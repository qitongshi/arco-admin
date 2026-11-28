package com.ontology.admin.dict.domain.event;

import com.ontology.admin.common.domain.DomainEvent;

import java.time.Instant;
import java.util.Map;
import java.util.Set;

/**
 * Dictionary 上下文领域事件（建模文档 V2.0 §5 / 事件总表第 10 组，共 4 类）。
 *
 * 事件语义在 domain；eventId / traceId / Outbox / RocketMQ SDK 在 infrastructure。
 * 事件分区：平台级低频事件用固定 key 保证全局有序（建模文档第一部分 3）。
 *
 * 【tenantId 为何返回空串】字典是平台级**全局共享**受控枚举（A9：所有上下文从字典读取，
 * 前端下拉禁止硬编码），不带租户维度；PLATFORM 是 A15 的**隔离哨兵域**（平台成员不得读租户业务数据），
 * 二者语义不同，字典不属于 PLATFORM 域，故 tenantId 恒为空串（DomainEvent 契约中的"平台级事件"）。
 *
 * 细粒度事件供 Audit 记录"发生了什么"；DictionaryChanged 为合并事实，
 * 供前端字典缓存单一订阅点失效（与 OrgTreeChanged 同构）。
 */
public final class DictionaryEvents {

    private DictionaryEvents() {}

    public record DictionaryTypeCreated(
            String dictTypeId,
            String dictTypeCode,
            String dictTypeName,
            boolean builtIn,
            Instant occurredAt) implements DomainEvent {

        @Override public String eventType() { return "DictionaryTypeCreated"; }
        @Override public String aggregateType() { return "DictionaryType"; }
        @Override public String aggregateId() { return dictTypeId; }
        @Override public String tenantId() { return ""; }
        @Override public String identityId() { return ""; }
        @Override public String dutyScope() { return ""; }
        @Override public Map<String, Object> payload() {
            return Map.of("dictTypeId", dictTypeId,
                    "dictTypeCode", dictTypeCode,
                    "dictTypeName", dictTypeName,
                    "builtIn", builtIn);
        }
    }

    public record DictionaryItemAdded(
            String dictTypeId,
            String dictTypeCode,
            String dictItemId,
            String itemLabel,
            String itemValue,
            int sortOrder,
            Instant occurredAt) implements DomainEvent {

        @Override public String eventType() { return "DictionaryItemAdded"; }
        @Override public String aggregateType() { return "DictionaryType"; }
        @Override public String aggregateId() { return dictTypeId; }
        @Override public String tenantId() { return ""; }
        @Override public String identityId() { return ""; }
        @Override public String dutyScope() { return ""; }
        @Override public Map<String, Object> payload() {
            return Map.of("dictTypeId", dictTypeId,
                    "dictTypeCode", dictTypeCode,
                    "dictItemId", dictItemId,
                    "itemLabel", itemLabel,
                    "itemValue", itemValue,
                    "sortOrder", sortOrder);
        }
    }

    public record DictionaryItemDisabled(
            String dictTypeId,
            String dictTypeCode,
            String dictItemId,
            String itemValue,
            Instant occurredAt) implements DomainEvent {

        @Override public String eventType() { return "DictionaryItemDisabled"; }
        @Override public String aggregateType() { return "DictionaryType"; }
        @Override public String aggregateId() { return dictTypeId; }
        @Override public String tenantId() { return ""; }
        @Override public String identityId() { return ""; }
        @Override public String dutyScope() { return ""; }
        @Override public Map<String, Object> payload() {
            return Map.of("dictTypeId", dictTypeId,
                    "dictTypeCode", dictTypeCode,
                    "dictItemId", dictItemId,
                    "itemValue", itemValue);
        }
    }

    /** 合并事实：前端字典缓存 / Audit 单一订阅点 */
    public record DictionaryChanged(
            String changeType,
            String dictTypeCode,
            Set<String> affectedItemValues,
            String reason,
            Instant occurredAt) implements DomainEvent {

        public DictionaryChanged {
            affectedItemValues = Set.copyOf(affectedItemValues);
        }

        @Override public String eventType() { return "DictionaryChanged"; }
        @Override public String aggregateType() { return "DictionaryType"; }
        @Override public String aggregateId() { return dictTypeCode; }
        @Override public String tenantId() { return ""; }
        @Override public String identityId() { return ""; }
        @Override public String dutyScope() { return ""; }
        @Override public Map<String, Object> payload() {
            return Map.of("changeType", changeType,
                    "dictTypeCode", dictTypeCode,
                    "affectedItemValues", affectedItemValues,
                    "reason", reason);
        }
    }
}
