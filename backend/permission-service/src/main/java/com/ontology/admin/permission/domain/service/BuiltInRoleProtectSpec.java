package com.ontology.admin.permission.domain.service;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.common.domain.Specification;
import com.ontology.admin.permission.domain.model.role.Role;

/** A7：内置角色（含三员角色）禁止物理删除、禁止修改 roleKey，只允许停用。 */
public final class BuiltInRoleProtectSpec implements Specification<Role> {

    /** 满足 = 允许物理删除 */
    @Override
    public boolean isSatisfiedBy(Role role) {
        return role != null && !role.isBuiltIn();
    }

    public void assertDeletable(Role role) {
        if (!isSatisfiedBy(role)) {
            throw new DomainRuleViolation("A7",
                    "内置角色禁止物理删除，只允许停用: " + role.roleKey());
        }
    }

    public void assertKeyChangeable(Role role) {
        if (role != null && role.isBuiltIn()) {
            throw new DomainRuleViolation("A7",
                    "内置角色 roleKey 不可修改: " + role.roleKey());
        }
    }
}
