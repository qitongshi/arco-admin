package com.ontology.admin.file.domain.model.shared;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.common.domain.ValueObject;

/**
 * FileSize —— 文件字节数（本体 FileResource.fileSize）。
 *
 * 【只做数值域合法性，不做业务上限】负值非法；具体「最大允许多大」由
 * {@link com.ontology.admin.file.domain.service.FileSizeLimitSpec} 经策略端口取得，
 * domain 不硬编码任何上限常量。
 *
 * 【待确认 Q2】本体未定义 0 字节文件是否允许上传。本轮按「不拒绝任何非负数值」
 * 的保守口径处理（不做静默拒绝，也不自行放开业务规则），留 Step 4 拍板。
 */
public final class FileSize implements ValueObject {

    private final long bytes;

    public FileSize(long bytes) {
        if (bytes < 0) {
            throw new DomainRuleViolation("A12", "fileSize 不能为负: " + bytes);
        }
        this.bytes = bytes;
    }

    public long bytes() {
        return bytes;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof FileSize s && bytes == s.bytes;
    }

    @Override
    public int hashCode() {
        return Long.hashCode(bytes);
    }

    @Override
    public String toString() {
        return Long.toString(bytes);
    }
}
