package com.ontology.admin.org.domain.service;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.org.domain.model.Organization;
import com.ontology.admin.org.domain.model.shared.EffectiveOrgStatus;
import com.ontology.admin.org.domain.model.shared.OrgStatus;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * OrgEffectiveStatusResolver —— 组织有效状态派生领域服务（本体 V2.4 / A7 / A20 / A1 / A15）。
 *
 * 【职责】把「停用父节点即整支下线」的级联语义（待办 4 方案 B）落成**只读派生值**：
 *  - 不写子树 status、不发子树事件、不引入 enable() / 状态回流公理（B2）；
 *  - 沿 {@code OrgPath} 物化路径段顺序取祖先，与本节点 status 做 AND；
 *  - 判定结果只用于 R1 结构层（禁挂新子 / 禁移入 / 树灰显），**不参与 A2 / A6 / A14**。
 *
 * 【祖先链完整性 = 安全边界】物化路径已把祖先 ID 全部编码在段里，因此可 O(树高) 校验：
 *  - 祖先集合必须与路径段（除末段自身）**逐一对应、顺序一致**；
 *  - 缺段、多余、乱序、路径前缀不符、重复段、跨租户，一律按**数据损坏**拒绝（A20 / A1），
 *    绝不「宽容地」按 ENABLED 放行——否则已停用分支会被重新挂上新节点。
 *  - 祖先数据由 application 从 {@code findTreeByTenant} 结果按 orgPath 段筛选后传入，
 *    本服务不依赖仓储、不依赖框架，纯 domain 计算。
 *
 * 【平台域豁免】{@code PLATFORM_ORG} 哨兵恒为 ENABLED（A15），不参与租户树派生链。
 */
public final class OrgEffectiveStatusResolver {

    /**
     * 计算目标组织的有效状态。
     *
     * @param target     目标组织（不能为空）
     * @param ancestors  从根到直接父的祖先链（按路径顺序；根节点传空集合）
     */
    public EffectiveOrgStatus resolve(Organization target, List<Organization> ancestors) {
        Objects.requireNonNull(target, "target 不能为空");
        if (target.isPlatformSentinel()) {
            return EffectiveOrgStatus.enabled();                 // A15 豁免
        }
        // 刻意不用 List.copyOf：它会先对 null 元素抛 NPE，
        // 使「祖先链含 null」绕过 A20 数据损坏口径；副本仅在本方法内只读遍历
        List<Organization> chain = ancestors == null ? List.of() : new ArrayList<>(ancestors);
        List<String> segments = target.orgPath().segments();
        List<String> ancestorSegments = segments.subList(0, segments.size() - 1);

        // 历史脏数据：路径自身含重复段即自环痕迹
        Set<String> seen = new HashSet<>();
        for (String seg : segments) {
            if (!seen.add(seg)) {
                throw new DomainRuleViolation("A20",
                        "组织路径存在重复段，数据损坏: " + target.orgPath().value());
            }
        }

        if (chain.size() != ancestorSegments.size()) {
            throw new DomainRuleViolation("A20",
                    "祖先链不完整（路径需 " + ancestorSegments.size() + " 个祖先，实得 "
                            + chain.size() + "），拒绝派生有效状态: " + target.orgPath().value());
        }

        List<String> disabledAncestors = new ArrayList<>();
        for (int i = 0; i < chain.size(); i++) {
            Organization a = chain.get(i);
            if (a == null) {
                // 数据损坏而非编程错误：与缺段/乱序同口径，统一按 A20 拒绝
                throw new DomainRuleViolation("A20",
                        "祖先链第 " + (i + 1) + " 项为 null，数据损坏: " + target.orgPath().value());
            }
            String expected = ancestorSegments.get(i);
            if (!a.id().value().equals(expected)) {
                throw new DomainRuleViolation("A20",
                        "祖先链顺序错乱：路径第 " + (i + 1) + " 段应为 " + expected
                                + "，实得 " + a.id().value());
            }
            if (a.orgPath().depth() != i + 1 || !target.orgPath().isStrictDescendantOf(a.orgPath())) {
                throw new DomainRuleViolation("A20",
                        "祖先路径与目标路径前缀不符，数据损坏: " + a.orgPath().value()
                                + " vs " + target.orgPath().value());
            }
            if (!a.tenantId().value().equals(target.tenantId().value())) {
                throw new DomainRuleViolation("A1",
                        "祖先跨租户，拒绝派生有效状态: " + a.id().value());
            }
            if (a.status() == OrgStatus.DISABLED) {
                disabledAncestors.add(a.id().value());
            }
        }
        return EffectiveOrgStatus.derive(target.status(), disabledAncestors);
    }

    /** R1 结构层前置判定：有效停用节点不得挂载新子组织（A20 节点合法性） */
    public EffectiveOrgStatus assertCanAttachChild(EffectiveOrgStatus parentEffective) {
        Objects.requireNonNull(parentEffective, "parentEffective 不能为空");
        if (parentEffective.isDisabled()) {
            throw new DomainRuleViolation("A20",
                    "有效停用组织（含祖先链停用）不得挂载新子组织: " + parentEffective.reason());
        }
        return parentEffective;
    }

    /** R1 结构层前置判定：有效停用节点不得作为子树移动的目标父节点（A20 节点合法性） */
    public EffectiveOrgStatus assertCanMoveInto(EffectiveOrgStatus newParentEffective) {
        Objects.requireNonNull(newParentEffective, "newParentEffective 不能为空");
        if (newParentEffective.isDisabled()) {
            throw new DomainRuleViolation("A20",
                    "有效停用组织（含祖先链停用）不得作为移动目标父节点: "
                            + newParentEffective.reason());
        }
        return newParentEffective;
    }
}
