package com.ontology.admin.file.domain.model;

import com.ontology.admin.common.domain.AggregateRoot;
import com.ontology.admin.common.domain.CallContext;
import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.file.domain.event.FileEvents;
import com.ontology.admin.file.domain.model.shared.FileId;
import com.ontology.admin.file.domain.model.shared.FileSize;
import com.ontology.admin.file.domain.model.shared.MimeType;
import com.ontology.admin.file.domain.model.shared.StorageKey;
import com.ontology.admin.file.domain.service.FileSizeLimitSpec;
import com.ontology.admin.file.domain.service.FileTypeWhitelistSpec;
import com.ontology.admin.file.domain.service.PlatformDomainFileSpec;
import com.ontology.admin.file.domain.service.StorageKeyTenantPrefixSpec;

import java.time.Instant;
import java.util.Objects;

/**
 * FileResource 聚合根（本体 §3 / 建模文档 §6 文件资源上下文 File）。
 *
 * 【属性严格同源本体，一个不多】fileId / tenantId / fileName / storageKey / mimeType /
 * fileSize / bizModule / uploadedBy 八个本体属性；额外仅一个 {@code deleted} 布尔标记，
 * 用于承载 A12「逻辑删除」这一**实现状态**（与本体 A7「物理删除沿用 deleted 布尔标记」
 * 同款口径，不是新增领域概念）。
 *
 * 承载公理：
 *  - A12：只存元数据；类型白名单与大小上限在创建前置校验；逻辑删除 + FileDeleted 事件驱动异步物理清理；
 *  - **A23 款 1（V2.7）**：`fileSize > 0`，0 字节空文件为本体非法值，由 `FileSize` 值对象
 *    在构造期按 A12 拒绝；本聚合只持有已通过值域校验的 `FileSize`，不重复判定；
 *  - A1 / A15：请求方域必须与文件归属域一致，平台域不得访问真实租户文件；
 *  - A1：storageKey 必须含归属租户前缀（格式由策略端口注入）；
 *  - A22（V2.6）：已删除状态重复调用 {@code markDeleted} 为幂等写命令——
 *    不改写状态、不递增 {@code version}、不产生领域事件，前置校验仍完整执行；
 *  - 裁决 A：MIME 白名单 / 大小上限与配额键名 / storageKey 前缀格式三处运维取值全部外置。
 *
 * 【刻意不提供的方法】changeName / changeStorageKey / changeTenant / restoreDeleted / 物理 delete：
 * 本体与建模未定义改名、迁移存储键、跨租户转移、恢复已删除文件等业务能力，
 * 不臆造流转；校验与状态流转全部封装在聚合内部，禁止外移到 application。
 */
public final class FileResource extends AggregateRoot<FileId> {

    private final String tenantId;
    private final String fileName;
    private final StorageKey storageKey;
    private final MimeType mimeType;
    private final FileSize fileSize;
    private final String bizModule;
    private final String uploadedBy;

    /** A12 逻辑删除标记；物理清理由 FileDeleted 事件在 Step 4 异步驱动 */
    private boolean deleted;

    private FileResource(FileId id, String tenantId, String fileName, StorageKey storageKey,
                         MimeType mimeType, FileSize fileSize, String bizModule,
                         String uploadedBy, boolean deleted) {
        super(id);
        this.tenantId = requireText(tenantId, "tenantId", "A1");
        this.fileName = requireText(fileName, "fileName", "A12");
        this.storageKey = Objects.requireNonNull(storageKey, "storageKey 不能为空");
        this.mimeType = Objects.requireNonNull(mimeType, "mimeType 不能为空");
        this.fileSize = Objects.requireNonNull(fileSize, "fileSize 不能为空");
        this.bizModule = requireText(bizModule, "bizModule", "A12");
        this.uploadedBy = requireText(uploadedBy, "uploadedBy", "A12");
        this.deleted = deleted;
    }

    // ---------- 工厂：创建即完成全部前置校验 ----------

    /**
     * 登记一次上传。校验顺序刻意固定：
     * ① A15/A1 域隔离 → ② A1 storageKey 租户前缀 → ③ A12 类型白名单 → ④ A12 大小上限 → ⑤ 发事实。
     * 任一失败都不产生聚合、不发事件。
     *
     * 【C08 / 方案 A】{@link CallContext} 是统一调用上下文（本体 {@code FileResource}
     * 无「操作人」属性），由 <strong>application 单一装配点</strong>从会话态解析后显式传入；
     * A15 / A1 判定只取 {@link CallContext#requesterTenantId()}，其余身份字段供
     * application / A8 留痕 / Step 4 ACL 使用，domain 不假设来源、不读会话、不开放端口。
     * 与 config-service 同款口径；跨真实租户 A1 兜底落地层仍由台账 **C09** 承接。
     */
    public static FileResource create(
            FileId id,
            String tenantId,
            String fileName,
            StorageKey storageKey,
            MimeType mimeType,
            FileSize fileSize,
            String bizModule,
            String uploadedBy,
            CallContext callContext,
            PlatformDomainFileSpec domainSpec,
            StorageKeyTenantPrefixSpec prefixSpec,
            FileTypeWhitelistSpec typeSpec,
            FileSizeLimitSpec sizeSpec,
            Instant now) {

        Objects.requireNonNull(id, "fileId 不能为空");
        Objects.requireNonNull(domainSpec, "PlatformDomainFileSpec 不能为空");
        Objects.requireNonNull(prefixSpec, "StorageKeyTenantPrefixSpec 不能为空");
        Objects.requireNonNull(typeSpec, "FileTypeWhitelistSpec 不能为空");
        Objects.requireNonNull(sizeSpec, "FileSizeLimitSpec 不能为空");
        Objects.requireNonNull(now, "occurredAt 不能为空");
        Objects.requireNonNull(callContext, "CallContext 不能为空（C08 唯一注入通道）");

        domainSpec.assertAccessible(callContext.requesterTenantId(), tenantId);          // A15 / A1
        prefixSpec.assertCompliant(storageKey, tenantId);                   // A1
        typeSpec.assertAllowed(mimeType);                                   // A12 类型
        sizeSpec.assertWithinLimit(fileSize, tenantId, bizModule);          // A12 大小

        FileResource file = new FileResource(id, tenantId, fileName, storageKey,
                mimeType, fileSize, bizModule, uploadedBy, false);
        file.registerEvent(new FileEvents.FileUploaded(
                id.value(), tenantId, fileName, mimeType.value(), fileSize.bytes(),
                bizModule, uploadedBy, now));
        return file;
    }

    /**
     * A12 逻辑删除：只置标记 + 发 FileDeleted，不触碰对象存储。
     *
     * 【A22 / V2.6 已裁决】单向终态幂等：已删除时不再赋值、不再注册事件、
     * 不递增 {@code version}。该行为此前按 A7 同款口径登记为 file 交付说明 Q1
     * 待确认项，现由 A22「值未变即幂等」正式覆盖；**代码逻辑零改动，仅刷新口径**，
     * 避免重复事件触发重复物理清理。
     *
     * 域隔离校验即便在幂等分支也照常执行（A22 明文要求前置校验不得跳过），
     * 避免删除接口被用作跨租户探测。
     */
    public void markDeleted(CallContext callContext,
                            PlatformDomainFileSpec domainSpec,
                            Instant now) {
        Objects.requireNonNull(domainSpec, "PlatformDomainFileSpec 不能为空");
        Objects.requireNonNull(now, "occurredAt 不能为空");
        Objects.requireNonNull(callContext, "CallContext 不能为空（C08 唯一注入通道）");
        domainSpec.assertAccessible(callContext.requesterTenantId(), tenantId);           // A15 / A1
        if (deleted) {
            return;
        }
        this.deleted = true;
        registerEvent(new FileEvents.FileDeleted(
                id().value(), tenantId, storageKey.bucket(), storageKey.objectKey(), now));
    }

    /** infrastructure 从持久化重建完整聚合；重建不是业务事实，不发事件 */
    public static FileResource restore(
            FileId id, String tenantId, String fileName, StorageKey storageKey,
            MimeType mimeType, FileSize fileSize, String bizModule, String uploadedBy,
            boolean deleted, long version) {
        FileResource file = new FileResource(id, tenantId, fileName, storageKey,
                mimeType, fileSize, bizModule, uploadedBy, deleted);
        file.restoreVersion(version);
        return file;
    }

    private static String requireText(String raw, String name, String axiom) {
        Objects.requireNonNull(raw, name + " 不能为空");
        if (raw.isBlank()) {
            throw new DomainRuleViolation(axiom, name + " 不能为空白");
        }
        return raw;
    }

    // ---------- 只读访问 ----------

    public String tenantId() { return tenantId; }
    public String fileName() { return fileName; }
    public StorageKey storageKey() { return storageKey; }
    public MimeType mimeType() { return mimeType; }
    public FileSize fileSize() { return fileSize; }
    public String bizModule() { return bizModule; }
    public String uploadedBy() { return uploadedBy; }
    public boolean isDeleted() { return deleted; }
}
