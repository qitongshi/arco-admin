package com.ontology.admin.permission.domain.model.shared;

import com.ontology.admin.common.domain.ValueObject;

import java.util.Objects;
import java.util.regex.Pattern;

/** roleKey —— 角色标识值对象（本体 Role.roleKey，租户内唯一）。 */
public final class RoleKey implements ValueObject {

    private static final Pattern PATTERN = Pattern.compile("[a-z][a-z0-9_]{1,63}");

    private final String value;

    public RoleKey(String value) {
        this.value = Objects.requireNonNull(value, "roleKey 不能为空");
        if (!PATTERN.matcher(value).matches()) {
            throw new IllegalArgumentException("roleKey 格式非法: " + value);
        }
    }

    public String value() {
        return value;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof RoleKey k && value.equals(k.value);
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
