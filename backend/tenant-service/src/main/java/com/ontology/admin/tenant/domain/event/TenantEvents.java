package com.ontology.admin.tenant.domain.event;

import com.ontology.admin.common.domain.DomainEvent;

import java.time.Instant;
import java.util.Map;
import java.util.Set;

/**
 * Tenant 上下文领域事件（建模文档 V2.0 §2 事件表，共 5 类）。
 *
 * 事件语义在 domain；eventId / traceId / Outbox / RocketMQ SDK 在 infrastructure。
 * record 组件 tenantId / occurredAt 自动满足 DomainEvent 同名方法。
 *
 * 【已知缺口，待本体 V2.1 补】建模文档类图列了 enable() / extendExpire(at)，
 * 但事件表无 TenantEnabled / TenantExpireExtended。本轮实现方法但不臆造新事件，
 * Step 4 的 ACL 快照需通过主动拉取补偿，详见交付说明 §五。
 */
public final class TenantEvents {

    private TenantEvents() {}

    /** Saga 全部成功才发；订阅者：各上下文 ACL 快照、Permission、Audit */
    public record TenantCreated(
            String tenantId,
            String tenantCode,
            String packageId,
            String rootOrgId,
            Set<String> dutyRoleIds,
            Instant occurredAt) implements DomainEvent {

        public TenantCreated {
            dutyRoleIds = Set.copyOf(dutyRoleIds);
        }

        @Override public String eventType() { return "TenantCreated"; }
        @Override public String aggregateType() { return "Tenant"; }
        @Override public String aggregateId() { return tenantId; }
        @Override public String identityId() { return ""; }
        @Override public String dutyScope() { return ""; }
        @Override public Map<String, Object> payload() {
            return Map.of("tenantId", tenantId,
                    "tenantCode", tenantCode,
                    "packageId", packageId,
                    "rootOrgId", rootOrgId,
                    "dutyRoleIds", dutyRoleIds);
        }
    }

    /** Saga 任一步失败；订阅者：补偿回滚、Audit、告警 */
    public record TenantInitFailed(
            String tenantId,
            String failedStep,
            String reason,
            Instant occurredAt) implements DomainEvent {

        @Override public String eventType() { return "TenantInitFailed"; }
        @Override public String aggregateType() { return "Tenant"; }
        @Override public String aggregateId() { return tenantId; }
        @Override public String identityId() { return ""; }
        @Override public String dutyScope() { return ""; }
        @Override public Map<String, Object> payload() {
            return Map.of("tenantId", tenantId,
                    "failedStep", failedStep,
                    "reason", reason);
        }
    }

    /** 停用；订阅者：各快照、Auth 会话失效(A14)、Audit（高优先级通道） */
    public record TenantDisabled(
            String tenantId,
            Instant occurredAt) implements DomainEvent {

        @Override public String eventType() { return "TenantDisabled"; }
        @Override public String aggregateType() { return "Tenant"; }
        @Override public String aggregateId() { return tenantId; }
        @Override public String identityId() { return ""; }
        @Override public String dutyScope() { return ""; }
        @Override public Map<String, Object> payload() {
            return Map.of("tenantId", tenantId);
        }
    }

    /** 到期定时任务；订阅者：同上、Auth 拒绝登录 */
    public record TenantExpired(
            String tenantId,
            String expireAt,
            Instant occurredAt) implements DomainEvent {

        @Override public String eventType() { return "TenantExpired"; }
        @Override public String aggregateType() { return "Tenant"; }
        @Override public String aggregateId() { return tenantId; }
        @Override public String identityId() { return ""; }
        @Override public String dutyScope() { return ""; }
        @Override public Map<String, Object> payload() {
            return Map.of("tenantId", tenantId, "expireAt", expireAt);
        }
    }

    /** changePackage()；订阅者：配额重载、Audit */
    public record PackageChanged(
            String tenantId,
            String oldPackageId,
            String newPackageId,
            Instant occurredAt) implements DomainEvent {

        @Override public String eventType() { return "PackageChanged"; }
        @Override public String aggregateType() { return "Tenant"; }
        @Override public String aggregateId() { return tenantId; }
        @Override public String identityId() { return ""; }
        @Override public String dutyScope() { return ""; }
        @Override public Map<String, Object> payload() {
            return Map.of("tenantId", tenantId,
                    "oldPackageId", oldPackageId,
                    "newPackageId", newPackageId);
        }
    }
}
