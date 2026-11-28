package com.ontology.admin.permission.domain.model.shared;

/** 数据范围类型（本体 Role.dataScope，默认 SELF）。 */
public enum DataScopeType {

    ALL, DEPT, DEPT_AND_CHILD, SELF, CUSTOM;

    /** A6：无规则时按最小权限「仅本人」处理 */
    public static final DataScopeType DEFAULT = SELF;

    /** A6：CUSTOM 必须携带 DataScopeRule.customOrgIds */
    public boolean requiresRule() {
        return this == CUSTOM;
    }

    /** A6：需要组织树展开的类型 */
    public boolean needsOrgExpansion() {
        return this == DEPT || this == DEPT_AND_CHILD;
    }
}
