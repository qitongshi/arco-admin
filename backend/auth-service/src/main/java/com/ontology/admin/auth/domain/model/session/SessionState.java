package com.ontology.admin.auth.domain.model.session;

import com.ontology.admin.auth.domain.event.SessionEvents;
import com.ontology.admin.auth.domain.model.shared.ActiveDuty;
import com.ontology.admin.auth.domain.model.shared.IdentityId;
import com.ontology.admin.auth.domain.model.shared.PermKey;
import com.ontology.admin.auth.domain.model.shared.UserId;
import com.ontology.admin.auth.domain.service.DutySeparationSpec;
import com.ontology.admin.common.domain.AggregateRoot;
import com.ontology.admin.common.domain.DomainRuleViolation;

import java.time.Instant;
import java.util.Objects;
import java.util.Set;

/**
 * SessionState —— 服务端会话聚合根（V3.0 单租户，裁决 3/5 薄 token 的落点）。
 *
 * 关键：token 只携带 sessionId / identityId / userId，**不携带 permKeys / activeDuty**。
 * 权限与履职身份的权威状态全部在这里，由 A14 每次请求复核、permVersion 懒失效驱动重算。
 * 因此权限撤销零延迟生效（P0-2 修复）。
 */
public final class SessionState extends AggregateRoot<SessionId> {

    private final IdentityId identityId;
    private UserId userId;
    private ActiveDuty activeDuty;          // 可空：普通成员无履职身份
    private Set<PermKey> permKeys;
    private long permVersion;
    private boolean invalidated;
    private final Instant issuedAt;

    private SessionState(SessionId id, IdentityId identityId, UserId userId,
                         ActiveDuty activeDuty, Set<PermKey> permKeys, long permVersion) {
        super(id);
        this.identityId = Objects.requireNonNull(identityId);
        this.userId = Objects.requireNonNull(userId);
        this.activeDuty = activeDuty;
        this.permKeys = Set.copyOf(Objects.requireNonNull(permKeys));
        this.permVersion = permVersion;
        this.invalidated = false;
        this.issuedAt = Instant.now();
    }

    /** 签发会话：由 application 层在 A2 全部通过、DutySeparationSpec 校验后调用 */
    public static SessionState issue(SessionId id, IdentityId identityId, UserId userId,
                                     ActiveDuty activeDuty, Set<PermKey> permKeys, long permVersion) {
        return new SessionState(id, identityId, userId, activeDuty, permKeys, permVersion);
    }

    public static SessionState restore(SessionId id, IdentityId identityId, UserId userId,
                                       ActiveDuty activeDuty, Set<PermKey> permKeys,
                                       long permVersion, boolean invalidated,
                                       Instant issuedAt, long version) {
        SessionState s = new SessionState(id, identityId, userId, activeDuty, permKeys, permVersion);
        s.invalidated = invalidated;
        s.restoreVersion(version);
        return s;
    }

    /**
     * 登录成功这一领域事实由会话聚合自己登记，避免 application 层"伪造"领域事件。
     * 注意载荷不含 permKeys / passwordHash（A8 + 薄 token 约定）。
     */
    public void recordLogin(String loginType) {
        registerEvent(new SessionEvents.LoginSucceeded(
                identityId.value(), userId.value(),
                loginType == null ? "PASSWORD" : loginType, Instant.now()));
    }

    /** A14：每次请求前置断言；权限版本不一致时重算而不是直接放行 */
    public void assertValid(long currentPermVersion) {
        if (invalidated) {
            throw new DomainRuleViolation("A14", "会话已失效");
        }
        if (currentPermVersion != permVersion) {
            throw new DomainRuleViolation("A14", "权限版本不一致，需重算服务端会话态");
        }
    }

    /** 权限重算：版本不一致时由 application 调 PermissionGrantCollector 后写回 */
    public void refreshPermissions(Set<PermKey> newKeys, long newVersion) {
        this.permKeys = Set.copyOf(newKeys);
        this.permVersion = newVersion;
        this.invalidated = false;
        bumpVersion();
    }

    /** A16：切换履职身份，必须换发会话并入审计 */
    public void switchDuty(ActiveDuty target, DutySeparationSpec spec) {
        if (invalidated) throw new DomainRuleViolation("A14", "会话已失效，不能切换履职身份");
        spec.assertSwitchAllowed(identityId.value(), target);
        String from = activeDuty == null ? "NONE" : activeDuty.duty().name();
        this.activeDuty = target;
        registerEvent(new SessionEvents.MemberDutySwitched(
                identityId.value(), userId.value(), from, target.duty().name(), Instant.now()));
    }

    /** A14：identity 停用 / 改密 / 退出时使会话失效，无需黑名单 */
    public void invalidate() {
        this.invalidated = true;
    }

    public IdentityId identityId() { return identityId; }
    public UserId userId() { return userId; }
    public ActiveDuty activeDuty() { return activeDuty; }
    public Set<PermKey> permKeys() { return permKeys; }
    public long permVersion() { return permVersion; }
    public boolean invalidated() { return invalidated; }
    public Instant issuedAt() { return issuedAt; }

    /** A17：审计日志读权限判定收敛到会话聚合，避免散落在 Controller */
    public boolean canReadAuditLog() {
        return !invalidated && activeDuty != null && activeDuty.canReadAuditLog();
    }
}
