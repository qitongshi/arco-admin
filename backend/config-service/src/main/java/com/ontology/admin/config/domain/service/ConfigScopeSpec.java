package com.ontology.admin.config.domain.service;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.common.domain.Specification;
import com.ontology.admin.config.domain.model.SystemConfig;
import com.ontology.admin.config.domain.model.shared.ConfigKey;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * ConfigScopeSpec ——【A10 配置覆盖公理】TENANT 覆盖 PLATFORM。
 *
 * 【规约的判定对象是候选集合而非单个实体】A10 描述的是两层配置之间的
 * 优先级关系，因此本类实现 {@code Specification<List<SystemConfig>>}：
 * isSatisfiedBy 判定候选集合是否「可解析」（无 null、无同层同键重复），
 * 覆盖结果由 resolve / resolveAll 给出。
 *
 * 【规则不得外移】infrastructure 实现
 * {@code SystemConfigRepository.findAllEffective(tenantId)} 时，
 * 必须先取 PLATFORM 全量 + 该租户 TENANT 全量作为候选，再调用本规约的
 * resolveAll 应用覆盖；**禁止在 SQL / 缓存层另行实现一套覆盖逻辑**。
 *
 * 【与 A15 的分工】本规约只做「生效值解析」，不做请求方域鉴权；
 * 租户域读到 PLATFORM 层默认值是 A10 的应有语义，不受 A15 限制。
 * 见 {@link PlatformDomainConfigSpec}。
 */
public final class ConfigScopeSpec implements Specification<List<SystemConfig>> {

    /** 满足 = 候选集合可解析（同一 scope + configKey 至多一条） */
    @Override
    public boolean isSatisfiedBy(List<SystemConfig> candidates) {
        if (candidates == null) {
            return false;
        }
        Set<String> seen = new HashSet<>();
        for (SystemConfig c : candidates) {
            if (c == null || c.scope() == null || c.configKey() == null) {
                return false;
            }
            String layerKey = c.scope().name() + ":" + c.configKey().value();
            if (!seen.add(layerKey)) {
                return false;
            }
        }
        return true;
    }

    /** 数据损坏（同层同键重复）按 A10 拒绝，避免覆盖结果随查询顺序漂移 */
    public void assertResolvable(List<SystemConfig> candidates) {
        if (!isSatisfiedBy(candidates)) {
            throw new DomainRuleViolation("A10",
                    "配置候选集合不可解析：存在 null 或同一 scope 下重复 configKey");
        }
    }

    /** 解析单个 key 的生效值：TENANT 优先，其次 PLATFORM，都没有则空 */
    public Optional<SystemConfig> resolve(ConfigKey key, List<SystemConfig> candidates) {
        Objects.requireNonNull(key, "configKey 不能为空");
        assertResolvable(candidates);
        SystemConfig platformLayer = null;
        SystemConfig tenantLayer = null;
        for (SystemConfig c : candidates) {
            if (!key.equals(c.configKey())) {
                continue;
            }
            if (c.scope().isTenant()) {
                tenantLayer = c;
            } else if (c.scope().isPlatform()) {
                platformLayer = c;
            }
        }
        return Optional.ofNullable(tenantLayer != null ? tenantLayer : platformLayer);
    }

    /** 全量解析：先铺 PLATFORM 默认层，再用 TENANT 层按键覆盖，返回不可变快照 */
    public Map<ConfigKey, SystemConfig> resolveAll(List<SystemConfig> candidates) {
        assertResolvable(candidates);
        Map<ConfigKey, SystemConfig> effective = new LinkedHashMap<>();
        for (SystemConfig c : candidates) {
            if (c.scope().isPlatform()) {
                effective.put(c.configKey(), c);
            }
        }
        for (SystemConfig c : candidates) {
            if (c.scope().isTenant()) {
                effective.put(c.configKey(), c);       // A10 覆盖
            }
        }
        return Map.copyOf(effective);
    }
}
