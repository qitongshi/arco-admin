package com.ontology.admin.permission.domain.model.shared;

/** 角色状态（本体 Role.status）。 */
public enum RoleStatus {
    ACTIVE, DISABLED;

    public boolean isEnabled() {
        return this == ACTIVE;
    }
}
