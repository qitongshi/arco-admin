package com.ontology.admin.tenant.domain.repository;

import com.ontology.admin.common.domain.Repository;
import com.ontology.admin.tenant.domain.model.Tenant;
import com.ontology.admin.tenant.domain.model.shared.TenantCode;
import com.ontology.admin.tenant.domain.model.shared.TenantId;

import java.util.List;
import java.util.Optional;

/**
 * Tenant 仓储契约（建模文档 §2：findByCode / findById / save）。
 * A15 补充 findAllExcludingPlatform：租户列表与审计统计必须过滤哨兵域。
 */
public final class TenantRepositories {

    private TenantRepositories() {}

    public interface TenantRepository extends Repository<Tenant, TenantId> {

        Optional<Tenant> findByCode(TenantCode code);

        List<Tenant> findAllExcludingPlatform();

        boolean existsByCode(TenantCode code);
    }
}
