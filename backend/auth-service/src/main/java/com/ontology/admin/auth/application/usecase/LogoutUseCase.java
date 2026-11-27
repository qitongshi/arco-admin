package com.ontology.admin.auth.application.usecase;

import com.ontology.admin.auth.application.Commands;
import com.ontology.admin.auth.application.Results;
import com.ontology.admin.auth.application.UseCaseDeps;
import com.ontology.admin.auth.domain.model.session.SessionState;

import java.util.Objects;

/** 退出：只置服务端会话态失效，token 本身不需要黑名单（A14） */
public final class LogoutUseCase {

    private final UseCaseDeps d;

    public LogoutUseCase(UseCaseDeps deps) {
        this.d = Objects.requireNonNull(deps);
    }

    public Results.EmptyResult execute(Commands.LogoutCommand cmd) {
        Objects.requireNonNull(cmd, "退出命令不能为空");
        SessionState session = UseCaseSupport.loadSession(d, cmd.sessionId());
        session.invalidate();
        d.tx().run(() -> d.sessionRepo().save(session));
        return new Results.EmptyResult(true);
    }
}
