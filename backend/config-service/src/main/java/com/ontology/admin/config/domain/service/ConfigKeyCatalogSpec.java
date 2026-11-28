package com.ontology.admin.config.domain.service;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.common.domain.Specification;
import com.ontology.admin.config.domain.model.shared.ConfigKey;

import java.util.Objects;

/**
 * ConfigKeyCatalogSpec —— 配置项准入规约（【裁决 A】策略收口点）。
 *
 * 把「configKey 取值集合 / 命名规范 / 是否允许运行时新增」三处本体留白
 * 收敛为一次策略判定；**domain 不含任何具体键名**，具体值由
 * {@link Ports.ConfigKeyCatalogPort} 在 Step 4 注入。
 *
 * 【禁令】禁止在本类或 ConfigKey 中硬编码白名单 / 前缀；
 * 违者等于绕过本体、把部署参数写进领域语义标准。
 */
public final class ConfigKeyCatalogSpec implements Specification<ConfigKey> {

    private final Ports.ConfigKeyCatalogPort catalog;

    public ConfigKeyCatalogSpec(Ports.ConfigKeyCatalogPort catalog) {
        this.catalog = Objects.requireNonNull(catalog, "ConfigKeyCatalogPort 不能为空");
    }

    /** 满足 = 该 key 在注入的目录内 */
    @Override
    public boolean isSatisfiedBy(ConfigKey candidate) {
        return candidate != null && catalog.isKnown(candidate);
    }

    /** 新建配置项前置：先查运行时开关，再查目录 */
    public void assertCreatable(ConfigKey key) {
        Objects.requireNonNull(key, "configKey 不能为空");
        if (!catalog.allowsRuntimeCreation()) {
            throw new DomainRuleViolation("A10",
                    "运行期新增配置项已关闭（策略由 Step 4 注入）: " + key.value());
        }
        assertKnown(key);
    }

    /** 已存在的配置项在任何操作前复核目录（防止策略收紧后仍可改值） */
    public void assertKnown(ConfigKey key) {
        if (!isSatisfiedBy(key)) {
            throw new DomainRuleViolation("A10",
                    "configKey 不在允许目录内（策略由 Step 4 注入）: " + key.value());
        }
    }
}
