package com.ontology.admin.permission.domain.event;

import com.ontology.admin.common.domain.DomainEvent;

import java.time.Instant;
import java.util.Map;
import java.util.Set;

/**
 * Permission 上下文领域事件（建模文档 V2.0 §3 事件表）。
 *
 * 事件语义在 domain；eventId / traceId / Outbox / RocketMQ SDK 在 infrastructure。
 * 与 auth-service 相同：record 组件 tenantId / occurredAt 自动满足 DomainEvent 同名方法，
 * 其余方法显式实现；identityId 在本上下文统一留空（关联键为 userId，Step 4 ACL 可补 identityIdOf）。
 *
 * 【V2.4 落地边界】本体 A16 已把互斥判定主体收紧为 `identityId`（自然人），
 * 但 `DutyConflictRejected` 等事件载荷仍沿用建模 V2.0 的 `userId` 命名，
 * **本轮不改事件契约、不新增字段**；Step 4 由 Auth ACL 提供 `identityIdOf(userId)`
 * 完成映射后统一收紧。组织 `effectiveStatus` 为派生只读值，亦不进入任何事件载荷。
 */
public final class PermissionEvents {

    private PermissionEvents() {}

    /** 角色勾选权限：一次操作同时携带新增与移除，供 Auth 做 permVersion INCR */
    public record RolePermissionAssigned(
            String roleId,
            String tenantId,
            Set<String> addedPermKeys,
            Set<String> removedPermKeys,
            Instant occurredAt) implements DomainEvent {

        public RolePermissionAssigned {
            addedPermKeys = Set.copyOf(addedPermKeys);
            removedPermKeys = Set.copyOf(removedPermKeys);
        }

        @Override public String eventType() { return "RolePermissionAssigned"; }
        @Override public String aggregateType() { return "Role"; }
        @Override public String aggregateId() { return roleId; }
        @Override public String identityId() { return ""; }
        @Override public String dutyScope() { return ""; }
        @Override public Map<String, Object> payload() {
            return Map.of("roleId", roleId,
                    "addedPermKeys", addedPermKeys,
                    "removedPermKeys", removedPermKeys);
        }
    }

    /** 授权给成员（已通过 A16 职责分离前置校验） */
    public record RoleGranted(
            String userId,
            String tenantId,
            Set<String> roleIds,
            String dutyScope,
            Instant occurredAt) implements DomainEvent {

        public RoleGranted {
            roleIds = Set.copyOf(roleIds);
        }

        @Override public String eventType() { return "RoleGranted"; }
        @Override public String aggregateType() { return "RoleAssignment"; }
        @Override public String aggregateId() { return userId; }
        @Override public String identityId() { return ""; }
        @Override public Map<String, Object> payload() {
            return Map.of("userId", userId, "roleIds", roleIds, "dutyScope", dutyScope);
        }
    }

    public record RoleRevoked(
            String userId,
            String tenantId,
            Set<String> roleIds,
            String dutyScope,
            Instant occurredAt) implements DomainEvent {

        public RoleRevoked {
            roleIds = Set.copyOf(roleIds);
        }

        @Override public String eventType() { return "RoleRevoked"; }
        @Override public String aggregateType() { return "RoleAssignment"; }
        @Override public String aggregateId() { return userId; }
        @Override public String identityId() { return ""; }
        @Override public Map<String, Object> payload() {
            return Map.of("userId", userId, "roleIds", roleIds, "dutyScope", dutyScope);
        }
    }

    /**
     * A16 互斥校验拒绝（安全事件，Audit 高优先级订阅）。
     * 注意：该事件不能挂在被回滚的聚合上，由 application 捕获 A16 异常后经独立 Outbox 发布。
     */
    /**
     * 【V2.8 / C07 · A16 补充款】映射不可用导致授权被拒时，由 application 经**独立 Outbox** 发布本事件
     * 留痕：`conflictDuties` 为**空集**（不是真实冲突，而是「映射不可用」），配合 A16 异常码表达。
     * **载荷字段不变**（仍 `userId / dutyScope / conflictDuties`），不新增 `reason` 字段；
     * 既有「A16 真实冲突」场景仍传真实冲突集合，两条语义由集合是否为空区分，写入运维手册。
     */
    public record DutyConflictRejected(
            String userId,
            String tenantId,
            String dutyScope,
            Set<String> conflictDuties,
            Instant occurredAt) implements DomainEvent {

        public DutyConflictRejected {
            conflictDuties = Set.copyOf(conflictDuties);
        }

        @Override public String eventType() { return "DutyConflictRejected"; }
        @Override public String aggregateType() { return "RoleAssignment"; }
        @Override public String aggregateId() { return userId; }
        @Override public String identityId() { return ""; }
        @Override public Map<String, Object> payload() {
            return Map.of("userId", userId,
                    "dutyScope", dutyScope,
                    "conflictDuties", conflictDuties);
        }
    }

    public record DataScopeChanged(
            String roleId,
            String tenantId,
            String dataScope,
            Set<String> customOrgIds,
            Instant occurredAt) implements DomainEvent {

        public DataScopeChanged {
            customOrgIds = Set.copyOf(customOrgIds);
        }

        @Override public String eventType() { return "DataScopeChanged"; }
        @Override public String aggregateType() { return "Role"; }
        @Override public String aggregateId() { return roleId; }
        @Override public String identityId() { return ""; }
        @Override public String dutyScope() { return ""; }
        @Override public Map<String, Object> payload() {
            return Map.of("roleId", roleId,
                    "dataScope", dataScope,
                    "customOrgIds", customOrgIds);
        }
    }

    public record PermissionCreated(
            String permissionId,
            String permKey,
            Instant occurredAt) implements DomainEvent {

        @Override public String eventType() { return "PermissionCreated"; }
        @Override public String aggregateType() { return "Permission"; }
        @Override public String aggregateId() { return permissionId; }
        @Override public String tenantId() { return ""; }
        @Override public String identityId() { return ""; }
        @Override public String dutyScope() { return ""; }
        @Override public Map<String, Object> payload() {
            return Map.of("permissionId", permissionId, "permKey", permKey);
        }
    }

    public record PermissionDeleted(
            String permissionId,
            String permKey,
            Instant occurredAt) implements DomainEvent {

        @Override public String eventType() { return "PermissionDeleted"; }
        @Override public String aggregateType() { return "Permission"; }
        @Override public String aggregateId() { return permissionId; }
        @Override public String tenantId() { return ""; }
        @Override public String identityId() { return ""; }
        @Override public String dutyScope() { return ""; }
        @Override public Map<String, Object> payload() {
            return Map.of("permissionId", permissionId, "permKey", permKey);
        }
    }

    public record MenuTreeChanged(
            String tenantId,
            Set<String> menuIds,
            Instant occurredAt) implements DomainEvent {

        public MenuTreeChanged {
            menuIds = Set.copyOf(menuIds);
        }

        @Override public String eventType() { return "MenuTreeChanged"; }
        @Override public String aggregateType() { return "Menu"; }
        @Override public String aggregateId() { return tenantId; }
        @Override public String identityId() { return ""; }
        @Override public String dutyScope() { return ""; }
        @Override public Map<String, Object> payload() {
            return Map.of("menuIds", menuIds);
        }
    }
}
