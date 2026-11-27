package com.ontology.admin.auth.application;

import com.ontology.admin.auth.domain.model.shared.AdminDutyType;

import java.time.Instant;

/**
 * 应用层命令对象（写操作的输入契约）。
 * 统一显式携带 now，避免应用服务内部隐式调用系统时钟（与 TenantSelector 的约定一致）。
 */
public final class Commands {

    private Commands() {}

    /** 登录三段式：tenantCode → UserIdentity → User（本体 A2） */
    public record LoginCommand(
            String tenantCode,
            String account,               // email / mobile / 租户内 username
            String rawPassword,
            AdminDutyType requestedDuty,  // 兼任多履职身份时必填（A16）
            String loginType,
            Instant now
    ) {}

    /** 邀请入住：同库本地事务同步创建 UserIdentity + User（裁决 4/5） */
    public record InviteMemberCommand(
            String tenantCode,
            String email,
            String mobile,
            String rawPassword,
            String username,
            String nickname,
            String orgId,
            Instant now
    ) {}

    public record SwitchTenantCommand(
            String sessionId,
            String targetTenantId,
            AdminDutyType requestedDuty,
            Instant now
    ) {}

    /** 租户层动态互斥下的履职身份切换；平台层静态互斥不允许调用（A16） */
    public record SwitchDutyCommand(
            String sessionId,
            AdminDutyType targetDuty,
            Instant now
    ) {}

    /** 每次请求由网关组装（A14）；accessedTenantId 为空表示访问当前会话租户域 */
    public record AssertSessionCommand(
            String sessionId,
            String accessedTenantId,
            Instant now
    ) {}

    /** A11 停用自然人身份，并使存量会话立即失效（A14） */
    public record DisableIdentityCommand(String identityId, Instant now) {}

    public record LogoutCommand(String sessionId, Instant now) {}
}
