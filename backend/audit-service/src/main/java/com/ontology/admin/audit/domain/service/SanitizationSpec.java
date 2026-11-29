package com.ontology.admin.audit.domain.service;

import com.ontology.admin.audit.domain.model.shared.RawRequest;
import com.ontology.admin.audit.domain.model.shared.SanitizedRequest;
import com.ontology.admin.common.domain.DomainRuleViolation;

import java.util.Objects;

/**
 * SanitizationSpec ——【A8 / 建模 §7 具名规约】写入前脱敏。
 *
 * 本体 A8：「OperationLog / LoginLog 为 append-only，禁止更新与删除；敏感字段写入前脱敏」。
 * 本规约负责前半句里的**脱敏**：
 *  - {@link #sanitize(RawRequest)} 把本体六个请求属性逐个交给注入的策略，
 *    组装成不可变 {@link SanitizedRequest}；domain 不硬编码「哪些字段敏感、怎么脱敏」；
 *  - {@link #apply(String, String)} 单字段通道，供「访问留痕条件摘要」等散字段脱敏；
 *  - {@link #assertSanitized(String, String, String)} 复核写入值确已按当前策略脱敏，
 *    防止策略收紧后残留旧明文。
 *
 * 【为何不 implements {@code Specification<T>}】本规约是「转换器 + 复核器」而非
 * 单一入参的布尔判定；与 config-service 的 {@code PlatformDomainConfigSpec}、
 * file-service 的 {@code PlatformDomainFileSpec} 同款，作为普通 final 领域规约类存在。
 * 三个具名规约中只有 {@link AuditReadPermissionSpec} 适合 {@code Specification<T>}。
 *
 * 【禁令】禁止在本类或 {@link SanitizedRequest} 中硬编码字段名白名单 / 掩码规则；
 * 违者等于把部署参数写进领域语义标准（见交付说明「前置裁决」）。
 */
public final class SanitizationSpec {

    private final Ports.SanitizationPolicyPort policy;

    public SanitizationSpec(Ports.SanitizationPolicyPort policy) {
        this.policy = Objects.requireNonNull(policy, "SanitizationPolicyPort 不能为空");
    }

    /** 单字段脱敏：委托策略，domain 不判断该字段是否敏感 */
    public String apply(String fieldName, String rawValue) {
        Objects.requireNonNull(fieldName, "fieldName 不能为空");
        return policy.sanitize(fieldName, rawValue);
    }

    /**
     * 整体脱敏：把这六个「本体已有属性」逐个交给策略，由 domain 组装不可变值对象。
     * 此处列出的是 {@link SanitizedRequest} 的结构字段，不是「敏感字段清单」——
     * 谁该脱敏、脱成什么完全由策略对每个 fieldName 的回答决定。
     */
    public SanitizedRequest sanitize(RawRequest raw) {
        Objects.requireNonNull(raw, "RawRequest 不能为空");
        return SanitizedRequest.of(
                apply("requestUri", raw.requestUri()),
                apply("httpMethod", raw.httpMethod()),
                apply("requestParams", raw.requestParams()),
                apply("ip", raw.ip()),
                apply("userAgent", raw.userAgent()),
                apply("location", raw.location()));
    }

    /** 候选值是否等于当前策略对该字段的脱敏结果 */
    public boolean isSanitized(String fieldName, String rawValue, String candidate) {
        return Objects.equals(apply(fieldName, rawValue), candidate);
    }

    /** A8 复核：写入值不是当前策略的脱敏结果即拒绝（例如策略收紧后残留明文） */
    public void assertSanitized(String fieldName, String rawValue, String candidate) {
        if (!isSanitized(fieldName, rawValue, candidate)) {
            throw new DomainRuleViolation("A8",
                    "字段未按当前脱敏策略处理，禁止写入审计日志: " + fieldName);
        }
    }
}
