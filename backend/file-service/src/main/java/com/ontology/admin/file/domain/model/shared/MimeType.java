package com.ontology.admin.file.domain.model.shared;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.common.domain.ValueObject;

import java.util.Objects;

/**
 * MimeType —— 文件媒体类型（本体 FileResource.mimeType）。
 *
 * 【裁决 A：只做值对象合法性，不做业务准入】
 * 本体 / 建模只写了 mimeType 属性，未定义 MIME 白名单具体集合。
 * 本类仅保证值不可变、非空、不含空白；**「哪些类型允许上传」由
 * {@link com.ontology.admin.file.domain.service.Ports.FileTypePolicyPort} 注入策略**，
 * 具体集合留 Step 4 配置化。禁止在此处硬编码任何具体 MIME 值。
 *
 * 完整 RFC 语法校验同样不在此处臆造（是否接受通配符、参数等由策略决定）。
 */
public final class MimeType implements ValueObject {

    private final String value;

    public MimeType(String value) {
        Objects.requireNonNull(value, "mimeType 不能为空");
        if (value.isBlank()) {
            throw new DomainRuleViolation("A12", "mimeType 不能为空白");
        }
        for (int i = 0; i < value.length(); i++) {
            if (Character.isWhitespace(value.charAt(i))) {
                throw new DomainRuleViolation("A12",
                        "mimeType 不得包含空白字符: " + value);
            }
        }
        this.value = value;
    }

    public String value() {
        return value;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof MimeType m && value.equals(m.value);
    }

    @Override
    public int hashCode() {
        return value.hashCode();
    }

    @Override
    public String toString() {
        return value;
    }
}
