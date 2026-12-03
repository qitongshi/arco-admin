package com.ontology.admin.auth.domain.service;

import com.ontology.admin.auth.domain.model.identity.IdentityStatus;
import com.ontology.admin.auth.domain.model.member.MemberStatus;
import com.ontology.admin.auth.domain.specification.AuthSpecifications;
import com.ontology.admin.common.domain.DomainRuleViolation;

import java.time.Instant;
import java.util.Objects;

/**
 * SessionValiditySpec —— A14 会话持续有效性领域服务。
 * 每次请求由网关调用：复核 identity / 成员 / permVersion 三项。
 * 任一失效即抛领域异常；身份停用或改密后存量会话无需黑名单即可失效。
 */
public final class SessionValiditySpec {

    private final Ports.PermissionVersionPort versionPort;

    public SessionValiditySpec(Ports.PermissionVersionPort versionPort) {
        this.versionPort = Objects.requireNonNull(versionPort);
    }

    public void assertValid(SessionSnapshot snapshot) {
        Objects.requireNonNull(snapshot, "会话快照不能为空");

        if (snapshot.identityStatus() == null || !snapshot.identityStatus().canAuthenticate()) {
            throw new DomainRuleViolation("A14", "自然人身份已停用，会话失效");
        }
        new AuthSpecifications.MemberActiveSpec().check(
                new AuthSpecifications.MemberCandidate(snapshot.memberStatus(), snapshot.lockedUntil()), "A14");

        if (versionPort.isStale(snapshot.sessionPermVersion())) {
            throw new DomainRuleViolation("A14", "权限版本已变更，需重算会话态");
        }
    }

    /** 每次请求由网关/应用服务组装的不可变快照 */
    public record SessionSnapshot(
            IdentityStatus identityStatus,
            MemberStatus memberStatus,
            Instant lockedUntil,
            long sessionPermVersion
    ) {}
}
