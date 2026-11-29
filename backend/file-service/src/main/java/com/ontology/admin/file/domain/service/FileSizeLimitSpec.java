package com.ontology.admin.file.domain.service;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.file.domain.model.shared.FileSize;

import java.util.Objects;

/**
 * FileSizeLimitSpec ——【A12 + 裁决 A 留白 ②】单文件大小上限。
 *
 * 建模 §6 具名规约，并注明「配额来自 Tenant 快照」。
 *
 * 【为何不实现 {@code Specification<FileSize>}】本判定需要
 * (fileSize, tenantId, bizModule) 三元上下文，而 {@code Specification<T>} 是单参判定；
 * 与 {@code config-service} 的 {@code PlatformDomainConfigSpec} 同款，采用
 * 「持有端口 + 显式断言方法」形态，避免为凑接口而造一个携带租户上下文的伪候选类型。
 *
 * 【C 组隔离点】配额键名、全局上限、Tenant 快照时效与三者的组合规则
 * 全部封装在 {@link Ports.FileQuotaPort} 的 Step 4 ACL 实现内；
 * domain 只保留「{@code fileSize <= 允许上限}」这一条 A12 比较，
 * 不自行假设任何组合规则、不提前裁决 C 组「ACL 快照时效」待办。
 *
 * 【A23 / V2.7 边界】本规约只管 **C15 侧的配额上界**；`fileSize > 0` 的本体下界由
 * {@link FileSize} 值对象在构造期保证，二者正交、不得互相覆盖：
 * 策略端口返回的负值仍是「策略配置错误」fail-closed，与 A23 的值域违规按 A12 拒绝
 * 使用同一异常码但语义不同。本轮**逻辑零改动**，仅刷新口径注释。
 */
public final class FileSizeLimitSpec {

    private final Ports.FileQuotaPort quota;

    public FileSizeLimitSpec(Ports.FileQuotaPort quota) {
        this.quota = Objects.requireNonNull(quota, "FileQuotaPort 不能为空");
    }

    /** 端口返回的负值视为策略配置错误，一律拒绝（fail-closed） */
    public boolean isWithinLimit(FileSize size, String tenantId, String bizModule) {
        if (size == null) {
            return false;
        }
        long max = quota.maxFileSizeBytes(tenantId, bizModule);
        return max >= 0 && size.bytes() <= max;
    }

    public void assertWithinLimit(FileSize size, String tenantId, String bizModule) {
        long max = size == null ? -1L : quota.maxFileSizeBytes(tenantId, bizModule);
        if (size == null || max < 0 || size.bytes() > max) {
            throw new DomainRuleViolation("A12",
                    "文件大小超出允许上限或配额策略非法（配额由 Step 4 注入）: "
                            + (size == null ? "null" : size.bytes()) + " / max=" + max);
        }
    }

    /** 供 application / 前端展示当前生效上限；不参与业务判定 */
    public long limitOf(String tenantId, String bizModule) {
        return quota.maxFileSizeBytes(tenantId, bizModule);
    }
}
