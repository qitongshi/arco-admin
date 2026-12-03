package com.ontology.admin.auth.infrastructure.acl;

import com.ontology.admin.auth.domain.model.shared.PermKey;
import com.ontology.admin.auth.domain.service.Ports;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * 权限并集采集 ACL 适配器（内存实现）。
 *
 * !!! 生产替换点 !!! Step 4 替换为 Permission 上下文的 OpenFeign 客户端，
 * 由对端 PermissionGrantSpec（A3）计算"角色权限并集"后返回；
 * Auth 上下文不自行拼装权限，也不缓存完整权限树到 token。
 */
public final class InMemoryPermissionGrantCollector implements Ports.PermissionGrantCollector {

    private final Map<String, Set<PermKey>> grants = new HashMap<>();

    public InMemoryPermissionGrantCollector grant(String userId, Set<String> permKeys) {
        grants.put(userId, PermKey.of(permKeys));
        return this;
    }

    /** 测试用：模拟角色被撤销权限 */
    public InMemoryPermissionGrantCollector revokeAll(String userId) {
        grants.put(userId, Set.of());
        return this;
    }

    @Override public Set<PermKey> collect(String userId) {
        return grants.getOrDefault(userId, Set.of());
    }
}
