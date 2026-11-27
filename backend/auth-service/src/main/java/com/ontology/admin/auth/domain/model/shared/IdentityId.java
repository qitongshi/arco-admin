package com.ontology.admin.auth.domain.model.shared;

import com.ontology.admin.common.domain.EntityId;

/** identityId —— 自然人全局唯一标识（本体 UserIdentity.identityId） */
public final class IdentityId extends EntityId {
    public IdentityId(String value) { super(value); }
}
