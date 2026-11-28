package com.ontology.admin.org.domain.service;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.org.domain.model.Organization;

/**
 * 组织单父树防环规约（**本体 A20** / 建模文档 §4 不变量）。
 *
 * 【与菜单树的差异】MenuTreeCycleSpec 靠 parentId 逐层回溯，O(树高)；
 * 组织树持有物化路径 OrgPath，直接用「新父路径是否落在被移动节点子树内」前缀判定，O(1)。
 *
 * 【V2.3 公理归位】本体已补 A20（单父 / 无环 / 唯一根 / 物化路径完整性），
 * 本规约 4 处判定统一携带 A20；原「暂归 A5、待 V2.1 补号」的历史注释删除。
 * 边界：同租户校验仍归 A1，平台哨兵仍归 A15，本规约不覆盖。
 */
public final class OrgTreeCycleSpec {

    /**
     * @param moving    被移动节点及其整棵子树
     * @param newParent 目标新父节点（null 表示移到根，但组织树不允许无父根，故禁止）
     */
    public void assertNoCycle(Organization moving, Organization newParent) {
        if (newParent == null) {
            throw new DomainRuleViolation("A20",
                    "组织树必须有且仅有一个根，禁止把节点移出树成为新根");
        }
        if (newParent.id().equals(moving.id())) {
            throw new DomainRuleViolation("A20",
                    "组织不得成为自身的父节点: " + moving.id().value());
        }
        // 关键：新父若落在 moving 的子树内（含自身），移动后必然成环
        if (moving.orgPath().contains(newParent.orgPath())) {
            throw new DomainRuleViolation("A20",
                    "移动后组织树成环: " + moving.id().value()
                            + " (" + moving.orgPath().value() + ") -> "
                            + newParent.id().value() + " (" + newParent.orgPath().value() + ")");
        }
        // 历史脏数据自检：新父自身路径不得含重复段（自环痕迹）
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (String seg : newParent.orgPath().segments()) {
            if (!seen.add(seg)) {
                throw new DomainRuleViolation("A20",
                        "目标父节点路径存在重复段，数据损坏: " + newParent.orgPath().value());
            }
        }
    }
}
