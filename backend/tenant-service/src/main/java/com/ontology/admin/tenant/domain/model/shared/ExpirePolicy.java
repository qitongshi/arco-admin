package com.ontology.admin.tenant.domain.model.shared;

import com.ontology.admin.common.domain.ValueObject;

import java.time.Instant;
import java.util.Objects;

/**
 * ExpirePolicy —— 租户有效期值对象（本体 Tenant.expireAt，可空 = 永不过期）。
 *
 * A15：PLATFORM 域恒为永不过期，不受套餐/过期策略约束。
 * 时间一律由调用方显式传入 Instant，domain 层不读系统时钟（可测、无框架依赖）。
 */
public final class ExpirePolicy implements ValueObject {

    private final Instant expireAt;   // null = 永不过期

    private ExpirePolicy(Instant expireAt) {
        this.expireAt = expireAt;
    }

    public static ExpirePolicy never() {
        return new ExpirePolicy(null);
    }

    public static ExpirePolicy at(Instant expireAt) {
        return new ExpirePolicy(Objects.requireNonNull(expireAt, "expireAt 不能为空"));
    }

    public boolean isNever() {
        return expireAt == null;
    }

    public boolean isExpired(Instant now) {
        return expireAt != null && !now.isBefore(expireAt);
    }

    public Instant expireAt() {
        return expireAt;
    }

    /** 续期：新到期时间必须晚于当前时刻，且不得早于原到期时间（防止把有效期改短绕过策略） */
    public ExpirePolicy extendTo(Instant newExpireAt, Instant now) {
        Objects.requireNonNull(newExpireAt, "newExpireAt 不能为空");
        if (!newExpireAt.isAfter(now)) {
            throw new IllegalArgumentException("续期时间必须晚于当前时刻");
        }
        if (expireAt != null && !newExpireAt.isAfter(expireAt)) {
            throw new IllegalArgumentException("续期时间必须晚于原到期时间");
        }
        return new ExpirePolicy(newExpireAt);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof ExpirePolicy p && Objects.equals(expireAt, p.expireAt);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(expireAt);
    }

    @Override
    public String toString() {
        return expireAt == null ? "NEVER" : expireAt.toString();
    }
}
