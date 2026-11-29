package com.ontology.admin.audit.domain.service;

import com.ontology.admin.audit.domain.model.shared.AuditReadContext;
import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.common.domain.Specification;

import java.util.Objects;

/**
 * AuditReadPermissionSpec ——【A17 / A15 / 建模 §7 具名规约】审计日志独占读。
 *
 * 本体 V2.5 A17 条文：审计日志完整明细读权限仅 {@code AUDIT_ADMIN}；
 * **平台审计员仅可读 {@code PLATFORM} 哨兵域自身产生的审计日志，不得读取任何真实租户日志
 * （A15 优先）**；租户审计员仅读本租户；{@code SYS_ADMIN} / {@code SEC_ADMIN} **零读权限**；
 * 审计员读取日志的行为本身也入日志（防监守自盗）。
 *
 * 判定分三支：
 *  ① 任何非 {@code AUDIT_ADMIN} 履职身份一律拒绝（零读权限）；
 *  ② {@code dutyScope=PLATFORM} 的审计员**仅当 targetTenantId == PLATFORM** 放行
 *     —— 真实租户目标一律拒绝（V2.5 / C01 方案 B）；
 *  ③ {@code dutyScope=TENANT} 的审计员仅当 targetTenantId == requesterTenantId 放行；
 *     且 requesterTenantId 不得为 PLATFORM 哨兵（防止「平台域冒充租户审计员」）。
 *
 * 【术语口径】{@code AUDIT_ADMIN} / {@code PLATFORM} / {@code TENANT} 是本体 A4-1
 * 三员枚举与 A4-2 平台哨兵的**字符串协议**（零跨上下文编译依赖，不 import
 * permission-service 的 {@code AdminDutyType} / {@code DutyScope}）；它们属于领域语义，
 * 不是部署时可调参数，故可在本规约内以常量表达，不违反裁决 1「运维取值外置」。
 *
 * 【C08 / 方案 A 已闭环】{@code requesterDuty} / {@code dutyScope} 的解析由
 * <strong>application 单一装配点</strong>从会话态完成并组装为共享 {@code CallContext}；
 * {@code AuditReadContext} 现为 {@code CallContext + targetTenantId} 的组合。
 * 本规约只接已解析的字符串，不自行假设映射、不读会话、不开放端口。
 * **一致性校验归属（C08 子决策 2 · 规约单点判定）**：{@code dutyScope} 值域与
 * {@code dutyScope ↔ requesterTenantId ↔ targetTenantId} 的业务一致性
 * **单点在本规约 ②③ 分支**（A17 / {@code Axiom: AuditIsolation}），
 * application 不重复实现、不省略；{@code CallContext} 只保证结构性自洽与不可变。
 *
 * 【A15 / A17 张力已闭环】V2.4 曾按 A17 字面放行任意 targetTenantId，并在交付说明 §五 Q1
 * 登记「未自行消除张力，若收紧须升本体」。V2.5 由用户裁决方案 B（A15 优先）后，
 * 本体 A15 补限定词「审计日志属于隔离约束范围、A17 不构成 A15 豁免通道」，
 * A17 收紧读范围；本规约 ② 随之收紧。**条文先行、代码后动**，不在代码里悄悄改。
 * 依据见 10-本体变更单-V2.4至V2.5.md。
 */
public final class AuditReadPermissionSpec implements Specification<AuditReadContext> {

    /** 本体 A4-1：唯一拥有审计日志完整明细读权限的履职身份 */
    public static final String AUDIT_ADMIN = "AUDIT_ADMIN";

    /** 本体 A4-2：平台域哨兵 / 三员作用域 */
    public static final String PLATFORM = "PLATFORM";
    public static final String TENANT = "TENANT";

    @Override
    public boolean isSatisfiedBy(AuditReadContext ctx) {
        if (ctx == null) {
            return false;
        }
        if (!AUDIT_ADMIN.equals(ctx.requesterDuty())) {
            return false;                                        // ① SYS/SEC 零读权限
        }
        if (PLATFORM.equals(ctx.dutyScope())) {
            // ② V2.5 / A15 优先：平台域审计员只能读 PLATFORM 哨兵域自身日志
            return PLATFORM.equals(ctx.targetTenantId());
        }
        if (TENANT.equals(ctx.dutyScope())) {
            return !PLATFORM.equals(ctx.requesterTenantId())     // ③ 平台域不得冒充租户审计员
                    && ctx.requesterTenantId().equals(ctx.targetTenantId());
        }
        return false;                                            // 未知作用域一律拒绝
    }

    /** 查询前置：不满足 A17 即拒绝，且不产生任何访问留痕 */
    public void assertPermitted(AuditReadContext ctx) {
        Objects.requireNonNull(ctx, "AuditReadContext 不能为空");
        if (!isSatisfiedBy(ctx)) {
            throw new DomainRuleViolation("A17",
                    "审计日志完整明细读权限仅 AUDIT_ADMIN；平台审计员仅可读 PLATFORM 域日志（A15 优先），"
                            + "租户审计员仅可读本租户日志: " + ctx);
        }
    }
}
