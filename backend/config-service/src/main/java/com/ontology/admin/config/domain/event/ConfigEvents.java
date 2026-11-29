package com.ontology.admin.config.domain.event;

import com.ontology.admin.common.domain.DomainEvent;

import java.time.Instant;
import java.util.Map;

/**
 * Config 上下文领域事件（建模文档 §8 / 事件总表第 12 组）：仅 ConfigChanged 一类。
 *
 * 事件语义在 domain；eventId / traceId / Outbox / RocketMQ SDK 在 infrastructure。
 * 订阅方：各上下文配置快照刷新、Audit。
 *
 * 【A22 / V2.6】领域事件表达「状态确实变了」，不是「有人调了方法」：
 * {@code ConfigChanged} 仅在配置值 / 描述确实变化时产生；目标值未变的写命令
 * 不注册事件、不递增 {@code version}，但域隔离与目录策略校验不得跳过。
 * 本版只改产生条件，事件载荷与 {@code ConfigChangeType} 一律不变。
 *
 * 【tenantId 口径】本体 SystemConfig 属性中**没有 tenantId**，租户维度只作为
 * 查询 / 事件上下文存在（与建模 §8 findAllEffective(tenantId) 同款）。
 * 因此事件按 scope 分区：scope=PLATFORM 时为 A4-2 哨兵 "PLATFORM"，
 * scope=TENANT 时为真实租户 ID；不使用空串，否则租户级配置快照无法按租户失效。
 *
 * 【载荷不含 configValue】配置值可能含密钥等敏感内容，事件只通知
 * 「哪个 key 变了」，订阅方按 configKey 回查刷新快照，避免敏感值扩散到 MQ / 审计日志。
 *
 * 【已知约束】配置事件无操作人身份本体属性，identityId / dutyScope 恒空串；
 * A8 所需操作人上下文由 infrastructure 从 trace 补齐（Step 4 落地）。
 */
public final class ConfigEvents {

    private ConfigEvents() {}

    public record ConfigChanged(
            String configId,
            String configKey,
            String valueType,
            String scope,
            String changeType,
            String tenantId,
            Instant occurredAt) implements DomainEvent {

        @Override public String eventType() { return "ConfigChanged"; }
        @Override public String aggregateType() { return "SystemConfig"; }
        @Override public String aggregateId() { return configId; }
        @Override public String identityId() { return ""; }
        @Override public String dutyScope() { return ""; }
        @Override public Map<String, Object> payload() {
            return Map.of("configId", configId,
                    "configKey", configKey,
                    "valueType", valueType,
                    "scope", scope,
                    "changeType", changeType);
        }
    }
}
