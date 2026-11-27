package com.ontology.admin.auth.domain.service;

import com.ontology.admin.auth.domain.model.identity.IdentityStatus;
import com.ontology.admin.auth.domain.model.member.MemberStatus;
import com.ontology.admin.auth.domain.specification.AuthSpecifications;
import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.auth.domain.model.shared.TenantId;

import java.time.Instant;
import java.util.Objects;

/**
 * SessionValiditySpec —— A14 会话持续有效性领域服务。
 * 每次请求由网关调用：复核 identity / 成员 / 租户 / 履职身份 / permVersion 五项。
 * 任一失效即抛领域异常；身份停用或改密后存量会话无需黑名单即可失效。
 */
public final class SessionValiditySpec {

    private final Ports.TenantStatusPort tenantStatusPort;
    private final Ports.PermissionVersionPort versionPort;

    public SessionValiditySpec(Ports.TenantStatusPort tenantStatusPort,
                               Ports.PermissionVersionPort versionPort) {
        this.tenantStatusPort = Objects.requireNonNull(tenantStatusPort);
        this.versionPort = Objects.requireNonNull(versionPort);
    }

    public void assertValid(SessionSnapshot snapshot) {
        Objects.requireNonNull(snapshot, "会话快照不能为空");

        if (snapshot.identityStatus() == null || !snapshot.identityStatus().canAuthenticate()) {
            throw new DomainRuleViolation("A14", "自然人身份已停用，会话失效");
        }
        new AuthSpecifications.MemberActiveSpec().check(
                new AuthSpecifications.MemberCandidate(snapshot.memberStatus(), snapshot.lockedUntil()), "A14");

        if (snapshot.tenantId() == null || !tenantStatusPort.isAvailable(snapshot.tenantId())) {
            throw new DomainRuleViolation("A14", "租户不可用，会话失效");
        }
        // A15：平台域会话不得访问真实租户数据
        if (tenantStatusPort.isPlatformDomain(snapshot.tenantId())
                && snapshot.accessedTenantId() != null
                && !snapshot.accessedTenantId().isPlatformDomain()) {
            throw new DomainRuleViolation("A15", "平台域会话越权访问真实租户数据");
        }
        if (versionPort.isStale(snapshot.tenantId(), snapshot.sessionPermVersion())) {
            throw new DomainRuleViolation("A14", "权限版本已变更，需重算会话态");
        }
    }

    /** 每次请求由网关/应用服务组装的不可变快照 */
    public record SessionSnapshot(
            IdentityStatus identityStatus,
            MemberStatus memberStatus,
            Instant lockedUntil,
            TenantId tenantId,
            TenantId accessedTenantId,
            long sessionPermVersion
    ) {}
}
