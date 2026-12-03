package com.ontology.admin.permission.domain.repository;

import com.ontology.admin.common.domain.Repository;
import com.ontology.admin.permission.domain.model.menu.Menu;
import com.ontology.admin.permission.domain.model.permission.Permission;
import com.ontology.admin.permission.domain.model.role.Role;
import com.ontology.admin.permission.domain.model.role.RoleAssignment;
import com.ontology.admin.permission.domain.model.shared.MenuId;
import com.ontology.admin.permission.domain.model.shared.PermKey;
import com.ontology.admin.permission.domain.model.shared.PermissionId;
import com.ontology.admin.permission.domain.model.shared.RoleId;
import com.ontology.admin.permission.domain.model.shared.RoleKey;
import com.ontology.admin.permission.domain.model.shared.UserId;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Permission 上下文仓储契约（按聚合边界存取，不是表映射 DAO）。 */
public final class PermissionRepositories {

    private PermissionRepositories() {}

    public interface RoleRepository extends Repository<Role, RoleId> {
        Optional<Role> findByRoleKey(RoleKey roleKey);

        List<Role> findAll();

        List<Role> findAllById(Collection<RoleId> ids);
    }

    /** 以 UserId 为聚合 ID：一个成员一个 RoleAssignment 聚合 */
    public interface RoleAssignmentRepository extends Repository<RoleAssignment, UserId> {
    }

    public interface PermissionRepository extends Repository<Permission, PermissionId> {
        Optional<Permission> findByPermKey(PermKey permKey);
    }

    public interface MenuRepository extends Repository<Menu, MenuId> {
        List<Menu> findTree();
    }
}
