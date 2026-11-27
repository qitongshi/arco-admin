package com.ontology.admin.auth.domain.model.identity;

import com.ontology.admin.common.domain.ValueObject;

import java.util.Objects;

/**
 * Credential 值对象（本体 UserIdentity.passwordHash 的领域封装）。
 * 不可变；只保存哈希，绝不出 VO / DTO / 事件 / 日志（A8）。
 * 具体哈希算法由 infrastructure 的 PasswordHasher 端口实现，domain 不依赖框架。
 */
public final class Credential implements ValueObject {

    private final String passwordHash;

    public Credential(String passwordHash) {
        this.passwordHash = Objects.requireNonNull(passwordHash, "passwordHash 不能为空");
    }

    /** 用于仓储重载的快照；注意调用方不得把该值写入 DTO / 日志 */
    public String passwordHashForPersistence() { return passwordHash; }

    @Override public boolean equals(Object o) {
        return o instanceof Credential c && passwordHash.equals(c.passwordHash);
    }
    @Override public int hashCode() { return passwordHash.hashCode(); }

    /** 刻意不暴露明文 */
    @Override public String toString() { return "[PROTECTED]"; }
}
