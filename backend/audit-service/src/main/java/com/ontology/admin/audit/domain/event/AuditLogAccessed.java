package com.ontology.admin.audit.domain.event;

import com.ontology.admin.audit.domain.model.shared.SanitizedRequest;

import java.time.Instant;
import java.util.Objects;

/**
 * AuditLogAccessed ——【裁决 4=A：终止型事实】审计员读取审计日志这一行为本身的事实记录。
 *
 * 本体 A17「审计员读取日志的行为本身也入日志（防监守自盗）」、建模 §7
 * 「消费侧产生，自身也 append」、事件总表第 13 组「AuditLogAccessed | Audit | 异步 |
 * Audit 自身 append | 幂等 是」。
 *
 * 【为什么不实现 DomainEvent —— 递归的结构性消除】
 * 若本事实实现 {@code DomainEvent} 并经 Outbox / RocketMQ 广播、由 Audit 自订阅 append，
 * 就会形成「读日志 → 发事件 → 落一条日志 → 该日志又被读 / 又发事件」的自引用链；
 * 要截断它必须引入 {@code source} / {@code isSelfAccess} 之类判别字段，而
 * {@code OperationLog} 本体属性中并没有这些字段，加字段即违反裁决 1
 * 「不升版、不自行假设业务规则」，且判别靠 infrastructure 记得加判断，比结构性终止脆弱。
 *
 * 因此本版定为**终止型事实**：
 *  - 刻意 **不 implements** {@code com.ontology.admin.common.domain.DomainEvent}；
 *  - 不进聚合的领域事件注册方法、不进 Outbox、不向任何上下文广播；
 *  - 由 {@code AuditQueryService.query()} 产生，application 经
 *    {@code OperationLog.appendFromAccess(fact)} 一步转换为 append-only 聚合后直接
 *    {@code OperationLogRepository.append()} 落库，链路到此终止；
 *  - A17 要的是「读必留痕」，不是「留痕必须可再订阅」——查询成功必然返回本事实，
 *    append 必然落一条日志，A17 完整满足。
 *
 * 【事件总表第 13 组「异步」的解释（需留痕）】本版把「异步」解释为
 * 「查询链路与留痕落库链路分离」，而非「经 MQ 异步广播」；「幂等」落在
 * application / infrastructure 的 logId 唯一约束，与 C 组「消费幂等」口径同款，
 * 不在 domain 引入 eventId。此解释已在交付说明登记为判断项。
 *
 * 【不可变】record，字段全 final；不含任何二进制 / 明文敏感内容，
 * 查询条件摘要为已脱敏的 {@link SanitizedRequest}。
 *
 * 【A23 款 2 / V2.7】`costMs ∈ {-1} ∪ [0,+∞)`，`-1` = 未知 / 未采集哨兵、
 * `0` = 真实瞬时耗时。本事实**刻意不重复校验** `costMs`：它是终止型事实，
 * 唯一落库链路是 {@code OperationLog.appendFromAccess(fact)}，值域校验在
 * `OperationLog` 私有构造单点执行（A8 违规码）。这样 `create` / `restore` /
 * `appendFromAccess` 三条入口口径一致，也不会因为「事实先产生、后落库」出现两处判定。
 */
public record AuditLogAccessed(
        String logId,
        String tenantId,
        String identityId,
        String userId,
        String username,
        String module,
        String operation,
        SanitizedRequest request,
        String resultStatus,
        long costMs,
        String dutyScope,
        String targetTenantId,
        Instant occurredAt) {

    public AuditLogAccessed {
        Objects.requireNonNull(logId, "logId 不能为空");
        Objects.requireNonNull(tenantId, "tenantId 不能为空");
        Objects.requireNonNull(identityId, "identityId 不能为空");
        Objects.requireNonNull(userId, "userId 不能为空");
        Objects.requireNonNull(username, "username 不能为空");
        Objects.requireNonNull(module, "module 不能为空");
        Objects.requireNonNull(operation, "operation 不能为空");
        Objects.requireNonNull(request, "request 不能为空");
        Objects.requireNonNull(resultStatus, "resultStatus 不能为空");
        Objects.requireNonNull(dutyScope, "dutyScope 不能为空");
        Objects.requireNonNull(targetTenantId, "targetTenantId 不能为空");
        Objects.requireNonNull(occurredAt, "occurredAt 不能为空");
    }
}
