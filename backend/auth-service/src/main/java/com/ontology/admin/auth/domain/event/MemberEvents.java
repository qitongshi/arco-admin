package com.ontology.admin.auth.domain.event;

import com.ontology.admin.common.domain.DomainEvent;

import java.time.Instant;
import java.util.Map;

/** 租户成员聚合的领域事件（本体 User / Member* 命名） */
public final class MemberEvents {

    private MemberEvents() {}

    public record MemberJoined(String userId, String identityId, String tenantId,
                               String orgId, Instant occurredAt) implements DomainEvent {
        @Override public String eventType() { return "MemberJoined"; }
        @Override public String aggregateType() { return "User"; }
        @Override public String aggregateId() { return userId; }
        @Override public String dutyScope() { return ""; }
        @Override public Map<String, Object> payload() {
            return Map.of("userId", userId, "identityId", identityId,
                    "tenantId", tenantId, "orgId", orgId);
        }
    }

    public record MemberLeft(String userId, String identityId, String tenantId,
                             Instant occurredAt) implements DomainEvent {
        @Override public String eventType() { return "MemberLeft"; }
        @Override public String aggregateType() { return "User"; }
        @Override public String aggregateId() { return userId; }
        @Override public String dutyScope() { return ""; }
        @Override public Map<String, Object> payload() {
            return Map.of("userId", userId, "identityId", identityId, "tenantId", tenantId);
        }
    }

    public record UserLocked(String userId, String identityId, String tenantId,
                             Instant lockedUntil, Instant occurredAt) implements DomainEvent {
        @Override public String eventType() { return "UserLocked"; }
        @Override public String aggregateType() { return "User"; }
        @Override public String aggregateId() { return userId; }
        @Override public String dutyScope() { return ""; }
        @Override public Map<String, Object> payload() {
            return Map.of("userId", userId, "tenantId", tenantId, "lockedUntil", lockedUntil.toString());
        }
    }

    /** A11 超时自动解锁的事件补齐（审计报告 P2-3） */
    public record UserUnlocked(String userId, String identityId, String tenantId,
                               Instant occurredAt) implements DomainEvent {
        @Override public String eventType() { return "UserUnlocked"; }
        @Override public String aggregateType() { return "User"; }
        @Override public String aggregateId() { return userId; }
        @Override public String dutyScope() { return ""; }
        @Override public Map<String, Object> payload() {
            return Map.of("userId", userId, "tenantId", tenantId);
        }
    }
}
