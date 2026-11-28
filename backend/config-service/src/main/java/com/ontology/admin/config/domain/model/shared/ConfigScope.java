package com.ontology.admin.config.domain.model.shared;

/**
 * 配置作用域（本体 SystemConfig.scope；术语表「全局/租户级基础配置（PLATFORM / TENANT 覆盖）」）。
 *
 * 【A10】TENANT 覆盖 PLATFORM：解析生效值时 TENANT 层优先。
 * 【A15】scope=PLATFORM 仅平台域可读写；平台域不得访问真实租户业务数据（含 TENANT 级配置）。
 *
 * 值域由本体 A10 / A15 明确，属于领域语义而非部署参数，故在此固化。
 */
public enum ConfigScope {
    PLATFORM,
    TENANT;

    public boolean isPlatform() {
        return this == PLATFORM;
    }

    public boolean isTenant() {
        return this == TENANT;
    }
}
