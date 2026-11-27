package com.ontology.admin.auth.domain.model.identity;

import com.ontology.admin.common.domain.ValueObject;

import java.util.Objects;

/** Email 值对象（本体 UserIdentity.email，A13 全局唯一） */
public final class Email implements ValueObject {
    private static final java.util.regex.Pattern P =
            java.util.regex.Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private final String value;

    public Email(String value) {
        this.value = Objects.requireNonNull(value, "email 不能为空");
        if (!P.matcher(value).matches()) throw new IllegalArgumentException("email 格式非法");
    }
    public String value() { return value; }

    @Override public boolean equals(Object o) { return o instanceof Email e && value.equals(e.value); }
    @Override public int hashCode() { return value.hashCode(); }
    @Override public String toString() { return value; }
}
