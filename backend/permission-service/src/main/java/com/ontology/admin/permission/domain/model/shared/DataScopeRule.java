package com.ontology.admin.permission.domain.model.shared;

import com.ontology.admin.common.domain.ValueObject;

import java.util.Objects;
import java.util.Set;

/**
 * DataScopeRule —— Role 聚合内实体（本体 §3，只挂 Role）。
 *
 * 不可变：生命周期完全依附 Role，不允许脱离 Role 单独修改。
 * A6 一致性：仅 CUSTOM 需要 customOrgIds 且必须非空；其余类型 customOrgIds 必须为空。
 */
public final class DataScopeRule implements ValueObject {

    private final String ruleId;
    private final DataScopeType scopeType;
    private final Set<String> customOrgIds;

    public DataScopeRule(String ruleId, DataScopeType scopeType, Set<String> customOrgIds) {
        this.ruleId = Objects.requireNonNull(ruleId, "ruleId 不能为空");
        this.scopeType = Objects.requireNonNull(scopeType, "scopeType 不能为空");
        this.customOrgIds = customOrgIds == null
                ? Set.of() : Set.copyOf(customOrgIds);

        if (scopeType.requiresRule() && this.customOrgIds.isEmpty()) {
            throw new IllegalArgumentException("CUSTOM 数据范围必须指定 customOrgIds (A6)");
        }
        if (!scopeType.requiresRule() && !this.customOrgIds.isEmpty()) {
            throw new IllegalArgumentException("非 CUSTOM 数据范围不得携带 customOrgIds (A6)");
        }
    }

    public String ruleId() {
        return ruleId;
    }

    public DataScopeType scopeType() {
        return scopeType;
    }

    public Set<String> customOrgIds() {
        return customOrgIds;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof DataScopeRule r
                && ruleId.equals(r.ruleId)
                && scopeType == r.scopeType
                && customOrgIds.equals(r.customOrgIds);
    }

    @Override
    public int hashCode() {
        return Objects.hash(ruleId, scopeType, customOrgIds);
    }
}
