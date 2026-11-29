import com.ontology.admin.auth.domain.model.identity.*;
import com.ontology.admin.auth.domain.model.member.*;
import com.ontology.admin.auth.domain.model.session.*;
import com.ontology.admin.auth.domain.model.shared.*;
import com.ontology.admin.auth.domain.service.*;
import com.ontology.admin.auth.domain.specification.AuthSpecifications;
import com.ontology.admin.common.domain.CallContext;
import com.ontology.admin.common.domain.DomainEvent;
import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.common.domain.ValueObject;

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

        System.out.println("\n[6] CallContext（C08 / 方案 A）：统一调用上下文是技术载体，不是本体概念");
        CallContext full = CallContext.of("id-1", "u-1", "alice", "AUDIT_ADMIN", "PLATFORM", "PLATFORM");
        check("C08：identityId", "id-1".equals(full.identityId()));
        check("C08：userId", "u-1".equals(full.userId()));
        check("C08：username", "alice".equals(full.username()));
        check("C08：requesterDuty", "AUDIT_ADMIN".equals(full.requesterDuty()));
        check("C08：dutyScope", "PLATFORM".equals(full.dutyScope()));
        check("C08：requesterTenantId", "PLATFORM".equals(full.requesterTenantId()));
        check("C08：字段全 final（不可变）", allFieldsFinal(CallContext.class));
        check("C08：按值相等", full.equals(CallContext.of(
                "id-1", "u-1", "alice", "AUDIT_ADMIN", "PLATFORM", "PLATFORM")));
        check("C08：hashCode 一致", full.hashCode() == CallContext.of(
                "id-1", "u-1", "alice", "AUDIT_ADMIN", "PLATFORM", "PLATFORM").hashCode());
        check("C08：换租户即不等", !full.equals(CallContext.of(
                "id-1", "u-1", "alice", "AUDIT_ADMIN", "TENANT", "t1")));
        check("C08：实现 ValueObject", full instanceof ValueObject);
        check("C08：不实现 DomainEvent（不进第 1~12 组事件总表）",
                !DomainEvent.class.isAssignableFrom(CallContext.class));
        check("C08：PLATFORM / TENANT 是字符串协议而非新枚举",
                "PLATFORM".equals(CallContext.PLATFORM) && "TENANT".equals(CallContext.TENANT));
        check("C08：无集合 / Map 字段（零硬编码）", noCollectionFields(CallContext.class));
        check("C08：有会话态非系统触发", !full.isSystemTriggered());

        // 子决策 2「规约单点判定」：构造期只做结构性自洽，不判业务值域 / 跨字段一致性
        check("C08：构造期不判 dutyScope 值域（留给 A17 / A1 / A15 规约）", runs(() ->
                CallContext.of("id-1", "u-1", "alice", "AUDIT_ADMIN", "WEIRD", "t1")));
        check("C08：构造期不判 scope↔requesterTenantId 一致性（规约单点判定）", runs(() ->
                CallContext.of("id-1", "u-1", "alice", "AUDIT_ADMIN", "PLATFORM", "t1")));

        // 六字段逐一 null 拒绝
        check("C08：identityId null 拒绝", !runs(() ->
                CallContext.of(null, "u", "a", "D", "PLATFORM", "PLATFORM")));
        check("C08：userId null 拒绝", !runs(() ->
                CallContext.of("id", null, "a", "D", "PLATFORM", "PLATFORM")));
        check("C08：username null 拒绝", !runs(() ->
                CallContext.of("id", "u", null, "D", "PLATFORM", "PLATFORM")));
        check("C08：requesterDuty null 拒绝", !runs(() ->
                CallContext.of("id", "u", "a", null, "PLATFORM", "PLATFORM")));
        check("C08：dutyScope null 拒绝", !runs(() ->
                CallContext.of("id", "u", "a", "D", null, "PLATFORM")));
        check("C08：requesterTenantId null 拒绝", !runs(() ->
                CallContext.of("id", "u", "a", "D", "PLATFORM", null)));

        // 无会话态：复用 V2.1 / V2.2 已登记的空串口径，不新增枚举 / 哨兵 / 异常码
        CallContext sys = CallContext.forSystemOperation("TENANT", "t-7788");
        check("C08：系统态身份三字段空串", "".equals(sys.identityId())
                && "".equals(sys.userId()) && "".equals(sys.username()));
        check("C08：系统态 requesterDuty 空串", "".equals(sys.requesterDuty()));
        check("C08：系统态 isSystemTriggered", sys.isSystemTriggered());
        check("C08：系统态作用域显式指定", "TENANT".equals(sys.dutyScope()));
        check("C08：系统态目标租户显式指定（C04 错配闭环）", "t-7788".equals(sys.requesterTenantId()));
        check("C08：系统态与有会话态不等", !sys.equals(full));
        check("C08：系统态 dutyScope null 也拒绝", !runs(() ->
                CallContext.forSystemOperation(null, "t1")));
        check("C08：系统态 requesterTenantId null 也拒绝", !runs(() ->
                CallContext.forSystemOperation("TENANT", null)));

        System.out.println("\n=== 全部通过：" + passed + " 项断言 ===");
    }

    static boolean allFieldsFinal(Class<?> type) {
        for (java.lang.reflect.Field f : type.getDeclaredFields()) {
            if (!java.lang.reflect.Modifier.isFinal(f.getModifiers())) return false;
        }
        return true;
    }

    static boolean noCollectionFields(Class<?> type) {
        for (java.lang.reflect.Field f : type.getDeclaredFields()) {
            Class<?> ft = f.getType();
            if (java.util.Set.class.isAssignableFrom(ft) || java.util.List.class.isAssignableFrom(ft)
                    || java.util.Map.class.isAssignableFrom(ft) || ft.isArray()) return false;
        }
        return true;
    }

    static boolean runs(Runnable r) {
        try { r.run(); return true; } catch (RuntimeException e) { return false; }
    }
}
