package com.ontology.admin.auth.domain.service;

import com.ontology.admin.auth.domain.model.identity.Credential;
import com.ontology.admin.auth.domain.model.identity.IdentityStatus;
import com.ontology.admin.auth.domain.specification.AuthSpecifications;
import com.ontology.admin.common.domain.DomainRuleViolation;

import java.util.Objects;

/**
 * CredentialVerifier —— A2 认证前半段的领域服务。
 * 校验凭证与自然人状态；成员/租户状态由 SessionValiditySpec 在 A14 链路中继续校验。
 * 注意：这里不写"登录"编排（那是 application 层），只判定领域事实。
 */
public final class CredentialVerifier {

    private final Ports.PasswordHasher hasher;
    private final AuthSpecifications.IdentityActiveSpec identityActiveSpec;

    public CredentialVerifier(Ports.PasswordHasher hasher) {
        this.hasher = Objects.requireNonNull(hasher);
        this.identityActiveSpec = new AuthSpecifications.IdentityActiveSpec();
    }

    public void verify(Credential stored, String rawPassword, IdentityStatus status) {
        if (stored == null || rawPassword == null || !hasher.matches(rawPassword, stored.passwordHashForPersistence())) {
            throw new DomainRuleViolation("A2", "凭证校验失败");
        }
        identityActiveSpec.check(status, "A2");
    }

    public Credential hash(String rawPassword) {
        if (rawPassword == null || rawPassword.isBlank()) {
            throw new DomainRuleViolation("A2", "口令不能为空");
        }
        return new Credential(hasher.hash(rawPassword));
    }
}
