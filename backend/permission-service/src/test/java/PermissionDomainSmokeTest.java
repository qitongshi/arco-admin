import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.permission.domain.event.PermissionEvents;
import com.ontology.admin.permission.domain.model.menu.Menu;
import com.ontology.admin.permission.domain.model.permission.Permission;
import com.ontology.admin.permission.domain.model.role.Role;
import com.ontology.admin.permission.domain.model.role.RoleAssignment;
import com.ontology.admin.permission.domain.model.shared.*;
import com.ontology.admin.permission.domain.repository.PermissionRepositories;
import com.ontology.admin.permission.domain.service.*;

import java.time.Instant;
import java.util.*;

/**
 * permission-service domain 层冒烟测试（纯 main，不依赖 JUnit / Spring）。
 * 覆盖 A1 / A3 / A4-1 / A4-2 / A5 / A6 / A7 / A15 / A16 / A17 / **A20**。
 * 【V2.3】菜单防环期望 axiom 由 A5 改挂 A20；菜单派生与「被菜单绑定禁删」仍是 A5 本义，保持不变。
 */
public final class PermissionDomainSmokeTest {

    private static int passed = 0;

    public static void main(String[] args) {
        TenantId platform = TenantId.platform();
        TenantId t1 = new TenantId("T1");
        TenantId t2 = new TenantId("T2");

        // ---------- 值对象与 A1 / A15 ----------
        expectViolation("A1 跨租户访问被拒", "A1", () -> t1.assertAccessible(t2));
        expectViolation("A15 平台域不得访问真实租户数据", "A15", () -> platform.assertAccessible(t1));
        check("同租户访问放行", safe(() -> t1.assertAccessible(t1)));
        check("平台域访问平台域放行", safe(() -> platform.assertAccessible(platform)));
        expectViolation("permKey 格式校验", "",
                () -> new PermKey("System:User:Create"));
        check("permKey 合法格式通过", "system:user:create".equals(new PermKey("system:user:create").value()));
        expectViolation("roleKey 格式校验", "",
                () -> new RoleKey("A-B"));

        // ---------- A4-1 / A4-2 三员角色构造 ----------
        expectViolation("A4-1 adminDutyType 与 dutyScope 必须成对", "A4-1",
                () -> newRoleCtor(new RoleId("R-bad"), t1, new RoleKey("bad_role"), "坏角色",
                        AdminDutyType.SYS_ADMIN, null, false));
        expectViolation("A15 履职域与租户域不一致被拒", "A15",
                () -> Role.createBuiltInDuty(new RoleId("R-bad2"), t1,
                        new RoleKey("bad_duty"), "坏三员",
                        AdminDutyType.SYS_ADMIN, DutyScope.PLATFORM));

        Role platformSec = Role.createBuiltInDuty(new RoleId("R-PS"), platform,
                new RoleKey("platform_sec_admin"), "平台安全管理员",
                AdminDutyType.SEC_ADMIN, DutyScope.PLATFORM);
        Role platformAudit = Role.createBuiltInDuty(new RoleId("R-PA"), platform,
                new RoleKey("platform_audit_admin"), "平台审计管理员",
                AdminDutyType.AUDIT_ADMIN, DutyScope.PLATFORM);
        Role platformSys = Role.createBuiltInDuty(new RoleId("R-PY"), platform,
                new RoleKey("platform_sys_admin"), "平台系统管理员",
                AdminDutyType.SYS_ADMIN, DutyScope.PLATFORM);
        check("A4-2 平台三员角色 builtIn=true", platformSec.isBuiltIn() && platformAudit.isBuiltIn());

        // ---------- A17 审计权限源头约束 ----------
        expectViolation("A17 SYS_ADMIN 不得被授予审计读权限", "A17",
                () -> platformSys.assignPermission(AuditPermKeys.LOG_READ));
        expectViolation("A17 SEC_ADMIN 不得被授予审计导出权限", "A17",
                () -> platformSec.assignPermission(AuditPermKeys.LOG_EXPORT));
        expectViolation("A17 普通角色不得被授予审计权限", "A17",
                () -> Role.createCustom(new RoleId("R-C"), t1, new RoleKey("custom_role"), "普通角色")
                        .assignPermission(AuditPermKeys.LOG_ARCHIVE));
        platformAudit.assignPermission(AuditPermKeys.LOG_READ);
        check("A17 AUDIT_ADMIN 可持有审计读权限",
                platformAudit.hasPermission(AuditPermKeys.LOG_READ));

        // ---------- A7 内置角色保护 / A6 规则一致性 ----------
        BuiltInRoleProtectSpec protectSpec = new BuiltInRoleProtectSpec();
        expectViolation("A7 内置角色禁止改 roleKey", "A7",
                () -> platformSec.changeRoleKey(new RoleKey("hacked_key"), protectSpec));
        expectViolation("A7 内置角色禁止物理删除", "A7",
                () -> platformSec.assertDeletable(protectSpec));
        check("A7 内置角色允许停用", safe(() -> platformSys.disable()));
        DataScopeRuleConsistencySpec consistencySpec = new DataScopeRuleConsistencySpec();
        expectViolation("A6 CUSTOM 缺 customOrgIds 被拒", "A6",
                () -> cloneCustomRole().setDataScope(DataScopeType.CUSTOM, Set.of(), consistencySpec));
        expectViolation("A6 SELF 携带 customOrgIds 被拒", "A6",
                () -> cloneCustomRole().setDataScope(DataScopeType.SELF, Set.of("5"), consistencySpec));
        check("A6 默认 dataScope = SELF", cloneCustomRole().dataScope() == DataScopeType.SELF);

        Role scoped = cloneCustomRole();
        scoped.setDataScope(DataScopeType.CUSTOM, Set.of("5", "12"), consistencySpec);
        check("A6 CUSTOM 规则落聚合内", scoped.dataScopeRule() != null
                && scoped.dataScopeRule().customOrgIds().size() == 2);
        check("A6 变更发出 DataScopeChanged",
                scoped.peekDomainEvents().stream().anyMatch(e -> e instanceof PermissionEvents.DataScopeChanged));

        // ---------- 权限变更事件 ----------
        Role permRole = cloneCustomRole();
        permRole.applyPermissions(Set.of(new PermKey("system:user:create"), new PermKey("system:user:read")));
        permRole.applyPermissions(Set.of(new PermKey("system:user:read"), new PermKey("system:user:delete")));
        long assignEvents = permRole.peekDomainEvents().stream()
                .filter(e -> e instanceof PermissionEvents.RolePermissionAssigned).count();
        check("A3 两次勾选产生 2 条 RolePermissionAssigned", assignEvents == 2);
        PermissionEvents.RolePermissionAssigned last = (PermissionEvents.RolePermissionAssigned)
                permRole.peekDomainEvents().stream()
                        .filter(e -> e instanceof PermissionEvents.RolePermissionAssigned)
                        .reduce((a, b) -> b).orElseThrow();
        check("A3 事件携带 added/removed 增量",
                last.addedPermKeys().contains("system:user:delete")
                        && last.removedPermKeys().contains("system:user:create"));
        check("A3 removed 项确实从聚合移除",
                !permRole.hasPermission(new PermKey("system:user:create")));

        // ---------- A5 菜单与派生 ----------
        Menu root = Menu.create(new MenuId("M1"), t1, null, "系统管理", "/system", "Layout",
                null, 1, true);
        Menu leafPublic = Menu.create(new MenuId("M2"), t1, "M1", "首页", "/home", "Home",
                null, 2, true);
        Menu leafProtected = Menu.create(new MenuId("M3"), t1, "M1", "用户管理", "/user", "User",
                new PermKey("system:user:read"), 3, true);
        Menu leafOther = Menu.create(new MenuId("M4"), t1, "M1", "审计日志", "/audit", "Audit",
                new PermKey("audit:log:read"), 4, true);
        List<Menu> tree = List.of(root, leafPublic, leafProtected, leafOther);

        MenuDerivationSpec derivation = new MenuDerivationSpec();
        check("A5 permKey 为空且 visible 时全员可见", leafPublic.isPubliclyVisible());
        check("A5 permKey 非空时要求权限", !leafProtected.isPubliclyVisible());
        List<Menu> visible = derivation.deriveVisibleMenus(
                Set.of(new PermKey("system:user:read")), tree);
        check("A5 派生：受保护菜单因权限命中可见", visible.contains(leafProtected));
        check("A5 派生：未授权菜单不可见", !visible.contains(leafOther));
        check("A5 派生：目录节点按子节点反推可见", visible.contains(root));
        check("A5 派生：不存储 Role↔Menu 关系（纯计算）",
                derivation.deriveVisibleMenus(Set.of(), tree).contains(leafPublic));

        MenuTreeCycleSpec cycleSpec = new MenuTreeCycleSpec();
        expectViolation("A20 菜单不能成为自身父节点", "A20",
                () -> leafProtected.moveTo("M3", tree, cycleSpec));
        expectViolation("A20 菜单移动后成环被拒", "A20",
                () -> root.moveTo("M3", tree, cycleSpec));
        expectViolation("A1 父菜单必须是同租户", "A1",
                () -> leafPublic.moveTo("M-FOREIGN", tree, cycleSpec));
        // A20 根约束分层：菜单树允许多个顶级节点（组织树按 A20 要求每租户唯一根）
        check("A20 菜单树允许多个顶级节点（与组织树唯一根不同）",
                safe(() -> leafPublic.moveTo(null, tree, cycleSpec)));

        // ---------- A5 权限删除引用检查 ----------
        Permission perm = Permission.register(new PermissionId("P1"),
                new PermKey("system:user:read"), PermType.API, "用户读");
        check("权限注册发出 PermissionCreated",
                perm.peekDomainEvents().stream().anyMatch(e -> e instanceof PermissionEvents.PermissionCreated));
        Ports.PermissionReferencePort referenced = (key, tenant) -> true;
        Ports.PermissionReferencePort notReferenced = (key, tenant) -> false;
        expectViolation("A5 仍被菜单绑定的权限禁止删除", "A5",
                () -> perm.markDeleted(t1, referenced));
        perm.markDeleted(t1, notReferenced);
        check("A5 无引用时删除并发出 PermissionDeleted", perm.deleted()
                && perm.peekDomainEvents().stream().anyMatch(e -> e instanceof PermissionEvents.PermissionDeleted));

        // ---------- 仓储 / 端口桩 ----------
        InMemoryRoleRepository roleRepo = new InMemoryRoleRepository();
        InMemoryAssignmentRepository assignmentRepo = new InMemoryAssignmentRepository();
        MutableTenantStatus tenantStatus = new MutableTenantStatus();
        MutableDutyAssignment dutyAssignment = new MutableDutyAssignment();
        OrgTreePortStub orgTree = new OrgTreePortStub();
        DutySeparationMatrix matrix = DutySeparationMatrix.platformDefault();
        DutySeparationSpec dutySpec = new DutySeparationSpec(matrix, dutyAssignment);
        PermissionGrantSpec grantSpec = new PermissionGrantSpec(assignmentRepo, roleRepo, tenantStatus);
        DataScopeResolver dataScope = new DataScopeResolver(grantSpec, orgTree);

        // ---------- A1 / A15 / A16 授权 ----------
        RoleAssignment tenantMember = RoleAssignment.create(new UserId("U1"), t1);
        expectViolation("A1 租户成员不得被授予平台角色", "A1",
                () -> tenantMember.grant(platformSec, dutySpec));
        RoleAssignment platformMember = RoleAssignment.create(new UserId("U0"), platform);
        expectViolation("A15 平台域成员不得被授予真实租户角色", "A15",
                () -> platformMember.grant(cloneCustomRole(), dutySpec));

        Role tenantSec = Role.createBuiltInDuty(new RoleId("R-TS"), t1,
                new RoleKey("tenant_sec_admin"), "租户安全管理员",
                AdminDutyType.SEC_ADMIN, DutyScope.TENANT);
        Role tenantAudit = Role.createBuiltInDuty(new RoleId("R-TA"), t1,
                new RoleKey("tenant_audit_admin"), "租户审计管理员",
                AdminDutyType.AUDIT_ADMIN, DutyScope.TENANT);
        Role tenantSys = Role.createBuiltInDuty(new RoleId("R-TY"), t1,
                new RoleKey("tenant_sys_admin"), "租户系统管理员",
                AdminDutyType.SYS_ADMIN, DutyScope.TENANT);

        dutyAssignment.heldPlatform.add(AdminDutyType.SYS_ADMIN);
        expectViolation("A16 平台层静态互斥：同一自然人不得持两员", "A16",
                () -> platformMember.grant(platformSec, dutySpec));
        dutyAssignment.heldPlatform.clear();

        dutyAssignment.heldTenant.add(AdminDutyType.SEC_ADMIN);
        dutyAssignment.approved = false;
        expectViolation("A16 租户层兼任未审批被拒", "A16",
                () -> tenantMember.grant(tenantAudit, dutySpec));
        dutyAssignment.approved = true;
        check("A16 租户层兼任已审批放行", safe(() -> tenantMember.grant(tenantAudit, dutySpec)));
        check("A16 授权成功发出 RoleGranted",
                tenantMember.peekDomainEvents().stream().anyMatch(e -> e instanceof PermissionEvents.RoleGranted));
        tenantMember.revoke(tenantAudit.id());
        check("A3 撤销发出 RoleRevoked",
                tenantMember.peekDomainEvents().stream().anyMatch(e -> e instanceof PermissionEvents.RoleRevoked));

        // ---------- V2.8 / C07：A16 映射不可用 fail-closed ----------
        DutySeparationSpec closedSpec = new DutySeparationSpec(matrix, new MappingUnavailableDutyAssignment());
        expectViolation("V2.8 映射不可用：平台层授权被阻断(A16)", "A16",
                () -> RoleAssignment.create(new UserId("U-C1"), platform).grant(platformSec, closedSpec));
        expectViolation("V2.8 映射不可用：租户层授权被阻断(A16)", "A16",
                () -> RoleAssignment.create(new UserId("U-C2"), t1).grant(tenantAudit, closedSpec));
        expectViolation("V2.8 映射不可用：conflictDuties 不返回空集(A16)", "A16",
                () -> closedSpec.conflictDuties("U-C3", t1, DutyScope.TENANT, AdminDutyType.SYS_ADMIN));
        check("V2.8 正常空集仍表示「确实无职责」并放行",
                safe(() -> new DutySeparationSpec(matrix, new MutableDutyAssignment())
                        .assertGrantAllowed("U-C4", t1, DutyScope.TENANT, AdminDutyType.SYS_ADMIN)));
        RoleAssignment blocked = RoleAssignment.create(new UserId("U-C5"), platform);
        try {
            blocked.grant(platformSec, closedSpec);
        } catch (DomainRuleViolation ignored) {
            // 预期：映射不可用阻断授权
        }
        check("V2.8 授权被阻断时不产生 RoleGranted",
                blocked.peekDomainEvents().stream()
                        .noneMatch(e -> e instanceof PermissionEvents.RoleGranted));
        PermissionEvents.DutyConflictRejected mappingMiss = new PermissionEvents.DutyConflictRejected(
                "U-C1", "T1", "PLATFORM", Set.of(), Instant.now());
        check("V2.8 映射不可用留痕：空集 conflictDuties 合法",
                ((Set<?>) mappingMiss.payload().get("conflictDuties")).isEmpty());
        check("V2.8 事件载荷字段不变（仍 3 键、无 reason）",
                mappingMiss.payload().size() == 3 && !mappingMiss.payload().containsKey("reason"));
        check("V2.8 DutyAssignmentPort 方法签名不变（仍 2 个方法）",
                Ports.DutyAssignmentPort.class.getDeclaredMethods().length == 2);
        check("V2.8 DutyConflictRejected 组件不变（仍 5 个）",
                PermissionEvents.DutyConflictRejected.class.getRecordComponents().length == 5);

        // ---------- A3 权限并集 ----------
        Role r1 = cloneCustomRole("R-1", "role_1");
        r1.assignPermission(new PermKey("system:user:read"));
        Role r2 = cloneCustomRole("R-2", "role_2");
        r2.assignPermission(new PermKey("system:user:read"));
        r2.assignPermission(new PermKey("system:user:create"));
        Role r3 = cloneCustomRole("R-3", "role_3");
        r3.assignPermission(new PermKey("system:user:delete"));
        roleRepo.put(r1); roleRepo.put(r2); roleRepo.put(r3);

        RoleAssignment a1 = RoleAssignment.create(new UserId("U1"), t1);
        a1.grant(r1, dutySpec);
        a1.grant(r2, dutySpec);
        a1.grant(r3, dutySpec);
        r3.disable();                       // 授权后停用，验证 A3 不并入停用角色权限
        assignmentRepo.put(a1);

        Set<PermKey> union = grantSpec.collect("U1", t1);
        check("A3 并集去重（read 只出现一次）", union.size() == 2);
        check("A3 并集含 read/create", union.contains(new PermKey("system:user:read"))
                && union.contains(new PermKey("system:user:create")));
        check("A3 停用角色的权限不并入", !union.contains(new PermKey("system:user:delete")));
        check("A3 has() 判定走领域服务", grantSpec.has("U1", t1, new PermKey("system:user:create"))
                && !grantSpec.has("U1", t1, new PermKey("system:user:delete")));
        tenantStatus.active = false;
        check("A3 租户停用/过期 → 空集（fail-closed）", grantSpec.collect("U1", t1).isEmpty());
        tenantStatus.active = true;

        // A16 三参版本：三员角色按 activeDuty 收窄
        tenantSec.assignPermission(new PermKey("system:role:grant"));
        tenantSys.assignPermission(new PermKey("system:tenant:create"));
        roleRepo.put(tenantSec); roleRepo.put(tenantSys);
        RoleAssignment a2 = RoleAssignment.create(new UserId("U2"), t1);
        dutyAssignment.heldTenant.clear();
        dutyAssignment.approved = true;
        a2.grant(tenantSec, dutySpec);
        dutyAssignment.heldTenant.add(AdminDutyType.SEC_ADMIN);
        a2.grant(tenantSys, dutySpec);
        assignmentRepo.put(a2);
        Set<PermKey> narrowed = grantSpec.collect("U2", t1, AdminDutyType.SEC_ADMIN);
        check("A16 三参并集只含当前激活履职角色的权限",
                narrowed.contains(new PermKey("system:role:grant"))
                        && !narrowed.contains(new PermKey("system:tenant:create")));
        check("A16 两参版本为全量潜在权限",
                grantSpec.collect("U2", t1).contains(new PermKey("system:tenant:create")));

        // ---------- A6 数据范围（P0-1 核心回归） ----------
        RoleAssignment noRole = RoleAssignment.create(new UserId("U9"), t1);
        assignmentRepo.put(noRole);
        DataScopeDecision noRoleDecision = dataScope.resolve("U9", t1);
        check("A6 无任何规则 → 最小权限「仅本人」", noRoleDecision.isSelfOnly());
        check("A6 SELF 能看自己", noRoleDecision.canSee("U9", "5"));
        check("A6 SELF 不能看同组织他人（P0-1 回归：不得退化为 DEPT）",
                !noRoleDecision.canSee("U8", "5"));

        Role selfRole = cloneCustomRole("R-SELF", "role_self");
        selfRole.setDataScope(DataScopeType.SELF, Set.of(), consistencySpec);
        Role deptRole = cloneCustomRole("R-DEPT", "role_dept");
        deptRole.setDataScope(DataScopeType.DEPT, Set.of(), consistencySpec);
        Role treeRole = cloneCustomRole("R-TREE", "role_tree");
        treeRole.setDataScope(DataScopeType.DEPT_AND_CHILD, Set.of(), consistencySpec);
        Role customRole = cloneCustomRole("R-CUSTOM", "role_custom");
        customRole.setDataScope(DataScopeType.CUSTOM, Set.of("5", "FOREIGN"), consistencySpec);
        Role allRole = cloneCustomRole("R-ALL", "role_all");
        allRole.setDataScope(DataScopeType.ALL, Set.of(), consistencySpec);
        roleRepo.put(selfRole); roleRepo.put(deptRole); roleRepo.put(treeRole);
        roleRepo.put(customRole); roleRepo.put(allRole);

        check("A6 显式 SELF 角色仍是仅本人",
                resolveWith(dataScope, assignmentRepo, "U-SELF", selfRole, t1).canSee("U-SELF", "5")
                        && !resolveWith(dataScope, assignmentRepo, "U-SELF", selfRole, t1).canSee("U-X", "5"));
        check("A6 DEPT = 主属组织",
                resolveWith(dataScope, assignmentRepo, "U-DEPT", deptRole, t1).canSee("U-X", "5")
                        && !resolveWith(dataScope, assignmentRepo, "U-DEPT", deptRole, t1).canSee("U-X", "12"));
        check("A6 DEPT_AND_CHILD 按 OrgPath 展开子树",
                resolveWith(dataScope, assignmentRepo, "U-TREE", treeRole, t1).canSee("U-X", "12"));
        check("A6 CUSTOM 跨租户 orgId 被 A1 过滤",
                !resolveWith(dataScope, assignmentRepo, "U-CUSTOM", customRole, t1)
                        .visibleOrgIds().contains("FOREIGN"));
        check("A6 ALL 放行全部",
                resolveWith(dataScope, assignmentRepo, "U-ALL", allRole, t1).canSee("U-X", "999"));
        check("A6 多角色合并取并集（ALL 短路）",
                DataScopeDecision.merge(List.of(
                        DataScopeDecision.self("U1"),
                        DataScopeDecision.orgs(Set.of("5")),
                        DataScopeDecision.all()), "U1").allData());
        check("A6 组织缺失时 DEPT 降级为仅本人（不得越权）",
                new DataScopeResolver(grantSpec, new OrgTreePortStub() {
                    @Override public String primaryOrgIdOf(String userId, TenantId tenantId) { return null; }
                }).resolve("U-DEPT", t1).isSelfOnly());

        // ---------- DutyConflictRejected 事件契约 ----------
        PermissionEvents.DutyConflictRejected rejected = new PermissionEvents.DutyConflictRejected(
                "U1", "T1", "PLATFORM",
                Set.of("SYS_ADMIN", "SEC_ADMIN"), Instant.now());
        check("A16 拒绝事件含冲突履职集合",
                rejected.payload().get("conflictDuties") instanceof Set
                        && ((Set<?>) rejected.payload().get("conflictDuties")).size() == 2);
        check("领域事件不携带技术信封字段", rejected.eventType().equals("DutyConflictRejected"));

        System.out.println("PermissionDomainSmokeTest: " + passed + " 项断言全部通过");
    }

    // ---------------- 测试辅助 ----------------

    private static DataScopeDecision resolveWith(DataScopeResolver resolver,
                                                 InMemoryAssignmentRepository repo,
                                                 String userId, Role role, TenantId tenantId) {
        RoleAssignment assignment = RoleAssignment.restore(
                new UserId(userId), tenantId, List.of(role.id()), 0L);
        repo.put(assignment);
        return resolver.resolve(userId, tenantId);
    }

    private static Role cloneCustomRole() {
        return cloneCustomRole("R-C", "custom_role");
    }

    private static Role cloneCustomRole(String id, String key) {
        return Role.createCustom(new RoleId(id), new TenantId("T1"), new RoleKey(key), "普通角色");
    }

    private static void newRoleCtor(RoleId id, TenantId tenantId, RoleKey key, String name,
                                    AdminDutyType duty, DutyScope scope, boolean builtIn) {
        Role.restore(id, tenantId, key, name, duty, scope, builtIn,
                RoleStatus.ACTIVE, DataScopeType.SELF, null, Set.of(), 0L);
    }

    private static boolean safe(Runnable action) {
        try {
            action.run();
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static void check(String name, boolean condition) {
        if (!condition) {
            throw new AssertionError("断言失败: " + name);
        }
        passed++;
    }

    private static void expectViolation(String name, String axiom, Runnable action) {
        try {
            action.run();
        } catch (DomainRuleViolation e) {
            if (!axiom.isEmpty() && !axiom.equals(e.axiom())) {
                throw new AssertionError("公理编号不符，期望 " + axiom + " 实际 " + e.axiom() + ": " + name);
            }
            passed++;
            return;
        } catch (IllegalArgumentException e) {
            if (axiom.isEmpty()) {
                passed++;
                return;
            }
            throw new AssertionError("期望领域异常但得到参数异常: " + name + " / " + e.getMessage());
        }
        throw new AssertionError("期望被拒绝但通过了: " + name);
    }

    // ---------------- 桩 ----------------

    private static final class InMemoryRoleRepository
            implements PermissionRepositories.RoleRepository {
        private final Map<String, Role> store = new LinkedHashMap<>();

        void put(Role role) { store.put(role.id().value(), role); }

        @Override public Optional<Role> findById(RoleId id) { return Optional.ofNullable(store.get(id.value())); }
        @Override public Role save(Role aggregate) { put(aggregate); return aggregate; }
        @Override public Optional<Role> findByRoleKey(TenantId tenantId, RoleKey roleKey) {
            return store.values().stream()
                    .filter(r -> r.tenantId().equals(tenantId) && r.roleKey().equals(roleKey))
                    .findFirst();
        }
        @Override public List<Role> findByTenant(TenantId tenantId) {
            return store.values().stream().filter(r -> r.tenantId().equals(tenantId)).toList();
        }
        @Override public List<Role> findByDutyScope(DutyScope scope) {
            return store.values().stream().filter(r -> scope.equals(r.dutyScope())).toList();
        }
        @Override public List<Role> findAllById(Collection<RoleId> ids) {
            List<Role> result = new ArrayList<>();
            for (RoleId id : ids) {
                Role role = store.get(id.value());
                if (role != null) result.add(role);
            }
            return result;
        }
    }

    private static final class InMemoryAssignmentRepository
            implements PermissionRepositories.RoleAssignmentRepository {
        private final Map<String, RoleAssignment> store = new LinkedHashMap<>();

        void put(RoleAssignment a) { store.put(a.id().value(), a); }

        @Override public Optional<RoleAssignment> findById(UserId id) {
            return Optional.ofNullable(store.get(id.value()));
        }
        @Override public RoleAssignment save(RoleAssignment aggregate) { put(aggregate); return aggregate; }
    }

    private static final class MutableTenantStatus implements Ports.TenantStatusPort {
        boolean active = true;
        @Override public boolean isActiveAndNotExpired(TenantId tenantId) { return active; }
    }

    private static final class MutableDutyAssignment implements Ports.DutyAssignmentPort {
        final Set<AdminDutyType> heldPlatform = EnumSet.noneOf(AdminDutyType.class);
        final Set<AdminDutyType> heldTenant = EnumSet.noneOf(AdminDutyType.class);
        boolean approved = false;

        @Override public Set<AdminDutyType> dutiesOf(String userId, TenantId tenantId, DutyScope scope) {
            return scope == DutyScope.PLATFORM ? heldPlatform : heldTenant;
        }
        @Override public boolean isConcurrentDutyApproved(String userId, TenantId tenantId) {
            return approved;
        }
    }

    /** 【V2.8 / C07】模拟 ACL 侧 identityIdOf(userId) 映射不可用：必须抛 A16，绝不返回空集 */
    private static final class MappingUnavailableDutyAssignment implements Ports.DutyAssignmentPort {
        @Override public Set<AdminDutyType> dutiesOf(String userId, TenantId tenantId, DutyScope scope) {
            throw new DomainRuleViolation("A16",
                    "identityIdOf(userId) 映射不可用（A16 V2.8 补充款：fail-closed）: " + userId);
        }
        @Override public boolean isConcurrentDutyApproved(String userId, TenantId tenantId) {
            throw new DomainRuleViolation("A16", "映射不可用，兼任审批态不可判定: " + userId);
        }
    }

    private static class OrgTreePortStub implements Ports.OrgTreePort {
        @Override public String primaryOrgIdOf(String userId, TenantId tenantId) { return "5"; }
        @Override public String orgPathOf(String orgId, TenantId tenantId) { return "/1/5/"; }
        @Override public List<String> subtreeOrgIds(String orgPath, TenantId tenantId) {
            return List.of("5", "12");
        }
        @Override public boolean belongsToTenant(String orgId, TenantId tenantId) {
            return !"FOREIGN".equals(orgId);
        }
    }
}
