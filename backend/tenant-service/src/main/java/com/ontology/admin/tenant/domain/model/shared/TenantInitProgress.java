package com.ontology.admin.tenant.domain.model.shared;

import com.ontology.admin.common.domain.ValueObject;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * TenantInitProgress —— Saga 初始化进度（不可变值对象）。
 *
 * 【设计要点】「全部成功才发 TenantCreated」是建模文档 §2 的业务不变量，
 * 必须收在 domain 层，不能外放给 application 层的 Saga 编排绕过。
 * 每次 acknowledge 返回新实例，符合「值对象必须不可变」硬约束。
 */
public final class TenantInitProgress implements ValueObject {

    private final Set<TenantInitStep> completed;

    private TenantInitProgress(Set<TenantInitStep> completed) {
        this.completed = Set.copyOf(completed);
    }

    /** 创建 Tenant 自身已完成第一步 */
    public static TenantInitProgress initial() {
        EnumSet<TenantInitStep> steps = EnumSet.noneOf(TenantInitStep.class);
        steps.add(TenantInitStep.TENANT);
        return new TenantInitProgress(steps);
    }

    public static TenantInitProgress empty() {
        return new TenantInitProgress(Set.of());
    }

    /** 平台哨兵域不经过 Saga，视为全部完成 */
    public static TenantInitProgress completedAll() {
        return new TenantInitProgress(EnumSet.allOf(TenantInitStep.class));
    }

    public static TenantInitProgress of(Set<TenantInitStep> completed) {
        return new TenantInitProgress(Objects.requireNonNull(completed));
    }

    public TenantInitProgress acknowledge(TenantInitStep step) {
        Objects.requireNonNull(step, "step 不能为空");
        EnumSet<TenantInitStep> next = EnumSet.noneOf(TenantInitStep.class);
        next.addAll(completed);
        next.add(step);
        return new TenantInitProgress(next);
    }

    public boolean isComplete() {
        return completed.containsAll(EnumSet.allOf(TenantInitStep.class));
    }

    public boolean isAcknowledged(TenantInitStep step) {
        return completed.contains(step);
    }

    public Set<TenantInitStep> missing() {
        EnumSet<TenantInitStep> missing = EnumSet.allOf(TenantInitStep.class);
        missing.removeAll(completed);
        return Set.copyOf(missing);
    }

    public Set<TenantInitStep> completed() {
        return completed;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof TenantInitProgress p && completed.equals(p.completed);
    }

    @Override
    public int hashCode() {
        return completed.hashCode();
    }

    @Override
    public String toString() {
        return "TenantInitProgress" + completed + " missing=" + missing();
    }
}
