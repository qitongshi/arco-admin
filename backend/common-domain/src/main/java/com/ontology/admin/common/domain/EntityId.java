package com.ontology.admin.common.domain;

import java.util.Objects;

/**
 * 实体 ID 基类（不可变值对象）。
 * 所有 ID 与本体属性命名同源：identityId / tenantId / orgId / userId / permKey。
 */
public abstract class EntityId implements ValueObject {

    private final String value;

    protected EntityId(String value) {
        this.value = Objects.requireNonNull(value, "ID 不能为空");
        if (value.isBlank()) {
            throw new IllegalArgumentException("ID 不能为空白");
        }
    }

    public final String value() {
        return value;
    }

    @Override
    public final boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        return value.equals(((EntityId) o).value);
    }

    @Override
    public final int hashCode() {
        return Objects.hash(getClass(), value);
    }

    @Override
    public String toString() {
        return value;
    }
}
