package com.ontology.admin.permission.domain.model.shared;

/** 三员类型（本体 A4-1，V2.0 新增）。 */
public enum AdminDutyType {
    SYS_ADMIN, SEC_ADMIN, AUDIT_ADMIN;

    /** A17：仅审计管理员可读审计日志完整明细 */
    public boolean canReadAuditLog() {
        return this == AUDIT_ADMIN;
    }

    public boolean isDuty() {
        return true;
    }
}
