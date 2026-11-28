package com.ontology.admin.dict.domain.event;

import com.ontology.admin.common.domain.DomainEvent;

import java.time.Instant;
import java.util.Map;
import java.util.Set;

/**
 * Dictionary 上下文领域事件（建模文档 V2.1 §5 / 事件总表第 10 组，共 5 类；
 * V2.1 新增 DictionaryItemEnabled）。
 *
 * 事件语义在 domain；eventId / traceId / Outbox / RocketMQ SDK 在 infrastructure。
 * 事件分区：平台级低频事件用固定 key 保证全局有序（建模文档第一部分 3）。
 *
 * 【tenantId 为何返回空串】字典是平台级**全局共享**受控枚举（A9：所有上下文从字典读取，
 * 前端下拉禁止硬编码），不带租户维度；PLATFORM 是 A15 的**隔离哨兵域**（平台成员不得读租户业务数据），
 * 二者语义不同，字典不属于 PLATFORM 域，故 tenantId 恒为空串（DomainEvent 契约中的"平台级事件"）。
 *
 * 【订阅口径（V2.1 统一，消除 V2.0 两处注释自相矛盾）】
 *  - 细粒度事件 = 一等领域事实，供 Audit 精确追溯"发生了什么"；
 *  - DictionaryChanged = 合并事实，供前端字典缓存**单一订阅点**失效；Audit 亦可订阅；
 *  - 状态流转（增 / 停 / 启）双发：细粒度事件 + DictionaryChanged；
 *  - 删除 / 改名只有合并事实（刻意决策，见 05-本体变更单-V2.0至V2.1.md §五）。
 *
 * 【已知约束】平台级全局事件，tenantId / identityId / dutyScope 恒为空串；
 * A8 所需操作人上下文由 infrastructure 从 trace 补齐（Step 4 落地）。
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

    /**
     * 字典项启用（A19 状态回流，V2.1 新增）——与 DictionaryItemDisabled 对称的一等领域事实。
     * 由 DictionaryType.enableItem() 发出；同时双发 DictionaryChanged(ITEM_ENABLED)。
     */
    public record DictionaryItemEnabled(
            String dictTypeId,
            String dictTypeCode,
            String dictItemId,
            String itemValue,
            Instant occurredAt) implements DomainEvent {

        @Override public String eventType() { return "DictionaryItemEnabled"; }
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

    /** 合并事实：前端字典缓存单一订阅点（Audit 亦可订阅） */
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
