package com.ontology.admin.auth.domain.model.session;

import com.ontology.admin.auth.domain.model.shared.AdminDutyType;
import com.ontology.admin.auth.domain.model.shared.DutyScope;
import com.ontology.admin.common.domain.ValueObject;

import java.util.Set;

/**
 * DutySeparationMatrix —— 职责分离矩阵（本体 V2.0 新增，不可变值对象）。
 *
 * 决策：不引入双员审批，靠"矩阵平台初始化时固化、运行时不开放修改接口"缓解自我提权风险。
 * 因此本类没有 setter、没有 update 方法，只有静态工厂 platformDefault()。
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

    /** A16 平台层静态互斥：同一自然人不得持有两员 */
    public boolean conflictsAtPlatform(Set<AdminDutyType> heldDuties) {
        if (heldDuties == null || heldDuties.size() < 2) return false;
        return PLATFORM_CONFLICT_PAIRS.stream().anyMatch(heldDuties::containsAll);
    }

    /**
     * A16 租户层动态互斥：允许兼任，但同一会话只能激活一个 ActiveDuty。
     * 判定逻辑落在 SessionState.switchDuty()，本方法只回答"该 scope 是否采用静态互斥"。
     */
    public boolean isStaticSeparation(DutyScope scope) {
        return scope == DutyScope.PLATFORM;
    }

    public boolean canReadAuditLog(AdminDutyType duty) {
        return duty != null && duty.canReadAuditLog();   // A17
    }
}
