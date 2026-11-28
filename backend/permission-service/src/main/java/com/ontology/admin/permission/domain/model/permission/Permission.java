package com.ontology.admin.permission.domain.model.permission;

import com.ontology.admin.common.domain.AggregateRoot;
import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.permission.domain.event.PermissionEvents;
import com.ontology.admin.permission.domain.model.shared.PermKey;
import com.ontology.admin.permission.domain.model.shared.PermType;
import com.ontology.admin.permission.domain.model.shared.PermissionId;
import com.ontology.admin.permission.domain.model.shared.TenantId;
import com.ontology.admin.permission.domain.service.Ports;

import java.time.Instant;
import java.util.Objects;

/** Permission 聚合根（本体 §3，与 Menu 分离；permKey 全局唯一）。 */
public final class Permission extends AggregateRoot<PermissionId> {

    private final PermKey permKey;
    private final PermType permType;
    private String permName;
    private boolean deleted;

    private Permission(PermissionId id, PermKey permKey, PermType permType,
                       String permName, boolean deleted) {
        super(id);
        this.permKey = Objects.requireNonNull(permKey);
        this.permType = Objects.requireNonNull(permType);
        this.permName = Objects.requireNonNull(permName);
        this.deleted = deleted;
    }

    public static Permission register(PermissionId id, PermKey permKey,
                                      PermType permType, String permName) {
        Permission permission = new Permission(id, permKey, permType, permName, false);
        permission.registerEvent(new PermissionEvents.PermissionCreated(
                id.value(), permKey.value(), Instant.now()));
        return permission;
    }

    public static Permission restore(PermissionId id, PermKey permKey, PermType permType,
                                     String permName, boolean deleted, long version) {
        Permission permission = new Permission(id, permKey, permType, permName, deleted);
        permission.restoreVersion(version);
        return permission;
    }

    /** A5：被菜单展示绑定的权限项不得删除，否则菜单派生会出现悬空绑定 */
    public void markDeleted(TenantId callerTenantId, Ports.PermissionReferencePort referencePort) {
        if (deleted) {
            return;
        }
        if (referencePort.isReferencedByMenu(permKey, callerTenantId)) {
            throw new DomainRuleViolation("A5",
                    "权限项仍被菜单展示绑定，禁止删除: " + permKey);
        }
        this.deleted = true;
        registerEvent(new PermissionEvents.PermissionDeleted(
                id().value(), permKey.value(), Instant.now()));
    }

    public void rename(String name) {
        this.permName = Objects.requireNonNull(name);
    }

    public PermKey permKey() { return permKey; }
    public PermType permType() { return permType; }
    public String permName() { return permName; }
    public boolean deleted() { return deleted; }
}
