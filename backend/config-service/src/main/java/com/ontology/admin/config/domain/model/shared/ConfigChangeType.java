package com.ontology.admin.config.domain.model.shared;

/**
 * 配置变更分类（ConfigChanged 事件载荷字段）。
 *
 * 【不是本体枚举】本体 / 建模 §8 只定义 ConfigChanged 一个领域事件；
 * 本枚举是事件载荷的技术分类，与 DictChangeType / OrgChangeType 同构，
 * 不新增领域概念、不新增事件类型。
 */
public enum ConfigChangeType {
    CREATED,
    VALUE_CHANGED,
    DESCRIPTION_CHANGED
}
