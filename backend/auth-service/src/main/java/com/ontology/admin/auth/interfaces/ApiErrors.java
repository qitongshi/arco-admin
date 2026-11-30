package com.ontology.admin.auth.interfaces;

import com.ontology.admin.common.domain.DomainErrorMapping;
import com.ontology.admin.common.domain.DomainRuleViolation;

/**
 * 领域异常 → HTTP 语义映射（auth 上下文门面）。
 *
 * <p>【C10 / 方案 A】映射表已上提 common-domain 的 {@link DomainErrorMapping}，供 8 个上下文
 * 共享单点复用；本类保留为 auth 的接口层门面，{@code of()} 一律委托，不再自带 switch，
 * 杜绝「同一公理在不同服务返回不同状态码」的口径漂移。Step 4 换成
 * {@code @RestControllerAdvice} 时直接复用，业务代码零改动。</p>
 */
public final class ApiErrors {

    private ApiErrors() {}

    public static DomainErrorMapping.HttpError of(DomainRuleViolation e) {
        return DomainErrorMapping.of(e);
    }
}
