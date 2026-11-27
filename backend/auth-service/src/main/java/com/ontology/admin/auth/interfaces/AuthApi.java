package com.ontology.admin.auth.interfaces;

/**
 * Auth 上下文对外接口契约（等价于 Step 4 的 OpenAPI 定义）。
 *
 * 本轮零框架依赖，用普通 Java 接口表达路径与方法；Step 4 加
 * @RestController / @RequestMapping / @Operation 即可，方法签名保持不变。
 */
public interface AuthApi {

    /** POST /api/auth/login —— 登录三段式；响应不返回 permKeys */
    AuthDtos.LoginResponse login(AuthDtos.LoginRequest request);

    /** POST /api/auth/members/invite —— 邀请入住（同库本地事务） */
    AuthDtos.MemberResponse inviteMember(AuthDtos.InviteMemberRequest request);

    /** POST /api/auth/sessions/switch-tenant */
    AuthDtos.SwitchResponse switchTenant(AuthDtos.SwitchTenantRequest request);

    /** POST /api/auth/sessions/switch-duty —— 租户层履职切换，平台层禁用 */
    AuthDtos.SwitchResponse switchDuty(AuthDtos.SwitchDutyRequest request);

    /**
     * 内部：每次请求由 Gateway 全局过滤器在路由前调用（A14）。
     * 刻意不生成对外 HTTP 路由，避免被客户端伪造放行结果。
     */
    AuthDtos.SessionAssertionResponse assertSession(AuthDtos.AssertSessionRequest request);

    /** POST /api/auth/identities/{identityId}/disable */
    AuthDtos.CommandResponse disableIdentity(String identityId);

    /** POST /api/auth/logout */
    AuthDtos.CommandResponse logout(String sessionId);
}
