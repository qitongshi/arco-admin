package com.ontology.admin.audit.domain.model.shared;

import com.ontology.admin.common.domain.ValueObject;

/**
 * RawRequest —— 审计日志**写入前的原始请求载荷**（输入载体，不是本体领域概念）。
 *
 * 承载本体 {@code OperationLog.requestUri / httpMethod / requestParams} 与
 * {@code LoginLog.ip / userAgent / location} 六个属性的原始值；经
 * {@link com.ontology.admin.audit.domain.service.SanitizationSpec#sanitize(RawRequest)}
 * 脱敏后得到 {@link SanitizedRequest}（本体 A8「敏感字段写入前脱敏」）。
 *
 * 【不可变】record，字段全 final，不暴露 setter。
 * 【边界】本类型只在 domain 工厂入参处流转，**绝不持久化、绝不进事件载荷**——
 * 落库与跨上下文传递的只能是脱敏后的 {@link SanitizedRequest} 或其脱敏字段。
 * 它是对本体已有属性的写入输入编组，不是凭空新增的实体或枚举。
 */
public record RawRequest(
        String requestUri,
        String httpMethod,
        String requestParams,
        String ip,
        String userAgent,
        String location) implements ValueObject {
}
