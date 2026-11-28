package com.ontology.admin.dict.domain.model.shared;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.common.domain.ValueObject;

import java.util.Objects;

/**
 * ItemValue —— 字典项取值（本体 DictionaryItem.itemValue，类型内唯一）。
 *
 * 【A9】受控枚举的权威取值；前端下拉只能从字典上下文读取，禁止硬编码。
 * 值本身不含租户维度；唯一性由 DictionaryType 聚合在 addItem 时保证（组合边界）。
 */
public final class ItemValue implements ValueObject {

    private final String value;

    public ItemValue(String value) {
        Objects.requireNonNull(value, "itemValue 不能为空");
        if (value.isBlank() || value.length() > 64) {
            throw new DomainRuleViolation("A9",
                    "itemValue 不得为空白且长度不得超过 64: " + value);
        }
        this.value = value;
    }

    public String value() {
        return value;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof ItemValue v && value.equals(v.value);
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
