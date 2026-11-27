package com.ontology.admin.common.domain;

/**
 * 领域规则违反异常。
 * axiom 字段直接引用本体公理编号（A1~A17），使异常信息可追溯到唯一语义标准。
 */
public class DomainRuleViolation extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String axiom;

    public DomainRuleViolation(String axiom, String message) {
        super("[" + axiom + "] " + message);
        this.axiom = axiom;
    }

    public DomainRuleViolation(String axiom, String message, Throwable cause) {
        super("[" + axiom + "] " + message, cause);
        this.axiom = axiom;
    }

    public String axiom() {
        return axiom;
    }
}
