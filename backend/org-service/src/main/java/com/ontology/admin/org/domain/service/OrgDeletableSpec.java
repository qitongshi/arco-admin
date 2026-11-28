package com.ontology.admin.org.domain.service;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.common.domain.Specification;
import com.ontology.admin.org.domain.model.Organization;

/**
 * A7 删除公理规约：存在下级、存在成员的组织禁止物理删除，只允许停用。
 *
 * 建模文档 §5 口径：引用检查统一走开放接口 ACL（本类依赖 OrgReferencePort），
 * 避免 V1.1 「或」字歧义导致各上下文各自查表、判定不一致。
 */
public final class OrgDeletableSpec implements Specification<Organization> {

    private final Ports.OrgReferencePort referencePort;

    public OrgDeletableSpec(Ports.OrgReferencePort referencePort) {
        this.referencePort = java.util.Objects.requireNonNull(referencePort);
    }

    @Override
    public boolean isSatisfiedBy(Organization candidate) {
        if (candidate == null) {
            return false;
        }
        if (candidate.isPlatformSentinel()) {
            return false;                     // A15：哨兵组织永不删除
        }
        return !referencePort.hasChildren(candidate.id(), candidate.tenantId())
                && !referencePort.hasMembers(candidate.id(), candidate.tenantId());
    }

    /** 不满足即抛 A7（携带具体原因，便于前端提示改用停用） */
    public void assertDeletable(Organization candidate) {
        if (candidate == null) {
            throw new DomainRuleViolation("A7", "待删除组织不能为空");
        }
        if (candidate.isPlatformSentinel()) {
            throw new DomainRuleViolation("A15", "平台哨兵组织不得删除");
        }
        if (referencePort.hasChildren(candidate.id(), candidate.tenantId())) {
            throw new DomainRuleViolation("A7",
                    "存在下级组织，禁止物理删除，请改用停用: " + candidate.id().value());
        }
        if (referencePort.hasMembers(candidate.id(), candidate.tenantId())) {
            throw new DomainRuleViolation("A7",
                    "存在组织成员，禁止物理删除，请改用停用: " + candidate.id().value());
        }
    }
}
