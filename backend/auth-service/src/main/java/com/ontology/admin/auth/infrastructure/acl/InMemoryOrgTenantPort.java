package com.ontology.admin.auth.infrastructure.acl;

import com.ontology.admin.auth.domain.model.shared.TenantId;
import com.ontology.admin.auth.domain.service.Ports;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 组织归属 ACL 适配器（内存实现）。
 * Step 4 替换为 Org 上下文的 OpenFeign + ACL 适配器；subtreeOrgIds 走 OrgPath LIKE，
 * 达梦兼容策略下不使用 MySQL 专有函数（建模文档 V2.0 达梦兼容章节）。
 */
public final class InMemoryOrgTenantPort implements Ports.OrgTenantPort {

    private final Map<String, String> orgToTenant = new LinkedHashMap<>();

    public InMemoryOrgTenantPort register(String orgId, String tenantId) {
        orgToTenant.put(orgId, tenantId);
        return this;
    }

    @Override public boolean belongsToTenant(String orgId, TenantId tenantId) {
        return tenantId.value().equals(orgToTenant.get(orgId));
    }

    @Override public List<String> subtreeOrgIds(String orgPath) {
        if (orgPath == null || orgPath.isBlank()) return List.of();
        return orgToTenant.keySet().stream()
                .filter(id -> id.equals(orgPath) || id.startsWith(orgPath + "/"))
                .toList();
    }
}
