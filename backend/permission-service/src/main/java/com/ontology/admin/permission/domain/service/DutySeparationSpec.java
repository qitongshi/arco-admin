package com.ontology.admin.permission.domain.service;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.permission.domain.model.shared.AdminDutyType;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * DutySeparationSpec —— 三权分立领域服务（本体 A16），授权侧实现。
 *
 * 全局静态互斥：三员两两互斥，任意两员不得由同一自然人担任，授予前校验、冲突即拒绝；
 * 判定主体唯一为 `identityId`（自然人）。冲突集合通过 conflictDuties() 暴露，
 * 供 application 构造 DutyConflictRejected 安全事件。
 *
 * 【V2.8 补充款 / C07 两拍 A+A】`identityId` 映射不可用时 fail-closed：端口实现抛
 * `DomainRuleViolation("A16")` 阻断授权，**禁止降级返回空集**；本类**不吞该异常、领域逻辑零改动**，
 * 异常自然冒泡即可满足。拒绝后由 application 经独立 Outbox 发 `DutyConflictRejected` 留痕。
 * 映射来源沿用 C06 方案 A 的事件驱动本地快照，禁止主动拉取补偿与实时 Feign 复核。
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
    public void assertGrantAllowed(String identityId, AdminDutyType targetDuty) {
        Set<AdminDutyType> held = conflictDuties(identityId, targetDuty);
        if (matrix.conflicts(held)) {
            throw new DomainRuleViolation("A16",
                    "三员须由不同自然人担任，冲突: " + held);
        }
    }

    /**
     * 已持有 + 本次目标，用于判定冲突与填充 DutyConflictRejected payload。
     *
     * 【V2.8 / C07 · A16 补充款】本方法**不吞端口异常**：`DutyAssignmentPort.dutiesOf` 在映射不可用时
     * 必须抛 `DomainRuleViolation("A16")`，异常由此直接冒泡阻断授权（fail-closed）。返回的空集
     * **只允许**表示「确实无履职身份」，不得用来表达「映射不可用」——空集会让 `held` 只剩
     * `targetDuty`，被冲突检测当作无冲突而放行（静默 fail-open）。本方法**逻辑零改动**。
     */
    public Set<AdminDutyType> conflictDuties(String identityId, AdminDutyType targetDuty) {
        Set<AdminDutyType> held = EnumSet.noneOf(AdminDutyType.class);
        held.addAll(assignmentPort.dutiesOf(identityId));
        if (targetDuty != null) {
            held.add(targetDuty);
        }
        return held;
    }

    public boolean isStaticSeparation() {
        return matrix.isStaticSeparation();
    }
}
