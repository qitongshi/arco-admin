package com.ontology.admin.auth.domain.model.shared;

import com.ontology.admin.common.domain.ValueObject;

import java.util.Objects;

/**
 * ActiveDuty —— 当前激活的履职身份（本体 A16）。
 * 服务端会话属性，绝不进入 token（A2 / 裁决 3/5 薄 token）。
 */
public final class ActiveDuty implements ValueObject {

    private final DutyScope scope;
    private final AdminDutyType duty;
    private final TenantId tenantId;

    public ActiveDuty(DutyScope scope, AdminDutyType duty, TenantId tenantId) {
        this.scope = Objects.requireNonNull(scope);
        this.duty = Objects.requireNonNull(duty);
        this.tenantId = Objects.requireNonNull(tenantId);
        // A15：平台层三员的 tenantId 必须是 PLATFORM 哨兵
        if (scope == DutyScope.PLATFORM && !tenantId.isPlatformDomain()) {
            throw new com.ontology.admin.common.domain.DomainRuleViolation(
                    "A15", "平台层三员的 tenantId 必须为 PLATFORM");
        }
        if (scope == DutyScope.TENANT && tenantId.isPlatformDomain()) {
            throw new com.ontology.admin.common.domain.DomainRuleViolation(
                    "A16", "租户层三员不得挂在平台域");
        }
    }

    public DutyScope scope() { return scope; }
    public AdminDutyType duty() { return duty; }
    public TenantId tenantId() { return tenantId; }
    public boolean canReadAuditLog() { return duty.canReadAuditLog(); }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof ActiveDuty a)) return false;
        return scope == a.scope && duty == a.duty && tenantId.equals(a.tenantId);
    }

    @Override
    public int hashCode() { return Objects.hash(scope, duty, tenantId); }

    @Override
    public String toString() { return scope + ":" + duty + "@" + tenantId; }
}
