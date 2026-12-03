package com.ontology.admin.permission.domain.service;

import com.ontology.admin.permission.domain.model.shared.AdminDutyType;
import com.ontology.admin.permission.domain.model.shared.PermKey;

import java.util.List;
import java.util.Set;

/**
 * Permission 上下文的 ACL 端口（接口在 domain，实现全部在 infrastructure）。
 * 与 auth-service 的 Ports 完全独立，二者通过字符串协议在 ACL 适配层对接。
 */
public final class Ports {

    private Ports() {}

    /**
     * A16：查询某自然人已持有的履职身份，用于职责分离前置校验。
     *
     * 【V2.8 补充款 / C07 两拍 A+A · 映射不可用即拒绝授权】实现本接口的 ACL 适配器在
     * `identityId` 映射不可用（本地快照未命中 / 事件延迟 / 死信 / 历史数据缺映射）时，
     * **必须抛 `DomainRuleViolation("A16")`**（沿用既有异常码、不新增）以阻断授权；
     * **禁止返回空集** —— 返回 `Set.of()` 只表示「确实无履职身份」，`DutySeparationSpec.conflictDuties`
     * 会把它当作无冲突而放行，构成**静默 fail-open**，恰好漏掉 A16 最怕的兼任冲突。
     * 注意与 {@link PermissionGrantSpec#activeRoles} 区分：那里的空集是收集**权限**、属 fail-closed；
     * 这里的空集是收集**已有职责用于查冲突**、属 fail-open，二者方向相反，不得互相照搬。
     *
     * 映射来源沿用 C06 方案 A 的事件驱动本地快照（第 3 组 `MemberJoined` / `MemberLeft` 既有载荷
     * 同时带 `userId, identityId`），**禁止主动拉取补偿、禁止实时 Feign 复核**；映射与快照重建
     * 全部留在 infrastructure ACL 侧，不进 domain。
     */
    public interface DutyAssignmentPort {
        Set<AdminDutyType> dutiesOf(String identityId);
    }

    /**
     * A6：组织树 ACL（走 Org 上下文 Feign + 本地快照，不直连组织库）。
     * DEPT 取 primaryOrgId；DEPT_AND_CHILD 按 OrgPath 前缀展开。
     */
    public interface OrgTreePort {
        String primaryOrgIdOf(String userId);

        String orgPathOf(String orgId);

        List<String> subtreeOrgIds(String orgPath);
    }

    /** A5：权限项是否仍被菜单展示绑定（删除前的引用检查） */
    public interface PermissionReferencePort {
        boolean isReferencedByMenu(PermKey permKey);
    }
}
