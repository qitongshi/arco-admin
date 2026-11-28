package com.ontology.admin.config.domain.model.shared;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.common.domain.ValueObject;

import java.util.Objects;

/**
 * TypedValue —— 带类型的配置值（建模 §8；本体 SystemConfig.configValue + valueType）。
 *
 * 【不可变值对象】构造时即执行 A10 类型匹配自检，保证任何流入聚合的
 * (valueType, configValue) 组合都合法，业务校验封装在领域对象内部而非应用服务。
 *
 * 【零框架依赖】NUMBER 用 JDK BigDecimal、BOOLEAN 严格 true/false、
 * JSON 只做形状校验并保留规范化字符串；完整 JSON 语法与对象映射在 infrastructure。
 */
public final class TypedValue implements ValueObject {

    private final ValueType valueType;
    private final String rawValue;

    public TypedValue(ValueType valueType, String rawValue) {
        this.valueType = Objects.requireNonNull(valueType, "valueType 不能为空");
        if (rawValue == null) {
            throw new DomainRuleViolation("A10", "configValue 不能为空（A10 类型匹配）");
        }
        valueType.assertAccepts(rawValue);            // A10
        this.rawValue = rawValue;
    }

    public ValueType valueType() {
        return valueType;
    }

    public String rawValue() {
        return rawValue;
    }

    /** 按 valueType 解释值；构造已保证可解析 */
    public Object parse() {
        return valueType.parse(rawValue);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof TypedValue v
                && valueType == v.valueType
                && rawValue.equals(v.rawValue);
    }

    @Override
    public int hashCode() {
        return Objects.hash(valueType, rawValue);
    }

    @Override
    public String toString() {
        return valueType + ":" + rawValue;
    }
}
