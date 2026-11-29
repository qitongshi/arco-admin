package com.ontology.admin.file.domain.service;

import com.ontology.admin.file.domain.model.shared.MimeType;

/**
 * File 上下文策略端口（接口在 domain，实现全部在 infrastructure / application 注入）。
 *
 * 【D 组开工口径：裁决 A 的复用落地点】
 * `config-service` 已确立「运维级取值不进本体、不硬编码、由端口注入策略」的模式，
 * 本上下文照搬同一模式收口建模 §6 遗留的三处留白：
 *   ① MIME 白名单具体集合 → {@link FileTypePolicyPort}
 *   ② 文件大小上限 / 配额键名 / Tenant 快照 → {@link FileQuotaPort}
 *   ③ storageKey 租户前缀格式 → {@link StorageKeyPolicyPort}
 *
 * 三者都**不是跨上下文 ACL**（不引用其它上下文的类型），而是「部署级策略供给端口」：
 * domain 只定义需要什么信息，不定义具体值、不定义值从哪来。
 * 唯一涉及跨上下文的数据（Tenant 套餐配额快照）被 {@link FileQuotaPort}
 * 完全封装在实现侧，domain 只看一个 long，因此零跨上下文编译依赖。
 */
public final class Ports {

    private Ports() {}

    /**
     * 文件类型准入策略 ——【裁决 A 留白 ①】
     *
     * 本体 / 建模均未定义 MIME 白名单集合。domain 不硬编码任何具体 MIME 值，
     * 由 Step 4（Nacos 配置 / 配置表 / 字典上下文均可）注入。
     */
    public interface FileTypePolicyPort {

        /** 该媒体类型是否允许上传（具体集合由 Step 4 注入，domain 不定义） */
        boolean isAllowed(MimeType mimeType);
    }

    /**
     * 文件大小配额策略 ——【裁决 A 留白 ② + C 组快照时效隔离点】
     *
     * 建模 §6 明确「FileSizeLimitSpec 配额来自 Tenant 快照」。这里刻意让端口
     * **直接返回该租户该业务模块最终允许的最大字节数**，而不是把配额快照、
     * 键名、全局上限分别暴露给 domain：
     *  - 配额键名（{@code capabilityQuota} 里具体取哪个 key）是运维参数；
     *  - 全局上限与租户配额如何组合（取 min / 覆盖 / 白名单豁免）本体未定义，
     *    domain 若自行选一种就是「假设业务规则」；
     *  - **Tenant 快照的时效 / 刷新策略正是 C 组待办**，绝不能在 Step 3 提前裁决。
     *
     * 因此以上全部收敛在 Step 4 的 ACL 适配器内，domain 只做
     * 「{@code fileSize <= maxFileSizeBytes}」这一条 A12 比较判定。
     */
    public interface FileQuotaPort {

        /**
         * 返回指定租户、指定业务模块下单个文件的允许最大字节数。
         * 实现侧负责读取 Tenant 套餐配额快照、解析键名、应用全局上限与组合规则；
         * 返回值必须为非负数（负数视为策略配置错误，由规约按 A12 拒绝）。
         */
        long maxFileSizeBytes(String tenantId, String bizModule);
    }

    /**
     * storageKey 租户前缀规范策略 ——【裁决 A 留白 ③】
     *
     * 建模 §6 不变量要求「storageKey 含租户前缀」；本体未定义前缀的具体格式。
     * domain 保留不变量判定（见 {@link StorageKeyTenantPrefixSpec}），
     * 但格式由 Step 4 注入，避免把部署约定写进领域语义标准。
     */
    public interface StorageKeyPolicyPort {

        /** objectKey 是否符合该租户的前缀规范（具体模板由 Step 4 注入） */
        boolean isTenantPrefixCompliant(String objectKey, String tenantId);
    }
}
