package com.ontology.admin.auth.application.usecase;

import com.ontology.admin.auth.application.UseCaseDeps;
import com.ontology.admin.auth.domain.model.session.SessionId;
import com.ontology.admin.auth.domain.model.session.SessionState;
import com.ontology.admin.common.domain.DomainRuleViolation;

/** 各应用服务共用的加载逻辑（不承载业务规则） */
public final class UseCaseSupport {

    private UseCaseSupport() {}

    public static SessionState loadSession(UseCaseDeps d, String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            throw new DomainRuleViolation("A14", "会话标识不能为空");
        }
        return d.sessionRepo().findById(new SessionId(sessionId))
                .orElseThrow(() -> new DomainRuleViolation("A14", "会话不存在或已过期: " + sessionId));
    }
}
