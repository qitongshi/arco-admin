package com.ontology.admin.tenant.domain.event;

import com.ontology.admin.common.domain.DomainEvent;

import java.time.Instant;
import java.util.Map;
import java.util.Set;

/**
 * Tenant 上下文领域事件（建模文档 V2.2 §2 / 事件总表第 6 组，共 7 类）。
 *
 * 事件语义在 domain；eventId / traceId / Outbox / RocketMQ SDK 在 infrastructure。
 * record 组件 tenantId / occurredAt 自动满足 DomainEvent 同名方法。
 *
 * 【本体依据 V2.2】A21「租户生命周期与 Saga 完整性公理」：
 *  - Saga 4 步全部 ACK 才发 TenantCreated，未完成/失败不得启用；
 *  - status / expireAt 的任何变化都必须发对应事件，供下游按 eventType 重建 ACL 快照，
 *    禁止以「主动拉取」代替事件（A2 登录前置 + A14 每次请求复核依赖快照及时性）；
 *  - 流转幂等；PLATFORM 哨兵域按 A15 豁免，不产生启停/到期/续期事件。
 *
 * 【已知约束】系统 / 定时任务触发的事件 identityId() / dutyScope() 恒空串，
 * A8 追溯的操作人上下文由 infrastructure 从 trace 补齐（Step 4 落地），本版不改事件契约。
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

    /** Saga 任一步失败；订阅者：补偿回滚、Audit、告警。Step 4 须经独立 Outbox 发布 */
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

    /** 停用（幂等）；订阅者：各快照、Auth 会话失效(A14)、Audit（高优先级通道） */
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

    /**
     * 重新启用（V2.2 新增，A21 事件完备性）。
     * 只有 DISABLED → ENABLED 才发；与 TenantDisabled 对称，供下游快照重建可用态。
     */
    public record TenantEnabled(
            String tenantId,
            Instant occurredAt) implements DomainEvent {

        @Override public String eventType() { return "TenantEnabled"; }
        @Override public String aggregateType() { return "Tenant"; }
        @Override public String aggregateId() { return tenantId; }
        @Override public String identityId() { return ""; }
        @Override public String dutyScope() { return ""; }
        @Override public Map<String, Object> payload() {
            return Map.of("tenantId", tenantId);
        }
    }

    /** 到期定时任务（只发一次）；订阅者：同上、Auth 拒绝登录 */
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

    /**
     * 续期（V2.2 新增，A21 事件完备性）。
     * 订阅者：各上下文 ACL 快照重建有效期、Auth(A2/A14)、Audit。
     *
     * oldExpireAt = "" 表示原为永不过期（ExpirePolicy.never()）；
     * domain 层 payload 用 Map.of 构造、不接受 null，空值统一以空串表达，
     * infrastructure 反序列化时还原为 null。
     */
    public record TenantExpireExtended(
            String tenantId,
            String oldExpireAt,
            String newExpireAt,
            Instant occurredAt) implements DomainEvent {

        @Override public String eventType() { return "TenantExpireExtended"; }
        @Override public String aggregateType() { return "Tenant"; }
        @Override public String aggregateId() { return tenantId; }
        @Override public String identityId() { return ""; }
        @Override public String dutyScope() { return ""; }
        @Override public Map<String, Object> payload() {
            return Map.of("tenantId", tenantId,
                    "oldExpireAt", oldExpireAt,
                    "newExpireAt", newExpireAt);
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
