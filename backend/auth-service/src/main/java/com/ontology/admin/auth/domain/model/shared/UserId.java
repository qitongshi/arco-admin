package com.ontology.admin.auth.domain.model.shared;

import com.ontology.admin.common.domain.EntityId;

/** userId —— 租户成员 ID（本体 User.userId） */
public final class UserId extends EntityId {
    public UserId(String value) { super(value); }
}
