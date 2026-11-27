package com.ontology.admin.auth.infrastructure.persistence;

import com.ontology.admin.auth.domain.model.identity.Email;
import com.ontology.admin.auth.domain.model.identity.Mobile;
import com.ontology.admin.auth.domain.model.identity.UserIdentity;
import com.ontology.admin.auth.domain.model.shared.IdentityId;
import com.ontology.admin.auth.domain.repository.AuthRepositories;
import com.ontology.admin.auth.domain.service.Ports;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * UserIdentity 聚合仓储 + A13 全局查重端口（内存适配器）。
 * Step 4 替换为 MyBatis-Plus 实现：sys_identity 表 + email/mobile 唯一索引兜底，
 * 仓储接口与 IdentityUniquenessPort 均不变。
 */
public final class InMemoryUserIdentityRepository
        implements AuthRepositories.UserIdentityRepository, Ports.IdentityUniquenessPort {

    private final Map<String, UserIdentity> byId = new LinkedHashMap<>();

    @Override public Optional<UserIdentity> findById(IdentityId id) {
        return Optional.ofNullable(byId.get(id.value()));
    }

    @Override public UserIdentity save(UserIdentity aggregate) {
        byId.put(aggregate.id().value(), aggregate);
        return aggregate;
    }

    @Override public Optional<UserIdentity> findByEmail(Email email) {
        if (email == null) return Optional.empty();
        return byId.values().stream()
                .filter(i -> i.email() != null && i.email().equals(email))
                .findFirst();
    }

    @Override public Optional<UserIdentity> findByMobile(Mobile mobile) {
        if (mobile == null) return Optional.empty();
        return byId.values().stream()
                .filter(i -> i.mobile() != null && i.mobile().equals(mobile))
                .findFirst();
    }

    @Override public boolean existsByEmail(Email email) { return findByEmail(email).isPresent(); }

    @Override public boolean existsByMobile(Mobile mobile) { return findByMobile(mobile).isPresent(); }
}
