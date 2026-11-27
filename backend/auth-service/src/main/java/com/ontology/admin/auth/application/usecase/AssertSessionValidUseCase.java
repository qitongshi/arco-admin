package com.ontology.admin.auth.application.usecase;

import com.ontology.admin.auth.application.Commands;
import com.ontology.admin.auth.application.Results;
import com.ontology.admin.auth.application.UseCaseDeps;
import com.ontology.admin.auth.domain.model.identity.UserIdentity;
import com.ontology.admin.auth.domain.model.member.User;
import com.ontology.admin.auth.domain.model.session.SessionState;
import com.ontology.admin.auth.domain.model.shared.PermKey;
import com.ontology.admin.auth.domain.model.shared.TenantId;
import com.ontology.admin.auth.domain.service.SessionValiditySpec;
import com.ontology.admin.common.domain.DomainRuleViolation;

import java.util.Objects;
import java.util.Set;

/**
 * AssertSessionValidUseCase —— A14「每次请求」会话持续有效性复核。
 *
 * 由 Step 4 的 Gateway 全局过滤器在路由前调用，五项复核：
 *   identity 状态 / 成员状态 / 租户状态 / 平台域隔离 / permVersion。
 *
 * permVersion 不一致时不直接拒绝，而是**重算后放行**（懒失效）：
 * 重新向 Permission 上下文拉权限并集 → refreshPermissions → 再执行规约校验。
 * 这样角色变更导致的权限撤销零延迟生效，且不会触发缓存清理风暴。
 */
public final class AssertSessionValidUseCase {

    private final UseCaseDeps d;

    public AssertSessionValidUseCase(UseCaseDeps deps) {
        this.d = Objects.requireNonNull(deps);
    }

    public Results.SessionAssertionResult execute(Commands.AssertSessionCommand cmd) {
        Objects.requireNonNull(cmd, "会话复核命令不能为空");
        SessionState session = UseCaseSupport.loadSession(d, cmd.sessionId());

        UserIdentity identity = d.identityRepo().findById(session.identityId())
                .orElseThrow(() -> new DomainRuleViolation("A14", "自然人身份不存在，会话失效"));
        User user = d.userRepo().findByTenantAndId(session.activeTenantId(), session.userId())
                .orElseThrow(() -> new DomainRuleViolation("A14", "成员关系已失效，会话失效"));

        TenantId accessed = cmd.accessedTenantId() == null
                ? session.activeTenantId() : new TenantId(cmd.accessedTenantId());
        // A1 跨租户 / A15 平台域越权，都收敛在这一处断言
        session.activeTenantId().assertAccessible(accessed);

        long current = d.versionPort().current(session.activeTenantId());
        boolean stale = d.versionPort().isStale(session.activeTenantId(), session.permVersion());
        if (stale) {
            Set<PermKey> fresh = d.materializer().collectPermissions(user.id(), session.activeTenantId());
            session.refreshPermissions(fresh, current);
        }

        d.validitySpec().assertValid(new SessionValiditySpec.SessionSnapshot(
                identity.identityStatus(), user.status(), user.lockedUntil(),
                session.activeTenantId(), accessed, current));
        session.assertValid(current);

        if (stale) {
            d.tx().run(() -> {
                d.sessionRepo().save(session);
                d.outbox().enqueue(session.pullDomainEvents());
            });
        }

        return new Results.SessionAssertionResult(
                session.id().value(), stale, current, session.canReadAuditLog());
    }
}
