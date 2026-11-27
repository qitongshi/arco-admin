package com.ontology.admin.auth.domain.event;

import com.ontology.admin.common.domain.DomainEvent;

import java.time.Instant;
import java.util.Map;

/** 自然人身份聚合的领域事件（V2.0：IdentityCreated 降级为纯通知，不承担创建成员） */
public final class IdentityEvents {

    private IdentityEvents() {}

    /** record 组件 identityId / occurredAt 自动满足 DomainEvent 的同名方法 */
    public record IdentityCreated(String identityId, String email, String mobile, Instant occurredAt)
            implements DomainEvent {
        @Override public String eventType() { return "IdentityCreated"; }
        @Override public String aggregateType() { return "UserIdentity"; }
        @Override public String aggregateId() { return identityId; }
        @Override public String tenantId() { return ""; }
        @Override public String dutyScope() { return ""; }
        @Override public Map<String, Object> payload() {
            return Map.of("identityId", identityId, "email", email == null ? "" : email,
                    "mobile", mobile == null ? "" : mobile);
        }
    }

    public record IdentityDisabled(String identityId, Instant occurredAt) implements DomainEvent {
        @Override public String eventType() { return "IdentityDisabled"; }
        @Override public String aggregateType() { return "UserIdentity"; }
        @Override public String aggregateId() { return identityId; }
        @Override public String tenantId() { return ""; }
        @Override public String dutyScope() { return ""; }
        @Override public Map<String, Object> payload() { return Map.of("identityId", identityId); }
    }

    public record PasswordChanged(String identityId, Instant occurredAt) implements DomainEvent {
        @Override public String eventType() { return "PasswordChanged"; }
        @Override public String aggregateType() { return "UserIdentity"; }
        @Override public String aggregateId() { return identityId; }
        @Override public String tenantId() { return ""; }
        @Override public String dutyScope() { return ""; }
        /** 刻意不含 passwordHash（A8） */
        @Override public Map<String, Object> payload() { return Map.of("identityId", identityId); }
    }
}
