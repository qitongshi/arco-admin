package com.ontology.admin.tenant.domain.model.shared;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.common.domain.ValueObject;

import java.util.Objects;
import java.util.regex.Pattern;

/** tenantCode —— 全局唯一值对象（本体 Tenant.tenantCode，A13 / A4-2）。 */
public final class TenantCode implements ValueObject {

    public static final String RESERVED_PLATFORM = "PLATFORM";

    private static final Pattern PATTERN = Pattern.compile("[a-z][a-z0-9_-]{1,63}");

    private final String value;

    public TenantCode(String value) {
        this.value = Objects.requireNonNull(value, "tenantCode 不能为空");
        if (!PATTERN.matcher(value).matches()) {
            throw new IllegalArgumentException("tenantCode 格式非法: " + value);
        }
    }

    /** 仅供平台哨兵域构造：保留字本身不符合小写字母开头的普通编码规范 */
    private TenantCode(String value, boolean trusted) {
        this.value = value;
    }

    public static TenantCode platformReserved() {
        return new TenantCode(RESERVED_PLATFORM, true);
    }

    /** A4-2：PLATFORM 是系统保留字，禁止普通租户占用 */
    public void assertNotReserved() {
        if (RESERVED_PLATFORM.equalsIgnoreCase(value())) {
            throw new DomainRuleViolation("A4-2",
                    "PLATFORM 为系统保留 tenantCode，禁止创建同名租户");
        }
    }

    public String value() {
        return value;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof TenantCode c && value.equals(c.value);
    }

    @Override
    public int hashCode() {
        return value.hashCode();
    }

    @Override
    public String toString() {
        return value;
    }
}
