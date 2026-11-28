package com.ontology.admin.permission.domain.model.menu;

import com.ontology.admin.common.domain.AggregateRoot;
import com.ontology.admin.permission.domain.event.PermissionEvents;
import com.ontology.admin.permission.domain.model.shared.MenuId;
import com.ontology.admin.permission.domain.model.shared.PermKey;
import com.ontology.admin.permission.domain.model.shared.TenantId;
import com.ontology.admin.permission.domain.service.MenuTreeCycleSpec;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Menu 聚合根（本体 A5）。
 *
 * 关键约束：角色可见菜单是 derived，Menu 不持有任何 Role 关联；
 * permKey 仅作展示绑定，不参与按钮级鉴权（鉴权只看 Role∩Permission 并集）。
 */
public final class Menu extends AggregateRoot<MenuId> {

    private final TenantId tenantId;
    private String parentId;          // 可空 = 根节点（单父树）
    private String menuName;
    private String routePath;
    private String componentPath;
    private PermKey permKey;          // 可空 = 全员可见
    private int sortOrder;
    private boolean visible;
    private boolean enabled;

    private Menu(MenuId id, TenantId tenantId, String parentId, String menuName,
                 String routePath, String componentPath, PermKey permKey,
                 int sortOrder, boolean visible, boolean enabled) {
        super(id);
        this.tenantId = Objects.requireNonNull(tenantId);
        this.parentId = parentId;
        this.menuName = Objects.requireNonNull(menuName);
        this.routePath = routePath;
        this.componentPath = componentPath;
        this.permKey = permKey;
        this.sortOrder = sortOrder;
        this.visible = visible;
        this.enabled = enabled;
    }

    public static Menu create(MenuId id, TenantId tenantId, String parentId,
                              String menuName, String routePath, String componentPath,
                              PermKey permKey, int sortOrder, boolean visible) {
        return new Menu(id, tenantId, parentId, menuName, routePath, componentPath,
                permKey, sortOrder, visible, true);
    }

    /** infrastructure 从持久化重建聚合 */
    public static Menu restore(MenuId id, TenantId tenantId, String parentId,
                               String menuName, String routePath, String componentPath,
                               PermKey permKey, int sortOrder, boolean visible,
                               boolean enabled, long version) {
        Menu menu = new Menu(id, tenantId, parentId, menuName, routePath,
                componentPath, permKey, sortOrder, visible, enabled);
        menu.restoreVersion(version);
        return menu;
    }

    /** A20 / A1：移动父节点前校验单父树无环（A20）与同租户（A1） */
    public void moveTo(String newParentId, List<Menu> tree, MenuTreeCycleSpec cycleSpec) {
        cycleSpec.assertNoCycle(tree, id(), newParentId, tenantId);
        this.parentId = newParentId;
        registerEvent(new PermissionEvents.MenuTreeChanged(
                tenantId.value(), Set.of(id().value()), Instant.now()));
    }

    /** A5 本义（V2.3 保留）：permKey 仅展示绑定；绑定/解绑不改变鉴权口径 */
    public void bindPermKey(PermKey key) {
        this.permKey = key;
        registerEvent(new PermissionEvents.MenuTreeChanged(
                tenantId.value(), Set.of(id().value()), Instant.now()));
    }

    public void unbindPermKey() {
        this.permKey = null;
        registerEvent(new PermissionEvents.MenuTreeChanged(
                tenantId.value(), Set.of(id().value()), Instant.now()));
    }

    public void show() { this.visible = true; }
    public void hide() { this.visible = false; }
    public void disable() { this.enabled = false; }
    public void enable() { this.enabled = true; }

    /** A5 派生规则：permKey 为空 ∧ visible=true → 全员可见 */
    public boolean isPubliclyVisible() {
        return permKey == null && visible && enabled;
    }

    public boolean requiresPermission() {
        return permKey != null;
    }

    public TenantId tenantId() { return tenantId; }
    public String parentId() { return parentId; }
    public String menuName() { return menuName; }
    public String routePath() { return routePath; }
    public String componentPath() { return componentPath; }
    public PermKey permKey() { return permKey; }
    public int sortOrder() { return sortOrder; }
    public boolean visible() { return visible; }
    public boolean enabled() { return enabled; }
}
