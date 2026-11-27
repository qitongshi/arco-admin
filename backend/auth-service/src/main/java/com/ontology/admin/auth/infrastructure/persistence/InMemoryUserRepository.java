package com.ontology.admin.auth.infrastructure.persistence;

import com.ontology.admin.auth.domain.model.member.MemberStatus;
import com.ontology.admin.auth.domain.model.member.User;
import com.ontology.admin.auth.domain.model.shared.IdentityId;
import com.ontology.admin.auth.domain.model.shared.TenantId;
import com.ontology.admin.auth.domain.model.shared.UserId;
import com.ontology.admin.auth.domain.repository.AuthRepositories;
import com.ontology.admin.auth.domain.service.Ports;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * User（租户成员）聚合仓储 + A13 用户名查重端口（内存适配器）。
 * Step 4 替换为 MyBatis-Plus 实现：sys_member 表 + (tenant_id, username) 唯一索引兜底。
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

    @Override public List<User> findAvailableByIdentityId(IdentityId identityId) {
        return byId.values().stream()
                .filter(u -> u.identityId().equals(identityId))
                .filter(u -> u.status() != MemberStatus.DISABLED)
                .toList();
    }

    @Override public Optional<User> findByTenantAndUsername(TenantId tenantId, String username) {
        return byId.values().stream()
                .filter(u -> u.tenantId().equals(tenantId))
                .filter(u -> u.username().equals(username))
                .findFirst();
    }

    @Override public Optional<User> findByTenantAndId(TenantId tenantId, UserId userId) {
        return Optional.ofNullable(byId.get(userId.value()))
                .filter(u -> u.tenantId().equals(tenantId));
    }

    @Override public boolean existsInTenant(TenantId tenantId, String username) {
        return findByTenantAndUsername(tenantId, username).isPresent();
    }
}
