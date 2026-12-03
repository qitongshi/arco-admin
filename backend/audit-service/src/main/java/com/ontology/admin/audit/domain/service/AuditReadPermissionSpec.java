package com.ontology.admin.audit.domain.service;

import com.ontology.admin.audit.domain.model.shared.AuditReadContext;
import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.common.domain.Specification;

import java.util.Objects;

/**
 * AuditReadPermissionSpec ——【A17 / 建模 §7 具名规约】审计日志独占读。
 *
 * 单租户语义：审计日志完整明细读权限仅 {@code AUDIT_ADMIN}；审计管理员可读全局审计日志。
 * {@code SYS_ADMIN} / {@code SEC_ADMIN} **零读权限**；审计员读取日志的行为本身也入日志
 * （防监守自盗）。
 *
 * 【术语口径】{@code AUDIT_ADMIN} 是本体 A4-1 三员枚举的**字符串协议**
 * （零跨上下文编译依赖，不 import permission-service 的 {@code AdminDutyType}）；
 * 它属于领域语义，不是部署时可调参数，故可在本规约内以常量表达，
 * 不违反「运维取值外置」。
 *
 * 【C08 / 方案 A 已闭环】{@code requesterDuty} 的解析由
 * <strong>application 单一装配点</strong>从会话态完成并组装为共享 {@code CallContext}；
 * {@code AuditReadContext} 现为 {@code CallContext} 的薄封装。
 * 本规约只接已解析的字符串，不自行假设映射、不读会话、不开放端口。
 * **一致性校验归属（规约单点判定）**：A17 判定**单点在本规约**，
 * application 不重复实现、不省略；{@code CallContext} 只保证结构性自洽与不可变。
 */
public final class AuditReadPermissionSpec implements Specification<AuditReadContext> {

    /** 本体 A4-1：唯一拥有审计日志完整明细读权限的履职身份 */
    public static final String AUDIT_ADMIN = "AUDIT_ADMIN";

    @Override
    public boolean isSatisfiedBy(AuditReadContext ctx) {
        return ctx != null && AUDIT_ADMIN.equals(ctx.requesterDuty());
    }

    /** 查询前置：不满足 A17 即拒绝，且不产生任何访问留痕 */
    public void assertPermitted(AuditReadContext ctx) {
        Objects.requireNonNull(ctx, "AuditReadContext 不能为空");
        if (!isSatisfiedBy(ctx)) {
            throw new DomainRuleViolation("A17",
                    "审计日志完整明细读权限仅 AUDIT_ADMIN（审计管理员可读全局）: " + ctx);
        }
    }
}
