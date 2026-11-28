package com.ontology.admin.tenant.domain.model.shared;

/**
 * 租户初始化 Saga 步骤（建模文档 §2 不变量）：
 * Tenant → 根组织 → 3 个租户级三员角色 → 3 个履职身份。
 *
 * TENANT 步骤由 Tenant 聚合创建时自动完成；其余 3 步由 application 层 Saga 编排后 ACK。
 */
public enum TenantInitStep {
    TENANT,
    ROOT_ORG,
    DUTY_ROLES,
    DUTY_ASSIGNMENTS
}
