package com.ontology.admin.common.domain;

/**
 * 规约（Specification）—— 业务规则的可组合、可复用判定单元。
 * 本体公理 A1~A17 中的约束以规约形式落在 domain 层，供聚合与领域服务调用。
 */
public interface Specification<T> {

    boolean isSatisfiedBy(T candidate);

    /** 不满足时抛出带公理编号的领域异常，便于定位违反了哪条本体约束 */
    default void check(T candidate, String axiom) {
        if (!isSatisfiedBy(candidate)) {
            throw new DomainRuleViolation(axiom, "规约校验失败: " + getClass().getSimpleName());
        }
    }

    default Specification<T> and(Specification<T> other) {
        return c -> isSatisfiedBy(c) && other.isSatisfiedBy(c);
    }

    default Specification<T> or(Specification<T> other) {
        return c -> isSatisfiedBy(c) || other.isSatisfiedBy(c);
    }

    default Specification<T> not() {
        return c -> !isSatisfiedBy(c);
    }
}
