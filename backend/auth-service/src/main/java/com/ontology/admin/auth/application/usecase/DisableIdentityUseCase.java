package com.ontology.admin.auth.application.usecase;

import com.ontology.admin.auth.application.Commands;
import com.ontology.admin.auth.application.Results;
import com.ontology.admin.auth.application.UseCaseDeps;
import com.ontology.admin.auth.domain.model.identity.UserIdentity;
import com.ontology.admin.auth.domain.model.shared.IdentityId;
import com.ontology.admin.common.domain.DomainRuleViolation;

import java.util.Objects;

/**
 * DisableIdentityUseCase —— A11 停用自然人身份，并让 A14 立即生效。
 *
 * 由于每次请求都会复核 identity 状态，本用例只需把存量会话置为 invalidated，
 * 无需维护 token 黑名单；这也避免"停用了但旧 token 还能用到过期"的窗口。
 */
public final class DisableIdentityUseCase {

    private final UseCaseDeps d;

    public DisableIdentityUseCase(UseCaseDeps deps) {
        this.d = Objects.requireNonNull(deps);
    }

    public Results.EmptyResult execute(Commands.DisableIdentityCommand cmd) {
        Objects.requireNonNull(cmd, "停用身份命令不能为空");
        d.tx().run(() -> {
            UserIdentity identity = d.identityRepo().findById(new IdentityId(cmd.identityId()))
                    .orElseThrow(() -> new DomainRuleViolation("A11", "自然人身份不存在"));
            identity.disable();                       // A11 状态机在聚合内
            d.identityRepo().save(identity);
            d.sessionRepo().invalidateByIdentityId(identity.id());  // A14 存量会话失效
            d.outbox().enqueue(identity.pullDomainEvents());
        });
        return new Results.EmptyResult(true);
    }
}
