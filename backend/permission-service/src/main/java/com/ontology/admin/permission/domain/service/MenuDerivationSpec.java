package com.ontology.admin.permission.domain.service;

import com.ontology.admin.permission.domain.model.menu.Menu;
import com.ontology.admin.permission.domain.model.shared.MenuId;
import com.ontology.admin.permission.domain.model.shared.PermKey;

import java.util.*;

/**
 * MenuDerivationSpec —— A5 角色可见菜单派生（V2.0 裁决 1/5：derived，不存储 Role↔Menu）。
 *
 * 派生规则：
 *  1. permKey 为空 ∧ visible=true ∧ enabled → 全员可见；
 *  2. permKey 非空 → 仅当权限并集包含该 permKey 时可见；
 *  3. 目录节点按子节点反推可见性（任一子节点可见则目录可见）；
 *  4. A5 明确：本派生只影响前端展示，不参与鉴权判定。
 */
public final class MenuDerivationSpec {

    /** 单个节点的直接可见性（不含子节点反推） */
    public boolean isDirectlyVisible(Menu menu, Set<PermKey> granted) {
        if (menu == null || !menu.enabled() || !menu.visible()) {
            return false;
        }
        if (menu.isPubliclyVisible()) {
            return true;
        }
        return menu.permKey() != null && granted.contains(menu.permKey());
    }

    /** 在整棵树上派生可见菜单，按 sortOrder 稳定排序 */
    public List<Menu> deriveVisibleMenus(Set<PermKey> granted, List<Menu> tree) {
        Objects.requireNonNull(tree, "menu tree 不能为空");
        Set<PermKey> keys = granted == null ? Set.of() : Set.copyOf(granted);

        Map<String, List<Menu>> childrenByParent = new HashMap<>();
        for (Menu menu : tree) {
            String parent = menu.parentId() == null ? "" : menu.parentId();
            childrenByParent.computeIfAbsent(parent, k -> new ArrayList<>()).add(menu);
        }

        // 迭代收敛，避免递归栈溢出与历史环导致的死循环
        Set<String> visibleIds = new HashSet<>();
        for (Menu menu : tree) {
            if (isDirectlyVisible(menu, keys)) {
                visibleIds.add(menu.id().value());
            }
        }
        boolean changed;
        do {
            changed = false;
            for (Menu menu : tree) {
                if (visibleIds.contains(menu.id().value())) {
                    continue;
                }
                List<Menu> children = childrenByParent.getOrDefault(menu.id().value(), List.of());
                if (children.stream().anyMatch(c -> visibleIds.contains(c.id().value()))) {
                    visibleIds.add(menu.id().value());
                    changed = true;
                }
            }
        } while (changed);

        List<Menu> result = new ArrayList<>();
        for (Menu menu : tree) {
            if (visibleIds.contains(menu.id().value())) {
                result.add(menu);
            }
        }
        result.sort(Comparator.comparingInt(Menu::sortOrder)
                .thenComparing(m -> m.id().value()));
        return List.copyOf(result);
    }

    /** 便于上层只取 ID 集合 */
    public Set<MenuId> visibleIds(Set<PermKey> granted, List<Menu> tree) {
        return deriveVisibleMenus(granted, tree).stream()
                .map(Menu::id)
                .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
    }
}
