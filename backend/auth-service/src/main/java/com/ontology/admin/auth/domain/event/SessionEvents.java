package com.ontology.admin.auth.domain.event;

import com.ontology.admin.common.domain.DomainEvent;

import java.time.Instant;
import java.util.Map;

/** 服务端会话聚合的领域事件（A14 / A16） */
public final class SessionEvents {

    private SessionEvents() {}

    public record LoginSucceeded(String identityId, String userId, String tenantId,
                                 String dutyScope, String loginType, Instant occurredAt)
            implements DomainEvent {
        @Override public String eventType() { return "LoginSucceeded"; }
        @Override public String aggregateType() { return "SessionState"; }
        @Override public String aggregateId() { return userId; }
        @Override public Map<String, Object> payload() {
            return Map.of("identityId", identityId, "userId", userId,
                    "tenantId", tenantId, "loginType", loginType);
        }
    }

    public record LoginFailed(String identityId, String tenantId, String reason,
                              Instant occurredAt) implements DomainEvent {
        @Override public String eventType() { return "LoginFailed"; }
        @Override public String aggregateType() { return "SessionState"; }
        @Override public String aggregateId() { return identityId == null ? "" : identityId; }
        @Override public String dutyScope() { return ""; }
        @Override public Map<String, Object> payload() {
            return Map.of("reason", reason, "tenantId", tenantId == null ? "" : tenantId);
        }
    }

    public record TenantSwitched(String identityId, String userId, String fromTenantId,
                                 String toTenantId, Instant occurredAt) implements DomainEvent {
        @Override public String eventType() { return "TenantSwitched"; }
        @Override public String aggregateType() { return "SessionState"; }
        @Override public String aggregateId() { return userId; }
        @Override public String tenantId() { return toTenantId; }
        @Override public String dutyScope() { return ""; }
        @Override public Map<String, Object> payload() {
            return Map.of("identityId", identityId, "fromTenantId", fromTenantId,
                    "toTenantId", toTenantId);
        }
    }

    /** A16：租户层兼任者切换履职身份，强制入审计 */
    public record MemberDutySwitched(String identityId, String userId, String tenantId,
                                     String fromDuty, String toDuty, Instant occurredAt)
            implements DomainEvent {
        @Override public String eventType() { return "MemberDutySwitched"; }
        @Override public String aggregateType() { return "SessionState"; }
        @Override public String aggregateId() { return userId; }
        @Override public String dutyScope() { return "TENANT"; }
        @Override public Map<String, Object> payload() {
            return Map.of("identityId", identityId, "userId", userId, "tenantId", tenantId,
                    "fromDuty", fromDuty, "toDuty", toDuty);
        }
    }
}
