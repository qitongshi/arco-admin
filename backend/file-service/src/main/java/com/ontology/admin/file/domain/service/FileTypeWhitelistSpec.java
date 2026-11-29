package com.ontology.admin.file.domain.service;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.common.domain.Specification;
import com.ontology.admin.file.domain.model.shared.MimeType;

import java.util.Objects;

/**
 * FileTypeWhitelistSpec ——【A12 + 裁决 A 留白 ①】文件类型白名单准入。
 *
 * 建模 §6 具名规约。本体未定义 MIME 白名单集合，故本规约**不含任何具体类型常量**，
 * 判定完全委托 {@link Ports.FileTypePolicyPort}；具体集合由 Step 4 注入。
 *
 * 【禁令】禁止在本类或 {@link MimeType} 中硬编码白名单；违者等于绕过本体、
 * 把部署参数写进领域语义标准（见本上下文交付说明「前置裁决」章节）。
 */
public final class FileTypeWhitelistSpec implements Specification<MimeType> {

    private final Ports.FileTypePolicyPort policy;

    public FileTypeWhitelistSpec(Ports.FileTypePolicyPort policy) {
        this.policy = Objects.requireNonNull(policy, "FileTypePolicyPort 不能为空");
    }

    @Override
    public boolean isSatisfiedBy(MimeType candidate) {
        return candidate != null && policy.isAllowed(candidate);
    }

    /** 上传前置：类型不在注入的白名单内即按 A12 拒绝 */
    public void assertAllowed(MimeType candidate) {
        if (!isSatisfiedBy(candidate)) {
            throw new DomainRuleViolation("A12",
                    "文件类型不在允许白名单内（策略由 Step 4 注入）: " + candidate);
        }
    }
}
