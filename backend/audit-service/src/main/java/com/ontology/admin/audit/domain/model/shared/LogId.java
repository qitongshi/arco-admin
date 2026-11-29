package com.ontology.admin.audit.domain.model.shared;

import com.ontology.admin.common.domain.EntityId;

/**
 * 审计日志标识（本体 OperationLog.logId / LoginLog.logId）。
 *
 * 两个聚合共享同一 ID 类型（本体同名同义），但各自独立聚合、独立 append 仓储、
 * 独立库表（建模 §4：audit-service 必须独立）。不含租户维度——租户隔离由
 * 聚合的 tenantId 属性与 A17 判定上下文承担。
 */
public final class LogId extends EntityId {

    public LogId(String value) {
        super(value);
    }
}
