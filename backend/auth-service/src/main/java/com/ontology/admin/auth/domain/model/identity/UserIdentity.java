package com.ontology.admin.auth.domain.model.identity;

import com.ontology.admin.auth.domain.event.IdentityEvents;
import com.ontology.admin.auth.domain.model.shared.IdentityId;
import com.ontology.admin.auth.domain.service.CredentialVerifier;
import com.ontology.admin.auth.domain.specification.AuthSpecifications;
import com.ontology.admin.common.domain.AggregateRoot;
import com.ontology.admin.common.domain.DomainRuleViolation;

import java.time.Instant;
import java.util.Objects;

/**
 * UserIdentity —— 自然人身份聚合根（本体 V2.0 Class: UserIdentity）。
 *
 * 不变量：
 *  - A13：email / mobile 至少其一必填且全局唯一；
 *  - 不携带任何成员业务数据（角色、组织、配置全挂在 User 上）；
 *  - A8 / A2：passwordHash 只经 Credential 封装，绝不出现在 VO / 事件 / 日志；
 *  - A11：全局状态 ACTIVE↔DISABLED。
 *
 * 业务校验与状态流转全部在本聚合内部，application 层只做编排。
 */
public final class UserIdentity extends AggregateRoot<IdentityId> {

    private Email email;
    private Mobile mobile;
    private Credential credential;
    private IdentityStatus identityStatus;
    private final boolean realNameVerified;

    private UserIdentity(IdentityId id, Email email, Mobile mobile, Credential credential,
                         IdentityStatus status, boolean realNameVerified) {
        super(id);
        this.email = email;
        this.mobile = mobile;
        this.credential = Objects.requireNonNull(credential, "credential 不能为空");
        this.identityStatus = Objects.requireNonNull(status);
        this.realNameVerified = realNameVerified;
    }

    /** 注册 / 邀请注册：A13 唯一性与"至少其一"在本聚合内校验 */
    public static UserIdentity register(IdentityId id, Email email, Mobile mobile, String rawPassword,
                                        CredentialVerifier verifier,
                                        AuthSpecifications.IdentityContactUniqueSpec uniqueSpec) {
        uniqueSpec.check(new AuthSpecifications.ContactCandidate(email, mobile), "A13");
        UserIdentity identity = new UserIdentity(id, email, mobile, verifier.hash(rawPassword),
                IdentityStatus.ACTIVE, false);
        identity.registerEvent(new IdentityEvents.IdentityCreated(
                id.value(),
                email == null ? null : email.value(),
                mobile == null ? null : mobile.value(),
                Instant.now()));
        return identity;
    }

    /** 仓储重载用工厂（不产生事件） */
    public static UserIdentity restore(IdentityId id, Email email, Mobile mobile, Credential credential,
                                       IdentityStatus status, boolean realNameVerified, long version) {
        UserIdentity identity = new UserIdentity(id, email, mobile, credential, status, realNameVerified);
        identity.restoreVersion(version);
        return identity;
    }

    /** A2：凭证 + 全局状态校验（委托领域服务，判定仍是领域层职责） */
    public void authenticate(String rawPassword, CredentialVerifier verifier) {
        verifier.verify(credential, rawPassword, identityStatus);
    }

    /** A11：ACTIVE→DISABLED，语义上使全部会话失效（生效点由 A14 定义） */
    public void disable() {
        if (identityStatus == IdentityStatus.DISABLED) {
            throw new DomainRuleViolation("A11", "自然人身份已处于停用状态");
        }
        this.identityStatus = IdentityStatus.DISABLED;
        registerEvent(new IdentityEvents.IdentityDisabled(id().value(), Instant.now()));
    }

    public void enable() {
        if (identityStatus == IdentityStatus.ACTIVE) {
            throw new DomainRuleViolation("A11", "自然人身份已处于启用状态");
        }
        this.identityStatus = IdentityStatus.ACTIVE;
    }

    /** 改密：旧密码校验在聚合内；事件刻意不含 hash（A8） */
    public void changePassword(String oldRaw, String newRaw, CredentialVerifier verifier) {
        verifier.verify(credential, oldRaw, identityStatus);
        this.credential = verifier.hash(newRaw);
        registerEvent(new IdentityEvents.PasswordChanged(id().value(), Instant.now()));
    }

    /**
     * V3.1 管理性写操作：管理员重置口令，不校验旧密码。
     *
     * <p>与自助 changePassword(old,new) 并列：重置由管理员发起、无旧口令，故只经 verifier.hash 生成新哈希；
     * 复用 PasswordChanged 事件（载荷不含 hash，A8）；口令非空由 A2 的 verifier.hash 内校验。</p>
     */
    public void resetPassword(String newRaw, CredentialVerifier verifier) {
        this.credential = verifier.hash(newRaw);
        registerEvent(new IdentityEvents.PasswordChanged(id().value(), Instant.now()));
    }

    /** 换绑邮箱/手机号：A13 全局查重 */
    public void changeContact(Email newEmail, Mobile newMobile,
                              AuthSpecifications.IdentityContactUniqueSpec uniqueSpec) {
        uniqueSpec.check(new AuthSpecifications.ContactCandidate(newEmail, newMobile), "A13");
        this.email = newEmail;
        this.mobile = newMobile;
    }

    public Email email() { return email; }
    public Mobile mobile() { return mobile; }
    public IdentityStatus identityStatus() { return identityStatus; }
    public boolean realNameVerified() { return realNameVerified; }

    /** 仅 infrastructure 仓储持久化时可取，禁止传入 DTO / 事件 / 日志 */
    public String passwordHashForPersistence() { return credential.passwordHashForPersistence(); }
}
