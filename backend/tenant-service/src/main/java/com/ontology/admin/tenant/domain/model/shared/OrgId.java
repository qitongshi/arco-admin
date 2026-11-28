package com.ontology.admin.tenant.domain.model.shared;

import com.ontology.admin.common.domain.EntityId;

/** 组织标识（Saga 回填的根组织）。A4-2：PLATFORM_ORG 为平台域组织哨兵。 */
public final class OrgId extends EntityId {

    public static final String PLATFORM_ORG = "PLATFORM_ORG";

    public OrgId(String value) {
        super(value);
    }

    public static OrgId platformRoot() {
        return new OrgId(PLATFORM_ORG);
    }

    public boolean isPlatformOrg() {
        return PLATFORM_ORG.equals(value());
    }
}
