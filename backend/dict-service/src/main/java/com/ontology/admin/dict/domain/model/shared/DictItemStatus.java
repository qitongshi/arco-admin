package com.ontology.admin.dict.domain.model.shared;

/** 字典项状态（本体 DictionaryItem.status；A9 被引用项禁止停用）。 */
public enum DictItemStatus {
    ENABLED, DISABLED;

    public boolean isEnabled() {
        return this == ENABLED;
    }
}
