package com.ontology.admin.auth.interfaces;

import com.ontology.admin.auth.domain.model.shared.AdminDutyType;

import java.util.List;

/**
 * 接口层 DTO / VO（等价于 Step 4 的 springdoc OpenAPI Schema）。
 *
 * 安全契约（A8 + 薄 token）：
 *  - LoginResponse **不含 permKeys、不含 passwordHash、不含角色列表**；
 *  - 前端菜单树由 Permission 上下文按会话权限单独派生（A5：Role ⇢ Menu derived）；
 *  - 任何 DTO 都不得出现 passwordHashForPersistence() 的取值。
 */
public final class AuthDtos {

    private AuthDtos() {}

    public record LoginRequest(
            String tenantCode,
            String account,
            String rawPassword,
            AdminDutyType requestedDuty,
            String loginType
    ) {}

    public record LoginResponse(
            String token,
            String sessionId,
            String tenantId,
            String activeDuty,
            List<String> availableDuties,
            List<String> availableTenantIds
    ) {}

    public record InviteMemberRequest(
            String tenantCode,
            String email,
            String mobile,
            String rawPassword,
            String username,
            String nickname,
            String orgId
    ) {}

    public record MemberResponse(
            String identityId, String userId, String tenantId, String orgId
    ) {}

    public record SwitchTenantRequest(
            String sessionId, String targetTenantId, AdminDutyType requestedDuty
    ) {}

    public record SwitchDutyRequest(String sessionId, AdminDutyType targetDuty) {}

    /** 网关内部复核入参，不暴露为对外路由 */
    public record AssertSessionRequest(String sessionId, String accessedTenantId) {}

    public record SessionAssertionResponse(
            String sessionId, boolean refreshed, long permVersion, boolean canReadAuditLog
    ) {}

    public record SwitchResponse(
            String sessionId, String tenantId, String activeDuty, boolean canReadAuditLog
    ) {}

    public record CommandResponse(boolean ok) {}
}
