package com.ontology.admin.auth.infrastructure.session;

import com.ontology.admin.auth.application.ApplicationPorts;
import com.ontology.admin.auth.domain.event.SessionEvents;

import java.util.ArrayList;
import java.util.List;

/**
 * 登录失败留痕适配器（Step 3 续：内存实现）。
 * Step 4 替换为直写 Audit 上下文的审计通道（A17：明细仅 AUDIT_ADMIN 可读）。
 * 刻意不复用 OutboxPublisher：失败路径抛异常会回滚事务，事件会被一起吞掉。
 */
public final class InMemoryLoginFailureRecorder implements ApplicationPorts.LoginFailureRecorder {

    private final List<SessionEvents.LoginFailed> failures = new ArrayList<>();

    @Override public void record(SessionEvents.LoginFailed event) { failures.add(event); }

    public List<SessionEvents.LoginFailed> recorded() { return List.copyOf(failures); }

    public int size() { return failures.size(); }
}
