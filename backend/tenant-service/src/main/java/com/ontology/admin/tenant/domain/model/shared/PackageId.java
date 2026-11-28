package com.ontology.admin.tenant.domain.model.shared;

import com.ontology.admin.common.domain.ValueObject;

import java.util.Objects;
import java.util.regex.Pattern;

/** packageId —— 外部套餐配置引用（裁决：Package 保持引用，不独立成聚合）。 */
public final class PackageId implements ValueObject {

    private static final Pattern PATTERN = Pattern.compile("[a-z][a-z0-9_-]{0,63}");

    private final String value;

    public PackageId(String value) {
        this.value = Objects.requireNonNull(value, "packageId 不能为空");
        if (!PATTERN.matcher(value).matches()) {
            throw new IllegalArgumentException("packageId 格式非法: " + value);
        }
    }

    public String value() {
        return value;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof PackageId p && value.equals(p.value);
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
