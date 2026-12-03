import com.ontology.admin.auth.bootstrap.AdapterWiring;
import com.ontology.admin.auth.domain.model.session.SessionId;
import com.ontology.admin.auth.domain.model.session.SessionState;
import com.ontology.admin.auth.domain.model.shared.AdminDutyType;
import com.ontology.admin.auth.domain.model.shared.IdentityId;
import com.ontology.admin.auth.domain.model.shared.UserId;
import com.ontology.admin.auth.infrastructure.session.InMemoryTokenIssuer;
import com.ontology.admin.auth.interfaces.ApiException;
import com.ontology.admin.auth.interfaces.ApiErrors;
import com.ontology.admin.auth.interfaces.AuthDtos;
import com.ontology.admin.common.domain.DomainErrorMapping;
import com.ontology.admin.common.domain.DomainEvent;
import com.ontology.admin.common.domain.DomainRuleViolation;

import java.util.Set;

/**
 * application → infrastructure → interfaces 三层贯通冒烟测试。
 *
 * 延续 domain 层的验证风格：纯 main 方法、零测试框架依赖，保证
 * "领域层纯净"这一约束在本轮依然成立（不引 JUnit / Spring Test / Mockito）。
 */
public class LayeredSmokeTest {

    static int passed = 0;

    static void check(String name, boolean condition) {
        if (!condition) throw new AssertionError("FAIL: " + name);
        passed++;
        System.out.println("  PASS  " + name);
    }

    static void expectApi(String name, int status, String axiom, Runnable action) {
        try {
            action.run();
            throw new AssertionError("FAIL: " + name + "（应被拒绝但未抛异常）");
        } catch (ApiException e) {
            check(name + " -> " + status + "/" + axiom,
                    e.error().status() == status && e.error().axiom().equals(axiom));
        }
    }

    public static void main(String[] args) {
        System.out.println("=== 三层贯通冒烟测试（本体 V3.0 单租户）===\n");

        AdapterWiring w = new AdapterWiring();

        System.out.println("[1] 邀请入住：同库本地事务 + 事件同事务入 Outbox（裁决 4/5）");
        AuthDtos.MemberResponse m = w.authApi.inviteMember(new AuthDtos.InviteMemberRequest(
                "zhangsan@acme.com", "13800138000", "P@ssw0rd",
                "zhangsan", "张三", "ORG-1"));
        check("自然人身份与成员分别落库", w.identityRepo.findById(new IdentityId(m.identityId())).isPresent()
                && w.userRepo.findById(new UserId(m.userId())).isPresent());
        check("仅一次本地事务提交", w.tx.commits() == 1);
        check("IdentityCreated 与 MemberJoined 同批入 Outbox",
                w.outbox.exists("IdentityCreated") && w.outbox.exists("MemberJoined"));
        check("IdentityCreated 事件不含 passwordHash（A8）", w.outbox.published().stream()
                .filter(e -> e.eventType().equals("IdentityCreated"))
                .allMatch(e -> !e.payload().containsKey("passwordHash")));
        int commitsBefore = w.tx.commits();
        expectApi("用户名全局重复被拒（A13）", 409, "A13",
                () -> w.authApi.inviteMember(new AuthDtos.InviteMemberRequest(
                        "other@acme.com", null, "P@ssw0rd",
                        "zhangsan", "重复用户", "ORG-1")));
        check("失败用例未产生事务提交", w.tx.commits() == commitsBefore);

        System.out.println("\n[2] 登录三段式 + 薄 token 契约（A2 / A14）");
        w.seedPermissions(m.userId(), Set.of("system:user:create", "system:role:list"));
        AuthDtos.LoginResponse login = w.authApi.login(new AuthDtos.LoginRequest(
                "zhangsan", "P@ssw0rd", null, "PASSWORD"));
        String claims = InMemoryTokenIssuer.decode(login.token());
        check("token 仅含三个薄字段", claims.contains("sid=") && claims.contains("iid=")
                && claims.contains("uid="));
        check("token 不含权限标识", !claims.contains("system:user:create"));
        check("token 不含明文口令", !claims.contains("P@ssw0rd"));
        check("token 不含履职身份", !claims.toLowerCase().contains("duty"));
        check("登录响应不含 activeDuty（普通成员）", login.activeDuty() == null);
        check("登录成功事件由会话聚合登记", w.outbox.exists("LoginSucceeded"));
        expectApi("错误口令被拒（A2 → 401）", 401, "A2",
                () -> w.authApi.login(new AuthDtos.LoginRequest(
                        "zhangsan", "wrong", null, "PASSWORD")));
        check("登录失败走独立审计留痕", w.failures.size() == 1);
        check("失败记录不含口令", w.failures.recorded().get(0).payload().values().stream()
                .noneMatch(v -> String.valueOf(v).contains("wrong")));

        System.out.println("\n[3] A14 每次请求复核 + permVersion 懒失效（权限撤销零延迟）");
        AuthDtos.SessionAssertionResponse a1 =
                w.authApi.assertSession(new AuthDtos.AssertSessionRequest(login.sessionId()));
        check("首次复核放行且未重算", !a1.refreshed() && a1.permVersion() == 1L);
        check("普通成员无审计读权限（A17）", !a1.canReadAuditLog());
        w.revokeAllPermissions(m.userId()).bumpPermissionVersion();
        AuthDtos.SessionAssertionResponse a2 =
                w.authApi.assertSession(new AuthDtos.AssertSessionRequest(login.sessionId()));
        check("permVersion 变更触发懒失效重算", a2.refreshed() && a2.permVersion() == 2L);
        SessionState s = w.sessionRepo.findById(new SessionId(login.sessionId())).orElseThrow();
        check("重算后权限即时回收", s.permKeys().isEmpty());

        System.out.println("\n[4] A16 三权分立 + A17 审计独占");
        AuthDtos.MemberResponse auditor = w.authApi.inviteMember(new AuthDtos.InviteMemberRequest(
                "lisi@acme.com", null, "Li@12345",
                "lisi", "审计员", "ORG-1"));
        w.seedDuty(auditor.identityId(), AdminDutyType.AUDIT_ADMIN);
        AuthDtos.LoginResponse auditLogin = w.authApi.login(new AuthDtos.LoginRequest(
                "lisi", "Li@12345", null, "PASSWORD"));
        check("审计管理员登录激活 AUDIT_ADMIN", "AUDIT_ADMIN".equals(auditLogin.activeDuty()));
        check("审计管理员具备审计读权限（A17）", w.authApi.assertSession(
                new AuthDtos.AssertSessionRequest(auditLogin.sessionId())).canReadAuditLog());
        // 历史兼任数据：多身份时必须显式指定本次激活身份
        w.seedDuty(auditor.identityId(), AdminDutyType.SEC_ADMIN);
        expectApi("兼任多身份未显式选择被拒（A16）", 403, "A16",
                () -> w.authApi.login(new AuthDtos.LoginRequest(
                        "lisi", "Li@12345", null, "PASSWORD")));
        AuthDtos.LoginResponse lisi2 = w.authApi.login(new AuthDtos.LoginRequest(
                "lisi", "Li@12345", AdminDutyType.AUDIT_ADMIN, "PASSWORD"));
        check("显式指定后激活唯一 ActiveDuty", "AUDIT_ADMIN".equals(lisi2.activeDuty()));
        check("履职切换器只返回已持有身份", lisi2.availableDuties().size() == 2);
        AuthDtos.SwitchResponse sw = w.authApi.switchDuty(
                new AuthDtos.SwitchDutyRequest(lisi2.sessionId(), AdminDutyType.SEC_ADMIN));
        check("切换履职后失去审计读权限", "SEC_ADMIN".equals(sw.activeDuty())
                && !sw.canReadAuditLog());
        check("履职切换强制入审计事件", w.outbox.exists("MemberDutySwitched"));
        expectApi("切换到未持有身份被拒（A16）", 403, "A16",
                () -> w.authApi.switchDuty(new AuthDtos.SwitchDutyRequest(
                        lisi2.sessionId(), AdminDutyType.SYS_ADMIN)));

        System.out.println("\n[5] A11 停用身份 / 退出 → A14 立即生效");
        w.authApi.disableIdentity(m.identityId());
        expectApi("停用自然人后存量会话失效（A14 → 401）", 401, "A14",
                () -> w.authApi.assertSession(new AuthDtos.AssertSessionRequest(
                        login.sessionId())));
        w.authApi.logout(auditLogin.sessionId());
        expectApi("退出后会话失效（A14 → 401）", 401, "A14",
                () -> w.authApi.assertSession(new AuthDtos.AssertSessionRequest(
                        auditLogin.sessionId())));

        System.out.println("\n[6] C10 共享异常映射表（方案 A / 共享内核 + A20 升 409）");
        check("C10：A2 → 401", DomainErrorMapping.statusOf("A2") == 401);
        check("C10：A14 → 401", DomainErrorMapping.statusOf("A14") == 401);
        check("C10：A16 → 403", DomainErrorMapping.statusOf("A16") == 403);
        check("C10：A17 → 403", DomainErrorMapping.statusOf("A17") == 403);
        check("C10：A11 → 409", DomainErrorMapping.statusOf("A11") == 409);
        check("C10：A13 → 409", DomainErrorMapping.statusOf("A13") == 409);
        check("C10：A20 → 409（升档，原 default 400）", DomainErrorMapping.statusOf("A20") == 409);
        check("C10：A18 → 400（未升档）", DomainErrorMapping.statusOf("A18") == 400);
        check("C10：A19 → 400（未升档）", DomainErrorMapping.statusOf("A19") == 400);
        check("C10：A12 → 400（default）", DomainErrorMapping.statusOf("A12") == 400);
        check("C10：未知公理 → 400 兜底", DomainErrorMapping.statusOf("A99") == 400);
        check("C10：null → 400 兜底", DomainErrorMapping.statusOf(null) == 400);
        DomainErrorMapping.HttpError e20 = DomainErrorMapping.of(new DomainRuleViolation("A20", "挂到停用分支"));
        check("C10：of(A20) 状态码 409", e20.status() == 409);
        check("C10：of(A20) 错误码 DOMAIN_A20", "DOMAIN_A20".equals(e20.code()));
        check("C10：of(A20) 载荷公理号 A20", "A20".equals(e20.axiom()));
        DomainErrorMapping.HttpError facade = ApiErrors.of(new DomainRuleViolation("A13", "唯一性冲突"));
        check("C10：auth 门面委托共享表（A13 → 409）", facade.status() == 409);
        check("C10：门面返回类型即共享 HttpError", facade instanceof DomainErrorMapping.HttpError);

        long total = w.outbox.published().stream().map(DomainEvent::eventType).distinct().count();
        check("Outbox 事件类型覆盖完整（>=5 类）", total >= 5);
        System.out.println("\n=== 全部通过：" + passed + " 项断言；Outbox 事件类型 " + total + " 类 ===");
    }
}
