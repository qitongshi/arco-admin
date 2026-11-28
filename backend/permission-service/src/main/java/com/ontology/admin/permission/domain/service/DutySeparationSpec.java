package com.ontology.admin.permission.domain.service;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.permission.domain.model.shared.AdminDutyType;
import com.ontology.admin.permission.domain.model.shared.DutyScope;
import com.ontology.admin.permission.domain.model.shared.TenantId;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * DutySeparationSpec —— 三权分立领域服务（本体 A16），授权侧实现。
 *
 * 平台层静态互斥：授予前校验，冲突即拒绝；
 * 租户层动态互斥：允许兼任，但须平台 SEC_ADMIN 审批（单会话单 ActiveDuty 由 auth 侧保证）。
 * 冲突集合通过 conflictDuties() 暴露，供 application 构造 DutyConflictRejected 安全事件。
 */
public final class DutySeparationSpec {

    private final DutySeparationMatrix matrix;
    private final Ports.DutyAssignmentPort assignmentPort;

    public DutySeparationSpec(DutySeparationMatrix matrix,
                              Ports.DutyAssignmentPort assignmentPort) {
        this.matrix = Objects.requireNonNull(matrix);
        this.assignmentPort = Objects.requireNonNull(assignmentPort);
    }

    /** 授予三员角色前的 A16 前置校验；违反直接抛带公理编号的领域异常 */
    public void assertGrantAllowed(String userId, TenantId tenantId,
                                   DutyScope scope, AdminDutyType targetDuty) {
        Set<AdminDutyType> held = conflictDuties(userId, tenantId, scope, targetDuty);

        if (scope == DutyScope.PLATFORM && matrix.conflictsAtPlatform(held)) {
            throw new DomainRuleViolation("A16",
                    "平台层三员须由不同自然人担任，冲突: " + held);
        }
        if (scope == DutyScope.TENANT && held.size() > 1
                && !assignmentPort.isConcurrentDutyApproved(userId, tenantId)) {
            throw new DomainRuleViolation("A16",
                    "租户层兼任三员须经平台安全管理员审批: " + userId);
        }
    }

    /** 已持有 + 本次目标，用于判定冲突与填充 DutyConflictRejected payload */
    public Set<AdminDutyType> conflictDuties(String userId, TenantId tenantId,
                                             DutyScope scope, AdminDutyType targetDuty) {
        Set<AdminDutyType> held = EnumSet.noneOf(AdminDutyType.class);
        held.addAll(assignmentPort.dutiesOf(userId, tenantId, scope));
        if (targetDuty != null) {
            held.add(targetDuty);
        }
        return held;
    }

    public boolean isStaticSeparation(DutyScope scope) {
        return matrix.isStaticSeparation(scope);
    }
}
