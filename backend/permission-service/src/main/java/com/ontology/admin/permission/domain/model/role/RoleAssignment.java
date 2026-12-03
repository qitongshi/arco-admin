package com.ontology.admin.permission.domain.model.role;

import com.ontology.admin.common.domain.AggregateRoot;
import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.permission.domain.event.PermissionEvents;
import com.ontology.admin.permission.domain.model.shared.RoleId;
import com.ontology.admin.permission.domain.model.shared.UserId;
import com.ontology.admin.permission.domain.service.DutySeparationSpec;

import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * RoleAssignment 聚合根 —— 本体 §3「被授予 User ↔ Role N:N」的持久化落点。
 *
 * 建模文档 §3 类图未显式列出该聚合，但 RoleGranted / RoleRevoked 事件需要聚合归属；
 * 本类不新增本体概念，只是把已有关系落成代码。以 UserId 为聚合 ID（一成员一聚合）。
 */
public final class RoleAssignment extends AggregateRoot<UserId> {

    private final Set<RoleId> roleIds = new LinkedHashSet<>();

    private RoleAssignment(UserId userId) {
        super(userId);
    }

    public static RoleAssignment create(UserId userId) {
        return new RoleAssignment(userId);
    }

    /** infrastructure 从持久化重建聚合 */
    public static RoleAssignment restore(UserId userId,
                                         Collection<RoleId> grantedRoleIds, long version) {
        RoleAssignment assignment = new RoleAssignment(userId);
        assignment.roleIds.addAll(grantedRoleIds);
        assignment.restoreVersion(version);
        return assignment;
    }

    /**
     * A3 / A16：授予角色。
     * 三员角色必须先过 DutySeparationSpec 前置校验；违反 A16 抛异常，
     * DutyConflictRejected 由 application 捕获后经独立 Outbox 发布（不能挂在被回滚的聚合上）。
     *
     * 【V2.8 / C07 · A16 补充款】`DutySeparationSpec` 在映射不可用时抛
     * `DomainRuleViolation("A16")`，异常**不被本方法吞掉**，授权事务不提交、不产生 `RoleGranted`；
     * 由 application 捕获后经独立 Outbox 发 `DutyConflictRejected`。互斥判定主体为
     * `identityId`（自然人），本聚合以 `UserId` 为 ID，映射由 ACL 完成。
     */
    public void grant(Role role, DutySeparationSpec dutySpec) {
        Objects.requireNonNull(role, "role 不能为空");
        if (!role.isEnabled()) {
            throw new DomainRuleViolation("A3", "已停用角色不得授予成员: " + role.roleKey());
        }
        if (role.isDutyRole()) {
            Objects.requireNonNull(dutySpec, "授予三员角色必须提供 DutySeparationSpec");
            dutySpec.assertGrantAllowed(id().value(), role.adminDutyType());     // A16
        }
        if (!roleIds.add(role.id())) {
            return;                                             // 幂等
        }
        registerEvent(new PermissionEvents.RoleGranted(
                id().value(), Set.of(role.id().value()), Instant.now()));
    }

    /** A3：撤销角色（A14 保证撤销后会话 permVersion 立即失效） */
    public void revoke(RoleId roleId) {
        Objects.requireNonNull(roleId, "roleId 不能为空");
        if (roleIds.remove(roleId)) {
            registerEvent(new PermissionEvents.RoleRevoked(
                    id().value(), Set.of(roleId.value()), Instant.now()));
        }
    }

    public Set<RoleId> roleIds() { return Set.copyOf(roleIds); }
}
