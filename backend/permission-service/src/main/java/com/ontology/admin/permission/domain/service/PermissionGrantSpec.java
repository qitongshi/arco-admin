package com.ontology.admin.permission.domain.service;

import com.ontology.admin.permission.domain.model.role.Role;
import com.ontology.admin.permission.domain.model.role.RoleAssignment;
import com.ontology.admin.permission.domain.model.shared.AdminDutyType;
import com.ontology.admin.permission.domain.model.shared.PermKey;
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
 * ACL 实现必须调用两参 collect(userId, activeDuty) 并传入服务端会话的 activeDuty：
 * 因为 A16 要求「同一会话只激活一个 ActiveDuty」，若用全量版本会把三员角色的权限全部并入，
 * 造成越权。全量版本仅供管理端查询「该成员的全部潜在权限」。
 */
public final class PermissionGrantSpec {

    private final PermissionRepositories.RoleAssignmentRepository assignments;
    private final PermissionRepositories.RoleRepository roles;

    public PermissionGrantSpec(PermissionRepositories.RoleAssignmentRepository assignments,
                               PermissionRepositories.RoleRepository roles) {
        this.assignments = Objects.requireNonNull(assignments);
        this.roles = Objects.requireNonNull(roles);
    }

    /** 全量潜在权限（管理端查询用，不按 A16 收窄） */
    public Set<PermKey> collect(String userId) {
        return union(activeRoles(userId));
    }

    /** A3 + A16：按当前会话激活的履职身份收窄三员角色 */
    public Set<PermKey> collect(String userId, AdminDutyType activeDuty) {
        List<Role> filtered = new ArrayList<>();
        for (Role role : activeRoles(userId)) {
            if (!role.isDutyRole() || role.adminDutyType() == activeDuty) {
                filtered.add(role);
            }
        }
        return union(filtered);
    }

    public boolean has(String userId, PermKey key) {
        return collect(userId).contains(key);
    }

    public boolean has(String userId, AdminDutyType activeDuty, PermKey key) {
        return collect(userId, activeDuty).contains(key);
    }

    /** 取该成员的全部启用角色，供 DataScopeResolver 复用。 */
    public List<Role> activeRoles(String userId) {
        Objects.requireNonNull(userId, "userId 不能为空");
        Optional<RoleAssignment> assignment = assignments.findById(new UserId(userId));
        if (assignment.isEmpty()) {
            return List.of();
        }
        List<Role> result = new ArrayList<>();
        for (Role role : roles.findAllById(assignment.get().roleIds())) {
            if (!role.isEnabled()) {
                continue;
            }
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
