package com.ontology.admin.org.domain.repository;

import com.ontology.admin.common.domain.Repository;
import com.ontology.admin.org.domain.model.Organization;
import com.ontology.admin.org.domain.model.shared.OrgId;
import com.ontology.admin.org.domain.model.shared.TenantId;

import java.util.List;
import java.util.Optional;

/**
 * Organization 仓储契约（建模文档 §4：findTreeByTenant / findSubtreeByPath / findById / save）。
 *
 * 【A20 物化路径完整性 / 达梦兼容 / Step 4 硬要求】findSubtreeByPath 入参是
 * {@link com.ontology.admin.org.domain.model.shared.OrgPath#subtreeLikePrefix()} 产出的
 * '/1/5/%'（哨兵为 '/PLATFORM\_ORG/%'），实现层必须生成
 * {@code LIKE ? ESCAPE '\'}，不得使用 MySQL 专有路径函数，也不能省略 ESCAPE
 * （省略则 '_' 变单字符通配，会跨组织误匹配）。
 */
public final class OrgRepositories {

    private OrgRepositories() {}

    public interface OrganizationRepository extends Repository<Organization, OrgId> {

        /** 某租户完整组织树（A1：按 tenantId 过滤；A15：调用方决定是否含平台域） */
        List<Organization> findTreeByTenant(TenantId tenantId);

        /** 子树：LIKE 前缀匹配，返回以给定路径为前缀的所有后代（不含路径自身的父节点） */
        List<Organization> findSubtreeByPath(String likePrefix, TenantId tenantId);

        /** 租户根组织（Saga 幂等检查：一个租户只能有一个根） */
        Optional<Organization> findRootByTenant(TenantId tenantId);

        boolean existsById(OrgId orgId, TenantId tenantId);
    }
}
