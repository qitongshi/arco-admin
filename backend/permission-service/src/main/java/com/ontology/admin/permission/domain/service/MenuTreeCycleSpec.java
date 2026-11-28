package com.ontology.admin.permission.domain.service;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.permission.domain.model.menu.Menu;
import com.ontology.admin.permission.domain.model.shared.MenuId;
import com.ontology.admin.permission.domain.model.shared.TenantId;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 菜单单父树防环规约（**本体 A20** / 建模文档 §3 不变量）。
 *
 * 【V2.3 公理归位】本体已补 A20，菜单自父 / 历史环 / 移动成环 3 处判定统一携带 A20；
 * 原「暂归 A5 约束族、待 V2.1 补号」的历史注释删除。
 *
 * 【A20 根约束分层】菜单树允许多个顶级节点，故下式对空 newParentId 直接放行是合法行为；
 * 组织树按 A20 要求每租户唯一根，禁止这样做（见 OrgTreeService），二者不得复用同一实现。
 * 边界：父菜单不存在 / 跨租户仍归 A1，不改挂 A20。
 */
public final class MenuTreeCycleSpec {

    public void assertNoCycle(List<Menu> tree, MenuId movingId,
                              String newParentId, TenantId tenantId) {
        if (newParentId == null || newParentId.isBlank()) {
            return;                       // 移到根节点，不可能成环
        }
        if (newParentId.equals(movingId.value())) {
            throw new DomainRuleViolation("A20", "菜单不得成为自身的父节点: " + movingId);
        }

        Menu parent = tree.stream()
                .filter(m -> newParentId.equals(m.id().value()))
                .findFirst()
                .orElseThrow(() -> new DomainRuleViolation("A1",
                        "父菜单不存在或不属于本租户: " + newParentId));
        tenantId.assertAccessible(parent.tenantId());

        Set<String> visited = new HashSet<>();
        String cursor = parent.parentId();
        while (cursor != null && !cursor.isBlank()) {
            if (!visited.add(cursor)) {
                throw new DomainRuleViolation("A20", "菜单树存在历史环，数据损坏: " + cursor);
            }
            if (cursor.equals(movingId.value())) {
                throw new DomainRuleViolation("A20",
                        "移动后菜单树成环: " + movingId + " -> " + newParentId);
            }
            final String current = cursor;
            cursor = tree.stream()
                    .filter(m -> current.equals(m.id().value()))
                    .map(Menu::parentId)
                    .findFirst()
                    .orElse(null);
        }
    }
}
