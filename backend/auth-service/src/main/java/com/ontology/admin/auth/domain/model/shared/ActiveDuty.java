package com.ontology.admin.auth.domain.model.shared;

import com.ontology.admin.common.domain.ValueObject;

import java.util.Objects;

/**
 * ActiveDuty —— 当前激活的履职身份（本体 A16，V3.0 单租户全局单层）。
 * 服务端会话属性，绝不进入 token（A2 / 裁决 3/5 薄 token）。
 */
public final class ActiveDuty implements ValueObject {

    private final AdminDutyType duty;

    public ActiveDuty(AdminDutyType duty) {
        this.duty = Objects.requireNonNull(duty);
    }

    public AdminDutyType duty() { return duty; }
    public boolean canReadAuditLog() { return duty.canReadAuditLog(); }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ActiveDuty a)) return false;
        return duty == a.duty;
    }

    @Override
    public int hashCode() { return Objects.hash(duty); }

    @Override
    public String toString() { return String.valueOf(duty); }
}
