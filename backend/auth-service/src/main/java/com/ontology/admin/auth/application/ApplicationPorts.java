package com.ontology.admin.auth.application;

import com.ontology.admin.auth.domain.event.SessionEvents;
import com.ontology.admin.auth.domain.model.session.SessionState;

import java.util.function.Supplier;

/**
 * 应用层端口（Application Ports）。
 *
 * 与 domain 的 Ports 区别：domain 端口查询"领域事实"，应用层端口提供"编排所需的技术能力"。
 * 全部接口定义在 application，实现在 infrastructure；Step 4 换成 Spring 实现时业务代码零改动。
 */
public final class ApplicationPorts {

    private ApplicationPorts() {}

    /**
     * 本地事务边界（裁决 4/5：邀请入住同步强一致）。
     * UserIdentity + User + Outbox 必须在同一个本地事务内提交，禁止分两次提交。
     * Step 4 替换为 TransactionTemplate（且与仓储/Outbox 共用同一 Connection）。
     */
    public interface TransactionRunner {
        <T> T execute(Supplier<T> work);
        void run(Runnable work);
    }

    /**
     * 薄 token 签发（A2 / A14 / 裁决 3/5）。
     * 契约：token 只允许携带 sessionId / identityId / activeTenantId / userId；
     * 严禁携带 permKeys / activeDuty / passwordHash / 任何角色信息。
     * Step 4 换 JWT 时必须保持同一契约，否则权限撤销零延迟立即失效。
     */
    public interface TokenIssuer {
        String issue(SessionState session);
    }

    /**
     * 登录失败留痕（A17）。
     * 失败路径没有聚合可挂领域事件，因此走独立审计通道、不参与业务事务；
     * 若放进事务性 Outbox，异常回滚会把失败记录一起吞掉。
     */
    public interface LoginFailureRecorder {
        void record(SessionEvents.LoginFailed event);
    }
}
