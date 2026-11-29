package com.ontology.admin.audit.domain.model.shared;

import com.ontology.admin.common.domain.CallContext;
import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.common.domain.ValueObject;

import java.util.Objects;

/**
 * AuditReadContext —— A17 独占读的**判定上下文**（规约输入载体，不是本体领域概念）。
 *
 * 建模 §7 {@code AuditQueryService.query(requesterDuty, tenantScope, condition)} 把
 * 判定入参编组为一个不可变值对象，便于规约实现 {@code Specification<T>} 并让
 * 「鉴权通过」与「访问留痕」拿到同一份上下文（避免两处传参漂移）。
 *
 * 【C08 / 方案 A · 改为组合统一调用上下文】本类型现在是
 * <strong>{@link CallContext} + {@code targetTenantId}</strong> 的组合：
 * 「谁在调用」六字段一律来自 {@code common-domain} 的共享 {@code CallContext}，
 * 「读哪个租户的日志」是本上下文专有的查询目标。
 * 两个类型并存不是回到各写一套：统一的是<strong>注入通道与来源</strong>，
 * 本类型仍是 A17 专用的规约输入（{@code Specification<AuditReadContext>}），
 * 且保留比通用载体更严的 A17 上下文校验。
 *
 * 【C 组来源顺延 —— 现由 C08 收口】{@code requesterDuty} / {@code dutyScope} 的
 * **取值来源**是 A16 的 {@code identityIdOf(userId)} 映射与服务端会话态 {@code ActiveDuty}
 * （本体 V2.4 已收紧判定主体到 identityId）。C08 已定：由 <strong>application 单一装配点</strong>
 * 从会话态解析成 {@code CallContext} 后显式传入，domain 只按本体 A4-1 / A4-2 语义判定
 * （见 {@link com.ontology.admin.audit.domain.service.AuditReadPermissionSpec}），
 * <strong>不读会话、不读 ThreadLocal、不开放新端口</strong>。
 *
 * 【一致性校验归属（C08 子决策 2）】{@code dutyScope} 与 {@code requesterTenantId} /
 * {@code targetTenantId} 的业务一致性**单点在** {@code AuditReadPermissionSpec} 的 ②③ 分支
 * （A17 / {@code Axiom: AuditIsolation}），本值对象只做结构性校验，application 不重复判定。
 *
 * 【零跨上下文依赖】三员枚举与平台哨兵一律用字符串协议，不 import
 * permission-service 的 {@code AdminDutyType} / {@code DutyScope}。
 */
public final class AuditReadContext implements ValueObject {

    private final CallContext callContext;
    private final String targetTenantId;

    /**
     * 【C08 首选构造】由统一调用上下文 + A17 查询目标组合。
     *
     * @param callContext    application 单一装配点解析出的调用者上下文（不可为 {@code null}）
     * @param targetTenantId 本次要读取的日志所属租户 / {@code PLATFORM} 哨兵域
     */
    public AuditReadContext(CallContext callContext, String targetTenantId) {
        this.callContext = Objects.requireNonNull(callContext, "CallContext 不能为空");
        this.targetTenantId = requireText(targetTenantId, "targetTenantId");
    }

    /**
     * 【便利重载 · 保留 D 组以来的 7 参形状】内部组装 {@link CallContext}。
     *
     * 保留它是为了不改动既有调用方与冒烟测试形状，并维持 A17 上下文的**专用校验**：
     * 身份三字段与 {@code requesterDuty} 均要求非空白（通用 {@code CallContext} 允许系统态空串）。
     * 这不是第二套注入通道 —— 它只是把同一份字符串协议编组成共享载体的语法糖。
     */
    public AuditReadContext(String requesterIdentityId, String requesterUserId,
                            String requesterUsername, String requesterDuty, String dutyScope,
                            String requesterTenantId, String targetTenantId) {
        this(CallContext.of(
                requireText(requesterIdentityId, "requesterIdentityId"),
                requireText(requesterUserId, "requesterUserId"),
                requireText(requesterUsername, "requesterUsername"),
                requireText(requesterDuty, "requesterDuty"),
                requireText(dutyScope, "dutyScope"),
                requireText(requesterTenantId, "requesterTenantId")),
                requireText(targetTenantId, "targetTenantId"));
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
    public String dutyScope() { return callContext.dutyScope(); }
    public String requesterTenantId() { return callContext.requesterTenantId(); }
    public String targetTenantId() { return targetTenantId; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AuditReadContext c)) return false;
        return callContext.equals(c.callContext)
                && targetTenantId.equals(c.targetTenantId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(callContext, targetTenantId);
    }

    @Override
    public String toString() {
        return "AuditReadContext[" + callContext.requesterDuty()
                + "@" + callContext.dutyScope() + "]";
    }
}
