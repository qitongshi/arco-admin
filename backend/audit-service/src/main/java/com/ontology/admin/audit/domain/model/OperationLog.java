package com.ontology.admin.audit.domain.model;

import com.ontology.admin.audit.domain.event.AuditLogAccessed;
import com.ontology.admin.audit.domain.model.shared.LogId;
import com.ontology.admin.audit.domain.model.shared.RawRequest;
import com.ontology.admin.audit.domain.model.shared.SanitizedRequest;
import com.ontology.admin.audit.domain.service.SanitizationSpec;
import com.ontology.admin.common.domain.AggregateRoot;
import com.ontology.admin.common.domain.DomainRuleViolation;

import java.time.Instant;
import java.util.Objects;

/**
 * OperationLog 聚合根（本体 §3 / 建模 §7，append-only）。
 *
 * 【属性严格同源本体 §3，一个不多】logId（基类）、tenantId（**可空**，平台级操作）、
 * identityId、userId / username、module / operation、request（收敛本体
 * requestUri / httpMethod / requestParams（脱敏）为 {@link SanitizedRequest}）、
 * resultStatus、errorMsg（截断 2000）、costMs、occurredAt。
 *
 * 承载公理：
 *  - A8：append-only（字段全 final、无变更方法、不 registerEvent）；敏感字段写入前脱敏；
 *  - **A23 款 2（V2.7）**：`costMs ∈ {-1} ∪ [0,+∞)`，`-1` 唯一表示「未知 / 未采集」且
 *    不得参与耗时聚合 / P99 / 排序 / 告警阈值计算（Step 4 报表侧须先过滤）；`0` 为真实瞬时，
 *    `< -1` 按 A8 拒绝。校验唯一落点是本类私有构造，`create` / `restore` / `appendFromAccess`
 *    三条入口共用，`AuditLogAccessed` 终止型事实不重复校验；
 *  - A17：审计员读日志本身也入日志 —— 由 {@link #appendFromAccess(AuditLogAccessed)} 承接；
 *  - A15 / A1：tenantId 可空表示平台级，真实租户操作带归属租户，由查询侧做隔离。
 *
 * 【A8 脱敏是结构性保证，不靠调用方自觉】两个写入工厂只接受 {@link RawRequest}
 * 原始载荷 + {@link SanitizationSpec}，内部转换为 {@link SanitizedRequest}；
 * 聚合持有的永远是脱敏值，外部无法绕过。
 *
 * 【裁决 4=A：不产生可订阅事件】本聚合**全程不调用 registerEvent**：
 * 事件总表第 1~12 组中 Audit 是订阅方而非发布方，唯一「Audit 发布」的
 * AuditLogAccessed 也已定为终止型事实（不实现 DomainEvent、直接落库）。
 * 因此「读日志 → 落日志 → 再发事件」的自引用链在源头即不存在。
 *
 * 【刻意不提供】changeXxx / 删除 / 恢复 / 按 ID 编辑 / registerEvent 的任何实例方法。
 */
public final class OperationLog extends AggregateRoot<LogId> {

    /** 本体 §3 明确「errorMsg（截断 2000）」 */
    private static final int ERROR_MSG_MAX = 2000;

    private final String tenantId;          // 可空：平台级操作日志
    private final String identityId;
    private final String userId;
    private final String username;
    private final String module;
    private final String operation;
    private final SanitizedRequest request;
    private final String resultStatus;
    private final String errorMsg;
    private final long costMs;
    private final Instant occurredAt;

    private OperationLog(LogId id, String tenantId, String identityId, String userId,
                         String username, String module, String operation,
                         SanitizedRequest request, String resultStatus, String errorMsg,
                         long costMs, Instant occurredAt) {
        super(id);
        this.tenantId = tenantId;           // 本体明确可空，不 requireText
        this.identityId = requireText(identityId, "identityId", "A8");
        this.userId = requireText(userId, "userId", "A8");
        this.username = requireText(username, "username", "A8");
        this.module = requireText(module, "module", "A8");
        this.operation = requireText(operation, "operation", "A8");
        this.request = Objects.requireNonNull(request, "request 不能为空");
        this.resultStatus = requireText(resultStatus, "resultStatus", "A8");
        this.errorMsg = truncate(errorMsg);
        this.costMs = requireValidCostMs(costMs);
        this.occurredAt = Objects.requireNonNull(occurredAt, "occurredAt 不能为空");
    }

    // ---------- 写入工厂：创建即完成全部前置校验，创建即终态 ----------

    /**
     * 登记一条操作日志。{@code raw} 中的敏感字段按注入策略脱敏后才进入聚合。
     * 不产生任何领域事件（append-only 终止型记录）。
     */
    public static OperationLog create(
            LogId id, String tenantId, String identityId, String userId, String username,
            String module, String operation, RawRequest raw,
            String resultStatus, String errorMsg, long costMs,
            SanitizationSpec spec, Instant occurredAt) {
        Objects.requireNonNull(id, "logId 不能为空");
        Objects.requireNonNull(spec, "SanitizationSpec 不能为空");
        return new OperationLog(id, tenantId, identityId, userId, username,
                module, operation, spec.sanitize(raw), resultStatus, errorMsg, costMs, occurredAt);
    }

    /**
     * 【裁决 4=A / A17 防监守自盗】把「审计员读日志」的终止型事实落成一条日志。
     *
     * fact 已携带脱敏后的 {@link SanitizedRequest}，此处**不再脱敏、不 registerEvent**：
     * 查询成功 → 产生 fact → 本工厂转聚合 → application 直接 append 落库，链路到此终止。
     * 这是「读必留痕」的落点，也是递归无从发生的结构性原因。
     */
    public static OperationLog appendFromAccess(AuditLogAccessed fact) {
        Objects.requireNonNull(fact, "AuditLogAccessed 不能为空");
        return new OperationLog(
                new LogId(fact.logId()), fact.tenantId(), fact.identityId(),
                fact.userId(), fact.username(), fact.module(), fact.operation(),
                fact.request(), fact.resultStatus(), "", fact.costMs(), fact.occurredAt());
    }

    /**
     * infrastructure 从持久化重建只读投影用的完整聚合；重建不是业务事实，不发事件。
     * 静态方法，不属于变更方法（见 {@code AppendOnlySpec.assertImmutableAggregate}）。
     */
    public static OperationLog restore(
            LogId id, String tenantId, String identityId, String userId, String username,
            String module, String operation, SanitizedRequest request, String resultStatus,
            String errorMsg, long costMs, Instant occurredAt, long version) {
        OperationLog log = new OperationLog(id, tenantId, identityId, userId, username,
                module, operation, request, resultStatus, errorMsg, costMs, occurredAt);
        log.restoreVersion(version);
        return log;
    }

    private static String requireText(String raw, String name, String axiom) {
        Objects.requireNonNull(raw, name + " 不能为空");
        if (raw.isBlank()) {
            throw new DomainRuleViolation(axiom, name + " 不能为空白");
        }
        return raw;
    }

    private static String truncate(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.length() <= ERROR_MSG_MAX ? raw : raw.substring(0, ERROR_MSG_MAX);
    }

    /**
     * 【A23 款 2 / V2.7】`costMs` 值域校验：合法值 = `{-1} ∪ [0,+∞)`。
     * `-1` 是未知 / 未采集哨兵（沿用本体既有 `PLATFORM` 哨兵风格），`0` 是真实瞬时耗时，
     * 二者语义可区分；`< -1` 为非法值。异常码仍报 A8，不新增异常码
     * （C10「DomainRuleViolation → HTTP 统一映射表」尚未裁决，不得引入需映射的新编号）。
     */
    private static long requireValidCostMs(long v) {
        if (v < -1L) {
            throw new DomainRuleViolation("A8",
                    "costMs 非法（A23 款2：允许 -1 未知哨兵或 >= 0）: " + v);
        }
        return v;
    }

    // ---------- 只读访问 ----------

    public String tenantId() { return tenantId; }
    public String identityId() { return identityId; }
    public String userId() { return userId; }
    public String username() { return username; }
    public String module() { return module; }
    public String operation() { return operation; }
    public SanitizedRequest request() { return request; }
    public String resultStatus() { return resultStatus; }
    public String errorMsg() { return errorMsg; }
    public long costMs() { return costMs; }
    public Instant occurredAt() { return occurredAt; }
}
