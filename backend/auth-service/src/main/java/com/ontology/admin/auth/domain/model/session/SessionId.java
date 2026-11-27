package com.ontology.admin.auth.domain.model.session;

import com.ontology.admin.common.domain.EntityId;

/** sessionId —— 服务端会话 ID（本体 V2.0 SessionState 聚合标识） */
public final class SessionId extends EntityId {
    public SessionId(String value) { super(value); }
}
