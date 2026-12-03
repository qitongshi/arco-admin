package com.ontology.admin.config.domain.repository;

import com.ontology.admin.common.domain.Repository;
import com.ontology.admin.config.domain.model.SystemConfig;
import com.ontology.admin.config.domain.model.shared.ConfigId;
import com.ontology.admin.config.domain.model.shared.ConfigKey;

import java.util.List;
import java.util.Optional;

/**
 * SystemConfig 仓储契约（建模文档 §8：findByKey / findAll / save）。
 *
 * 【无删除方法】本体 A7 的禁删清单不含配置项，建模 §8 也未定义配置删除事件，
 * 故不臆造 markDeleted / delete 契约。
 */
public final class ConfigRepositories {

    private ConfigRepositories() {}

    public interface SystemConfigRepository extends Repository<SystemConfig, ConfigId> {

        /** 按配置键定位唯一配置项 */
        Optional<SystemConfig> findByKey(ConfigKey key);

        /** 返回全部生效配置集合（不可变快照） */
        List<SystemConfig> findAll();
    }
}
