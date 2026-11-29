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
 *
 * 【V2.4 A16 口径 / 落地边界】本体已把互斥判定主体唯一收紧为
 * `UserIdentity.identityId`（自然人），**`User.userId` 不得作为互斥判定主体**——同一自然人
 * 在不同租户可持有多个 userId，按 userId 判定会漏掉跨租户兼任。但本类签名仍沿用建模 V2.0 的
 * `userId` 命名，**本轮不改签名、不改事件契约**：Step 4 由 Auth ACL 提供 `identityIdOf(userId)`
 * 完成映射后统一收紧，避免本体与实现两套口径、也避免跨上下文半改状态。
 * 详见 `08-本体变更单-V2.3至V2.4.md` §三。
 *
 * 【V2.8 补充款 / C07 两拍 A+A】`identityIdOf(userId)` **映射不可用时 fail-closed**：端口实现抛
 * `DomainRuleViolation("A16")` 阻断授权，**禁止降级返回空集**；本类**不吞该异常、领域逻辑零改动**，
 * 异常自然冒泡即可满足。拒绝后由 application 经独立 Outbox 发 `DutyConflictRejected` 留痕。
 * 映射来源沿用 C06 方案 A 的事件驱动本地快照，禁止主动拉取补偿与实时 Feign 复核。
 * 详见 `13-本体变更单-V2.7至V2.8.md`。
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

    /**
     * 已持有 + 本次目标，用于判定冲突与填充 DutyConflictRejected payload。
     *
     * 【V2.8 / C07 · A16 补充款】本方法**不吞端口异常**：`DutyAssignmentPort.dutiesOf` 在映射不可用时
     * 必须抛 `DomainRuleViolation("A16")`，异常由此直接冒泡阻断授权（fail-closed）。返回的空集
     * **只允许**表示「确实无履职身份」，不得用来表达「映射不可用」——空集会让 `held` 只剩
     * `targetDuty`，被冲突检测当作无冲突而放行（静默 fail-open）。本方法**逻辑零改动**。
     */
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
