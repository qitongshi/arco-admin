package com.ontology.admin.org.domain.service;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.org.domain.model.Organization;

/**
 * 组织同租户规约（A1 租户隔离 / A15 平台域隔离）。
 * 父子必须同租户；平台哨兵域的组织不得挂到真实租户树下，反之亦然。
 *
 * 【V2.3 边界】A20 只管树结构，不覆盖隔离语义，本规约 axiom 保持 A1，不改挂 A20。
 */
public final class OrgSameTenantSpec {

    public void assertSameTenant(Organization child, Organization parent) {
        if (child == null || parent == null) {
            throw new DomainRuleViolation("A1", "组织父子节点不能为空");
        }
        child.tenantId().assertAccessible(parent.tenantId());
        if (!child.tenantId().value().equals(parent.tenantId().value())) {
            throw new DomainRuleViolation("A1",
                    "跨租户挂载组织被拒绝: " + child.tenantId().value()
                            + " -> " + parent.tenantId().value());
        }
    }
}
