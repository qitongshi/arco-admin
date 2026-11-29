package com.ontology.admin.audit.domain.service;

import com.ontology.admin.audit.domain.model.shared.AuditReadContext;
import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.common.domain.Specification;

import java.util.Objects;

/**
 * AuditReadPermissionSpec ——【A17 / 建模 §7 具名规约】审计日志独占读。
 *
 * 本体 A17 原文：审计日志完整明细读权限仅 {@code AUDIT_ADMIN}；平台审计员读全平台、
 * 租户审计员仅读本租户；{@code SYS_ADMIN} / {@code SEC_ADMIN} **零读权限**；
 * 审计员读取日志的行为本身也入日志（防监守自盗）。
 *
 * 判定分三支：
 *  ① 任何非 {@code AUDIT_ADMIN} 履职身份一律拒绝（零读权限）；
 *  ② {@code dutyScope=PLATFORM} 的审计员可读全平台（任意 targetTenantId）；
 *  ③ {@code dutyScope=TENANT} 的审计员仅当 targetTenantId == requesterTenantId 放行；
 *     且 requesterTenantId 不得为 PLATFORM 哨兵（防止「平台域冒充租户审计员」）。
 *
 * 【术语口径】{@code AUDIT_ADMIN} / {@code PLATFORM} / {@code TENANT} 是本体 A4-1
 * 三员枚举与 A4-2 平台哨兵的**字符串协议**（零跨上下文编译依赖，不 import
 * permission-service 的 {@code AdminDutyType} / {@code DutyScope}）；它们属于领域语义，
 * 不是部署时可调参数，故可在本规约内以常量表达，不违反裁决 1「运维取值外置」。
 *
 * 【C 组来源顺延】requesterDuty / dutyScope 的解析（A16 identityIdOf 映射）
 * 由 application 在 Step 4 完成，本规约只接已解析的字符串，不自行假设映射。
 *
 * 【与 A15 的边界】A15 规定「PLATFORM 域成员不得访问任何真实租户的业务数据」，
 * 而 A17 明确授予「平台审计员读全平台」。本版按**本体 A17 字面**落地（② 放行），
 * 不自行消除这一张力，已登记为待确认项 Q（见交付说明 §五）。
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
            return true;                                         // ② 平台审计员读全平台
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
                    "审计日志完整明细读权限仅 AUDIT_ADMIN，且租户审计员仅可读本租户日志: "
                            + ctx);
        }
    }
}
