package com.ontology.admin.auth.domain.specification;

import com.ontology.admin.auth.domain.model.identity.Email;
import com.ontology.admin.auth.domain.model.identity.IdentityStatus;
import com.ontology.admin.auth.domain.model.identity.Mobile;
import com.ontology.admin.auth.domain.model.member.MemberStatus;
import com.ontology.admin.auth.domain.service.Ports;
import com.ontology.admin.common.domain.Specification;

import java.time.Instant;
import java.util.Objects;

/** 认证相关规约集合（对应本体公理 A1 / A2 / A11 / A13） */
public final class AuthSpecifications {

    private AuthSpecifications() {}

    /** A13：email/mobile 至少其一必填，且全局唯一 */
    public static final class IdentityContactUniqueSpec implements Specification<ContactCandidate> {
        private final Ports.IdentityUniquenessPort port;
        public IdentityContactUniqueSpec(Ports.IdentityUniquenessPort port) {
            this.port = Objects.requireNonNull(port);
        }
        @Override public boolean isSatisfiedBy(ContactCandidate c) {
            if (c.email() == null && c.mobile() == null) return false;
            if (c.email() != null && port.existsByEmail(c.email())) return false;
            return c.mobile() == null || !port.existsByMobile(c.mobile());
        }
    }

    public record ContactCandidate(Email email, Mobile mobile) {}

    /** A2：自然人状态可认证 */
    public static final class IdentityActiveSpec implements Specification<IdentityStatus> {
        @Override public boolean isSatisfiedBy(IdentityStatus s) {
            return s != null && s.canAuthenticate();
        }
    }

    /** A11：成员状态 ACTIVE 且未锁定（或锁定已过期） */
    public static final class MemberActiveSpec implements Specification<MemberCandidate> {
        @Override public boolean isSatisfiedBy(MemberCandidate c) {
            if (c.status() == null) return false;
            if (c.status() == MemberStatus.ACTIVE) return true;
            if (c.status() == MemberStatus.LOCKED) {
                return c.lockedUntil() != null && Instant.now().isAfter(c.lockedUntil());
            }
            return false;
        }
    }

    public record MemberCandidate(MemberStatus status, Instant lockedUntil) {}

    /** A13：username 租户内唯一 */
    public static final class UsernameUniqueInTenantSpec implements Specification<UsernameCandidate> {
        private final Ports.UsernameUniquenessPort port;
        public UsernameUniqueInTenantSpec(Ports.UsernameUniquenessPort port) {
            this.port = Objects.requireNonNull(port);
        }
        @Override public boolean isSatisfiedBy(UsernameCandidate c) {
            return c.username() != null && !c.username().isBlank()
                    && !port.existsInTenant(c.tenantId(), c.username());
        }
    }

    public record UsernameCandidate(com.ontology.admin.auth.domain.model.shared.TenantId tenantId,
                                    String username) {}

    /** A1：成员的 orgId 必须属于同租户；平台域取 PLATFORM_ORG 哨兵 */
    public static final class MemberOrgTenantMatchSpec implements Specification<OrgCandidate> {
        private final Ports.OrgTenantPort port;
        public MemberOrgTenantMatchSpec(Ports.OrgTenantPort port) {
            this.port = Objects.requireNonNull(port);
        }
        @Override public boolean isSatisfiedBy(OrgCandidate c) {
            if (c.tenantId().isPlatformDomain()) {
                return c.orgId().isPlatformSentinel();   // A15
            }
            return !c.orgId().isPlatformSentinel()
                    && port.belongsToTenant(c.orgId().value(), c.tenantId());
        }
    }

    public record OrgCandidate(com.ontology.admin.auth.domain.model.shared.TenantId tenantId,
                               com.ontology.admin.auth.domain.model.shared.OrgId orgId) {}
}
