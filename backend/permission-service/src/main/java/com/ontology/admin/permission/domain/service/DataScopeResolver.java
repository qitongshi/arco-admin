package com.ontology.admin.permission.domain.service;

import com.ontology.admin.permission.domain.model.role.Role;
import com.ontology.admin.permission.domain.model.shared.DataScopeDecision;

import java.util.*;

/**
 * DataScopeResolver —— A6 数据权限领域服务（P0-1 修复）。
 *
 * 本体硬约束：
 *  - SELF = 仅本人（userId 维度），禁止实现成「主属组织」（那是 DEPT 语义，构成越权）；
 *  - DEPT = 主属组织；DEPT_AND_CHILD 按单父树 OrgPath 前缀展开；CUSTOM 取 rule.customOrgIds；
 *  - 无任何规则时按最小权限「仅本人」处理；
 *  - 所有数据权限判定必须调用本服务，输出统一为 DataScopeDecision.canSee()。
 */
public final class DataScopeResolver {

    private final PermissionGrantSpec grantSpec;
    private final Ports.OrgTreePort orgTree;

    public DataScopeResolver(PermissionGrantSpec grantSpec, Ports.OrgTreePort orgTree) {
        this.grantSpec = Objects.requireNonNull(grantSpec);
        this.orgTree = Objects.requireNonNull(orgTree);
    }

    /** 多角色取并集（权限只扩不缩）；无启用角色 → 仅本人 */
    public DataScopeDecision resolve(String userId) {
        List<Role> roles = grantSpec.activeRoles(userId);
        if (roles.isEmpty()) {
            return DataScopeDecision.self(userId);       // A6 最小权限，非 DEPT
        }
        List<DataScopeDecision> decisions = new ArrayList<>();
        for (Role role : roles) {
            decisions.add(resolveOne(role, userId));
        }
        return DataScopeDecision.merge(decisions, userId);
    }

    private DataScopeDecision resolveOne(Role role, String userId) {
        switch (role.dataScope()) {
            case ALL:
                return DataScopeDecision.all();
            case SELF:
                // 【关键】只走 userId 维度，绝不取 primaryOrgId
                return DataScopeDecision.self(userId);
            case CUSTOM:
                Set<String> custom = role.dataScopeRule() == null
                        ? Set.of() : role.dataScopeRule().customOrgIds();
                return DataScopeDecision.orgs(custom);
            case DEPT:
                String primary = orgTree.primaryOrgIdOf(userId);
                return primary == null || primary.isBlank()
                        ? DataScopeDecision.self(userId)
                        : DataScopeDecision.orgs(Set.of(primary));
            case DEPT_AND_CHILD:
                String root = orgTree.primaryOrgIdOf(userId);
                if (root == null || root.isBlank()) {
                    return DataScopeDecision.self(userId);
                }
                String path = orgTree.orgPathOf(root);
                Set<String> subtree = new LinkedHashSet<>();
                subtree.add(root);
                if (path != null && !path.isBlank()) {
                    subtree.addAll(orgTree.subtreeOrgIds(path));
                }
                return DataScopeDecision.orgs(subtree);
            default:
                return DataScopeDecision.self(userId);
        }
    }
}
