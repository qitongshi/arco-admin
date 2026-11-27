package com.ontology.admin.auth.domain.model.member;

import com.ontology.admin.auth.domain.event.MemberEvents;
import com.ontology.admin.auth.domain.model.shared.IdentityId;
import com.ontology.admin.auth.domain.model.shared.OrgId;
import com.ontology.admin.auth.domain.model.shared.TenantId;
import com.ontology.admin.auth.domain.model.shared.UserId;
import com.ontology.admin.auth.domain.specification.AuthSpecifications;
import com.ontology.admin.common.domain.AggregateRoot;
import com.ontology.admin.common.domain.DomainRuleViolation;

import java.time.Instant;
import java.util.Objects;

/**
 * User —— 租户成员聚合根（本体 V2.0 Class: User，别名 TenantMembership）。
 *
 * 不变量：
 *  - A1：必属唯一租户（含 PLATFORM 哨兵域）；orgId 必须同租户（平台域取 PLATFORM_ORG）；
 *  - A13：username 租户内唯一；
 *  - A11：ACTIVE↔DISABLED、ACTIVE→LOCKED→ACTIVE 状态机在聚合内；
 *  - V2.0：userType 收敛为 NORMAL，管理员身份唯一来源 = Role（A4-2）。
 *
 * 注意：assignRole() 已移除（审计报告 P1-8）—— 授权动作唯一归属 Permission 上下文，
 * 本聚合只维护"成员身份"本身，不越界持有角色集合。
 */
public final class User extends AggregateRoot<UserId> {

    private final IdentityId identityId;
    private final TenantId tenantId;
    private final String username;
    private String nickname;
    private OrgId orgId;
    private MemberStatus status;
    private Instant lockedUntil;

    private User(UserId id, IdentityId identityId, TenantId tenantId, String username,
                 String nickname, OrgId orgId, MemberStatus status, Instant lockedUntil) {
        super(id);
        this.identityId = Objects.requireNonNull(identityId);
        this.tenantId = Objects.requireNonNull(tenantId);
        this.username = Objects.requireNonNull(username);
        this.nickname = Objects.requireNonNull(nickname);
        this.orgId = Objects.requireNonNull(orgId);
        this.status = Objects.requireNonNull(status);
        this.lockedUntil = lockedUntil;
    }

    /**
     * 入住租户（邀请入住 / 租户初始化 Saga 共用）。
     * A1 / A13 校验在聚合内完成，不做"先建再补"的半成品状态。
     */
    public static User joinTenant(UserId id, IdentityId identityId, TenantId tenantId,
                                  String username, String nickname, OrgId orgId,
                                  AuthSpecifications.UsernameUniqueInTenantSpec usernameSpec,
                                  AuthSpecifications.MemberOrgTenantMatchSpec orgSpec) {
        usernameSpec.check(new AuthSpecifications.UsernameCandidate(tenantId, username), "A13");
        orgSpec.check(new AuthSpecifications.OrgCandidate(tenantId, orgId), "A1");
        User user = new User(id, identityId, tenantId, username, nickname, orgId,
                MemberStatus.ACTIVE, null);
        user.registerEvent(new MemberEvents.MemberJoined(
                id.value(), identityId.value(), tenantId.value(), orgId.value(), Instant.now()));
        return user;
    }

    public static User restore(UserId id, IdentityId identityId, TenantId tenantId,
                               String username, String nickname, OrgId orgId,
                               MemberStatus status, Instant lockedUntil, long version) {
        User user = new User(id, identityId, tenantId, username, nickname, orgId, status, lockedUntil);
        user.restoreVersion(version);
        return user;
    }

    /** A11：状态流转合法性由 MemberStatus 枚举封装，聚合内强制校验 */
    private void transitTo(MemberStatus target) {
        if (!status.canTransitionTo(target)) {
            throw new DomainRuleViolation("A11",
                    "非法成员状态流转: " + status + " -> " + target);
        }
        this.status = target;
    }

    public void lock(Instant until) {
        if (until == null || !until.isAfter(Instant.now())) {
            throw new DomainRuleViolation("A11", "锁定到期时间必须晚于当前时间");
        }
        transitTo(MemberStatus.LOCKED);
        this.lockedUntil = until;
        registerEvent(new MemberEvents.UserLocked(id().value(), identityId.value(),
                tenantId.value(), until, Instant.now()));
    }

    /** 超时自动解锁：发 UserUnlocked（审计报告 P2-3 补齐） */
    public void unlock() {
        if (status != MemberStatus.LOCKED) {
            throw new DomainRuleViolation("A11", "仅锁定状态可解锁");
        }
        transitTo(MemberStatus.ACTIVE);
        this.lockedUntil = null;
        registerEvent(new MemberEvents.UserUnlocked(id().value(), identityId.value(),
                tenantId.value(), Instant.now()));
    }

    public void disable() { transitTo(MemberStatus.DISABLED); }

    public void enable() { transitTo(MemberStatus.ACTIVE); }

    public void changeNickname(String newNickname) {
        this.nickname = Objects.requireNonNull(newNickname);
    }

    /** A2 / A14：成员是否可登录（锁定过期视为可登录，由规约判定） */
    public boolean isActive(Instant now) {
        if (status == MemberStatus.ACTIVE) return true;
        return status == MemberStatus.LOCKED && lockedUntil != null && now.isAfter(lockedUntil);
    }

    public IdentityId identityId() { return identityId; }
    public TenantId tenantId() { return tenantId; }
    public String username() { return username; }
    public String nickname() { return nickname; }
    public OrgId orgId() { return orgId; }
    public MemberStatus status() { return status; }
    public Instant lockedUntil() { return lockedUntil; }
}
