package com.ontology.admin.file.domain.service;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.file.domain.model.shared.StorageKey;

import java.util.Objects;

/**
 * StorageKeyTenantPrefixSpec ——【A1 / A15 + 裁决 A 留白 ③】storageKey 租户前缀不变量。
 *
 * 建模 §6 不变量要求「storageKey 含租户前缀」，这是租户隔离在存储层的落地点：
 * 若 objectKey 不带归属租户标识，跨租户猜键读取与 A15 平台域越权都无法在存储侧兜底。
 *
 * 【裁决 A 分治】「必须含租户前缀」是领域不变量（本规约保留判定）；
 * 「前缀长什么样」是部署约定（本体未定义），由
 * {@link Ports.StorageKeyPolicyPort} 在 Step 4 注入。
 * domain 不硬编码任何前缀模板，也不假定 {@code {tenantId}/...} 这类具体格式。
 */
public final class StorageKeyTenantPrefixSpec {

    private final Ports.StorageKeyPolicyPort policy;

    public StorageKeyTenantPrefixSpec(Ports.StorageKeyPolicyPort policy) {
        this.policy = Objects.requireNonNull(policy, "StorageKeyPolicyPort 不能为空");
    }

    public boolean isCompliant(StorageKey key, String tenantId) {
        return key != null
                && tenantId != null && !tenantId.isBlank()
                && policy.isTenantPrefixCompliant(key.objectKey(), tenantId);
    }

    public void assertCompliant(StorageKey key, String tenantId) {
        if (!isCompliant(key, tenantId)) {
            throw new DomainRuleViolation("A1",
                    "storageKey 不符合归属租户的前缀规范（A1 租户隔离，格式策略由 Step 4 注入）: "
                            + key);
        }
    }
}
