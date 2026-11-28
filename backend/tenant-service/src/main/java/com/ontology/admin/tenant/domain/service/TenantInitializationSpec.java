package com.ontology.admin.tenant.domain.service;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.tenant.domain.model.Tenant;

import java.util.Objects;

/**
 * Saga 初始化完成规约（建模文档 V2.2 §2 不变量 / 本体 **A21**）。
 *
 * V2.0 时建模文档把「全部成功才发 TenantCreated」列为不变量，但 A1~A17 无对应公理，
 * 代码以伪编号 SAGA-INIT 标识；本体 V2.2 新增 A21（租户生命周期与 Saga 完整性公理）后，
 * 全部 axiom 字符串统一替换为 A21。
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
            throw new DomainRuleViolation("A21",
                    "租户初始化未完成，不得发布 TenantCreated: "
                            + tenant.initProgress());
        }
    }
}
