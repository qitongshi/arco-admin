package com.ontology.admin.audit.domain.service;

import com.ontology.admin.audit.domain.event.AuditLogAccessed;
import com.ontology.admin.audit.domain.model.shared.AuditReadContext;
import com.ontology.admin.audit.domain.model.shared.RawRequest;
import com.ontology.admin.audit.domain.model.shared.SanitizedRequest;
import com.ontology.admin.common.domain.DomainRuleViolation;

import java.time.Instant;
import java.util.Objects;

/**
 * AuditQueryService ——【A17 / 建模 §7】审计日志只读查询服务（domain 侧）。
 *
 * 建模 §7：{@code AuditQueryService.query(requesterDuty, tenantScope, condition)}，
 * 「查询侧单独提供只读服务并实施 A17 独占鉴权」，且「查询走独立的只读服务，
 * 与写入仓储分离」。
 *
 * 【只读边界：本服务只做两件事】
 *  ① A17 独占鉴权（委托 {@link AuditReadPermissionSpec}），失败即拒绝、**不产生留痕**；
 *  ② 鉴权通过后产生 {@link AuditLogAccessed} **终止型事实**（A17「读必留痕」），
 *     其中查询条件按 {@link SanitizationSpec} 脱敏。
 *
 * 它**不查库、不 append、不 registerEvent、不发布**：
 *  - 真正的数据读取由 application / infrastructure 的独立只读投影通道承担（Step 4），
 *    domain 层不持有查询仓储（见 {@code AuditRepositories} 注释）；
 *  - 留痕落库由 application 编排：拿到 fact 后
 *    {@code OperationLog.appendFromAccess(fact)} → {@code OperationLogRepository.append()}；
 *  - 这正是裁决 4=A 要求的「写库要由 application 编排而非只读服务自己 append」，
 *    也是「不产生可订阅事件」的落点。
 *
 * 【为何 domain 仍要有这个服务】A17 是领域规则，鉴权不能外移到 Controller；
 * 「查询必然产生一条留痕事实」也是领域不变量，必须由 domain 保证，
 * 而不是指望 application 记得调一次日志写入。
 */
public final class AuditQueryService {

    private final AuditReadPermissionSpec readSpec;
    private final SanitizationSpec sanitizationSpec;

    public AuditQueryService(AuditReadPermissionSpec readSpec, SanitizationSpec sanitizationSpec) {
        this.readSpec = Objects.requireNonNull(readSpec, "AuditReadPermissionSpec 不能为空");
        this.sanitizationSpec = Objects.requireNonNull(sanitizationSpec, "SanitizationSpec 不能为空");
    }

    /**
     * 执行一次审计日志查询的**鉴权 + 留痕事实产生**。
     *
     * @param accessLogId  本次访问留痕将使用的新 logId（由 application 生成，domain 不造 ID）
     * @param ctx          A17 判定上下文（含已解析的 requesterDuty / dutyScope / 租户范围）
     * @param rawCondition 查询条件的原始载荷（将按策略脱敏后写入留痕，不含明文）
     * @param module       留痕日志的 module（本体属性，由 application 传入，domain 不硬编码）
     * @param operation    留痕日志的 operation（同上）
     * @param resultStatus 本次查询的结果状态（本体属性，由 application 传入）
     * @param costMs       本次查询耗时（本体属性；**A23 款 2 / V2.7**：值域
     *                     `{-1} ∪ [0,+∞)`，`-1` = 未知 / 未采集，`0` = 真实瞬时）
     * @param now          发生时刻
     * @return 终止型事实；application 负责把它落成一条 OperationLog
     * @throws DomainRuleViolation A17 —— 非 AUDIT_ADMIN 或越租户读取
     */
    public AuditLogAccessed query(
            String accessLogId, AuditReadContext ctx, RawRequest rawCondition,
            String module, String operation, String resultStatus, long costMs, Instant now) {

        Objects.requireNonNull(accessLogId, "accessLogId 不能为空");
        Objects.requireNonNull(ctx, "AuditReadContext 不能为空");
        Objects.requireNonNull(rawCondition, "rawCondition 不能为空");
        Objects.requireNonNull(now, "now 不能为空");

        readSpec.assertPermitted(ctx);                       // A17：失败即终止，不产生任何事实

        SanitizedRequest sanitized = sanitizationSpec.sanitize(rawCondition);   // A8
        return new AuditLogAccessed(
                accessLogId,
                ctx.requesterTenantId(),
                ctx.requesterIdentityId(),
                ctx.requesterUserId(),
                ctx.requesterUsername(),
                module, operation, sanitized, resultStatus, costMs,
                ctx.dutyScope(), ctx.targetTenantId(), now);
    }

    /**
     * 仅做 A17 鉴权的轻量入口，供「不需要读取明细、只需判定权限」的场景
     * （如前端是否展示审计菜单）使用；不产生留痕事实，因为并未发生日志读取行为。
     */
    public void assertCanRead(AuditReadContext ctx) {
        readSpec.assertPermitted(ctx);
    }
}
