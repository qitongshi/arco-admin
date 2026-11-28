package com.ontology.admin.tenant.domain.model.shared;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.common.domain.EntityId;

import java.util.Objects;

/**
 * 租户标识（Tenant 上下文自有模型，与 auth / permission 侧同名类不共享类型）。
 * A4-2：PLATFORM 为系统保留哨兵值。
 */
public final class TenantId extends EntityId {

    public static final String PLATFORM = "PLATFORM";

    public TenantId(String value) {
        super(value);
    }

    public static TenantId platform() {
        return new TenantId(PLATFORM);
    }

    public boolean isPlatformDomain() {
        return PLATFORM.equals(value());
    }

    /** A1 租户隔离 + A15 平台域隔离 */
    public void assertAccessible(TenantId target) {
        Objects.requireNonNull(target, "目标租户不能为空");
        if (isPlatformDomain() && !target.isPlatformDomain()) {
            throw new DomainRuleViolation("A15",
                    "平台域不得访问真实租户数据: " + target.value());
        }
        if (!isPlatformDomain() && !value().equals(target.value())) {
            throw new DomainRuleViolation("A1",
                    "跨租户访问被拒绝: " + value() + " -> " + target.value());
        }
    }
}
