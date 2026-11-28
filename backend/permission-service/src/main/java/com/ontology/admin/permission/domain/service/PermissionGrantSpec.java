package com.ontology.admin.permission.domain.service;

import com.ontology.admin.permission.domain.model.role.Role;
import com.ontology.admin.permission.domain.model.role.RoleAssignment;
import com.ontology.admin.permission.domain.model.shared.AdminDutyType;
import com.ontology.admin.permission.domain.model.shared.PermKey;
import com.ontology.admin.permission.domain.model.shared.TenantId;
import com.ontology.admin.permission.domain.model.shared.UserId;
import com.ontology.admin.permission.domain.repository.PermissionRepositories;

import java.util.*;

/**
 * PermissionGrantSpec —— A3 权限并集领域服务（P1-9 修复）。
 *
 * 本体硬约束：并集计算与判定必须在领域服务，应用层只编排调用，
 * 不得自己拼并集或写 contains()。
 *
 * 【与 auth-service 的对接口径】auth 侧 Ports.PermissionGrantCollector 的 infrastructure
 * ACL 实现必须调用三参 collect(userId, tenantId, activeDuty) 并传入服务端会话的 activeDuty：
 * 因为 A16 要求「同一会话只激活一个 ActiveDuty」，若用两参全量版本会把三员角色的
 * 权限全部并入，造成越权。两参版本仅供管理端查询「该成员的全部潜在权限」。
 */
public final class PermissionGrantSpec {

    private final PermissionRepositories.RoleAssignmentRepository assignments;
    private final PermissionRepositories.RoleRepository roles;
    private final Ports.TenantStatusPort tenantStatus;

    public PermissionGrantSpec(PermissionRepositories.RoleAssignmentRepository assignments,
                               PermissionRepositories.RoleRepository roles,
                               Ports.TenantStatusPort tenantStatus) {
        this.assignments = Objects.requireNonNull(assignments);
        this.roles = Objects.requireNonNull(roles);
        this.tenantStatus = Objects.requireNonNull(tenantStatus);
    }

    /** 全量潜在权限（管理端查询用，不按 A16 收窄） */
    public Set<PermKey> collect(String userId, TenantId tenantId) {
        return union(activeRoles(userId, tenantId));
    }

    /** A3 + A16：按当前会话激活的履职身份收窄三员角色 */
    public Set<PermKey> collect(String userId, TenantId tenantId, AdminDutyType activeDuty) {
        List<Role> filtered = new ArrayList<>();
        for (Role role : activeRoles(userId, tenantId)) {
            if (!role.isDutyRole() || role.adminDutyType() == activeDuty) {
                filtered.add(role);
            }
        }
        return union(filtered);
    }

    public boolean has(String userId, TenantId tenantId, PermKey key) {
        return collect(userId, tenantId).contains(key);
    }

    public boolean has(String userId, TenantId tenantId, AdminDutyType activeDuty, PermKey key) {
        return collect(userId, tenantId, activeDuty).contains(key);
    }

    /**
     * 取该成员的全部启用角色，供 DataScopeResolver 复用。
     * A3：租户停用/过期 → 返回空集（fail-closed，不抛异常，鉴权自然为 false）；
     * A1/A15：成员归属与角色所属租户必须一致。
     */
    public List<Role> activeRoles(String userId, TenantId tenantId) {
        Objects.requireNonNull(userId, "userId 不能为空");
        Objects.requireNonNull(tenantId, "tenantId 不能为空");
        if (!tenantStatus.isActiveAndNotExpired(tenantId)) {
            return List.of();
        }
        Optional<RoleAssignment> assignment = assignments.findById(new UserId(userId));
        if (assignment.isEmpty()) {
            return List.of();
        }
        tenantId.assertAccessible(assignment.get().tenantId());

        List<Role> result = new ArrayList<>();
        for (Role role : roles.findAllById(assignment.get().roleIds())) {
            if (!role.isEnabled()) {
                continue;
            }
            tenantId.assertAccessible(role.tenantId());
            result.add(role);
        }
        return List.copyOf(result);
    }

    private Set<PermKey> union(Collection<Role> grantedRoles) {
        Set<PermKey> result = new LinkedHashSet<>();
        for (Role role : grantedRoles) {
            result.addAll(role.permissions());
        }
        return Set.copyOf(result);
    }
}
