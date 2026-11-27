import com.ontology.admin.auth.domain.model.identity.*;
import com.ontology.admin.auth.domain.model.member.*;
import com.ontology.admin.auth.domain.model.session.*;
import com.ontology.admin.auth.domain.model.shared.*;
import com.ontology.admin.auth.domain.service.*;
import com.ontology.admin.auth.domain.specification.AuthSpecifications;
import com.ontology.admin.common.domain.DomainRuleViolation;

import java.time.Instant;
import java.util.List;
import java.util.Set;

/** Step 3 领域层冒烟测试：验证业务规则确实封装在聚合/规约内部，而非外移到 Service */
public class DomainSmokeTest {

    static int passed = 0;

    static void check(String name, boolean condition) {
        if (!condition) throw new AssertionError("FAIL: " + name);
        passed++;
        System.out.println("  PASS  " + name);
    }

    static void expectViolation(String name, String axiom, Runnable action) {
        try {
            action.run();
            throw new AssertionError("FAIL: " + name + "（应抛出 " + axiom + " 违规但未抛）");
        } catch (DomainRuleViolation e) {
            check(name + " -> " + axiom, axiom.equals(e.axiom()));
        }
    }

    public static void main(String[] args) {
        System.out.println("=== 领域规则冒烟测试（本体 V2.0 / A1~A17）===\n");

        // 端口桩实现（domain 不依赖框架，测试用内存桩即可）
        Ports.PasswordHasher hasher = new Ports.PasswordHasher() {
            public String hash(String raw) { return "H(" + raw + ")"; }
            public boolean matches(String raw, String h) { return h.equals("H(" + raw + ")"); }
        };
        Ports.IdentityUniquenessPort uniqueness = new Ports.IdentityUniquenessPort() {
            public boolean existsByEmail(Email e) { return false; }
            public boolean existsByMobile(Mobile m) { return false; }
        };
        Ports.UsernameUniquenessPort usernamePort = new Ports.UsernameUniquenessPort() {
            public boolean existsInTenant(TenantId t, String u) { return false; }
        };
        Ports.OrgTenantPort orgPort = new Ports.OrgTenantPort() {
            public boolean belongsToTenant(String orgId, TenantId t) { return true; }
            public List<String> subtreeOrgIds(String p) { return List.of(); }
        };
        Ports.DutyAssignmentPort dutyPort = new Ports.DutyAssignmentPort() {
            public List<ActiveDuty> dutiesOf(String identityId, String tenantId) {
                if (TenantId.PLATFORM.equals(tenantId)) {
                    return List.of(new ActiveDuty(DutyScope.PLATFORM, AdminDutyType.SYS_ADMIN, TenantId.platform()));
                }
                // 租户层已持有 SEC_ADMIN，再授予 AUDIT_ADMIN 即构成"未审批兼任"
                return List.of(new ActiveDuty(DutyScope.TENANT, AdminDutyType.SEC_ADMIN, new TenantId(tenantId)));
            }
            public boolean isConcurrentDutyApproved(String i, String t) { return false; }
        };

        System.out.println("[1] UserIdentity 聚合：A13 注册约束 + A11 状态机 + A8 口令不外泄");
        CredentialVerifier verifier = new CredentialVerifier(hasher);
        AuthSpecifications.IdentityContactUniqueSpec contactSpec =
                new AuthSpecifications.IdentityContactUniqueSpec(uniqueness);
        expectViolation("email/mobile 都为空时禁止注册", "A13",
                () -> UserIdentity.register(new IdentityId("id-1"), null, null, "pwd", verifier, contactSpec));
        UserIdentity identity = UserIdentity.register(new IdentityId("id-1"),
                new Email("a@b.com"), null, "pwd1", verifier, contactSpec);
        check("注册产生 IdentityCreated 事件", identity.peekDomainEvents().size() == 1);
        check("事件类型正确", identity.peekDomainEvents().get(0).eventType().equals("IdentityCreated"));
        check("Credential.toString 不泄露明文", identity.passwordHashForPersistence().equals("H(pwd1)")
                && !identity.toString().contains("pwd1"));
        identity.changePassword("pwd1", "pwd2", verifier);
        check("改密后事件含 PasswordChanged", identity.peekDomainEvents().stream()
                .anyMatch(e -> e.eventType().equals("PasswordChanged")));
        identity.disable();
        expectViolation("重复 disable 被状态机拒绝", "A11", identity::disable);

        System.out.println("\n[2] User 聚合：A1 组织同租户 + A13 用户名唯一 + A11 锁定/解锁");
        AuthSpecifications.UsernameUniqueInTenantSpec usernameSpec =
                new AuthSpecifications.UsernameUniqueInTenantSpec(usernamePort);
        AuthSpecifications.MemberOrgTenantMatchSpec orgSpec =
                new AuthSpecifications.MemberOrgTenantMatchSpec(orgPort);
        User user = User.joinTenant(new UserId("u-1"), new IdentityId("id-1"),
                new TenantId("t-1"), "zhangsan", "张三", new OrgId("o-1"),
                usernameSpec, orgSpec);
        check("入住产生 MemberJoined", user.peekDomainEvents().get(0).eventType().equals("MemberJoined"));
        user.lock(Instant.now().plusSeconds(60));
        check("锁定后状态 LOCKED", user.status() == MemberStatus.LOCKED);
        expectViolation("锁定期间不可重复 lock", "A11",
                () -> user.lock(Instant.now().plusSeconds(60)));
        user.unlock();
        check("解锁产生 UserUnlocked", user.peekDomainEvents().stream()
                .anyMatch(e -> e.eventType().equals("UserUnlocked")));
        expectViolation("平台域成员误用真实组织被拒", "A1", () -> User.joinTenant(
                new UserId("u-2"), new IdentityId("id-2"), TenantId.platform(),
                "admin", "平台管理员", new OrgId("o-1"), usernameSpec, orgSpec));

        System.out.println("\n[3] DutySeparationSpec：A16 平台层静态互斥 / 租户层兼任需审批");
        DutySeparationSpec dutySpec = new DutySeparationSpec(DutySeparationMatrix.platformDefault(), dutyPort);
        expectViolation("平台层同自然人兼任 SEC_ADMIN 被拒", "A16",
                () -> dutySpec.assertGrantAllowed("id-1", TenantId.PLATFORM,
                        DutyScope.PLATFORM, AdminDutyType.SEC_ADMIN));
        expectViolation("租户层未审批兼任被拒", "A16",
                () -> dutySpec.assertGrantAllowed("id-1", "t-1",
                        DutyScope.TENANT, AdminDutyType.AUDIT_ADMIN));

        System.out.println("\n[4] SessionState 聚合：A14 薄 token / 权限撤销零延迟 / A17 审计独占");
        SessionState session = SessionState.issue(new SessionId("s-1"),
                new IdentityId("id-1"), new TenantId("t-1"), new UserId("u-1"),
                null, Set.of(new PermKey("system:user:create")), 1L);
        check("初始会话有效", runs(() -> session.assertValid(1L)));
        expectViolation("permVersion 变更后旧会话被拒（权限撤销零延迟）", "A14",
                () -> session.assertValid(2L));
        session.refreshPermissions(Set.of(), 2L);
        check("重算后会话恢复有效且权限已回收",
                runs(() -> session.assertValid(2L)) && session.permKeys().isEmpty());
        check("普通成员无审计读权限", !session.canReadAuditLog());
        session.invalidate();
        expectViolation("失效会话被拒", "A14", () -> session.assertValid(2L));

        ActiveDuty auditDuty = new ActiveDuty(DutyScope.TENANT, AdminDutyType.AUDIT_ADMIN, new TenantId("t-1"));
        SessionState auditSession = SessionState.issue(new SessionId("s-2"),
                new IdentityId("id-9"), new TenantId("t-1"), new UserId("u-9"),
                auditDuty, Set.of(), 1L);
        check("审计管理员具备读权限（A17）", auditSession.canReadAuditLog());

        System.out.println("\n[5] TenantId：A15 平台域隔离");
        expectViolation("平台域访问真实租户数据被拒", "A15",
                () -> TenantId.platform().assertAccessible(new TenantId("t-1")));
        expectViolation("跨租户访问被拒", "A1",
                () -> new TenantId("t-1").assertAccessible(new TenantId("t-2")));

        System.out.println("\n=== 全部通过：" + passed + " 项断言 ===");
    }

    static boolean runs(Runnable r) {
        try { r.run(); return true; } catch (RuntimeException e) { return false; }
    }
}
