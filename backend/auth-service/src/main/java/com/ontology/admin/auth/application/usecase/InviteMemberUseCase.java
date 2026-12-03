package com.ontology.admin.auth.application.usecase;

import com.ontology.admin.auth.application.Commands;
import com.ontology.admin.auth.application.Results;
import com.ontology.admin.auth.application.UseCaseDeps;
import com.ontology.admin.auth.domain.model.identity.Email;
import com.ontology.admin.auth.domain.model.identity.Mobile;
import com.ontology.admin.auth.domain.model.identity.UserIdentity;
import com.ontology.admin.auth.domain.model.member.User;
import com.ontology.admin.auth.domain.model.shared.IdentityId;
import com.ontology.admin.auth.domain.model.shared.OrgId;
import com.ontology.admin.auth.domain.model.shared.UserId;

import java.util.Objects;

/**
 * InviteMemberUseCase —— 邀请入住（裁决 4/5：同步强一致）。
 *
 * UserIdentity 与 User 属于同一限界上下文、同一库，因此用**本地事务**在一个原子操作里
 * 创建两个聚合，并把领域事件写入同事务的 Outbox；不使用 Saga、不产生孤儿 IdentityCreated。
 * IdentityCreated 在本体 V2.0 已降级为纯通知事件。
 */
public final class InviteMemberUseCase {

    private final UseCaseDeps d;

    public InviteMemberUseCase(UseCaseDeps deps) {
        this.d = Objects.requireNonNull(deps);
    }

    public Results.MemberResult execute(Commands.InviteMemberCommand cmd) {
        Objects.requireNonNull(cmd, "邀请入住命令不能为空");
        return d.tx().execute(() -> {
            Email email = blankToNull(cmd.email()) == null ? null : new Email(cmd.email());
            Mobile mobile = blankToNull(cmd.mobile()) == null ? null : new Mobile(cmd.mobile());
            OrgId orgId = blankToNull(cmd.orgId()) == null ? OrgId.root() : new OrgId(cmd.orgId());

            // A13 全局唯一 + A2 口令强度，判定在聚合 / CredentialVerifier 内
            UserIdentity identity = UserIdentity.register(
                    new IdentityId(d.ids().nextId()), email, mobile, cmd.rawPassword(),
                    d.verifier(), d.contactSpec());

            // A13 用户名全局唯一，判定在规约内
            User user = User.createUser(
                    new UserId(d.ids().nextId()), identity.id(),
                    cmd.username(), cmd.nickname(), orgId, d.usernameSpec());

            d.identityRepo().save(identity);
            d.userRepo().save(user);
            d.outbox().enqueue(identity.pullDomainEvents());
            d.outbox().enqueue(user.pullDomainEvents());

            return new Results.MemberResult(identity.id().value(), user.id().value(),
                    orgId.value());
        });
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s;
    }
}
