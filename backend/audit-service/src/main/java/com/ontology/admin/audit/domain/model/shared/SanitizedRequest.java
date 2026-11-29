package com.ontology.admin.audit.domain.model.shared;

import com.ontology.admin.common.domain.ValueObject;

import java.util.Objects;

/**
 * SanitizedRequest —— 脱敏后的请求上下文值对象（建模 §7，本体 A8）。
 *
 * 建模 §7 类图把 {@code OperationLog *-- SanitizedRequest} 注释为
 * 「脱敏后 URI / 参数 / IP / UA」；本值对象据此承载本体
 * {@code OperationLog.requestUri / httpMethod / requestParams（脱敏）} 与
 * {@code LoginLog.ip / userAgent / location} 六个属性的**脱敏后**取值。
 *
 * 【不可变】字段全 final、无 setter、构造器私有。
 * 【唯一构造入口 {@link #of}】只接受「已按当前策略脱敏的值」：
 * 生产路径是 {@link com.ontology.admin.audit.domain.service.SanitizationSpec#sanitize(RawRequest)}，
 * 重建路径是 infrastructure 从持久化读取。因此「拿到本类型实例」在类型层面即意味着
 * 脱敏已完成，A8 不需要靠调用方自觉。
 * 【零硬编码】哪些字段敏感、如何脱敏由注入的策略端口决定，本类不含任何脱敏清单。
 */
public final class SanitizedRequest implements ValueObject {

    private final String requestUri;
    private final String httpMethod;
    private final String requestParams;
    private final String ip;
    private final String userAgent;
    private final String location;

    private SanitizedRequest(String requestUri, String httpMethod, String requestParams,
                             String ip, String userAgent, String location) {
        this.requestUri = requestUri;
        this.httpMethod = httpMethod;
        this.requestParams = requestParams;
        this.ip = ip;
        this.userAgent = userAgent;
        this.location = location;
    }

    /** 从已脱敏值构造：供 SanitizationSpec 脱敏后构造、infrastructure 从持久化重建 */
    public static SanitizedRequest of(String requestUri, String httpMethod, String requestParams,
                                      String ip, String userAgent, String location) {
        return new SanitizedRequest(
                nullToEmpty(requestUri), nullToEmpty(httpMethod), nullToEmpty(requestParams),
                nullToEmpty(ip), nullToEmpty(userAgent), nullToEmpty(location));
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }

    public String requestUri() { return requestUri; }
    public String httpMethod() { return httpMethod; }
    public String requestParams() { return requestParams; }
    public String ip() { return ip; }
    public String userAgent() { return userAgent; }
    public String location() { return location; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SanitizedRequest r)) return false;
        return requestUri.equals(r.requestUri)
                && httpMethod.equals(r.httpMethod)
                && requestParams.equals(r.requestParams)
                && ip.equals(r.ip)
                && userAgent.equals(r.userAgent)
                && location.equals(r.location);
    }

    @Override
    public int hashCode() {
        return Objects.hash(requestUri, httpMethod, requestParams, ip, userAgent, location);
    }

    @Override
    public String toString() {
        return "SanitizedRequest[" + httpMethod + " " + requestUri + "]";
    }
}
