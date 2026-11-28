package com.ontology.admin.org.domain.event;

import com.ontology.admin.common.domain.DomainEvent;

import java.time.Instant;
import java.util.Map;

/**
 * Org 上下文领域事件（建模文档 V2.0 §4 / 事件总表第 9 组，共 4 类）。
 *
 * 事件语义在 domain；eventId / traceId / Outbox / RocketMQ SDK 在 infrastructure。
 * record 组件 tenantId / occurredAt 自动满足 DomainEvent 同名方法。
 *
 * 【合并事实】OrgTreeChanged 与细粒度事件并存：
 *  - OrgCreated / OrgMoved / OrgDisabled 供前端与 Audit 记录"发生了什么"；
 *  - OrgTreeChanged 供 Permission 单一订阅点重建组织快照，避免订阅 4 类事件分别失效。
 */
public final class OrgEvents {

    private OrgEvents() {}

    /**
     * 组织创建（根节点与子节点共用）。
     * rootOrgId 恒为树根 orgId —— 根节点时等于 orgId，供租户初始化 Saga 第 2 步回填。
     */
    public record OrgCreated(
            String orgId,
            String tenantId,
            String parentId,          // 根节点为空串
            String orgPath,
            String rootOrgId,
            String orgName,
            Instant occurredAt) implements DomainEvent {

        @Override public String eventType() { return "OrgCreated"; }
        @Override public String aggregateType() { return "Organization"; }
        @Override public String aggregateId() { return orgId; }
        @Override public String identityId() { return ""; }
        @Override public String dutyScope() { return ""; }
        @Override public Map<String, Object> payload() {
            return Map.of("orgId", orgId,
                    "tenantId", tenantId,
                    "parentId", parentId,
                    "orgPath", orgPath,
                    "rootOrgId", rootOrgId,
                    "orgName", orgName);
        }
    }

    /** 移动：记录旧/新父与旧/新路径；子树规模供审计核对是否整体 rebase */
    public record OrgMoved(
            String orgId,
            String tenantId,
            String oldParentId,
            String newParentId,
            String oldOrgPath,
            String newOrgPath,
            int subtreeSize,
            Instant occurredAt) implements DomainEvent {

        @Override public String eventType() { return "OrgMoved"; }
        @Override public String aggregateType() { return "Organization"; }
        @Override public String aggregateId() { return orgId; }
        @Override public String identityId() { return ""; }
        @Override public String dutyScope() { return ""; }
        @Override public Map<String, Object> payload() {
            return Map.of("orgId", orgId,
                    "tenantId", tenantId,
                    "oldParentId", oldParentId,
                    "newParentId", newParentId,
                    "oldOrgPath", oldOrgPath,
                    "newOrgPath", newOrgPath,
                    "subtreeSize", subtreeSize);
        }
    }

    /** 停用（A7 唯一允许的"删除"替代动作） */
    public record OrgDisabled(
            String orgId,
            String tenantId,
            String orgPath,
            Instant occurredAt) implements DomainEvent {

        @Override public String eventType() { return "OrgDisabled"; }
        @Override public String aggregateType() { return "Organization"; }
        @Override public String aggregateId() { return orgId; }
        @Override public String identityId() { return ""; }
        @Override public String dutyScope() { return ""; }
        @Override public Map<String, Object> payload() {
            return Map.of("orgId", orgId, "tenantId", tenantId, "orgPath", orgPath);
        }
    }

    /**
     * 合并事实：任何改变树拓扑的动作都发一条，Permission 据此重建组织快照。
     * affectedOrgIds 为本次受影响节点（移动含整棵子树；删除含被删节点）。
     */
    public record OrgTreeChanged(
            String tenantId,
            String changeType,
            String rootOrgId,
            java.util.Set<String> affectedOrgIds,
            String reason,
            Instant occurredAt) implements DomainEvent {

        public OrgTreeChanged {
            affectedOrgIds = java.util.Set.copyOf(affectedOrgIds);
        }

        @Override public String eventType() { return "OrgTreeChanged"; }
        @Override public String aggregateType() { return "Organization"; }
        @Override public String aggregateId() { return rootOrgId; }
        @Override public String identityId() { return ""; }
        @Override public String dutyScope() { return ""; }
        @Override public Map<String, Object> payload() {
            return Map.of("tenantId", tenantId,
                    "changeType", changeType,
                    "rootOrgId", rootOrgId,
                    "affectedOrgIds", affectedOrgIds,
                    "reason", reason);
        }
    }
}
