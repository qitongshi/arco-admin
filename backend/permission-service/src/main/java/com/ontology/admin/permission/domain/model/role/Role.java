package com.ontology.admin.permission.domain.model.role;

import com.ontology.admin.common.domain.AggregateRoot;
import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.permission.domain.event.PermissionEvents;
import com.ontology.admin.permission.domain.model.shared.*;
import com.ontology.admin.permission.domain.service.BuiltInRoleProtectSpec;
import com.ontology.admin.permission.domain.service.DataScopeRuleConsistencySpec;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Role 聚合根（本体 §3 权限与 RBAC 上下文）。
 *
 * 承载：A4-1 三员定义、A4-2 平台域哨兵、A5 菜单派生来源、A6 数据范围、
 * A7 内置角色保护、A15 平台域隔离、A17 审计权限源头约束。
 * 关键：permissionIds 在聚合内维护（P2-5 修复），避免退回贫血模型 + 关联表 CRUD。
 */
public final class Role extends AggregateRoot<RoleId> {

    private final TenantId tenantId;
    private RoleKey roleKey;
    private String roleName;
    private final AdminDutyType adminDutyType;   // 可空
    private final DutyScope dutyScope;           // 可空
    private final boolean builtIn;
    private RoleStatus status;
    private DataScopeType dataScope;
    private DataScopeRule dataScopeRule;         // 可空，仅 CUSTOM
    private final Set<PermKey> permissionIds = new LinkedHashSet<>();

    private Role(RoleId id, TenantId tenantId, RoleKey roleKey, String roleName,
                 AdminDutyType adminDutyType, DutyScope dutyScope, boolean builtIn) {
        super(id);
        this.tenantId = Objects.requireNonNull(tenantId);
        this.roleKey = Objects.requireNonNull(roleKey);
        this.roleName = Objects.requireNonNull(roleName);
        this.adminDutyType = adminDutyType;
        this.dutyScope = dutyScope;
        this.builtIn = builtIn;
        this.status = RoleStatus.ACTIVE;
        this.dataScope = DataScopeType.DEFAULT;

        // A4-1：adminDutyType ⟺ dutyScope 必须成对出现
        if ((adminDutyType == null) != (dutyScope == null)) {
            throw new DomainRuleViolation("A4-1",
                    "adminDutyType 与 dutyScope 必须成对出现: " + roleKey);
        }
        // A4-2 / A15：平台三员角色只能落在 PLATFORM 域，租户三员角色只能落在真实租户
        if (dutyScope != null && DutyScope.of(tenantId) != dutyScope) {
            throw new DomainRuleViolation("A15",
                    "履职域与角色所属租户域不一致: " + dutyScope + " / " + tenantId);
        }
    }

    /** 普通自定义角色 */
    public static Role createCustom(RoleId id, TenantId tenantId,
                                    RoleKey roleKey, String roleName) {
        return new Role(id, tenantId, roleKey, roleName, null, null, false);
    }

    /** 内置三员角色（租户初始化 Saga 调用，平台 3 个 + 每租户 3 个） */
    public static Role createBuiltInDuty(RoleId id, TenantId tenantId,
                                         RoleKey roleKey, String roleName,
                                         AdminDutyType duty, DutyScope scope) {
        if (duty == null || scope == null) {
            throw new DomainRuleViolation("A4-1", "内置三员角色必须指定履职类型与履职域");
        }
        return new Role(id, tenantId, roleKey, roleName, duty, scope, true);
    }

    /** infrastructure 从持久化重建聚合 */
    public static Role restore(RoleId id, TenantId tenantId, RoleKey roleKey, String roleName,
                               AdminDutyType duty, DutyScope scope, boolean builtIn,
                               RoleStatus status, DataScopeType dataScope,
                               DataScopeRule rule, Set<PermKey> permissions, long version) {
        Role role = new Role(id, tenantId, roleKey, roleName, duty, scope, builtIn);
        role.status = Objects.requireNonNull(status);
        role.dataScope = Objects.requireNonNull(dataScope);
        role.dataScopeRule = rule;
        role.permissionIds.addAll(permissions);
        role.restoreVersion(version);
        return role;
    }

    /** A3：一次勾选操作的权限变更，added/removed 一并入事件供 Auth 做 permVersion INCR */
    public void applyPermissions(Set<PermKey> selected) {
        Set<PermKey> target = selected == null ? Set.of() : Set.copyOf(selected);
        Set<PermKey> added = new LinkedHashSet<>(target);
        added.removeAll(permissionIds);
        Set<PermKey> removed = new LinkedHashSet<>(permissionIds);
        removed.removeAll(target);
        added.forEach(this::assertAssignable);

        permissionIds.clear();
        permissionIds.addAll(target);
        publishPermissionChange(added, removed);
    }

    public void assignPermission(PermKey key) {
        Objects.requireNonNull(key, "permKey 不能为空");
        assertAssignable(key);
        if (permissionIds.add(key)) {
            publishPermissionChange(Set.of(key), Set.of());
        }
    }

    public void revokePermission(PermKey key) {
        Objects.requireNonNull(key, "permKey 不能为空");
        if (permissionIds.remove(key)) {
            publishPermissionChange(Set.of(), Set.of(key));
        }
    }

    /** A17：审计日志读/导出/归档权限只能被 AUDIT_ADMIN 内置角色持有 */
    private void assertAssignable(PermKey key) {
        if (AuditPermKeys.isAuditLogPerm(key)
                && adminDutyType != AdminDutyType.AUDIT_ADMIN) {
            throw new DomainRuleViolation("A17",
                    "审计日志权限仅可授予 AUDIT_ADMIN 内置角色: " + key);
        }
    }

    private void publishPermissionChange(Set<PermKey> added, Set<PermKey> removed) {
        if (added.isEmpty() && removed.isEmpty()) {
            return;
        }
        registerEvent(new PermissionEvents.RolePermissionAssigned(
                id().value(), tenantId.value(),
                added.stream().map(PermKey::value).collect(Collectors.toUnmodifiableSet()),
                removed.stream().map(PermKey::value).collect(Collectors.toUnmodifiableSet()),
                Instant.now()));
    }

    /** A6：CUSTOM 必须带 customOrgIds；变更后发 DataScopeChanged 使快照失效 */
    public void setDataScope(DataScopeType type, Set<String> customOrgIds,
                             DataScopeRuleConsistencySpec consistencySpec) {
        Objects.requireNonNull(type, "dataScope 不能为空");
        Set<String> normalized = customOrgIds == null ? Set.of() : Set.copyOf(customOrgIds);
        consistencySpec.assertConsistent(type, normalized);
        this.dataScope = type;
        this.dataScopeRule = type.requiresRule()
                ? new DataScopeRule("DSR-" + id().value(), type, normalized)
                : null;
        registerEvent(new PermissionEvents.DataScopeChanged(
                id().value(), tenantId.value(), type.name(), normalized, Instant.now()));
    }

    /** A7：内置角色 roleKey 不可变 */
    public void changeRoleKey(RoleKey newKey, BuiltInRoleProtectSpec protectSpec) {
        protectSpec.assertKeyChangeable(this);
        this.roleKey = Objects.requireNonNull(newKey);
    }

    public void rename(String name) {
        this.roleName = Objects.requireNonNull(name);
    }

    public void disable() { this.status = RoleStatus.DISABLED; }
    public void enable() { this.status = RoleStatus.ACTIVE; }

    /** A7：内置角色只允许停用，不允许物理删除 */
    public void assertDeletable(BuiltInRoleProtectSpec protectSpec) {
        protectSpec.assertDeletable(this);
    }

    public boolean hasPermission(PermKey key) {
        return permissionIds.contains(key);
    }

    public boolean isEnabled() {
        return status.isEnabled();
    }

    public boolean isDutyRole() {
        return adminDutyType != null;
    }

    public TenantId tenantId() { return tenantId; }
    public RoleKey roleKey() { return roleKey; }
    public String roleName() { return roleName; }
    public AdminDutyType adminDutyType() { return adminDutyType; }
    public DutyScope dutyScope() { return dutyScope; }
    public boolean isBuiltIn() { return builtIn; }
    public RoleStatus status() { return status; }
    public DataScopeType dataScope() { return dataScope; }
    public DataScopeRule dataScopeRule() { return dataScopeRule; }
    public Set<PermKey> permissions() { return Set.copyOf(permissionIds); }
}
