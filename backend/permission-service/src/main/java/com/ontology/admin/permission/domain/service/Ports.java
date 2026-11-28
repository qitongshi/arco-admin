package com.ontology.admin.permission.domain.service;

import com.ontology.admin.permission.domain.model.shared.AdminDutyType;
import com.ontology.admin.permission.domain.model.shared.DutyScope;
import com.ontology.admin.permission.domain.model.shared.PermKey;
import com.ontology.admin.permission.domain.model.shared.TenantId;

import java.util.List;
import java.util.Set;

/**
 * Permission 上下文的 ACL 端口（接口在 domain，实现全部在 infrastructure）。
 * 与 auth-service 的 Ports 完全独立，二者通过字符串协议在 ACL 适配层对接。
 */
public final class Ports {

    private Ports() {}

    /**
     * A16：查询某成员已持有的履职身份，用于职责分离前置校验。
     *
     * 【V2.4 落地边界】本体 A16 已把互斥判定主体收紧为 `identityId`（自然人），
     * 本端口签名仍沿用建模 V2.0 的 `userId` 命名，**本轮不改**；Step 4 由 Auth ACL 提供
     * `identityIdOf(userId)` 完成映射后统一收紧，不改本轮事件契约。
     */
    public interface DutyAssignmentPort {
        Set<AdminDutyType> dutiesOf(String userId, TenantId tenantId, DutyScope scope);

        /** 租户层兼任是否已获平台 SEC_ADMIN 审批 */
        boolean isConcurrentDutyApproved(String userId, TenantId tenantId);
    }

    /**
     * A6：组织树 ACL（走 Org 上下文 Feign + 本地快照，不直连组织库）。
     * DEPT 取 primaryOrgId；DEPT_AND_CHILD 按 OrgPath 前缀展开。
     */
    public interface OrgTreePort {
        String primaryOrgIdOf(String userId, TenantId tenantId);

        String orgPathOf(String orgId, TenantId tenantId);

        List<String> subtreeOrgIds(String orgPath, TenantId tenantId);

        boolean belongsToTenant(String orgId, TenantId tenantId);
    }

    /** A3：租户 ENABLED ∧ 未过期（ACL 本地快照，高优先级事件通道维护） */
    public interface TenantStatusPort {
        boolean isActiveAndNotExpired(TenantId tenantId);
    }

    /** A5：权限项是否仍被菜单展示绑定（删除前的引用检查） */
    public interface PermissionReferencePort {
        boolean isReferencedByMenu(PermKey permKey, TenantId tenantId);
    }
}
