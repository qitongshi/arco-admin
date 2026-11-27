package com.ontology.admin.auth.domain.model.shared;

import com.ontology.admin.common.domain.ValueObject;

import java.util.Objects;
import java.util.Set;

/**
 * permKey —— 权限标识值对象（本体 Permission.permKey）。
 * 格式：模块:资源:操作，如 system:user:create。全局唯一。
 */
public final class PermKey implements ValueObject {

    private static final java.util.regex.Pattern PATTERN =
            java.util.regex.Pattern.compile("[a-z]+(:[a-z]+)+");

    private final String value;

    public PermKey(String value) {
        this.value = Objects.requireNonNull(value, "permKey 不能为空");
        if (!PATTERN.matcher(value).matches()) {
            throw new IllegalArgumentException("permKey 格式非法: " + value);
        }
    }

    public String value() { return value; }

    public static Set<PermKey> of(Set<String> values) {
        return values.stream().map(PermKey::new).collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof PermKey k && value.equals(k.value);
    }

    @Override
    public int hashCode() { return value.hashCode(); }

    @Override
    public String toString() { return value; }
}
