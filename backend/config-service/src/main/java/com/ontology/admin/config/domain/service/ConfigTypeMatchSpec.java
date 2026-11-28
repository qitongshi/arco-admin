package com.ontology.admin.config.domain.service;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.common.domain.Specification;
import com.ontology.admin.config.domain.model.shared.TypedValue;
import com.ontology.admin.config.domain.model.shared.ValueType;

/**
 * ConfigTypeMatchSpec ——【A10】configValue 必须与 valueType 匹配。
 *
 * 纯函数规约：判定逻辑固化在 {@link ValueType#accepts(String)}，
 * {@link TypedValue} 构造时即调用它自检，本规约供 application / 重建路径显式复核。
 * domain 层不引入任何 JSON / 表达式框架。
 */
public final class ConfigTypeMatchSpec implements Specification<TypedValue> {

    @Override
    public boolean isSatisfiedBy(TypedValue candidate) {
        return candidate != null
                && matches(candidate.valueType(), candidate.rawValue());
    }

    /** 供 TypedValue 之外的路径（如脏数据重建）复用 */
    public static boolean matches(ValueType type, String raw) {
        return type != null && type.accepts(raw);
    }

    public void assertMatched(TypedValue candidate) {
        if (!isSatisfiedBy(candidate)) {
            throw new DomainRuleViolation("A10",
                    "configValue 与 valueType 不匹配（A10）: " + candidate);
        }
    }
}
