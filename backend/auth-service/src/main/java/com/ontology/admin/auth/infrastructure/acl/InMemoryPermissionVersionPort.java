package com.ontology.admin.auth.infrastructure.acl;

import com.ontology.admin.auth.domain.service.Ports;
import com.ontology.admin.auth.domain.model.shared.TenantId;

import java.util.HashMap;
import java.util.Map;

/**
 * permVersion 版本号端口（内存适配器）。
 *
 * !!! 生产替换点 !!! Step 4 替换为 Redis `INCR permVersion:{tenantId}`：
 * 角色/权限变更时只递增版本号，不清理任何用户缓存（懒失效），
 * 从根本上避免"改一个角色 → 清几万个会话缓存"的清理风暴。
 */
public final class InMemoryPermissionVersionPort implements Ports.PermissionVersionPort {

    private final Map<String, Long> versions = new HashMap<>();

    @Override public long current(TenantId tenantId) {
        return versions.getOrDefault(tenantId.value(), 1L);
    }

    @Override public boolean isStale(TenantId tenantId, long sessionVersion) {
        return sessionVersion != current(tenantId);
    }

    @Override public void increment(TenantId tenantId) {
        versions.put(tenantId.value(), current(tenantId) + 1L);
    }

    public void set(TenantId tenantId, long version) {
        versions.put(tenantId.value(), version);
    }
}
