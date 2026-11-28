package com.ontology.admin.config.domain.model.shared;

import com.ontology.admin.common.domain.DomainRuleViolation;

import java.math.BigDecimal;

/**
 * 配置值类型（建模文档 §8 TypedValue.valueType：STRING / NUMBER / BOOLEAN / JSON）。
 *
 * 【A10】configValue 必须与 valueType 匹配。accepts() 是 domain 层的形状校验；
 * JSON 的完整语法校验属 infrastructure（Step 4 由 JSON 解析器兜底），
 * domain 只保证「值形状与类型标签一致」，避免领域层引入框架依赖。
 */
public enum ValueType {
    STRING {
        @Override public boolean accepts(String raw) { return raw != null; }
        @Override public Object parse(String raw) { return raw; }
    },
    NUMBER {
        @Override public boolean accepts(String raw) {
            if (raw == null || raw.isBlank()) return false;
            try {
                new BigDecimal(raw.trim());
                return true;
            } catch (NumberFormatException e) {
                return false;
            }
        }
        @Override public Object parse(String raw) { return new BigDecimal(raw.trim()); }
    },
    BOOLEAN {
        @Override public boolean accepts(String raw) {
            return raw != null && ("true".equals(raw.trim()) || "false".equals(raw.trim()));
        }
        @Override public Object parse(String raw) { return Boolean.valueOf(raw.trim()); }
    },
    JSON {
        @Override public boolean accepts(String raw) {
            if (raw == null) return false;
            String s = raw.trim();
            if (s.length() < 2) return false;
            char first = s.charAt(0);
            char last = s.charAt(s.length() - 1);
            return (first == '{' && last == '}') || (first == '[' && last == ']');
        }
        @Override public Object parse(String raw) { return raw.trim(); }
    };

    /** 形状校验：不涉及具体业务取值，只判断值能否按该类型解释 */
    public abstract boolean accepts(String raw);

    /** 按类型解析为 JDK 原生值；调用前须先通过 accepts() */
    public abstract Object parse(String raw);

    public void assertAccepts(String raw) {
        if (!accepts(raw)) {
            throw new DomainRuleViolation("A10",
                    "configValue 与 valueType=" + name() + " 不匹配: " + raw);
        }
    }
}
