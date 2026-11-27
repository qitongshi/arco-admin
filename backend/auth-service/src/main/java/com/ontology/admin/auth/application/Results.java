package com.ontology.admin.auth.application;

import java.util.List;

/**
 * 应用层返回结果（读模型 / 写操作回执）。
 *
 * 安全契约：LoginResult **不含 permKeys、不含 passwordHash、不含角色列表**。
 * 权限与 activeDuty 的权威状态只在服务端 SessionState，前端如需菜单树由
 * Permission 上下文按 permKeys 单独派生（A5：Role ⇢ Menu derived）。
 */
public final class Results {

    private Results() {}

    public record LoginResult(
            String token,
            String sessionId,
            String identityId,
            String userId,
            String tenantId,
            String activeDuty,                 // null = 普通成员
            List<String> availableDuties,       // 前端「履职身份切换器」数据源
            List<String> availableTenantIds     // 前端「租户切换器」数据源
    ) {}

    /** A14 每次请求复核结果；refreshed=true 表示本次触发了 permVersion 懒失效重算 */
    public record SessionAssertionResult(
            String sessionId,
            boolean refreshed,
            long permVersion,
            boolean canReadAuditLog
    ) {}

    public record MemberResult(
            String identityId,
            String userId,
            String tenantId,
            String orgId
    ) {}

    public record SwitchResult(
            String sessionId,
            String tenantId,
            String activeDuty,
            boolean canReadAuditLog
    ) {}

    public record EmptyResult(boolean ok) {}
}
