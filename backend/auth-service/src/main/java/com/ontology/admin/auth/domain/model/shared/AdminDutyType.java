package com.ontology.admin.auth.domain.model.shared;

/** 三员类型（本体 AdminDutyType 枚举，A4-1） */
public enum AdminDutyType {
    SYS_ADMIN,      // 系统管理员：租户/组织/账号/配置/文件
    SEC_ADMIN,      // 安全管理员：角色/权限/数据权限/安全策略/兼任审批
    AUDIT_ADMIN;    // 审计管理员：审计日志读/导出/归档

    /** A17：仅审计管理员可读审计日志完整明细 */
    public boolean canReadAuditLog() { return this == AUDIT_ADMIN; }
}
