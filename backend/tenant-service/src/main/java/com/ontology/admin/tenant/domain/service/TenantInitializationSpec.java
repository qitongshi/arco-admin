package com.ontology.admin.tenant.domain.service;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.tenant.domain.model.Tenant;

import java.util.Objects;

/**
 * Saga 初始化完成规约（建模文档 §2 不变量）。
 *
 * 本体待补号：建模文档把「全部成功才发 TenantCreated」列为不变量但 A1~A17 无对应公理，
 * 代码中以 SAGA-INIT 标识，建议 V2.1 补一条显式公理后统一替换 axiom 字符串。
 */
public final class TenantInitializationSpec {

    public boolean isComplete(Tenant tenant) {
        return tenant != null
                && tenant.isInitialized()
                && !tenant.isInitFailed()
                && tenant.initProgress().isComplete();
    }

    public void assertComplete(Tenant tenant) {
        Objects.requireNonNull(tenant, "tenant 不能为空");
        if (!isComplete(tenant)) {
            throw new DomainRuleViolation("SAGA-INIT",
                    "租户初始化未完成，不得发布 TenantCreated: "
                            + tenant.initProgress());
        }
    }
}
