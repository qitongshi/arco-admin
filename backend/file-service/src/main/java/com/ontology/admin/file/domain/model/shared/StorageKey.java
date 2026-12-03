package com.ontology.admin.file.domain.model.shared;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.common.domain.ValueObject;

import java.util.Objects;

/**
 * StorageKey —— 对象存储定位（建模 §6 值对象：bucket + objectKey）。
 *
 * 本体 FileResource.storageKey 只要求「只存元数据」；本类只做存储键自身的
 * 安全合法性校验，不附加任何前缀约定，也不硬编码前缀模板。
 *
 * 【安全底线（技术实现，非业务规则）】禁止路径穿越 {@code ..} 与前导 {@code /}，
 * 避免 objectKey 被构造成越权路径。
 */
public final class StorageKey implements ValueObject {

    private final String bucket;
    private final String objectKey;

    public StorageKey(String bucket, String objectKey) {
        this.bucket = requireSegment(bucket, "bucket");
        this.objectKey = requireSegment(objectKey, "objectKey");
        if (objectKey.startsWith("/")) {
            throw new DomainRuleViolation("A12", "objectKey 不得以前导 / 开头: " + objectKey);
        }
        if (objectKey.contains("..")) {
            throw new DomainRuleViolation("A12",
                    "objectKey 不得包含路径穿越片段 ..: " + objectKey);
        }
    }

    private static String requireSegment(String raw, String name) {
        Objects.requireNonNull(raw, name + " 不能为空");
        if (raw.isBlank()) {
            throw new DomainRuleViolation("A12", name + " 不能为空白");
        }
        for (int i = 0; i < raw.length(); i++) {
            if (Character.isWhitespace(raw.charAt(i))) {
                throw new DomainRuleViolation("A12", name + " 不得包含空白字符: " + raw);
            }
        }
        return raw;
    }

    public String bucket() {
        return bucket;
    }

    public String objectKey() {
        return objectKey;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof StorageKey k
                && bucket.equals(k.bucket) && objectKey.equals(k.objectKey);
    }

    @Override
    public int hashCode() {
        return Objects.hash(bucket, objectKey);
    }

    @Override
    public String toString() {
        return bucket + ":" + objectKey;
    }
}
