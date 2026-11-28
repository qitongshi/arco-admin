package com.ontology.admin.dict.domain.service;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.common.domain.Specification;
import com.ontology.admin.dict.domain.model.DictionaryItem;
import com.ontology.admin.dict.domain.model.DictionaryType;

/**
 * A9 引用检查规约：被业务引用的字典项禁止停用。
 *
 * 【单一 ACL 路径】只依赖 DictItemReferencePort（开放接口 ACL），
 * 不再保留 V1.1 的「事件快照或开放接口」二选一，避免两条路径判定不一致（审计报告 P2-6）。
 */
public final class ItemNotReferencedSpec implements Specification<DictionaryItem> {

    private final Ports.DictItemReferencePort referencePort;

    public ItemNotReferencedSpec(Ports.DictItemReferencePort referencePort) {
        this.referencePort = java.util.Objects.requireNonNull(referencePort,
                "DictItemReferencePort 不能为空（A9 引用检查必须走开放接口 ACL）");
    }

    @Override
    public boolean isSatisfiedBy(DictionaryItem candidate) {
        if (candidate == null) {
            return false;
        }
        return !referencePort.isReferenced(candidate.dictTypeCode(), candidate.value().value());
    }

    /** 关联的 DictionaryType 提供 code；禁止脱离类型直接判定项（组合边界） */
    public void assertDisableAllowed(DictionaryType type, DictionaryItem item) {
        if (!referencePort.isReferenced(type.code(), item.value().value())) {
            return;
        }
        throw new DomainRuleViolation("A9",
                "字典项已被业务引用，禁止停用: " + type.code().value()
                        + "." + item.value().value());
    }
}
