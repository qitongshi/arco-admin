package com.ontology.admin.auth.domain.model.shared;

import com.ontology.admin.common.domain.EntityId;

/**
 * tenantId —— 租户 ID（本体 Tenant.tenantId）。
 * 值域 = {真实租户ID} ∪ {PLATFORM}（A1 / A15）。
 */
public final class TenantId extends EntityId {

    public static final String PLATFORM = "PLATFORM";

    public TenantId(String value) { super(value); }

    public static TenantId platform() { return new TenantId(PLATFORM); }

    public boolean isPlatformDomain() { return PLATFORM.equals(value()); }

    /** A15：平台域成员不得访问真实租户业务数据 */
    public void assertAccessible(TenantId target) {
        if (isPlatformDomain() && !target.isPlatformDomain()) {
            throw new com.ontology.admin.common.domain.DomainRuleViolation(
                    "A15", "平台域成员不得访问真实租户数据: " + target.value());
        }
        if (!isPlatformDomain() && !value().equals(target.value())) {
            throw new com.ontology.admin.common.domain.DomainRuleViolation(
                    "A1", "跨租户访问被拒绝: " + value() + " -> " + target.value());
        }
    }
}
