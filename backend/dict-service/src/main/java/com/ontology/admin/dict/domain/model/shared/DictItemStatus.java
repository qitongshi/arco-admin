package com.ontology.admin.dict.domain.model.shared;

/**
 * 字典项状态（本体 DictionaryItem.status；V2.1 / A19 明确值域）。
 *
 * A19：ENABLED ↔ DISABLED 双向流转且幂等；流转不得改变 itemValue。
 * A18：系统状态字典（sys_member_status / sys_identity_status）的项恒为 ENABLED，
 *      不参与回流；A9 只约束停用，启用无需引用检查。
 */
public enum DictItemStatus {
    ENABLED, DISABLED;

    public boolean isEnabled() {
        return this == ENABLED;
    }
}
