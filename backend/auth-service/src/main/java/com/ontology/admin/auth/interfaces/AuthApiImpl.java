package com.ontology.admin.auth.interfaces;

import com.ontology.admin.auth.application.Commands;
import com.ontology.admin.auth.application.Results;
import com.ontology.admin.auth.application.UseCases;
import com.ontology.admin.common.domain.DomainRuleViolation;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;

/**
 * 接口层实现：只做 DTO ↔ Command 转换与异常映射，不写任何业务规则。
 * 这一层是整个调用链上最薄的一层，符合"业务判定全部在 domain"的项目约束。
 */
public final class AuthApiImpl implements AuthApi {

    private final UseCases useCases;
    private final Clock clock;

    public AuthApiImpl(UseCases useCases, Clock clock) {
        this.useCases = Objects.requireNonNull(useCases);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public AuthDtos.LoginResponse login(AuthDtos.LoginRequest r) {
        try {
            Results.LoginResult res = useCases.login().execute(new Commands.LoginCommand(
                    r.tenantCode(), r.account(), r.rawPassword(), r.requestedDuty(),
                    r.loginType(), now()));
            // 刻意不映射 permKeys / passwordHash（A8 + 薄 token）
            return new AuthDtos.LoginResponse(res.token(), res.sessionId(), res.tenantId(),
                    res.activeDuty(), res.availableDuties(), res.availableTenantIds());
        } catch (DomainRuleViolation e) {
            throw translate(e);
        }
    }

    @Override
    public AuthDtos.MemberResponse inviteMember(AuthDtos.InviteMemberRequest r) {
        try {
            Results.MemberResult res = useCases.inviteMember().execute(new Commands.InviteMemberCommand(
                    r.tenantCode(), r.email(), r.mobile(), r.rawPassword(),
                    r.username(), r.nickname(), r.orgId(), now()));
            return new AuthDtos.MemberResponse(res.identityId(), res.userId(),
                    res.tenantId(), res.orgId());
        } catch (DomainRuleViolation e) {
            throw translate(e);
        }
    }

    @Override
    public AuthDtos.SwitchResponse switchTenant(AuthDtos.SwitchTenantRequest r) {
        try {
            Results.SwitchResult res = useCases.switchTenant().execute(new Commands.SwitchTenantCommand(
                    r.sessionId(), r.targetTenantId(), r.requestedDuty(), now()));
            return toResponse(res);
        } catch (DomainRuleViolation e) {
            throw translate(e);
        }
    }

    @Override
    public AuthDtos.SwitchResponse switchDuty(AuthDtos.SwitchDutyRequest r) {
        try {
            Results.SwitchResult res = useCases.switchDuty().execute(new Commands.SwitchDutyCommand(
                    r.sessionId(), r.targetDuty(), now()));
            return toResponse(res);
        } catch (DomainRuleViolation e) {
            throw translate(e);
        }
    }

    @Override
    public AuthDtos.SessionAssertionResponse assertSession(AuthDtos.AssertSessionRequest r) {
        try {
            Results.SessionAssertionResult res = useCases.assertSession().execute(
                    new Commands.AssertSessionCommand(r.sessionId(), r.accessedTenantId(), now()));
            return new AuthDtos.SessionAssertionResponse(res.sessionId(), res.refreshed(),
                    res.permVersion(), res.canReadAuditLog());
        } catch (DomainRuleViolation e) {
            throw translate(e);
        }
    }

    @Override
    public AuthDtos.CommandResponse disableIdentity(String identityId) {
        try {
            return new AuthDtos.CommandResponse(useCases.disableIdentity()
                    .execute(new Commands.DisableIdentityCommand(identityId, now())).ok());
        } catch (DomainRuleViolation e) {
            throw translate(e);
        }
    }

    @Override
    public AuthDtos.CommandResponse logout(String sessionId) {
        try {
            return new AuthDtos.CommandResponse(useCases.logout()
                    .execute(new Commands.LogoutCommand(sessionId, now())).ok());
        } catch (DomainRuleViolation e) {
            throw translate(e);
        }
    }

    private static AuthDtos.SwitchResponse toResponse(Results.SwitchResult res) {
        return new AuthDtos.SwitchResponse(res.sessionId(), res.tenantId(),
                res.activeDuty(), res.canReadAuditLog());
    }

    private Instant now() { return clock.instant(); }

    private static ApiException translate(DomainRuleViolation e) {
        return new ApiException(ApiErrors.of(e));
    }
}
