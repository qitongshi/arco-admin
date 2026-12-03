package com.ontology.admin.auth.infrastructure.acl;

import com.ontology.admin.auth.domain.service.Ports;

/**
 * permVersion 版本号端口（内存适配器）。
 *
 * !!! 生产替换点 !!! Step 4 替换为 Redis `INCR permVersion`：
 * 角色/权限变更时只递增版本号，不清理任何用户缓存（懒失效），
 * 从根本上避免"改一个角色 → 清几万个会话缓存"的清理风暴。
 */
public final class InMemoryPermissionVersionPort implements Ports.PermissionVersionPort {

    private long version = 1L;

    @Override public long current() { return version; }

    @Override public boolean isStale(long sessionVersion) {
        return sessionVersion != version;
    }

    @Override public void increment() { version++; }

    public void set(long value) { version = value; }
}
