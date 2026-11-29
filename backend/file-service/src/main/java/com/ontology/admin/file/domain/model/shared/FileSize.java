package com.ontology.admin.file.domain.model.shared;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.common.domain.ValueObject;

/**
 * FileSize —— 文件字节数（本体 FileResource.fileSize）。
 *
 * 【只做数值域合法性，不做业务上限】非正值非法；具体「最大允许多大」由
 * {@link com.ontology.admin.file.domain.service.FileSizeLimitSpec} 经策略端口取得，
 * domain 不硬编码任何上限常量。
 *
 * 【A23 款 1 / V2.7 已裁决】本体值域为 {@code long > 0}：**0 字节空文件为非法值**，
 * 构造期按 A12 拒绝。此前「本体未定义、保守放行 0、留 Step 4 拍板」是 D 组默认口径，
 * 只作历史留痕保留，现行语义一律以本体 V2.7 / A23 为准。
 * 与 C15 的边界：本值对象只保证**下界**，配额上界仍归 FileSizeLimitSpec 的策略端口，
 * 二者正交；刻意不引入任何静态常量 / 字段（零硬编码禁令由冒烟测试反射钉死）。
 */
public final class FileSize implements ValueObject {

    private final long bytes;

    public FileSize(long bytes) {
        if (bytes <= 0) {
            throw new DomainRuleViolation("A12", "fileSize 必须为正（A23 款1：禁止 0 字节空文件）: " + bytes);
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
