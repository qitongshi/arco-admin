package com.ontology.admin.auth.infrastructure.acl;

import com.ontology.admin.auth.domain.model.shared.TenantId;
import com.ontology.admin.auth.domain.service.Ports;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 租户状态 ACL 本地快照（内存适配器）。
 *
 * !!! 生产替换点 !!! Step 4 由 Tenant 上下文经高优先级事件通道同步租户状态快照，
 * 登录/请求链路**不直连租户库**（避免跨上下文耦合）。
 * resolveTenantId 支持登录三段式的 tenantCode → tenantId 反查。
 */
public final class InMemoryTenantStatusPort implements Ports.TenantStatusPort {

    private final Map<String, TenantId> byCode = new LinkedHashMap<>();
    private final Set<String> available = new HashSet<>();

    public InMemoryTenantStatusPort register(String tenantCode, String tenantId) {
        byCode.put(tenantCode, new TenantId(tenantId));
        available.add(tenantId);
        return this;
    }

    public InMemoryTenantStatusPort disable(String tenantId) {
        available.remove(tenantId);
        return this;
    }

    @Override public boolean isAvailable(TenantId tenantId) {
        return tenantId.isPlatformDomain() || available.contains(tenantId.value());
    }

    @Override public boolean isPlatformDomain(TenantId tenantId) {
        return tenantId.isPlatformDomain();
    }

    @Override public TenantId resolveTenantId(String tenantCode) {
        return tenantCode == null ? null : byCode.get(tenantCode);
    }
}
