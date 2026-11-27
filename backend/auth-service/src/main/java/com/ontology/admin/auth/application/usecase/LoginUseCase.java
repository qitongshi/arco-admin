package com.ontology.admin.auth.application.usecase;

import com.ontology.admin.auth.application.Commands;
import com.ontology.admin.auth.application.Results;
import com.ontology.admin.auth.application.UseCaseDeps;
import com.ontology.admin.auth.domain.event.SessionEvents;
import com.ontology.admin.auth.domain.model.identity.Email;
import com.ontology.admin.auth.domain.model.identity.Mobile;
import com.ontology.admin.auth.domain.model.identity.UserIdentity;
import com.ontology.admin.auth.domain.model.member.User;
import com.ontology.admin.auth.domain.model.session.SessionState;
import com.ontology.admin.auth.domain.model.shared.TenantId;
import com.ontology.admin.auth.domain.service.SessionValiditySpec;
import com.ontology.admin.common.domain.DomainRuleViolation;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * LoginUseCase —— 登录三段式编排（本体 A2 + A14 + A15 + A16）。
 *
 * ① tenantCode → tenantId（TenantStatusPort 本地快照，不跨上下文直查）
 * ② account    → UserIdentity（email / mobile / 租户内 username 三种入口）
 * ③ identity + tenantId → User（TenantSelector 校验有效成员关系与租户可用性）
 *
 * 业务判定全部委托给聚合/规约/领域服务：本类只负责顺序、事务与事件发布，
 * 不写"密码对不对""成员能不能登录""该激活哪个履职身份"这类规则。
 */
public final class LoginUseCase {

    private final UseCaseDeps d;

    public LoginUseCase(UseCaseDeps deps) {
        this.d = Objects.requireNonNull(deps);
    }

    public Results.LoginResult execute(Commands.LoginCommand cmd) {
        Objects.requireNonNull(cmd, "登录命令不能为空");
        Instant now = cmd.now() == null ? d.clock().instant() : cmd.now();
        String resolvedIdentityId = null;

        try {
            // ①
            TenantId tenantId = d.tenantStatusPort().resolveTenantId(cmd.tenantCode());
            if (tenantId == null || !d.tenantStatusPort().isAvailable(tenantId)) {
                throw new DomainRuleViolation("A2", "租户编码无效或租户不可用");
            }
            // ②
            UserIdentity identity = resolveIdentity(tenantId, cmd.account());
            resolvedIdentityId = identity.id().value();
            // ③
            User user = d.tenantSelector().requireMembershipIn(identity.id(), tenantId, now);

            // A2：凭证与自然人状态，判定在 CredentialVerifier / 聚合内
            identity.authenticate(cmd.rawPassword(), d.verifier());

            // A14：登录前置复核（版本取当前值，此处不会 stale）
            long version = d.materializer().currentVersion(tenantId);
            d.validitySpec().assertValid(new SessionValiditySpec.SessionSnapshot(
                    identity.identityStatus(), user.status(), user.lockedUntil(),
                    tenantId, tenantId, version));

            // A16 履职身份 + A3 权限并集 + 服务端会话态，一次性签发
            SessionState session = d.materializer().issue(
                    identity.id(), tenantId, user.id(), cmd.requestedDuty());
            session.recordLogin(cmd.loginType());

            List<String> tenants = d.tenantSelector()
                    .availableMemberships(identity.id(), now).stream()
                    .map(u -> u.tenantId().value())
                    .toList();
            List<String> duties = d.materializer().availableDuties(identity.id(), tenantId);

            // 事务内保存会话 + 投递事件；token 在提交成功后才签发，避免回滚后残留有效串
            String token = d.tx().execute(() -> {
                d.sessionRepo().save(session);
                d.outbox().enqueue(session.pullDomainEvents());
                return d.tokenIssuer().issue(session);
            });

            return new Results.LoginResult(
                    token, session.id().value(), identity.id().value(), user.id().value(),
                    tenantId.value(),
                    session.activeDuty() == null ? null : session.activeDuty().duty().name(),
                    duties, tenants);

        } catch (DomainRuleViolation e) {
            // 失败路径无聚合可挂事件，走独立审计通道（不参与业务事务）
            d.failureRecorder().record(new SessionEvents.LoginFailed(
                    resolvedIdentityId, cmd.tenantCode(), e.axiom(), now));
            throw e;
        }
    }

    /** 统一错误信息，避免通过报错差异枚举账号（A2 安全性） */
    private UserIdentity resolveIdentity(TenantId tenantId, String account) {
        if (account == null || account.isBlank()) {
            throw new DomainRuleViolation("A2", "凭证无效或账号不存在");
        }
        Optional<UserIdentity> found;
        try {
            if (account.contains("@")) {
                found = d.identityRepo().findByEmail(new Email(account));
            } else if (account.matches("1[3-9][0-9]{9}")) {
                found = d.identityRepo().findByMobile(new Mobile(account));
            } else {
                found = d.userRepo().findByTenantAndUsername(tenantId, account)
                        .flatMap(u -> d.identityRepo().findById(u.identityId()));
            }
        } catch (IllegalArgumentException e) {
            throw new DomainRuleViolation("A2", "凭证无效或账号不存在");
        }
        return found.orElseThrow(() -> new DomainRuleViolation("A2", "凭证无效或账号不存在"));
    }
}
