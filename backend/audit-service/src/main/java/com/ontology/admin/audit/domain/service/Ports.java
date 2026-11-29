package com.ontology.admin.audit.domain.service;

/**
 * Audit 上下文策略端口（接口在 domain，实现全部在 infrastructure / application 注入）。
 *
 * 【D 组开工口径：裁决 1 的第三次复用】
 * `config-service`（configKey 目录）、`file-service`（MIME / 配额 / 前缀）已确立
 * 「运维级取值不进本体、不硬编码、由端口注入策略」的模式，本上下文照搬收口
 * 建模 §7 唯一的运维留白——**脱敏字段清单与脱敏规则**：
 * 本体 A8 只写「敏感字段写入前脱敏」，未定义哪些字段敏感、如何脱敏。
 * 这些是部署时可调参数（不同合规要求脱敏口径不同），不属于跨产品统一的领域语义，
 * 故不进本体、不硬编码，由 {@link SanitizationPolicyPort} 注入，Step 4 配置化。
 *
 * 【刻意不设的端口 —— C08 / 方案 A 已定案】A17 的 {@code requesterDuty} /
 * {@code dutyScope} 来源由 <strong>application 单一装配点</strong>从会话态
 * （{@code ActiveDuty} / A16 {@code identityIdOf(userId)} 映射）解析成共享
 * {@code common-domain.CallContext} 后显式传入；domain **不读会话、不读 ThreadLocal、
 * 不开放新端口** —— 这条禁令在 C08 后是<strong>正式裁决</strong>，不再是待办。
 * {@link com.ontology.admin.audit.domain.model.shared.AuditReadContext} 现为
 * {@code CallContext + targetTenantId} 的组合。
 * 同理，第 1~12 组事件的幂等消费口径仍顺延 C 组（C11）。
 */
public final class Ports {

    private Ports() {}

    /**
     * 脱敏策略 ——【裁决 1 留白】
     *
     * 本体 / 建模均未定义敏感字段清单与脱敏算法。domain 只声明
     * 「给我字段名与原始值，返回可持久化的值」，不含任何具体字段名白名单、掩码规则。
     *
     * 实现侧（Step 4）负责：判定该字段是否敏感、选用掩码 / 哈希 / 截断 / 保留原值，
     * 并保证幂等（同一输入恒返回同一输出，供 {@link SanitizationSpec#assertSanitized} 复核）。
     */
    public interface SanitizationPolicyPort {

        /**
         * 返回该字段脱敏后的可持久化值。端口是**纯字符串函数**：
         * infrastructure 只回答「这个字段该不该脱敏、脱成什么」，不构造 domain 值对象；
         * 值对象由 {@link SanitizationSpec} 统一组装，避免反向依赖。
         *
         * @param fieldName 本体属性名（如 {@code requestParams} / {@code ip} / {@code userAgent}）
         * @param rawValue  原始值，可为 {@code null}（实现须自行归一，不得把 NPE 扩散到 domain）
         */
        String sanitize(String fieldName, String rawValue);
    }
}
