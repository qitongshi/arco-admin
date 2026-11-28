package com.ontology.admin.dict.domain.model.shared;

/**
 * 字典变更类型 —— DictionaryChanged（合并事实）的载荷枚举。
 * 前端字典缓存与 Audit 单一订阅 DictionaryChanged，避免订阅多类细粒度事件分别失效。
 *
 * V2.1：补 ITEM_ENABLED（A19 状态回流）、ITEM_UPDATED / TYPE_UPDATED
 * （修 V2.0 用 ITEM_ADDED / TYPE_CREATED 表达"变更"的语义错配）。
 */
public enum DictChangeType {
    TYPE_CREATED,
    ITEM_ADDED,
    ITEM_DISABLED,
    ITEM_ENABLED,
    ITEM_UPDATED,
    TYPE_UPDATED,
    TYPE_DELETED
}
