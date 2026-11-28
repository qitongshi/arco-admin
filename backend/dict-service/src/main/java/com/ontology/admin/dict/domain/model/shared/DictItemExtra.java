package com.ontology.admin.dict.domain.model.shared;

import com.ontology.admin.common.domain.ValueObject;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * DictItemExtra —— 字典项扩展属性（本体 DictionaryItem.extraJson）。
 *
 * 达梦兼容策略（建模文档 V2.0 第三部分 4）：JSON 字段用 CLOB + 应用层解析，
 * 禁用 MySQL 专有 JSON 函数。本类不依赖任何 JSON 库，采用与 CapabilityQuota 一致的
 * `key=value;key2=value2` 可逆文本格式，infrastructure 存 CLOB，domain 只做解析与取值。
 */
public final class DictItemExtra implements ValueObject {

    private final Map<String, String> values;

    private DictItemExtra(Map<String, String> values) {
        this.values = new LinkedHashMap<>(values);
    }

    public static DictItemExtra empty() {
        return new DictItemExtra(Map.of());
    }

    public static DictItemExtra of(Map<String, String> values) {
        return new DictItemExtra(Objects.requireNonNull(values, "extraJson 不能为空"));
    }

    /** 从 CLOB 文本解析；空串/空白视为空扩展 */
    public static DictItemExtra parse(String clob) {
        if (clob == null || clob.isBlank()) {
            return empty();
        }
        Map<String, String> parsed = new LinkedHashMap<>();
        for (String pair : clob.split(";")) {
            if (pair.isBlank()) {
                continue;
            }
            int idx = pair.indexOf('=');
            if (idx <= 0) {
                throw new IllegalArgumentException("extraJson 片段格式非法: " + pair);
            }
            parsed.put(pair.substring(0, idx).trim(), pair.substring(idx + 1).trim());
        }
        return new DictItemExtra(parsed);
    }

    /** 序列化回 CLOB 文本（与 parse 可逆） */
    public String toClob() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : values.entrySet()) {
            if (sb.length() > 0) {
                sb.append(';');
            }
            sb.append(e.getKey()).append('=').append(e.getValue());
        }
        return sb.toString();
    }

    public String valueOf(String key) {
        return values.get(key);
    }

    public Map<String, String> values() {
        return Map.copyOf(values);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof DictItemExtra e && values.equals(e.values);
    }

    @Override
    public int hashCode() {
        return values.hashCode();
    }
}
