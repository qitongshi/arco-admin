package com.ontology.admin.org.domain.model.shared;

/** 组织状态（本体 Organization.status；A7 只允许停用，不物理删除有下级/成员的组织）。 */
public enum OrgStatus {
    ENABLED, DISABLED;

    public boolean isEnabled() {
        return this == ENABLED;
    }
}
