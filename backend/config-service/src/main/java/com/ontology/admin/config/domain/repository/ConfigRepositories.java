package com.ontology.admin.config.domain.repository;

import com.ontology.admin.common.domain.Repository;
import com.ontology.admin.config.domain.model.SystemConfig;
import com.ontology.admin.config.domain.model.shared.ConfigId;
import com.ontology.admin.config.domain.model.shared.ConfigKey;
import com.ontology.admin.config.domain.model.shared.ConfigScope;

import java.util.List;
import java.util.Optional;

/**
 * SystemConfig 仓储契约（建模文档 §8：findByScopeAndKey / findAllEffective(tenantId) / save）。
 *
 * 【租户维度是查询上下文，不是聚合属性】本体 §3 SystemConfig 只有
 * configId / configKey / configValue / valueType / scope / description 六个属性，
 * **没有 tenantId**。因此 TENANT 级配置的租户归属由本接口的 tenantId 参数承载
 * （与建模 findAllEffective(tenantId) 口径一致），聚合本身不新增字段，
 * 避免「先写代码、后补本体」的反向推导。
 *
 * 【覆盖规则不得下沉】findAllEffective 的 infrastructure 实现必须调用
 * {@code ConfigScopeSpec.resolveAll(candidates)} 应用 A10「TENANT 覆盖 PLATFORM」；
 * SQL / Redis 层只负责取回两层候选，不得自行实现优先级。
 *
 * 【无删除方法】本体 A7 的禁删清单不含配置项，建模 §8 也未定义配置删除事件，
 * 故不臆造 markDeleted / delete 契约。
 *
 * 【C09 / 方案 A · A1 兜底落地层】跨真实租户隔离（A1）的硬兜底落在本仓储的
 * infrastructure 查询实现，而不是 ACL 适配器或网关：所有接收 {@code tenantId} 的方法，
 * 其 SQL / Redis 查询条件必须由统一基类 / 模板强制注入「租户谓词」
 * （TENANT 层按给定 tenantId 过滤，PLATFORM 哨兵域不得带出任何真实租户配置），
 * 业务代码无法省略该谓词、禁止提供绕过 tenantId 的裸查询入口。domain 签名不变、
 * 规约仍只判「平台域 / 真实租户域」（A15），「哪个真实租户」由查询层兜底。
 * 详见建模文档 §「跨真实租户 A1 兜底落地层」条款与台账 C09。
 */
public final class ConfigRepositories {

    private ConfigRepositories() {}

    public interface SystemConfigRepository extends Repository<SystemConfig, ConfigId> {

        /** 按作用域 + 键定位；tenantId 仅作 TENANT 层的租户查询上下文 */
        Optional<SystemConfig> findByScopeAndKey(ConfigScope scope, ConfigKey key, String tenantId);

        /** 返回该租户视角下按 A10 覆盖后的生效配置集合（不可变快照） */
        List<SystemConfig> findAllEffective(String tenantId);
    }
}
