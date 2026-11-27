package com.ontology.admin.auth.application.usecase;

import com.ontology.admin.auth.application.Commands;
import com.ontology.admin.auth.application.Results;
import com.ontology.admin.auth.application.UseCaseDeps;
import com.ontology.admin.auth.domain.model.member.User;
import com.ontology.admin.auth.domain.model.session.SessionState;
import com.ontology.admin.auth.domain.model.shared.ActiveDuty;
import com.ontology.admin.auth.domain.model.shared.PermKey;
import com.ontology.admin.auth.domain.model.shared.TenantId;
import com.ontology.admin.common.domain.DomainRuleViolation;

import java.time.Instant;
import java.util.Objects;
import java.util.Set;

/**
 * SwitchTenantUseCase —— 切换当前租户域。
 *
 * 与"访问其他租户数据"不同，切换 activeTenantId 是合法操作，因此这里不用
 * TenantId.assertAccessible（那会触发 A1）；真正的授权依据是 TenantSelector
 * 确认自然人在目标租户存在有效成员关系。
 * 唯一硬约束是 A15：平台域会话不得切入真实租户。
 */
public final class SwitchTenantUseCase {

    private final UseCaseDeps d;

    public SwitchTenantUseCase(UseCaseDeps deps) {
        this.d = Objects.requireNonNull(deps);
    }

    public Results.SwitchResult execute(Commands.SwitchTenantCommand cmd) {
        Objects.requireNonNull(cmd, "切换租户命令不能为空");
        Instant now = cmd.now() == null ? d.clock().instant() : cmd.now();
        SessionState session = UseCaseSupport.loadSession(d, cmd.sessionId());
        session.assertValid(d.versionPort().current(session.activeTenantId()));

        TenantId current = session.activeTenantId();
        TenantId target = new TenantId(cmd.targetTenantId());
        if (current.isPlatformDomain() && !target.isPlatformDomain()) {
            throw new DomainRuleViolation("A15", "平台域会话不得切换到真实租户");
        }
        if (!d.tenantStatusPort().isAvailable(target)) {
            throw new DomainRuleViolation("A14", "目标租户不可用");
        }

        User targetUser = d.tenantSelector().requireMembershipIn(
                session.identityId(), target, now);
        ActiveDuty active = d.materializer().resolveDuty(
                session.identityId(), target, cmd.requestedDuty());
        Set<PermKey> keys = d.materializer().collectPermissions(targetUser.id(), target);
        long version = d.materializer().currentVersion(target);

        // 履职身份在切换瞬间一次性确定，避免 activeDuty 被置空后的半成品会话态
        session.switchTenant(target, targetUser.id(), active, keys, version);
        d.tx().run(() -> {
            d.sessionRepo().save(session);
            d.outbox().enqueue(session.pullDomainEvents());
        });

        return new Results.SwitchResult(session.id().value(), target.value(),
                active == null ? null : active.duty().name(), session.canReadAuditLog());
    }
}
