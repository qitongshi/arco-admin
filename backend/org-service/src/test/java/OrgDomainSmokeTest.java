import com.ontology.admin.common.domain.DomainEvent;
import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.org.domain.event.OrgEvents;
import com.ontology.admin.org.domain.model.Organization;
import com.ontology.admin.org.domain.model.shared.*;
import com.ontology.admin.org.domain.service.OrgDeletableSpec;
import com.ontology.admin.org.domain.service.OrgEffectiveStatusResolver;
import com.ontology.admin.org.domain.service.OrgTreeService;
import com.ontology.admin.org.domain.service.Ports;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * org-service domain 层冒烟测试（纯 main，不依赖 JUnit / Spring）。
 * 覆盖 A1 / A4-2 / **A20（单父树无环与物化路径完整性）** / A7 / A15 与建模文档 §4 四条不变量。
 * 【V2.3】原挂 A5 的树约束期望 axiom 全部改为 A20；A1 / A15 / A7 用例不变。
 * 【V2.4】新增派生有效态（B2）、祖先链完整性、R1 结构层前置判定、
 * 以及「零状态写入 / 零新增事件 / 无 enable()」的业务行为零变更证据。
 */
public final class OrgDomainSmokeTest {

    private static int passed = 0;
    private static final Instant NOW = Instant.parse("2026-11-28T08:00:00Z");

    public static void main(String[] args) {
        testOrgPath();
        testCreateRootAndPlatformSentinel();
        testCreateChild();
        testDisableAndDeleteA7();
        testMoveSubtree();
        testCycleAndTenantGuard();
        testEvents();
        testEffectiveStatusValueObject();
        testEffectiveStatusResolver();
        testEffectiveStatusAncestorChain();
        testR1Boundary();
        testZeroStateWriteAndNoEnable();

        System.out.println("OrgDomainSmokeTest: " + passed + " 项断言全部通过");
    }

    // ---------- OrgPath 值对象 ----------

    private static void testOrgPath() {
        OrgPath root = OrgPath.root(new OrgId("O1"));
        check("根路径格式 /O1/", "/O1/".equals(root.value()));
        check("根路径 isRoot", root.isRoot());
        check("根路径 depth=1", root.depth() == 1);
        check("根路径 rootOrgId", "O1".equals(root.rootOrgId()));
        check("根路径 parentPath=null", root.parentPath() == null);

        OrgPath child = root.child(new OrgId("O5"));
        check("子路径 /O1/O5/", "/O1/O5/".equals(child.value()));
        check("子路径 depth=2", child.depth() == 2);
        check("子路径 rootOrgId 仍为树根", "O1".equals(child.rootOrgId()));
        check("子路径 parentPath=/O1/", "/O1/".equals(child.parentPath().value()));

        OrgPath grand = child.child(new OrgId("O12"));
        check("孙路径 /O1/O5/O12/", "/O1/O5/O12/".equals(grand.value()));
        check("contains 判定后代", child.contains(grand));
        check("contains 含自身", child.contains(child));
        check("contains 不误匹配兄弟段", !child.contains(root.child(new OrgId("O50"))));
        check("严格后代排除自身", grand.isStrictDescendantOf(child) && !child.isStrictDescendantOf(child));

        // 防环关键：/O1/ 前缀不得误匹配 /O10/
        check("尾斜杠避免 /O1/ 误匹配 /O10/",
                !root.contains(new OrgPath("/O10/")));

        // rebase：把 /O1/ 前缀换成 /O9/O1/ 前缀
        OrgPath newParent = new OrgPath("/O9/");
        OrgPath rebased = grand.rebase(root, newParent);
        check("rebase 整棵子树前缀", "/O9/O5/O12/".equals(rebased.value()));
        check("rebase 后 parentPath 正确", "/O9/O5/".equals(rebased.parentPath().value()));

        check("subtreeLikePrefix 达梦/MySQL 通用", "/O1/O5/%".equals(child.subtreeLikePrefix()));
        check("LIKE_ESCAPE_CHAR 为反斜杠", OrgPath.LIKE_ESCAPE_CHAR == '\\');

        // A4-2 哨兵含 '_'：结构合法，但 LIKE 前缀必须转义，否则 '_' 成单字符通配
        OrgPath sentinelPath = OrgPath.root(OrgId.platformRoot());
        check("哨兵路径 /PLATFORM_ORG/ 合法", "/PLATFORM_ORG/".equals(sentinelPath.value()));
        check("哨兵 LIKE 前缀转义下划线",
                "/PLATFORM\\_ORG/%".equals(sentinelPath.subtreeLikePrefix()));
        check("转义后不再误匹配 /PLATFORMXORG/",
                !"/PLATFORMXORG/".matches(toRegex(sentinelPath.subtreeLikePrefix())));
        check("含 % 的段同样转义",
                "/A\\%B/%".equals(new OrgPath("/A%B/").subtreeLikePrefix()));

        expectViolation("orgPath 必须以 / 开头结尾", "A20",
                () -> new OrgPath("O1/O5/"));
        expectViolation("orgPath 段不得为空", "A20",
                () -> new OrgPath("/O1//O5/"));
        expectViolation("orgPath 段不得含首尾空白", "A20",
                () -> new OrgPath("/O1/ O5/"));
        expectViolation("orgId 不得含斜杠", "A20",
                () -> new OrgId("a/b"));
        expectViolation("rebase 前缀不匹配时拒绝", "A20",
                () -> grand.rebase(new OrgPath("/X/"), newParent));
    }

    // ---------- 根组织与平台哨兵 ----------

    private static void testCreateRootAndPlatformSentinel() {
        TenantId t1 = new TenantId("T1");
        Organization root = Organization.createRoot(
                new OrgId("O1"), t1, "总部", 0, "U1", NOW);

        check("根组织 parentId=null", root.parentId() == null);
        check("根组织 isRoot", root.isRoot());
        check("根组织 orgPath=/O1/", "/O1/".equals(root.orgPath().value()));
        check("根组织默认 ENABLED", root.status() == OrgStatus.ENABLED && root.isEnabled());
        check("根组织非平台哨兵", !root.isPlatformSentinel());

        List<DomainEvent> events = root.pullDomainEvents();
        check("createRoot 发 2 类事件", events.size() == 2);
        check("createRoot 含 OrgCreated", events.get(0) instanceof OrgEvents.OrgCreated);
        check("createRoot 含 OrgTreeChanged", events.get(1) instanceof OrgEvents.OrgTreeChanged);
        OrgEvents.OrgCreated created = (OrgEvents.OrgCreated) events.get(0);
        check("OrgCreated.rootOrgId 供 Saga 回填", "O1".equals(created.rootOrgId()));
        check("OrgCreated.tenantId 正确", "T1".equals(created.tenantId()));
        check("pullDomainEvents 一次性", root.pullDomainEvents().isEmpty());

        Organization sentinel = Organization.platformSentinel();
        check("哨兵 orgId=PLATFORM_ORG", sentinel.id().isPlatformOrg());
        check("哨兵 tenantId=PLATFORM", sentinel.tenantId().isPlatformDomain());
        check("哨兵识别 isPlatformSentinel", sentinel.isPlatformSentinel());
        check("哨兵 orgPath=/PLATFORM_ORG/", "/PLATFORM_ORG/".equals(sentinel.orgPath().value()));
        expectViolation("哨兵禁止停用(A15)", "A15", () -> sentinel.disable(NOW));
        expectViolation("哨兵禁止删除(A15)", "A15",
                () -> sentinel.markDeleted(new OrgDeletableSpec(new RefPort()), NOW));
        check("哨兵构造不发事件", sentinel.peekDomainEvents().isEmpty());

        expectViolation("普通创建流程禁止占用 PLATFORM 哨兵", "A4-2",
                () -> Organization.createRoot(OrgId.platformRoot(), t1, "x", 0, null, NOW));
    }

    // ---------- 子组织 ----------

    private static void testCreateChild() {
        Organization root = org("O1", "T1", null);
        Organization child = root.createChild(new OrgId("O5"), "研发部", 1, "U2", NOW);

        check("子组织 parentId=O1", "O1".equals(child.parentId().value()));
        check("子组织 orgPath=/O1/O5/", "/O1/O5/".equals(child.orgPath().value()));
        check("子组织与父同租户", "T1".equals(child.tenantId().value()));
        check("子组织非根", !child.isRoot());

        OrgEvents.OrgCreated ev = (OrgEvents.OrgCreated) child.pullDomainEvents().get(0);
        check("子组织 OrgCreated.rootOrgId 仍指树根 O1", "O1".equals(ev.rootOrgId()));
        check("子组织 OrgCreated.parentId=O1", "O1".equals(ev.parentId()));

        Organization grand = child.createChild(new OrgId("O12"), "后端组", 2, null, NOW);
        check("孙组织路径 /O1/O5/O12/", "/O1/O5/O12/".equals(grand.orgPath().value()));

        expectViolation("子组织 ID 不得等于父", "A20",
                () -> root.createChild(new OrgId("O1"), "x", 0, null, NOW));

        Organization disabled = org("O2", "T1", null);
        disabled.disable(NOW);
        expectViolation("已停用组织不得挂载新子组织", "A20",
                () -> disabled.createChild(new OrgId("O3"), "x", 0, null, NOW));
    }

    // ---------- A7 停用与删除 ----------

    private static void testDisableAndDeleteA7() {
        Organization org = org("O5", "T1", new OrgId("O1"));
        org.disable(NOW);
        check("停用后状态 DISABLED", org.status() == OrgStatus.DISABLED);
        check("停用后 isEnabled=false", !org.isEnabled());
        List<DomainEvent> evs = org.pullDomainEvents();
        check("停用发 OrgDisabled + OrgTreeChanged", evs.size() == 2);
        check("停用细粒度事件类型", evs.get(0) instanceof OrgEvents.OrgDisabled);
        OrgEvents.OrgTreeChanged merged = (OrgEvents.OrgTreeChanged) evs.get(1);
        check("停用合并事实 changeType=DISABLED", "DISABLED".equals(merged.changeType()));
        org.disable(NOW);
        check("停用幂等", org.pullDomainEvents().isEmpty());

        RefPort ref = new RefPort();
        OrgDeletableSpec spec = new OrgDeletableSpec(ref);
        Organization leaf = org("O9", "T1", new OrgId("O1"));

        ref.children = true;
        expectViolation("存在下级禁止物理删除(A7)", "A7", () -> leaf.markDeleted(spec, NOW));
        ref.children = false;
        ref.members = true;
        expectViolation("存在成员禁止物理删除(A7)", "A7", () -> leaf.markDeleted(spec, NOW));

        ref.members = false;
        check("无下级无成员规约放行", spec.isSatisfiedBy(leaf));
        leaf.markDeleted(spec, NOW);
        check("删除后标记 deleted", leaf.isDeleted());
        List<DomainEvent> del = leaf.pullDomainEvents();
        check("删除只发 1 条 OrgTreeChanged", del.size() == 1);
        check("删除不臆造 OrgDeleted 事件", del.get(0) instanceof OrgEvents.OrgTreeChanged);
        check("删除合并事实 changeType=DELETED",
                "DELETED".equals(((OrgEvents.OrgTreeChanged) del.get(0)).changeType()));
        expectViolation("已删除组织不得继续操作", "A7",
                () -> leaf.disable(NOW));
    }

    // ---------- 子树移动（核心不变量） ----------

    private static void testMoveSubtree() {
        // 树：O1(根) → O5 → O12 / O13；O1 → O9
        Organization root = org("O1", "T1", null);
        Organization o5 = root.createChild(new OrgId("O5"), "研发部", 1, null, NOW);
        Organization o9 = root.createChild(new OrgId("O9"), "市场部", 2, null, NOW);
        Organization o12 = o5.createChild(new OrgId("O12"), "后端组", 1, null, NOW);
        Organization o13 = o5.createChild(new OrgId("O13"), "前端组", 2, null, NOW);
        for (Organization o : List.of(root, o5, o9, o12, o13)) {
            o.pullDomainEvents();                       // 清空创建事件
        }

        OrgTreeService service = new OrgTreeService();
        OrgTreeService.MoveResult result = service.moveSubtree(
                o5, o9, List.of(o12, o13), NOW);

        check("O5 新路径 /O1/O9/O5/", "/O1/O9/O5/".equals(o5.orgPath().value()));
        check("O5 新父 = O9", "O9".equals(o5.parentId().value()));
        check("O12 子树整体 rebase", "/O1/O9/O5/O12/".equals(o12.orgPath().value()));
        check("O13 子树整体 rebase", "/O1/O9/O5/O13/".equals(o13.orgPath().value()));
        check("后代 parentId 不变", "O5".equals(o12.parentId().value()));
        check("未参与节点路径不变", "/O1/O9/".equals(o9.orgPath().value()));

        check("toSave 含整棵子树", result.toSave().size() == 3);
        check("affectedOrgIds=3", result.size() == 3 && result.affectedOrgIds().size() == 3);
        check("affectedOrgIds 含 O5/O12/O13",
                result.affectedOrgIds().equals(Set.of("O5", "O12", "O13")));
        check("oldOrgPath 保留审计", "/O1/O5/".equals(result.oldOrgPath()));
        check("newOrgPath 正确", "/O1/O9/O5/".equals(result.newOrgPath()));

        List<DomainEvent> moveEvents = o5.pullDomainEvents();
        check("仅被移动节点发事件（2 条）", moveEvents.size() == 2);
        check("发 OrgMoved", moveEvents.get(0) instanceof OrgEvents.OrgMoved);
        check("发 OrgTreeChanged", moveEvents.get(1) instanceof OrgEvents.OrgTreeChanged);
        OrgEvents.OrgMoved moved = (OrgEvents.OrgMoved) moveEvents.get(0);
        check("OrgMoved.subtreeSize=3", moved.subtreeSize() == 3);
        check("OrgMoved.oldParentId=O1", "O1".equals(moved.oldParentId()));
        check("OrgMoved.newParentId=O9", "O9".equals(moved.newParentId()));
        check("后代不发事件（抑制风暴）", o12.peekDomainEvents().isEmpty()
                && o13.peekDomainEvents().isEmpty());

        // 移动后仍可继续按新路径查子树（达梦 LIKE 前缀）
        check("移动后 subtreeLikePrefix 跟随新路径",
                "/O1/O9/O5/%".equals(o5.orgPath().subtreeLikePrefix()));
    }

    // ---------- 防环 / 同租户 / 根约束 ----------

    private static void testCycleAndTenantGuard() {
        Organization root = org("O1", "T1", null);
        Organization o5 = root.createChild(new OrgId("O5"), "研发部", 1, null, NOW);
        Organization o12 = o5.createChild(new OrgId("O12"), "后端组", 1, null, NOW);
        Organization o9 = root.createChild(new OrgId("O9"), "市场部", 2, null, NOW);
        for (Organization o : List.of(root, o5, o12, o9)) {
            o.pullDomainEvents();
        }
        OrgTreeService service = new OrgTreeService();

        // 把 O5 移到自己的后代 O12 之下 → 成环（物化路径前缀 O(1) 判定）
        expectViolation("移动到自身子树成环(A20)", "A20",
                () -> service.moveSubtree(o5, o12, List.of(), NOW));
        expectViolation("移动到自身(A20)", "A20",
                () -> service.moveSubtree(o5, o5, List.of(), NOW));
        expectViolation("newParent=null 禁止(A20 唯一根)", "A20",
                () -> service.moveSubtree(o5, null, List.of(), NOW));

        Organization otherTenant = org("X9", "T2", new OrgId("X1"));
        expectViolation("跨租户移动(A1)", "A1",
                () -> service.moveSubtree(o5, otherTenant, List.of(), NOW));

        expectViolation("根组织禁止移动(A20 唯一根)", "A20",
                () -> service.moveSubtree(root, o9, List.of(), NOW));

        Organization sentinel = Organization.platformSentinel();
        Organization sentinelChild = org("P2", "PLATFORM", OrgId.platformRoot());
        expectViolation("平台哨兵参与移动(A15)", "A15",
                () -> service.moveSubtree(sentinelChild, sentinel, List.of(), NOW));

        // 脏数据：传入的后代不属于被移动子树
        Organization stranger = org("O99", "T1", new OrgId("O1"));
        expectViolation("子树节点不属于被移动节点(A20)", "A20",
                () -> service.moveSubtree(o5, o9, List.of(stranger), NOW));

        // 同租户移动后防环仍成立（O9 不在 O5 子树内）
        OrgTreeService.MoveResult ok = service.moveSubtree(o5, o9, List.of(), NOW);
        check("合法移动放行", ok.size() == 1 && "/O1/O9/O5/".equals(o5.orgPath().value()));
    }

    // ---------- 事件语义 ----------

    private static void testEvents() {
        Organization root = Organization.createRoot(
                new OrgId("O1"), new TenantId("T1"), "总部", 0, null, NOW);
        List<DomainEvent> events = root.peekDomainEvents();
        for (DomainEvent e : events) {
            check("事件 aggregateType=Organization", "Organization".equals(e.aggregateType()));
            check("事件 tenantId 非空", "T1".equals(e.tenantId()));
            check("事件 occurredAt 非空", e.occurredAt() != null);
            check("事件 payload 非空", !e.payload().isEmpty());
            check("事件不含 passwordHash 类私密字段",
                    !e.payload().containsKey("passwordHash"));
        }
        check("OrgCreated payload 含 rootOrgId",
                events.get(0).payload().containsKey("rootOrgId"));
        check("OrgTreeChanged payload 含 affectedOrgIds",
                events.get(1).payload().containsKey("affectedOrgIds"));
    }

    // ---------- V2.4 派生有效态（B2 / A7 / R1） ----------

    /** EffectiveOrgStatus 值对象本身：只读、不可变、AND 派生、reason 三分支 */
    private static void testEffectiveStatusValueObject() {
        EffectiveOrgStatus on = EffectiveOrgStatus.enabled();
        check("enabled() 派生为 ENABLED", on.isEnabled() && !on.isDisabled());
        check("enabled() 停用祖先列表为空", on.disabledAncestorIds().isEmpty());
        check("enabled() reason 说明全链启用", on.reason().contains("均为 ENABLED"));

        EffectiveOrgStatus selfOff = EffectiveOrgStatus.ofSelf(OrgStatus.DISABLED);
        check("ofSelf(DISABLED) 为 DISABLED", selfOff.isDisabled());
        check("ofSelf 停用祖先列表为空", selfOff.disabledAncestorIds().isEmpty());
        check("ofSelf reason 区分「自身停用」", selfOff.reason().contains("自身"));

        EffectiveOrgStatus byAncestor = EffectiveOrgStatus.derive(
                OrgStatus.ENABLED, List.of("O1", "O5"));
        check("祖先停用 ⇒ 自身 ENABLED 也派生 DISABLED", byAncestor.isDisabled());
        check("派生记录停用祖先且保持路径顺序",
                byAncestor.disabledAncestorIds().equals(List.of("O1", "O5")));
        check("派生 reason 列出祖先链", byAncestor.reason().contains("O1 / O5"));

        check("derive 自身停用 + 无停用祖先 ⇒ DISABLED",
                EffectiveOrgStatus.derive(OrgStatus.DISABLED, List.of()).isDisabled());
        check("derive 全链启用 ⇒ ENABLED",
                EffectiveOrgStatus.derive(OrgStatus.ENABLED, List.of()).isEnabled());

        List<String> mutable = new ArrayList<>(List.of("O1"));
        EffectiveOrgStatus snapshot = EffectiveOrgStatus.derive(OrgStatus.ENABLED, mutable);
        mutable.add("O9");
        check("值对象对祖先列表做防御性拷贝（不可变）",
                snapshot.disabledAncestorIds().equals(List.of("O1")));
        check("值对象实现 ValueObject 标记接口",
                snapshot instanceof com.ontology.admin.common.domain.ValueObject);
        check("OrgStatus 值域仅 2 态（无 DELETED / 无第三态）",
                OrgStatus.values().length == 2);
    }

    /** Resolver：AND 派生、平台哨兵豁免、只读零副作用 */
    private static void testEffectiveStatusResolver() {
        OrgEffectiveStatusResolver resolver = new OrgEffectiveStatusResolver();
        Organization root = node("O1", "T1", "/O1/", OrgStatus.ENABLED);
        Organization mid = node("O5", "T1", "/O1/O5/", OrgStatus.ENABLED);
        Organization leaf = node("O12", "T1", "/O1/O5/O12/", OrgStatus.ENABLED);

        EffectiveOrgStatus allOn = resolver.resolve(leaf, List.of(root, mid));
        check("全链 ENABLED ⇒ 派生 ENABLED", allOn.isEnabled());
        check("全链启用不记录任何停用祖先", allOn.disabledAncestorIds().isEmpty());

        Organization midOff = node("O5", "T1", "/O1/O5/", OrgStatus.DISABLED);
        EffectiveOrgStatus cascaded = resolver.resolve(leaf, List.of(root, midOff));
        check("祖先停用 ⇒ 后代 effectiveStatus=DISABLED（B 的级联观感）", cascaded.isDisabled());
        check("级联仅记录停用的祖先 O5",
                cascaded.disabledAncestorIds().equals(List.of("O5")));
        check("派生不回写后代自身 status（B2 核心）",
                leaf.status() == OrgStatus.ENABLED);
        check("派生不修改任何祖先的 status", midOff.status() == OrgStatus.DISABLED);

        Organization bothOff = node("O5", "T1", "/O1/O5/", OrgStatus.DISABLED);
        Organization rootOff = node("O1", "T1", "/O1/", OrgStatus.DISABLED);
        check("多个祖先停用按根→父顺序全部记录",
                resolver.resolve(leaf, List.of(rootOff, bothOff))
                        .disabledAncestorIds().equals(List.of("O1", "O5")));

        Organization selfOff = node("O12", "T1", "/O1/O5/O12/", OrgStatus.DISABLED);
        EffectiveOrgStatus selfResult = resolver.resolve(selfOff, List.of(root, mid));
        check("自身停用 ⇒ DISABLED", selfResult.isDisabled());
        check("自身停用时停用祖先列表为空（区分自停/连带）",
                selfResult.disabledAncestorIds().isEmpty());

        check("根节点无祖先链可解析",
                resolver.resolve(root, List.of()).isEnabled());
        check("祖先链传 null 等价于空集合",
                resolver.resolve(root, null).isEnabled());

        Organization sentinel = Organization.platformSentinel();
        check("平台哨兵恒 ENABLED（A15 豁免）",
                resolver.resolve(sentinel, List.of()).isEnabled());
        check("平台哨兵即使传入脏祖先链也豁免校验",
                resolver.resolve(sentinel, List.of(midOff)).isEnabled());

        // 只读派生：不落库、不发事件、不参与状态流转（R1 语义的可验证部分）
        check("resolve 不给目标注册任何事件", leaf.peekDomainEvents().isEmpty());
        check("resolve 不给祖先注册任何事件", midOff.peekDomainEvents().isEmpty());
        check("resolve 不改变目标 isEnabled()（A2/A6/A14 不受影响）", leaf.isEnabled());
    }

    /** 祖先链完整性 = 安全边界：缺段/多余/乱序/前缀不符/重复段/跨租户全部按数据损坏拒绝 */
    private static void testEffectiveStatusAncestorChain() {
        OrgEffectiveStatusResolver resolver = new OrgEffectiveStatusResolver();
        Organization root = node("O1", "T1", "/O1/", OrgStatus.ENABLED);
        Organization mid = node("O5", "T1", "/O1/O5/", OrgStatus.ENABLED);
        Organization leaf = node("O12", "T1", "/O1/O5/O12/", OrgStatus.ENABLED);

        expectViolation("祖先链缺段 ⇒ 数据损坏(A20)", "A20",
                () -> resolver.resolve(leaf, List.of(root)));
        expectViolation("祖先链多余段 ⇒ 数据损坏(A20)", "A20",
                () -> resolver.resolve(leaf, List.of(root, mid, leaf)));
        expectViolation("祖先链乱序 ⇒ 数据损坏(A20)", "A20",
                () -> resolver.resolve(leaf, List.of(mid, root)));
        expectViolation("祖先路径与目标前缀不符 ⇒ 数据损坏(A20)", "A20",
                () -> resolver.resolve(leaf,
                        List.of(node("O1", "T1", "/X/", OrgStatus.ENABLED), mid)));
        expectViolation("祖先 orgPath 深度与序号不符 ⇒ 数据损坏(A20)", "A20",
                () -> resolver.resolve(leaf,
                        List.of(root, node("O5", "T1", "/O1/O5/O12/O5/", OrgStatus.ENABLED))));
        expectViolation("祖先跨租户 ⇒ 拒绝(A1)", "A1",
                () -> resolver.resolve(leaf,
                        List.of(node("O1", "T2", "/O1/", OrgStatus.ENABLED), mid)));
        expectViolation("目标路径存在重复段 ⇒ 自环痕迹(A20)", "A20",
                () -> resolver.resolve(
                        node("O1", "T1", "/O1/O1/", OrgStatus.ENABLED),
                        List.of(root)));
        expectViolation("祖先链含 null ⇒ 数据损坏(A20)", "A20",
                () -> resolver.resolve(leaf, java.util.Arrays.asList(root, null)));
    }

    /** R1 仅结构层：禁挂新子 / 禁移入；兼容签名行为零变更 */
    private static void testR1Boundary() {
        OrgEffectiveStatusResolver resolver = new OrgEffectiveStatusResolver();
        EffectiveOrgStatus off = EffectiveOrgStatus.derive(OrgStatus.ENABLED, List.of("O1"));
        EffectiveOrgStatus on = EffectiveOrgStatus.enabled();

        check("assertCanAttachChild 放行启用态", resolver.assertCanAttachChild(on).isEnabled());
        check("assertCanMoveInto 放行启用态", resolver.assertCanMoveInto(on).isEnabled());
        expectViolation("有效停用分支不得挂新子(A20/R1)", "A20",
                () -> resolver.assertCanAttachChild(off));
        expectViolation("有效停用分支不得作为移动目标父(A20/R1)", "A20",
                () -> resolver.assertCanMoveInto(off));

        // createChild 6 参重载：父自身 ENABLED，但祖先链停用 ⇒ 仍禁止挂新子
        Organization parent = org("O1", "T1", null);
        Organization child = parent.createChild(new OrgId("O5"), "研发部", 1, null, on, NOW);
        check("createChild 传入 ENABLED 派生态 ⇒ 放行", child != null);
        check("createChild 重载不改变原 5 参签名产物路径",
                "/O1/O5/".equals(child.orgPath().value()));
        expectViolation("父自身 ENABLED 但祖先停用 ⇒ 仍拒绝挂新子(A20/R1)", "A20",
                () -> parent.createChild(new OrgId("O6"), "新部", 2, null, off, NOW));
        check("拒绝后父节点状态未被改写", parent.status() == OrgStatus.ENABLED);
        check("原 5 参 createChild 签名保持兼容",
                parent.createChild(new OrgId("O7"), "老签名", 3, null, NOW) != null);

        // moveSubtree 5 参重载：显式传入有效停用态才拦截
        Organization root = org("M1", "T1", null);
        Organization src = root.createChild(new OrgId("M5"), "A", 1, null, NOW);
        Organization dst = root.createChild(new OrgId("M9"), "B", 2, null, NOW);
        Organization moving = src.createChild(new OrgId("M12"), "移动节点", 1, null, NOW);
        for (Organization o : List.of(root, src, dst, moving)) {
            o.pullDomainEvents();
        }
        OrgTreeService service = new OrgTreeService();
        expectViolation("moveSubtree 传入有效停用目标父 ⇒ 拒绝(A20/R1)", "A20",
                () -> service.moveSubtree(moving, dst, List.of(), off, NOW));
        check("被拒绝的移动未改写任何路径",
                "/M1/M5/M12/".equals(moving.orgPath().value()));
        check("5 参重载传 null ⇒ 与 4 参签名等价（不启用 R1 判定）",
                service.moveSubtree(moving, dst, List.of(), null, NOW).size() == 1);

        // 4 参兼容签名：V2.3 行为完全不变
        Organization r2 = org("N1", "T1", null);
        Organization s2 = r2.createChild(new OrgId("N5"), "A", 1, null, NOW);
        Organization d2 = r2.createChild(new OrgId("N9"), "B", 2, null, NOW);
        Organization m2 = s2.createChild(new OrgId("N12"), "移动节点", 1, null, NOW);
        for (Organization o : List.of(r2, s2, d2, m2)) {
            o.pullDomainEvents();
        }
        OrgTreeService.MoveResult legacy = service.moveSubtree(m2, d2, List.of(), NOW);
        check("4 参兼容签名仍正常移动（业务行为零变更）",
                "/N1/N9/N12/".equals(m2.orgPath().value()) && legacy.size() == 1);
    }

    /** 零状态写入 / 零新增事件 / 无 enable() / 派生字段不落库不进事件 */
    private static void testZeroStateWriteAndNoEnable() {
        Organization root = org("Z1", "T1", null);
        Organization mid = root.createChild(new OrgId("Z5"), "中层", 1, null, NOW);
        Organization leaf = mid.createChild(new OrgId("Z12"), "叶子", 1, null, NOW);
        for (Organization o : List.of(root, mid, leaf)) {
            o.pullDomainEvents();
        }

        mid.disable(NOW);
        check("停用只写本节点 status", mid.status() == OrgStatus.DISABLED);
        check("停用不写子树 status（B2 零写入铁证）", leaf.status() == OrgStatus.ENABLED);
        check("停用不改根节点 status", root.status() == OrgStatus.ENABLED);
        check("子树仍可由 Resolver 派生为有效停用",
                new OrgEffectiveStatusResolver().resolve(leaf, List.of(root, mid)).isDisabled());

        List<DomainEvent> evs = mid.pullDomainEvents();
        check("禁用仍只发 2 条事件（零新增事件）", evs.size() == 2);
        check("事件仍为 OrgDisabled + OrgTreeChanged",
                evs.get(0) instanceof OrgEvents.OrgDisabled
                        && evs.get(1) instanceof OrgEvents.OrgTreeChanged);
        OrgEvents.OrgTreeChanged merged = (OrgEvents.OrgTreeChanged) evs.get(1);
        check("OrgTreeChanged.changeType 仍为 DISABLED", "DISABLED".equals(merged.changeType()));
        check("affectedOrgIds 仍只含被停用节点（不扩子树）",
                merged.affectedOrgIds().equals(Set.of("Z5")));
        boolean payloadClean = evs.stream().noneMatch(e ->
                e.payload().containsKey("effectiveStatus")
                        || e.payload().containsKey("disabledAncestorIds"));
        check("effectiveStatus 不进入任何事件载荷", payloadClean);
        boolean noEnabledEvent = evs.stream().noneMatch(e ->
                e.eventType().contains("Enabled"));
        check("不引入 OrganizationEnabled 事件", noEnabledEvent);
        check("子树未因祖先停用产生任何事件", leaf.peekDomainEvents().isEmpty());

        boolean hasEnableMethod = java.util.Arrays.stream(
                        Organization.class.getDeclaredMethods())
                .anyMatch(m -> m.getName().equals("enable"));
        check("Organization 不提供 enable() 方法（单向终态）", !hasEnableMethod);
        boolean hasEffectiveField = java.util.Arrays.stream(
                        Organization.class.getDeclaredFields())
                .anyMatch(f -> f.getName().equals("effectiveStatus"));
        check("effectiveStatus 不作为聚合字段落库（纯派生）", !hasEffectiveField);
    }

    // ---------- 测试基建 ----------

    /** V2.4：构造任意深度 / 任意状态的组织节点，用于祖先链派生测试 */
    private static Organization node(String id, String tenant, String path, OrgStatus status) {
        return Organization.restore(new OrgId(id), new TenantId(tenant), null,
                "组织-" + id, new OrgPath(path), 0, status, null, false, 0L);
    }

    private static Organization org(String id, String tenant, OrgId parent) {
        TenantId t = new TenantId(tenant);
        if (parent == null) {
            Organization root = Organization.createRoot(
                    new OrgId(id), t, "组织-" + id, 0, null, NOW);
            root.pullDomainEvents();
            return root;
        }
        // 由父路径推导：父 orgId 即根；此处用 restore 构造任意深度节点
        OrgPath path = OrgPath.root(parent).child(new OrgId(id));
        return Organization.restore(new OrgId(id), t, parent, "组织-" + id,
                path, 0, OrgStatus.ENABLED, null, false, 0L);
    }

    private static final class RefPort implements Ports.OrgReferencePort {
        boolean children;
        boolean members;

        @Override public boolean hasChildren(OrgId orgId, TenantId tenantId) { return children; }
        @Override public boolean hasMembers(OrgId orgId, TenantId tenantId) { return members; }
    }

    /** 把 LIKE ? ESCAPE '\' 的前缀转成等价正则，用于验证转义后不会误匹配 */
    private static String toRegex(String likePrefix) {
        StringBuilder sb = new StringBuilder("^");
        for (int i = 0; i < likePrefix.length(); i++) {
            char c = likePrefix.charAt(i);
            if (c == '\\' && i + 1 < likePrefix.length()) {
                sb.append(java.util.regex.Pattern.quote(String.valueOf(likePrefix.charAt(++i))));
            } else if (c == '%') {
                sb.append(".*");
            } else {
                sb.append(java.util.regex.Pattern.quote(String.valueOf(c)));
            }
        }
        return sb.append('$').toString();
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
            throw new AssertionError("期望违反 " + axiom + " 但通过: " + name);
        } catch (DomainRuleViolation e) {
            check(name + " → " + axiom, axiom.equals(e.axiom()));
        }
    }
}
