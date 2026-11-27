package com.ontology.admin.auth.domain.model.identity;

import com.ontology.admin.common.domain.ValueObject;

import java.util.Objects;

/** Mobile 值对象（本体 UserIdentity.mobile，A13 全局唯一） */
public final class Mobile implements ValueObject {
    private static final java.util.regex.Pattern P =
            java.util.regex.Pattern.compile("^1[3-9]\\d{9}$");
    private final String value;

    public Mobile(String value) {
        this.value = Objects.requireNonNull(value, "mobile 不能为空");
        if (!P.matcher(value).matches()) throw new IllegalArgumentException("mobile 格式非法");
    }
    public String value() { return value; }

    /** A8：日志脱敏展示用，不产生新对象、不泄露完整号码 */
    public String masked() { return value.substring(0, 3) + "****" + value.substring(7); }

    @Override public boolean equals(Object o) { return o instanceof Mobile m && value.equals(m.value); }
    @Override public int hashCode() { return value.hashCode(); }
    @Override public String toString() { return masked(); }
}
