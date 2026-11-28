package com.ontology.admin.permission.domain.service;

import com.ontology.admin.common.domain.ValueObject;
import com.ontology.admin.permission.domain.model.shared.AdminDutyType;
import com.ontology.admin.permission.domain.model.shared.DutyScope;

import java.util.Set;

/**
 * DutySeparationMatrix —— 职责分离矩阵（本体 A16，不可变值对象）。
 *
 * 与 auth-service 的同名类属于不同限界上下文：本类在「授权侧」做前置判定，
 * auth 侧在「会话侧」做登录与切换判定；语义由 A16 对齐，不共享 Java 类型。
 * 决策（已入册遗留风险）：不引入双员审批，靠运行时不开放修改接口 + A8/A17 事后追责。
 */
public final class DutySeparationMatrix implements ValueObject {

    /** 平台层：三员两两互斥，任意两员不得由同一自然人持有 */
    private static final Set<Set<AdminDutyType>> PLATFORM_CONFLICT_PAIRS = Set.of(
            Set.of(AdminDutyType.SYS_ADMIN, AdminDutyType.SEC_ADMIN),
            Set.of(AdminDutyType.SYS_ADMIN, AdminDutyType.AUDIT_ADMIN),
            Set.of(AdminDutyType.SEC_ADMIN, AdminDutyType.AUDIT_ADMIN)
    );

    private DutySeparationMatrix() {}

    public static DutySeparationMatrix platformDefault() {
        return new DutySeparationMatrix();
    }

    /** A16 平台层静态互斥：任两员不得由同一自然人持有 */
    public boolean conflictsAtPlatform(Set<AdminDutyType> heldDuties) {
        if (heldDuties == null || heldDuties.size() < 2) {
            return false;
        }
        return PLATFORM_CONFLICT_PAIRS.stream().anyMatch(heldDuties::containsAll);
    }

    public boolean isStaticSeparation(DutyScope scope) {
        return scope == DutyScope.PLATFORM;
    }

    /** A17 */
    public boolean canReadAuditLog(AdminDutyType duty) {
        return duty != null && duty.canReadAuditLog();
    }
}
