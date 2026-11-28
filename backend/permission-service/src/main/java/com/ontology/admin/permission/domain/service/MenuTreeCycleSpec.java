package com.ontology.admin.permission.domain.service;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.permission.domain.model.menu.Menu;
import com.ontology.admin.permission.domain.model.shared.MenuId;
import com.ontology.admin.permission.domain.model.shared.TenantId;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 菜单单父树防环规约（建模文档 §3 不变量）。
 *
 * 本体待补号：建模文档把「单父树无环」列为不变量但未分配 A 编号，
 * 本实现暂归入 A5 约束族（菜单结构），同租户校验归 A1；
 * 建议本体 V2.1 补一条显式公理，代码届时只需替换 axiom 字符串。
 */
public final class MenuTreeCycleSpec {

    public void assertNoCycle(List<Menu> tree, MenuId movingId,
                              String newParentId, TenantId tenantId) {
        if (newParentId == null || newParentId.isBlank()) {
            return;                       // 移到根节点，不可能成环
        }
        if (newParentId.equals(movingId.value())) {
            throw new DomainRuleViolation("A5", "菜单不得成为自身的父节点: " + movingId);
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
                throw new DomainRuleViolation("A5", "菜单树存在历史环，数据损坏: " + cursor);
            }
            if (cursor.equals(movingId.value())) {
                throw new DomainRuleViolation("A5",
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
