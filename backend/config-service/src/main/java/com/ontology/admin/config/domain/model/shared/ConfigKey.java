package com.ontology.admin.config.domain.model.shared;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.common.domain.ValueObject;

import java.util.Objects;

/**
 * ConfigKey —— 配置键（本体 SystemConfig.configKey）。
 *
 * 【D 组开工口径（裁决 A）】本体**未定义** configKey 的取值集合与命名规范，
 * 这些属于部署时可调参数，不属于跨产品统一的领域语义。因此本值对象只做
 * **结构性校验**（非空 / 无空白字符 / 长度上限），具体允许哪些 key、
 * 采用何种命名规范、是否允许运行时新增，统一由
 * {@link com.ontology.admin.config.domain.service.Ports.ConfigKeyCatalogPort}
 * 注入策略，Step 4 配置化。**禁止在本文件硬编码任何业务键名。**
 */
public final class ConfigKey implements ValueObject {

    /** 结构性上限（技术约束，非业务取值）；与 ItemValue 的 64 位约定同款 */
    private static final int MAX_LENGTH = 128;

    private final String value;

    public ConfigKey(String value) {
        Objects.requireNonNull(value, "configKey 不能为空");
        if (value.isBlank() || value.length() > MAX_LENGTH || hasWhitespace(value)) {
            throw new DomainRuleViolation("A10",
                    "configKey 不得为空白、不得含空白字符且长度不得超过 "
                            + MAX_LENGTH + ": " + value);
        }
        this.value = value;
    }

    private static boolean hasWhitespace(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (Character.isWhitespace(s.charAt(i))) {
                return true;
            }
        }
        return false;
    }

    public String value() {
        return value;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof ConfigKey k && value.equals(k.value);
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
