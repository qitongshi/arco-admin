package com.ontology.admin.auth.application.usecase;

import com.ontology.admin.auth.application.Commands;
import com.ontology.admin.auth.application.Results;
import com.ontology.admin.auth.application.UseCaseDeps;
import com.ontology.admin.auth.domain.model.session.SessionState;
import com.ontology.admin.auth.domain.model.shared.ActiveDuty;
import com.ontology.admin.auth.domain.model.shared.DutyScope;
import com.ontology.admin.common.domain.DomainRuleViolation;

import java.util.Objects;

/**
 * SwitchDutyUseCase —— 租户层动态互斥下的履职身份切换（A16）。
 *
 * 切换后**不换发 token**：薄 token 本就不含 activeDuty，服务端 SessionState 更新后
 * 下一次请求的 A14 复核立即生效。这正是"薄 token + 服务端会话态"相对
 * "token 内嵌权限"的优势之一。
 */
public final class SwitchDutyUseCase {

    private final UseCaseDeps d;

    public SwitchDutyUseCase(UseCaseDeps deps) {
        this.d = Objects.requireNonNull(deps);
    }

    public Results.SwitchResult execute(Commands.SwitchDutyCommand cmd) {
        Objects.requireNonNull(cmd, "切换履职命令不能为空");
        if (cmd.targetDuty() == null) {
            throw new DomainRuleViolation("A16", "目标履职身份不能为空");
        }
        SessionState session = UseCaseSupport.loadSession(d, cmd.sessionId());
        session.assertValid(d.versionPort().current(session.activeTenantId()));

        if (session.activeTenantId().isPlatformDomain()) {
            throw new DomainRuleViolation("A16", "平台层三员静态互斥，不允许运行时切换履职身份");
        }

        ActiveDuty target = new ActiveDuty(DutyScope.TENANT,
                cmd.targetDuty(), session.activeTenantId());
        // 校验"目标必须是已持有身份"由 DutySeparationSpec 在聚合方法内部完成
        session.switchDuty(target, d.dutySpec());

        d.tx().run(() -> {
            d.sessionRepo().save(session);
            d.outbox().enqueue(session.pullDomainEvents());  // MemberDutySwitched → 审计
        });

        return new Results.SwitchResult(session.id().value(), session.activeTenantId().value(),
                target.duty().name(), session.canReadAuditLog());
    }
}
