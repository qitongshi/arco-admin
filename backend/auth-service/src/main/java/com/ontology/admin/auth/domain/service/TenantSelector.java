package com.ontology.admin.auth.domain.service;

import com.ontology.admin.auth.domain.model.shared.IdentityId;
import com.ontology.admin.auth.domain.model.member.User;
import com.ontology.admin.auth.domain.repository.AuthRepositories;
import com.ontology.admin.common.domain.DomainRuleViolation;

import java.util.List;
import java.util.Objects;

/**
 * TenantSelector —— 按自然人列出可用成员关系，生成 TenantScope（A2 / A15）。
 * 领域服务只做筛选与领域判定，不写"选哪个租户"的交互编排（那是 application 层）。
 */
public final class TenantSelector {

    private final AuthRepositories.UserRepository userRepository;
    private final Ports.TenantStatusPort tenantStatusPort;

    public TenantSelector(AuthRepositories.UserRepository userRepository,
                          Ports.TenantStatusPort tenantStatusPort) {
        this.userRepository = Objects.requireNonNull(userRepository);
        this.tenantStatusPort = Objects.requireNonNull(tenantStatusPort);
    }

    /** 显式传入时间，避免领域对象内隐式依赖系统时钟 */
    public List<User> availableMemberships(IdentityId identityId, java.time.Instant now) {
        return userRepository.findAvailableByIdentityId(identityId).stream()
                .filter(u -> u.isActive(now))
                .filter(u -> tenantStatusPort.isAvailable(u.tenantId()))
                .toList();
    }

    /** 平台域成员单独列出，且不得访问真实租户数据（A15） */
    public User requireMembershipIn(IdentityId identityId,
                                    com.ontology.admin.auth.domain.model.shared.TenantId tenantId,
                                    java.time.Instant now) {
        return availableMemberships(identityId, now).stream()
                .filter(u -> u.tenantId().equals(tenantId))
                .findFirst()
                .orElseThrow(() -> new DomainRuleViolation("A2",
                        "自然人在目标租户无有效成员关系: " + tenantId.value()));
    }
}
