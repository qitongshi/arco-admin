package com.ontology.admin.audit.domain.repository;

import com.ontology.admin.audit.domain.model.LoginLog;
import com.ontology.admin.audit.domain.model.OperationLog;

/**
 * Audit 上下文仓储契约（建模 §7：{@code OperationLogRepository.append()} /
 * {@code LoginLogRepository.append()}）。
 *
 * 【A8 结构性保证 —— 刻意不继承 {@code Repository<T, ID>} 基类】
 * common-domain 的通用仓储基类带 {@code save(T)}，且语义上允许「保存已存在聚合」，
 * 与 A8「禁止更新与删除」直接冲突。因此本上下文两个仓储**不继承该基类**，
 * 各自只声明一个 {@code append(...)}：
 *  - 无 save / update / delete / remove / findById；
 *  - 幂等由 logId 唯一约束在 infrastructure 兜底（eventId 幂等口径属 C 组，顺延）；
 *  - 契约形状由 {@link com.ontology.admin.audit.domain.service.AppendOnlySpec}
 *    反射钉住，不只是注释禁令。
 *
 * 【查询与写入分离】建模 §7 要求「查询走独立的只读服务，与写入仓储分离」，
 * 且 A17 独占鉴权在查询侧。本契约**不含任何查询方法**；只读投影由 application /
 * infrastructure 的独立查询通道提供（Step 4），鉴权由
 * {@code AuditQueryService} + {@code AuditReadPermissionSpec} 在 domain 承担。
 * 审计日志一经 append 即终态，domain 不提供「按 ID 取回再编辑」的任何入口。
 */
public final class AuditRepositories {

    private AuditRepositories() {}

    /** 操作日志 append-only 仓储；实现必须是纯 INSERT */
    public interface OperationLogRepository {
        void append(OperationLog log);
    }

    /** 登录日志 append-only 仓储；实现必须是纯 INSERT */
    public interface LoginLogRepository {
        void append(LoginLog log);
    }
}
