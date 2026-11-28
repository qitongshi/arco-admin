package com.ontology.admin.tenant.domain.model.shared;

/**
 * 租户状态（本体 §3：ENABLED / DISABLED）。
 *
 * 刻意不新增 INITIALIZING / EXPIRED 枚举：初始化中的租户就是 DISABLED（天然被 A2 拒绝登录），
 * 到期是 ExpirePolicy 的时间事实而非状态迁移。本体枚举零改动。
 */
public enum TenantStatus {
    ENABLED, DISABLED;

    public boolean isEnabled() {
        return this == ENABLED;
    }
}
