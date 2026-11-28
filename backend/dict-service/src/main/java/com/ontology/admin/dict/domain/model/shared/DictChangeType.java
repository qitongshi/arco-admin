package com.ontology.admin.dict.domain.model.shared;

/**
 * 字典变更类型 —— DictionaryChanged（合并事实）的载荷枚举。
 * 前端字典缓存与 Audit 单一订阅 DictionaryChanged，避免订阅 3 类细粒度事件分别失效。
 */
public enum DictChangeType {
    TYPE_CREATED,
    ITEM_ADDED,
    ITEM_DISABLED,
    TYPE_DELETED
}
