package com.ontology.admin.auth.domain.specification;

import com.ontology.admin.auth.domain.model.identity.Email;
import com.ontology.admin.auth.domain.model.identity.IdentityStatus;
import com.ontology.admin.auth.domain.model.identity.Mobile;
import com.ontology.admin.auth.domain.model.member.MemberStatus;
import com.ontology.admin.auth.domain.service.Ports;
import com.ontology.admin.common.domain.Specification;

import java.time.Instant;
import java.util.Objects;

/** 认证相关规约集合（对应本体公理 A2 / A11 / A13） */
public final class AuthSpecifications {

    private AuthSpecifications() {}

    /**
     * A13：email/mobile 全局唯一（本体 OWL: uniqueGlobal, max 1）。
     * 联系方式可选：两者皆空时无唯一性冲突，规约通过（A2 认证仅依赖用户名+凭证，不依赖联系方式）。
     * 属实现勘误：移除旧版"至少填一项"的硬编码，回归本体语义。
     */
    public static final class IdentityContactUniqueSpec implements Specification<ContactCandidate> {
        private final Ports.IdentityUniquenessPort port;
        public IdentityContactUniqueSpec(Ports.IdentityUniquenessPort port) {
            this.port = Objects.requireNonNull(port);
        }
        @Override public boolean isSatisfiedBy(ContactCandidate c) {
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

    /** A13：username 全局唯一 */
    public static final class UsernameUniqueSpec implements Specification<UsernameCandidate> {
        private final Ports.UsernameUniquenessPort port;
        public UsernameUniqueSpec(Ports.UsernameUniquenessPort port) {
            this.port = Objects.requireNonNull(port);
        }
        @Override public boolean isSatisfiedBy(UsernameCandidate c) {
            return c.username() != null && !c.username().isBlank()
                    && !port.exists(c.username());
        }
    }

    public record UsernameCandidate(String username) {}
}
