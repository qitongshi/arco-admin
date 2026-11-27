package com.ontology.admin.auth.domain.model.identity;

/** 自然人全局状态（本体 UserIdentity.identityStatus，A11 双层状态机） */
public enum IdentityStatus {
    ACTIVE, DISABLED;

    public boolean canAuthenticate() { return this == ACTIVE; }

    /** A11：ACTIVE↔DISABLED 双向可逆 */
    public IdentityStatus reverse() { return this == ACTIVE ? DISABLED : ACTIVE; }
}
