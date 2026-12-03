package com.ontology.admin.permission.domain.service;

import com.ontology.admin.common.domain.ValueObject;
import com.ontology.admin.permission.domain.model.shared.AdminDutyType;

import java.util.Set;

/**
 * DutySeparationMatrix —— 职责分离矩阵（本体 A16，不可变值对象）。
 *
 * 与 auth-service 的同名类属于不同限界上下文：本类在「授权侧」做前置判定，
 * auth 侧在「会话侧」做登录与切换判定；语义由 A16 对齐，不共享 Java 类型。
 * 全局静态互斥：三员两两互斥，任意两员不得由同一自然人持有。
 * 决策（已入册遗留风险）：不引入双员审批，靠运行时不开放修改接口 + A8/A17 事后追责。
 */
public final class DutySeparationMatrix implements ValueObject {

    private static final Set<Set<AdminDutyType>> CONFLICT_PAIRS = Set.of(
            Set.of(AdminDutyType.SYS_ADMIN, AdminDutyType.SEC_ADMIN),
            Set.of(AdminDutyType.SYS_ADMIN, AdminDutyType.AUDIT_ADMIN),
            Set.of(AdminDutyType.SEC_ADMIN, AdminDutyType.AUDIT_ADMIN)
    );

    private DutySeparationMatrix() {}

    public static DutySeparationMatrix defaultMatrix() {
        return new DutySeparationMatrix();
    }

    /** A16 全局静态互斥：任两员不得由同一自然人持有 */
    public boolean conflicts(Set<AdminDutyType> heldDuties) {
        if (heldDuties == null || heldDuties.size() < 2) {
            return false;
        }
        return CONFLICT_PAIRS.stream().anyMatch(heldDuties::containsAll);
    }

    public boolean isStaticSeparation() {
        return true;
    }

    /** A17 */
    public boolean canReadAuditLog(AdminDutyType duty) {
        return duty != null && duty.canReadAuditLog();
    }
}
