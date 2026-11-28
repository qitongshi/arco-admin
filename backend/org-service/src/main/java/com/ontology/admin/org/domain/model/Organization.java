package com.ontology.admin.org.domain.model;

import com.ontology.admin.common.domain.AggregateRoot;
import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.org.domain.event.OrgEvents;
import com.ontology.admin.org.domain.model.shared.*;
import com.ontology.admin.org.domain.service.OrgDeletableSpec;

import java.time.Instant;
import java.util.Objects;
import java.util.Set;

/**
 * Organization 聚合根（本体 §3 / 建模文档 §4）。
 *
 * 单父树 + 物化路径 OrgPath；承载 A1 租户隔离、A4-2 平台哨兵、
 * **A20 单父树无环 / 物化路径完整性 / 节点合法性**、A7 存在下级/成员禁删、A15 平台域隔离。
 * 【V2.3】原挂 A5 的树约束全部改挂 A20；A5 回归「菜单-权限单一来源」本义。
 * 【V2.4】A7 明确 status 仅 {ENABLED, DISABLED} 单向终态（无 enable() / 无状态回流）；
 * 级联语义由**派生只读属性** effectiveStatus 承载（方案 B2）——createChild 新增接收
 * EffectiveOrgStatus 的重载，把祖先链停用一并纳入 A20 节点合法性判定；
 * 原 5 参签名委托保持兼容。**disable() 本轮零变更**：仍只写本节点、不写子树、不发子树事件。
 *
 * 【子树移动不变量内聚】建模文档要求「移动节点 = 改 parentId + 重算子树 orgPath，单事务完成」。
 * 单聚合无法改写兄弟聚合，故由 OrgTreeService 统一编排：
 * 领域服务算好 oldParentPath/newParentPath 后，对本聚合及每个后代调用 applyRebase()，
 * application 层只负责在同一本地事务里 save 全部聚合，不得自行拼路径。
 *
 * 【事件口径】细粒度事件（OrgCreated/OrgMoved/OrgDisabled）记录"发生了什么"，
 * 同时发一条 OrgTreeChanged 合并事实，供 Permission 单一订阅点重建组织快照。
 */
public final class Organization extends AggregateRoot<OrgId> {

    private final TenantId tenantId;
    private OrgId parentId;                 // 根节点为 null
    private final String orgName;
    private OrgPath orgPath;
    private final int sortOrder;
    private OrgStatus status;
    private String leaderUserId;           // 可空
    private boolean deleted;               // 物理删除标记（A7 放行后）

    private Organization(OrgId id, TenantId tenantId, OrgId parentId, String orgName,
                         OrgPath orgPath, int sortOrder, OrgStatus status,
                         String leaderUserId, boolean deleted) {
        super(id);
        this.tenantId = Objects.requireNonNull(tenantId, "tenantId 不能为空");
        this.parentId = parentId;
        this.orgName = Objects.requireNonNull(orgName, "orgName 不能为空");
        if (orgName.isBlank()) {
            throw new DomainRuleViolation("A20", "orgName 不能为空白");
        }
        this.orgPath = Objects.requireNonNull(orgPath, "orgPath 不能为空");
        this.sortOrder = sortOrder;
        this.status = Objects.requireNonNull(status, "status 不能为空");
        this.leaderUserId = leaderUserId;
        this.deleted = deleted;
    }

    /**
     * 创建租户根组织 —— 租户初始化 Saga 第 2 步（P1-4：保证 User.orgId 必填）。
     * rootOrgId 恒等于自身 id，回填给 Tenant.acknowledgeRootOrg()。
     */
    public static Organization createRoot(OrgId id, TenantId tenantId, String orgName,
                                          int sortOrder, String leaderUserId, Instant now) {
        Objects.requireNonNull(id, "orgId 不能为空");
        Objects.requireNonNull(tenantId, "tenantId 不能为空");
        if (id.isPlatformOrg() || tenantId.isPlatformDomain()) {
            throw new DomainRuleViolation("A4-2",
                    "平台哨兵组织须用 platformSentinel() 构造，不得走普通创建流程");
        }
        Organization root = new Organization(id, tenantId, null, orgName,
                OrgPath.root(id), sortOrder, OrgStatus.ENABLED, leaderUserId, false);
        root.registerEvent(new OrgEvents.OrgCreated(id.value(), tenantId.value(), "",
                root.orgPath.value(), id.value(), orgName, now));
        root.registerEvent(new OrgEvents.OrgTreeChanged(tenantId.value(),
                OrgChangeType.ROOT_CREATED.name(), id.value(), Set.of(id.value()),
                "租户根组织创建", now));
        return root;
    }

    /** A4-2 / A15：平台域哨兵根组织，永不停用/移动/删除，不参与租户树 */
    public static Organization platformSentinel() {
        OrgId id = OrgId.platformRoot();
        return new Organization(id, TenantId.platform(), null, "平台管理域",
                OrgPath.root(id), 0, OrgStatus.ENABLED, null, false);
    }

    /**
     * 挂载子组织（兼容 V2.3 签名）。父路径 + 子 id 组成物化路径；父子同租户由调用方规约保证。
     * 未携带祖先链上下文时，等价于按本节点 status 判定（旧行为：父节点已停用禁止挂新子）。
     * 查询侧若已知祖先链，应改用 6 参重载传入派生的 {@link EffectiveOrgStatus}（V2.4 / A20 / R1）。
     */
    public Organization createChild(OrgId childId, String childName, int sortOrder,
                                    String leaderUserId, Instant now) {
        return createChild(childId, childName, sortOrder, leaderUserId,
                EffectiveOrgStatus.ofSelf(status), now);
    }

    /**
     * 挂载子组织（本体 V2.4 / A7 派生规则 / A20 节点合法性）。
     *
     * parentEffective 由查询侧经 OrgEffectiveStatusResolver 沿祖先链 AND 派生后传入：
     * 只要本节点或任一祖先有效停用，即禁止挂新子（覆盖「祖先停用导致整支连带下线」）。
     * 该判定是**只读前置校验**：不改本节点或后代 status、不发事件、不参与状态流转；
     * 作用范围 R1 仅结构层，不影响 A2 登录 / A6 数据范围 / A14 会话复核。
     */
    public Organization createChild(OrgId childId, String childName, int sortOrder,
                                    String leaderUserId, EffectiveOrgStatus parentEffective,
                                    Instant now) {
        assertNotDeleted();
        EffectiveOrgStatus effective = Objects.requireNonNull(parentEffective,
                "parentEffective 不能为空；无祖先上下文请传 EffectiveOrgStatus.ofSelf(status)");
        if (effective.isDisabled()) {
            throw new DomainRuleViolation("A20",
                    "有效停用组织（含祖先链停用）不得挂载新子组织: " + id().value()
                            + " — " + effective.reason());
        }
        Objects.requireNonNull(childId, "childId 不能为空");
        if (childId.equals(id())) {
            throw new DomainRuleViolation("A20", "子组织 ID 不得与父组织相同");
        }
        Organization child = new Organization(childId, tenantId, id(), childName,
                orgPath.child(childId), sortOrder, OrgStatus.ENABLED, leaderUserId, false);
        child.registerEvent(new OrgEvents.OrgCreated(childId.value(), tenantId.value(),
                id().value(), child.orgPath.value(), orgPath.rootOrgId(), childName, now));
        child.registerEvent(new OrgEvents.OrgTreeChanged(tenantId.value(),
                OrgChangeType.CHILD_CREATED.name(), orgPath.rootOrgId(),
                Set.of(childId.value()), "挂载子组织到 " + id().value(), now));
        return child;
    }

    /** infrastructure 从持久化重建聚合 */
    public static Organization restore(OrgId id, TenantId tenantId, OrgId parentId,
                                       String orgName, OrgPath orgPath, int sortOrder,
                                       OrgStatus status, String leaderUserId,
                                       boolean deleted, long version) {
        Organization org = new Organization(id, tenantId, parentId, orgName, orgPath,
                sortOrder, status, leaderUserId, deleted);
        org.restoreVersion(version);
        return org;
    }

    // ---------- 移动（由 OrgTreeService 编排，单事务内统一 rebase） ----------

    /**
     * 仅由 OrgTreeService 调用：把本节点及其后代的 orgPath 从旧父前缀平移到新父前缀。
     * 根节点额外改写 parentId。禁止 application 层直接调用。
     */
    public void applyRebase(OrgPath oldParentPath, OrgPath newParentPath,
                            OrgId newParentId, boolean isMovingRoot) {
        assertNotDeleted();
        if (isPlatformSentinel()) {
            throw new DomainRuleViolation("A15", "平台哨兵组织不得移动");
        }
        this.orgPath = orgPath.rebase(oldParentPath, newParentPath);
        if (isMovingRoot) {
            this.parentId = Objects.requireNonNull(newParentId, "newParentId 不能为空");
        }
    }

    /** 移动根节点的事件登记（只发一次，避免整棵子树产生事件风暴） */
    public void registerMoved(OrgId oldParentId, OrgId newParentId,
                              String oldOrgPath, int subtreeSize,
                              Set<String> affectedOrgIds, Instant now) {
        registerEvent(new OrgEvents.OrgMoved(id().value(), tenantId.value(),
                oldParentId == null ? "" : oldParentId.value(), newParentId.value(),
                oldOrgPath, orgPath.value(), subtreeSize, now));
        registerEvent(new OrgEvents.OrgTreeChanged(tenantId.value(),
                OrgChangeType.MOVED.name(), orgPath.rootOrgId(), affectedOrgIds,
                "组织移动，子树 " + subtreeSize + " 个节点整体 rebase", now));
    }

    // ---------- 停用与删除（A7） ----------

    /** A7 唯一允许的"删除"替代动作；平台哨兵禁止停用 */
    public void disable(Instant now) {
        assertNotDeleted();
        assertNotPlatformSentinel();
        if (status == OrgStatus.DISABLED) {
            return;                                    // 幂等
        }
        this.status = OrgStatus.DISABLED;
        registerEvent(new OrgEvents.OrgDisabled(id().value(), tenantId.value(),
                orgPath.value(), now));
        registerEvent(new OrgEvents.OrgTreeChanged(tenantId.value(),
                OrgChangeType.DISABLED.name(), orgPath.rootOrgId(),
                Set.of(id().value()), "组织停用（A7 替代物理删除）", now));
    }

    /**
     * 物理删除（A7 前置校验）。无下级、无成员的叶子组织才允许；
     * Saga 失败补偿删根组织也走此路径，删除事实并入 OrgTreeChanged(DELETED)。
     */
    public void markDeleted(OrgDeletableSpec deletableSpec, Instant now) {
        assertNotDeleted();
        deletableSpec.assertDeletable(this);
        this.deleted = true;
        registerEvent(new OrgEvents.OrgTreeChanged(tenantId.value(),
                OrgChangeType.DELETED.name(), orgPath.rootOrgId(),
                Set.of(id().value()), "组织物理删除（A7 校验通过）", now));
    }

    public void assignLeader(String userId) {
        assertNotDeleted();
        this.leaderUserId = userId;
    }

    // ---------- 断言 ----------

    private void assertNotDeleted() {
        if (deleted) {
            throw new DomainRuleViolation("A7", "组织已删除，不得继续操作: " + id().value());
        }
    }

    private void assertNotPlatformSentinel() {
        if (isPlatformSentinel()) {
            throw new DomainRuleViolation("A15", "平台哨兵组织不受停用 / 删除策略约束");
        }
    }

    public boolean isPlatformSentinel() {
        return id().isPlatformOrg() && tenantId.isPlatformDomain();
    }

    // ---------- 只读访问 ----------

    public TenantId tenantId() { return tenantId; }
    public OrgId parentId() { return parentId; }
    public String orgName() { return orgName; }
    public OrgPath orgPath() { return orgPath; }
    public int sortOrder() { return sortOrder; }
    public OrgStatus status() { return status; }
    public String leaderUserId() { return leaderUserId; }
    public boolean isDeleted() { return deleted; }
    public boolean isRoot() { return parentId == null; }
    public boolean isEnabled() { return !deleted && status.isEnabled(); }
}
