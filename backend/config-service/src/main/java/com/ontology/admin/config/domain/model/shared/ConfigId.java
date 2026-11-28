package com.ontology.admin.config.domain.model.shared;

import com.ontology.admin.common.domain.EntityId;

/**
 * 配置项标识（本体 SystemConfig.configId）。
 * 与本体属性同源；不含租户维度（见 SystemConfig 类注释）。
 */
public final class ConfigId extends EntityId {

    public ConfigId(String value) {
        super(value);
    }
}
