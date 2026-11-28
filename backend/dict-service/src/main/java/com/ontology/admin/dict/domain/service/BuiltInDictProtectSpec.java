package com.ontology.admin.dict.domain.service;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.common.domain.Specification;
import com.ontology.admin.dict.domain.model.DictionaryType;

/**
 * A7 内置字典保护规约：内置字典（含两个系统状态字典）禁止物理删除、
 * 禁止修改 dictTypeCode，只允许停用字典项。
 *
 * 与 permission-service 的 BuiltInRoleProtectSpec 同构，保证 A7 在各上下文口径一致。
 */
public final class BuiltInDictProtectSpec implements Specification<DictionaryType> {

    /** 满足 = 允许物理删除 */
    @Override
    public boolean isSatisfiedBy(DictionaryType candidate) {
        return candidate != null && !candidate.isBuiltIn();
    }

    public void assertDeletable(DictionaryType candidate) {
        if (!isSatisfiedBy(candidate)) {
            throw new DomainRuleViolation("A7",
                    "内置字典禁止物理删除，只允许停用字典项: " + candidate.code().value());
        }
    }

    public void assertCodeChangeable(DictionaryType candidate) {
        if (candidate != null && candidate.isBuiltIn()) {
            throw new DomainRuleViolation("A7",
                    "内置字典 dictTypeCode 不可修改: " + candidate.code().value());
        }
    }
}
