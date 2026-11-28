package com.ontology.admin.tenant.domain.service;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.common.domain.Specification;
import com.ontology.admin.tenant.domain.model.Tenant;

import java.time.Instant;
import java.util.Objects;

/** A2：租户有效性规约 = 已初始化 ∧ ENABLED ∧ 未过期。时间由调用方显式传入。 */
public final class TenantAvailableSpec implements Specification<Tenant> {

    private final Instant now;

    public TenantAvailableSpec(Instant now) {
        this.now = Objects.requireNonNull(now);
    }

    @Override
    public boolean isSatisfiedBy(Tenant tenant) {
        return tenant != null && tenant.isAvailable(now);
    }

    public void assertAvailable(Tenant tenant) {
        if (!isSatisfiedBy(tenant)) {
            throw new DomainRuleViolation("A2",
                    "租户不可用（未初始化 / 已停用 / 已过期）: "
                            + (tenant == null ? "null" : tenant.code()));
        }
    }
}
