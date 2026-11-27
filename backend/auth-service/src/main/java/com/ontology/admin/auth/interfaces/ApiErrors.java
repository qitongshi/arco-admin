package com.ontology.admin.auth.interfaces;

import com.ontology.admin.common.domain.DomainRuleViolation;

/**
 * 领域异常 → HTTP 语义映射（Step 3 续不引 Spring，只定义映射表）。
 * Step 4 换成 @RestControllerAdvice 时直接复用 ApiErrors.of()，业务代码零改动。
 */
public final class ApiErrors {

    private ApiErrors() {}

    /** 需随 ApiException 一同序列化，故显式实现 Serializable 并声明版本号 */
    public record HttpError(int status, String code, String axiom, String message)
            implements java.io.Serializable {
        private static final long serialVersionUID = 1L;
    }

    public static HttpError of(DomainRuleViolation e) {
        String axiom = e.axiom();
        int status = switch (axiom) {
            case "A2", "A14" -> 401;              // 认证失败 / 会话失效
            case "A1", "A15", "A16", "A17" -> 403; // 租户隔离 / 平台域 / 三权分立 / 审计独占
            case "A11", "A13" -> 409;             // 状态机冲突 / 唯一性冲突
            default -> 400;
        };
        return new HttpError(status, "DOMAIN_" + axiom, axiom, e.getMessage());
    }
}
