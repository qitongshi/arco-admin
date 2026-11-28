package com.ontology.admin.tenant.domain.service;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.common.domain.Specification;
import com.ontology.admin.tenant.domain.model.Tenant;

/** A15 / 启停规约：平台哨兵域禁停用；已停用租户无需重复停用。 */
public final class TenantDisableSpec implements Specification<Tenant> {

    @Override
    public boolean isSatisfiedBy(Tenant tenant) {
        return tenant != null && !tenant.isPlatformDomain()
                && tenant.status().isEnabled();
    }

    public void assertDisableAllowed(Tenant tenant) {
        if (tenant != null && tenant.isPlatformDomain()) {
            throw new DomainRuleViolation("A15", "平台哨兵域禁止停用");
        }
        if (!isSatisfiedBy(tenant)) {
            throw new DomainRuleViolation("A2", "租户已停用，无需重复停用");
        }
    }
}
