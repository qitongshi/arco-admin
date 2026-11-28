package com.ontology.admin.permission.domain.model.shared;

/** 履职域（本体 A4-2 / A16）。 */
public enum DutyScope {
    PLATFORM, TENANT;

    public static DutyScope of(TenantId tenantId) {
        return tenantId.isPlatformDomain() ? PLATFORM : TENANT;
    }
}
