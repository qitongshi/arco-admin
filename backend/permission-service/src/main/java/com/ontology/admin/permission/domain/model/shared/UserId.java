package com.ontology.admin.permission.domain.model.shared;

import com.ontology.admin.common.domain.EntityId;

/** 用户标识（本体 User.userId，系统用户层，非自然人层）。 */
public final class UserId extends EntityId {
    public UserId(String value) {
        super(value);
    }
}
