package com.ontology.admin.permission.domain.service;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.common.domain.Specification;
import com.ontology.admin.permission.domain.model.shared.DataScopeType;

import java.util.Set;

/**
 * A6 数据范围规则一致性规约。
 * CUSTOM 必须带 customOrgIds 且非空；非 CUSTOM（ALL/DEPT/DEPT_AND_CHILD/SELF）不得带组织清单。
 */
public final class DataScopeRuleConsistencySpec
        implements Specification<DataScopeRuleConsistencySpec.Candidate> {

    public record Candidate(DataScopeType type, Set<String> customOrgIds) {
        public Candidate {
            customOrgIds = customOrgIds == null ? Set.of() : Set.copyOf(customOrgIds);
        }
    }

    @Override
    public boolean isSatisfiedBy(Candidate candidate) {
        if (candidate == null || candidate.type() == null) {
            return false;
        }
        return candidate.type().requiresRule()
                ? !candidate.customOrgIds().isEmpty()
                : candidate.customOrgIds().isEmpty();
    }

    public void assertConsistent(DataScopeType type, Set<String> customOrgIds) {
        Candidate candidate = new Candidate(type, customOrgIds);
        if (!isSatisfiedBy(candidate)) {
            throw new DomainRuleViolation("A6",
                    "数据范围与规则不一致: " + type + " / customOrgIds=" + candidate.customOrgIds());
        }
    }
}
