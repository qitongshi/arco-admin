package com.ontology.admin.config.domain.service;

import com.ontology.admin.config.domain.model.shared.ConfigKey;

/**
 * Config 上下文端口（接口在 domain，实现全部在 infrastructure / application 注入）。
 * 与其他上下文的 Ports 完全独立，跨上下文一律走字符串协议。
 *
 * 【与 dict-service Ports 的区别】dict 的 DictItemReferencePort 是跨上下文 ACL（OHS）；
 * 本端口**不是** ACL，而是「部署级策略供给端口」——见下方裁决 A 说明。
 */
public final class Ports {

    private Ports() {}

    /**
     * 配置项目录策略端口 ——【D 组开工口径：裁决 A 的落地点】
     *
     * 本体 / 建模均**未定义**：configKey 的取值集合、命名规范、是否允许运行时新增配置项。
     * 裁决 A 认定三者属于「部署时可调参数」，塞进本体会让语义标准退化成配置清单，
     * 因此 domain 不硬编码任何具体值，改由本端口注入策略，具体值留 Step 4 配置化
     * （Nacos 配置 / 达梦配置表 / 启动参数均可，domain 不关心来源）。
     *
     * 【为什么 domain 仍需规约而不是直接放行】若完全不校验，
     * Step 4 就会退化为「谁都能写任意 key」，A10 覆盖语义与 A16 矩阵禁令都会被绕过；
     * 保留一层策略判定，既守住「不自行假设业务规则」，又不制造版本号通胀。
     * 见 {@link ConfigKeyCatalogSpec}。
     */
    public interface ConfigKeyCatalogPort {

        /** 该 configKey 是否在允许的目录内（具体集合由 Step 4 注入，domain 不定义） */
        boolean isKnown(ConfigKey key);

        /** 是否允许运行期新增配置项（系统初始化装载可注入允许全量的实现） */
        boolean allowsRuntimeCreation();
    }
}
