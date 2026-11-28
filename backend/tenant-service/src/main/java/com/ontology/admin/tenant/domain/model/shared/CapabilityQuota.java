package com.ontology.admin.tenant.domain.model.shared;

import com.ontology.admin.common.domain.ValueObject;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * CapabilityQuota —— 套餐能力配额（本体 Package.capabilityQuota）。
 *
 * 达梦兼容策略（本体 §9.4）：JSON 类型在达梦下用 CLOB + 应用层解析。
 * 本类不依赖任何 JSON 库，用 `key=value;key2=value2` 的可逆文本做持久化格式，
 * 由 infrastructure 存 CLOB，domain 只做解析与取值。
 */
public final class CapabilityQuota implements ValueObject {

    private final Map<String, String> values;

    private CapabilityQuota(Map<String, String> values) {
        this.values = new LinkedHashMap<>(values);
    }

    public static CapabilityQuota empty() {
        return new CapabilityQuota(Map.of());
    }

    public static CapabilityQuota of(Map<String, String> values) {
        return new CapabilityQuota(Objects.requireNonNull(values, "quota 不能为空"));
    }

    /** 从 CLOB 文本解析；空串/空白视为空配额 */
    public static CapabilityQuota parse(String clob) {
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
                throw new IllegalArgumentException("capabilityQuota 片段格式非法: " + pair);
            }
            parsed.put(pair.substring(0, idx).trim(), pair.substring(idx + 1).trim());
        }
        return new CapabilityQuota(parsed);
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

    public long quotaOf(String key, long defaultValue) {
        String raw = values.get(key);
        if (raw == null || raw.isBlank()) {
            return defaultValue;
        }
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public Map<String, String> values() {
        return Map.copyOf(values);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof CapabilityQuota q && values.equals(q.values);
    }

    @Override
    public int hashCode() {
        return values.hashCode();
    }
}
