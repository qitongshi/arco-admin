package com.ontology.admin.audit.domain.model.shared;

import com.ontology.admin.common.domain.CallContext;
import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.common.domain.ValueObject;

import java.util.Objects;

/**
 * AuditReadContext —— A17 独占读的**判定上下文**（规约输入载体，不是本体领域概念）。
 *
 * 建模 §7 {@code AuditQueryService.query(...)} 把判定入参编组为一个不可变值对象，
 * 便于规约实现 {@code Specification<T>} 并让「鉴权通过」与「访问留痕」拿到同一份上下文
 * （避免两处传参漂移）。
 *
 * 【C08 / 方案 A · 改为组合统一调用上下文】本类型现在是 {@link CallContext} 的薄封装：
 * 「谁在调用」四字段一律来自 {@code common-domain} 的共享 {@code CallContext}。
 * 两个类型并存不是回到各写一套：统一的是<strong>注入通道与来源</strong>，
 * 本类型仍是 A17 专用的规约输入（{@code Specification<AuditReadContext>}），
 * 且保留比通用载体更严的上下文校验。
 *
 * 【单租户】删除读范围 / 请求方归属维度：审计管理员可读全局审计日志，
 * 不再需要「读哪个范围的日志」这一查询目标。
 *
 * 【C 组来源顺延 —— 现由 C08 收口】{@code requesterDuty} 的取值来源是 A16 的
 * {@code identityIdOf(userId)} 映射与服务端会话态 {@code ActiveDuty}。C08 已定：
 * 由 <strong>application 单一装配点</strong>从会话态解析成 {@code CallContext} 后显式传入，
 * domain 只按本体 A4-1 语义判定
 * （见 {@link com.ontology.admin.audit.domain.service.AuditReadPermissionSpec}），
 * <strong>不读会话、不读 ThreadLocal、不开放新端口</strong>。
 *
 * 【一致性校验归属】本值对象只做结构性校验，application 不重复判定。
 *
 * 【零跨上下文依赖】三员枚举一律用字符串协议，不 import permission-service 的类型。
 */
public final class AuditReadContext implements ValueObject {

    private final CallContext callContext;

    /**
     * 【C08 首选构造】由统一调用上下文组装。
     *
     * @param callContext application 单一装配点解析出的调用者上下文（不可为 {@code null}）
     */
    public AuditReadContext(CallContext callContext) {
        this.callContext = Objects.requireNonNull(callContext, "CallContext 不能为空");
    }

    /**
     * 【便利重载 · 保留身份四参形状】内部组装 {@link CallContext}。
     *
     * 保留它是为了不改动既有调用方与冒烟测试形状，并维持 A17 上下文的**专用校验**：
     * 身份三字段与 {@code requesterDuty} 均要求非空白（通用 {@code CallContext} 允许系统态空串）。
     * 这不是第二套注入通道 —— 它只是把同一份字符串协议编组成共享载体的语法糖。
     */
    public AuditReadContext(String requesterIdentityId, String requesterUserId,
                            String requesterUsername, String requesterDuty) {
        this(CallContext.of(
                requireText(requesterIdentityId, "requesterIdentityId"),
                requireText(requesterUserId, "requesterUserId"),
                requireText(requesterUsername, "requesterUsername"),
                requireText(requesterDuty, "requesterDuty")));
    }

    private static String requireText(String raw, String name) {
        Objects.requireNonNull(raw, name + " 不能为空");
        if (raw.isBlank()) {
            throw new DomainRuleViolation("A17", name + " 不能为空白");
        }
        return raw;
    }

    /** 【C08】暴露统一调用上下文，供 application 装配点与 A8 留痕取同一份解析结果 */
    public CallContext callContext() { return callContext; }

    public String requesterIdentityId() { return callContext.identityId(); }
    public String requesterUserId() { return callContext.userId(); }
    public String requesterUsername() { return callContext.username(); }
    public String requesterDuty() { return callContext.requesterDuty(); }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AuditReadContext c)) return false;
        return callContext.equals(c.callContext);
    }

    @Override
    public int hashCode() {
        return Objects.hash(callContext);
    }

    @Override
    public String toString() {
        return "AuditReadContext[" + callContext.requesterDuty() + "]";
    }
}
