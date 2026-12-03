package com.ontology.admin.auth.infrastructure.persistence;

import com.ontology.admin.auth.domain.model.member.User;
import com.ontology.admin.auth.domain.model.shared.IdentityId;
import com.ontology.admin.auth.domain.model.shared.UserId;
import com.ontology.admin.auth.domain.repository.AuthRepositories;
import com.ontology.admin.auth.domain.service.Ports;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * User 聚合仓储 + A13 用户名查重端口（内存适配器）。
 * Step 4 替换为 MyBatis-Plus 实现：sys_member 表 + username 唯一索引兜底。
 */
public final class InMemoryUserRepository
        implements AuthRepositories.UserRepository, Ports.UsernameUniquenessPort {

    private final Map<String, User> byId = new LinkedHashMap<>();

    @Override public Optional<User> findById(UserId id) {
        return Optional.ofNullable(byId.get(id.value()));
    }

    @Override public User save(User aggregate) {
        byId.put(aggregate.id().value(), aggregate);
        return aggregate;
    }

    @Override public Optional<User> findByIdentityId(IdentityId identityId) {
        return byId.values().stream()
                .filter(u -> u.identityId().equals(identityId))
                .findFirst();
    }

    @Override public Optional<User> findByUsername(String username) {
        return byId.values().stream()
                .filter(u -> u.username().equals(username))
                .findFirst();
    }

    @Override public boolean exists(String username) {
        return findByUsername(username).isPresent();
    }
}
