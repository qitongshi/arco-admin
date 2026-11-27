package com.ontology.admin.auth.domain.model.member;

/** 租户成员状态（本体 User.status，A11 双层状态机） */
public enum MemberStatus {
    ACTIVE, LOCKED, DISABLED;

    public boolean isActive() { return this == ACTIVE; }

    /** A11：ACTIVE↔DISABLED；ACTIVE→LOCKED→ACTIVE（超时自动解锁） */
    public boolean canTransitionTo(MemberStatus target) {
        return switch (this) {
            case ACTIVE -> target == LOCKED || target == DISABLED;
            case LOCKED -> target == ACTIVE;
            case DISABLED -> target == ACTIVE;
        };
    }
}
