package com.ontology.admin.tenant.domain.service;

import com.ontology.admin.common.domain.Specification;
import com.ontology.admin.tenant.domain.model.shared.TenantCode;

import java.util.Objects;

/** A13：tenantCode 全局唯一（端口查重 + DB 唯一索引兜底）。 */
public final class TenantCodeUniqueSpec implements Specification<TenantCode> {

    private final Ports.TenantCodeUniquenessPort uniquenessPort;

    public TenantCodeUniqueSpec(Ports.TenantCodeUniquenessPort uniquenessPort) {
        this.uniquenessPort = Objects.requireNonNull(uniquenessPort);
    }

    @Override
    public boolean isSatisfiedBy(TenantCode code) {
        return code != null && !uniquenessPort.existsByCode(code);
    }
}
