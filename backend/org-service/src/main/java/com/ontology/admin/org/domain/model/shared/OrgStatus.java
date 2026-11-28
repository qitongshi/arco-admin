package com.ontology.admin.org.domain.model.shared;

/**
 * 组织状态（本体 §3 `Organization.status`；A7 只允许停用，不物理删除有下级/成员的组织）。
 *
 * 【V2.4 值域明确】仅 `{ENABLED, DISABLED}`，单向终态 `ENABLED → DISABLED` 且幂等：
 * 不提供 `enable()`、不做状态回流、不新增 `DELETED` 态，物理删除沿用 `Organization.deleted`
 * 布尔标记（A7）。停用父节点后整棵子树的「下线」由**派生只读属性** `effectiveStatus` 表达
 * （方案 B2），**禁止把父节点停用写入子树 status**；派生值不落库、不发事件、不参与状态流转。
 * 作用范围 R1 仅结构层（禁挂新子 / 禁移入 / 树灰显），**不影响 A2 登录 / A6 数据范围 / A14 会话复核**。
 */
public enum OrgStatus {
    ENABLED, DISABLED;

    public boolean isEnabled() {
        return this == ENABLED;
    }
}
