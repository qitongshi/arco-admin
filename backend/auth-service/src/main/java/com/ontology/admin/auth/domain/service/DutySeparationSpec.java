package com.ontology.admin.auth.domain.service;

import com.ontology.admin.auth.domain.model.session.DutySeparationMatrix;
import com.ontology.admin.auth.domain.model.shared.ActiveDuty;
import com.ontology.admin.auth.domain.model.shared.AdminDutyType;
import com.ontology.admin.common.domain.DomainRuleViolation;

import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * DutySeparationSpec —— 三权分立领域服务（本体 A16，V3.0 单租户全局静态互斥）。
 *
 * 业务规则放在领域服务而非应用服务：
 *  - 全局静态互斥：授予前校验，同一自然人不得兼任两员，冲突则拒绝；
 *  - 单会话单 ActiveDuty：兼任身份的激活由调用方显式指定。
 */
public final class DutySeparationSpec {

    private final DutySeparationMatrix matrix;
    private final Ports.DutyAssignmentPort assignmentPort;

    public DutySeparationSpec(DutySeparationMatrix matrix, Ports.DutyAssignmentPort assignmentPort) {
        this.matrix = Objects.requireNonNull(matrix);
        this.assignmentPort = Objects.requireNonNull(assignmentPort);
    }

    /** 授予三员身份前的校验；违反 A16 直接抛领域异常（附公理编号） */
    public void assertGrantAllowed(String identityId, AdminDutyType targetDuty) {
        List<ActiveDuty> held = assignmentPort.dutiesOf(identityId);
        Set<AdminDutyType> heldTypes = held.stream()
                .map(ActiveDuty::duty)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(AdminDutyType.class)));
        heldTypes.add(targetDuty);

        if (matrix.conflicts(heldTypes)) {
            throw new DomainRuleViolation("A16",
                    "三员须由不同自然人担任，冲突: " + heldTypes);
        }
    }

    /** 会话切换履职身份时的校验：目标必须是该自然人已持有的身份 */
    public void assertSwitchAllowed(String identityId, ActiveDuty target) {
        List<ActiveDuty> held = assignmentPort.dutiesOf(identityId);
        boolean owned = held.stream().anyMatch(d -> d.equals(target));
        if (!owned) {
            throw new DomainRuleViolation("A16",
                    "切换到未持有的履职身份被拒绝: " + target);
        }
    }

    /**
     * 登录时确定激活的履职身份（A16 编排规则，判定在领域服务内）。
     * 兼任多身份时必须由调用方显式指定 requestedDuty，否则拒绝
     * （强制"同一会话只激活一个 ActiveDuty"）。
     */
    public ActiveDuty resolveOnLogin(String identityId, AdminDutyType requestedDuty) {
        List<ActiveDuty> held = assignmentPort.dutiesOf(identityId);
        if (held.isEmpty()) return null;   // 普通成员无履职身份
        if (held.size() == 1) return held.get(0);

        if (requestedDuty == null) {
            throw new DomainRuleViolation("A16",
                    "兼任多履职身份时必须显式选择本次激活身份: " + identityId);
        }
        return held.stream()
                .filter(d -> d.duty() == requestedDuty)
                .findFirst()
                .orElseThrow(() -> new DomainRuleViolation("A16",
                        "指定的履职身份未持有: " + requestedDuty));
    }
}
