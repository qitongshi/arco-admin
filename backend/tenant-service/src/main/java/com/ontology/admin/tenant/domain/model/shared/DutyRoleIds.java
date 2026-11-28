package com.ontology.admin.tenant.domain.model.shared;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.common.domain.ValueObject;

import java.util.Objects;
import java.util.Set;

/**
 * DutyRoleIds —— Saga 产出的 3 个租户级三员角色 ID（建模文档 TenantCreated payload）。
 * 不变量：恰好 3 个、互不重复、非空白。平台/租户各一套三员角色（本体 A4-1）。
 */
public final class DutyRoleIds implements ValueObject {

    public static final int REQUIRED = 3;

    private final Set<String> values;

    public DutyRoleIds(Set<String> values) {
        Objects.requireNonNull(values, "dutyRoleIds 不能为空");
        Set<String> normalized = Set.copyOf(values);
        if (normalized.size() != REQUIRED) {
            throw new DomainRuleViolation("SAGA-INIT",
                    "租户初始化必须产出恰好 " + REQUIRED + " 个三员角色 ID，实际: "
                            + normalized.size());
        }
        if (normalized.stream().anyMatch(String::isBlank)) {
            throw new DomainRuleViolation("SAGA-INIT", "三员角色 ID 不得为空白");
        }
        this.values = normalized;
    }

    public Set<String> values() {
        return values;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof DutyRoleIds d && values.equals(d.values);
    }

    @Override
    public int hashCode() {
        return values.hashCode();
    }

    @Override
    public String toString() {
        return values.toString();
    }
}
