package com.ontology.admin.tenant.domain.service;

import com.ontology.admin.tenant.domain.model.Tenant;

import java.util.List;
import java.util.Objects;

/**
 * A15 平台域过滤规约：租户列表与审计统计必须过滤哨兵域。
 * 平台域不受套餐 / 过期策略约束，且不应出现在面向租户的列表中。
 */
public final class PlatformDomainFilterSpec {

    public boolean isVisibleInTenantList(Tenant tenant) {
        return tenant != null && !tenant.isPlatformDomain();
    }

    public List<Tenant> excludePlatform(List<Tenant> tenants) {
        Objects.requireNonNull(tenants, "tenants 不能为空");
        return tenants.stream().filter(this::isVisibleInTenantList).toList();
    }

    public long countVisible(List<Tenant> tenants) {
        return excludePlatform(tenants).size();
    }
}
