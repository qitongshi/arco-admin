package com.ontology.admin.permission.domain.model.shared;

import com.ontology.admin.common.domain.EntityId;

/** 成员标识（本体 User.userId，租户成员层，非自然人层）。 */
public final class UserId extends EntityId {
    public UserId(String value) {
        super(value);
    }
}
