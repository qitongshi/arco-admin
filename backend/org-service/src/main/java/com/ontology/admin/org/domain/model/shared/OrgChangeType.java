package com.ontology.admin.org.domain.model.shared;

/**
 * 组织树变更类型 —— OrgTreeChanged（合并事实）的载荷枚举。
 *
 * 建模文档 §4：OrgTreeChanged 是「合并事实」，Permission 消费后重建组织快照，
 * 使 DataScopeResolver 的 DEPT / DEPT_AND_CHILD 结果失效重算。
 *
 * 【本轮决策】物理删除不臆造 OrgDeleted 事件（事件表只有 4 个 Org 事件），
 * 统一以 DELETED 类型并入 OrgTreeChanged；Saga 补偿删根组织也走此通道。
 */
public enum OrgChangeType {
    ROOT_CREATED,
    CHILD_CREATED,
    MOVED,
    DISABLED,
    DELETED
}
