package com.ontology.admin.permission.domain.model.shared;

import java.util.Set;

/**
 * 审计日志相关权限项（本体 §6 三员职责矩阵：AUDIT_ADMIN 读 / 导出 / 归档）。
 *
 * A17 在权限源头的落地：这些 permKey 只能被 AUDIT_ADMIN 内置角色持有，
 * SYS_ADMIN / SEC_ADMIN / 普通角色一律不得被授予（Role.assignPermission 前置阻断）。
 * audit-service 的 AuditReadPermissionSpec 仍做二次校验（双保险）。
 */
public final class AuditPermKeys {

    public static final PermKey LOG_READ = new PermKey("audit:log:read");
    public static final PermKey LOG_EXPORT = new PermKey("audit:log:export");
    public static final PermKey LOG_ARCHIVE = new PermKey("audit:log:archive");

    private static final Set<PermKey> ALL = Set.of(LOG_READ, LOG_EXPORT, LOG_ARCHIVE);

    private AuditPermKeys() {}

    public static boolean isAuditLogPerm(PermKey key) {
        return ALL.contains(key);
    }

    public static Set<PermKey> all() {
        return ALL;
    }
}
