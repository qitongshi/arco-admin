package com.ontology.admin.permission.domain.model.shared;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.common.domain.EntityId;

import java.util.Objects;

/**
 * 租户标识（Permission 上下文自有模型）。
 *
 * 与 auth-service 的 TenantId 同名但属于不同限界上下文，二者不建立模块依赖；
 * 由 infrastructure 的 ACL 适配器用字符串协议转换。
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
                    "平台域角色不得作用于真实租户数据: " + target.value());
        }
        if (!isPlatformDomain() && !value().equals(target.value())) {
            throw new DomainRuleViolation("A1",
                    "跨租户访问被拒绝: " + value() + " -> " + target.value());
        }
    }
}
