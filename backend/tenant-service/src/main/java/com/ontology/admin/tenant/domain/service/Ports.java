package com.ontology.admin.tenant.domain.service;

import com.ontology.admin.tenant.domain.model.shared.PackageId;
import com.ontology.admin.tenant.domain.model.shared.PackageReference;
import com.ontology.admin.tenant.domain.model.shared.TenantCode;

/**
 * Tenant 上下文 ACL 端口（接口在 domain，实现全部在 infrastructure）。
 * 与 auth / permission 侧完全独立，通过字符串协议在 ACL 适配层对接。
 */
public final class Ports {

    private Ports() {}

    /** A13：tenantCode 全局查重（DB 唯一索引兜底） */
    public interface TenantCodeUniquenessPort {
        boolean existsByCode(TenantCode code);
    }

    /** 外部套餐服务 ACL：Package 保持引用，名称与配额按需拉取 */
    public interface CapabilityQuotaPort {
        boolean exists(PackageId packageId);

        PackageReference resolve(PackageId packageId);
    }
}
