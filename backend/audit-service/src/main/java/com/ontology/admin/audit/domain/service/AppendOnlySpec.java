package com.ontology.admin.audit.domain.service;

import com.ontology.admin.common.domain.AggregateRoot;
import com.ontology.admin.common.domain.DomainRuleViolation;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Objects;

/**
 * AppendOnlySpec ——【A8 / 建模 §7 具名规约】审计日志不可篡改。
 *
 * 建模原文：「仓储只暴露 append」。本规约把它做成**可执行的契约守卫**，而不只是注释：
 *  - {@link #assertAppendOnlyRepository(Class)} 反射校验仓储接口只声明 {@code append}，
 *    不出现 save / update / delete / remove / findById 等可变或按 ID 取回能力；
 *  - {@link #assertImmutableAggregate(Class)} 反射校验聚合不声明任何变更方法；
 *  - {@link #assertNeverBroadcasts(AggregateRoot)} 校验聚合未注册任何领域事件——
 *    这同时是【裁决 4=A】的结构性保证：日志聚合不产生可订阅事件，递归无从发生。
 *
 * 三条守卫与「两个聚合字段全 final、仓储刻意不继承带 {@code save} 的
 * {@code Repository<T,ID>} 基类」共同构成 append-only，测试直接调用钉住。
 *
 * 【为何不 implements {@code Specification<T>}】它是契约级守卫（输入是 Class / 聚合实例），
 * 不是单一业务候选的布尔判定；与 config / file 同款，作为普通 final 规约类存在。
 */
public final class AppendOnlySpec {

    /** 仓储接口允许出现的唯一方法名（append-only 的语义下限） */
    private static final String ALLOWED_REPO_METHOD = "append";

    /** 仓储接口禁止出现的能力名（子串匹配，覆盖常见 CRUD / 取回命名） */
    private static final String[] FORBIDDEN_REPO_WORDS = {
            "save", "update", "delete", "remove", "find", "get", "query",
            "merge", "modify", "put", "clear", "replace", "restore"
    };

    /** 聚合禁止声明的变更方法前缀 */
    private static final String[] FORBIDDEN_MUTATOR_PREFIXES = {
            "set", "change", "update", "delete", "remove", "mark", "enable",
            "disable", "restore", "mutate", "clear", "put", "add", "reset"
    };

    public AppendOnlySpec() {}

    /** A8：仓储接口只能暴露 append，禁止任何更新 / 删除 / 按 ID 取回能力 */
    public static void assertAppendOnlyRepository(Class<?> repositoryInterface) {
        Objects.requireNonNull(repositoryInterface, "仓储接口类型不能为空");
        if (!repositoryInterface.isInterface()) {
            throw new DomainRuleViolation("A8", "审计日志仓储必须是接口: " + repositoryInterface);
        }
        boolean hasAppend = false;
        for (Method m : repositoryInterface.getDeclaredMethods()) {
            String name = m.getName();
            if (ALLOWED_REPO_METHOD.equals(name)) {
                hasAppend = true;
                continue;
            }
            String lower = name.toLowerCase();
            for (String word : FORBIDDEN_REPO_WORDS) {
                if (lower.contains(word)) {
                    throw new DomainRuleViolation("A8",
                            "审计日志仓储不得暴露 " + name + "（append-only，禁止更新/删除/取回）");
                }
            }
            // 未命中禁止词但不叫 append 的方法同样拒绝：契约只允许 append 一个能力
            throw new DomainRuleViolation("A8",
                    "审计日志仓储出现契约外方法 " + name + "（只允许 append）");
        }
        if (!hasAppend) {
            throw new DomainRuleViolation("A8", "审计日志仓储必须声明 append 方法");
        }
    }

    /**
     * A8：聚合不得声明任何**实例**状态变更方法；一经创建即终态。
     * 静态工厂（{@code create} / {@code restore} / {@code appendFromAccess}）不是 mutator，
     * 只用于「落库前新建」与「只读投影重建」，故按 Modifier 排除。
     */
    public static void assertImmutableAggregate(Class<?> aggregateType) {
        Objects.requireNonNull(aggregateType, "聚合类型不能为空");
        for (Method m : aggregateType.getDeclaredMethods()) {
            if (m.isSynthetic() || Modifier.isStatic(m.getModifiers())) {
                continue;
            }
            String name = m.getName();
            for (String prefix : FORBIDDEN_MUTATOR_PREFIXES) {
                if (name.startsWith(prefix)) {
                    throw new DomainRuleViolation("A8",
                            "append-only 聚合不得声明变更方法 " + name + "（一经创建即终态）");
                }
            }
        }
    }

    /**
     * 【裁决 4=A】日志聚合不注册任何领域事件：既守住 append-only，
     * 也从结构上消除「读日志 → 发事件 → 落日志 → 再发事件」的自引用递归。
     */
    public static void assertNeverBroadcasts(AggregateRoot<?> log) {
        Objects.requireNonNull(log, "日志聚合不能为空");
        if (!log.peekDomainEvents().isEmpty()) {
            throw new DomainRuleViolation("A8",
                    "审计日志聚合不得注册领域事件（append-only 终止型事实）");
        }
    }
}
