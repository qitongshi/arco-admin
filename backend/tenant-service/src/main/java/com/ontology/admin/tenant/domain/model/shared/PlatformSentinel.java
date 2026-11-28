package com.ontology.admin.tenant.domain.model.shared;

import com.ontology.admin.common.domain.ValueObject;

/** A4-2 平台域哨兵（不可变值对象）：PLATFORM 域与 PLATFORM_ORG 组织哨兵。 */
public final class PlatformSentinel implements ValueObject {

    public static final String PLATFORM = "PLATFORM";
    public static final String PLATFORM_ORG = "PLATFORM_ORG";

    private PlatformSentinel() {}

    public static TenantId platformTenantId() {
        return TenantId.platform();
    }

    public static OrgId platformOrgId() {
        return OrgId.platformRoot();
    }

    public static boolean isPlatformDomain(String tenantId) {
        return PLATFORM.equals(tenantId);
    }
}
