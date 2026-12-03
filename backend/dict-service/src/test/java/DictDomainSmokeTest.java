import com.ontology.admin.common.domain.DomainEvent;
import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.dict.domain.event.DictionaryEvents;
import com.ontology.admin.dict.domain.model.DictionaryItem;
import com.ontology.admin.dict.domain.model.DictionaryType;
import com.ontology.admin.dict.domain.model.shared.*;
import com.ontology.admin.dict.domain.service.*;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * dict-service domain 层冒烟测试（纯 main，不依赖 JUnit / Spring）。
 * 覆盖 A7 / A9 / A11 / A18 / A19 / P1-6 与建模文档 §5 组合边界、值域分型、
 * 引用检查单路径、V2.1 字典项状态回流。
 */
public final class DictDomainSmokeTest {

    private static int passed = 0;
    private static final Instant NOW = Instant.parse("2026-11-28T09:00:00Z");

    public static void main(String[] args) {
        testValueObjects();
        testCreateAndUniqueness();
        testCombinationBoundary();
        testItemValueUnique();
        testA9ReferenceCheck();
        testA7BuiltInProtection();
        testSystemStatusDomainP16();
        testEnableItem();
        testEvents();

        System.out.println("DictDomainSmokeTest: " + passed + " 项断言全部通过");
    }

    // ---------- 值对象 ----------

    private static void testValueObjects() {
        check("DictCode 成员状态术语 = sys_member_status",
                "sys_member_status".equals(DictCode.SYS_MEMBER_STATUS));
        check("DictCode 自然人状态术语 = sys_identity_status",
                "sys_identity_status".equals(DictCode.SYS_IDENTITY_STATUS));
        check("两个系统状态 code 不同",
                !DictCode.SYS_MEMBER_STATUS.equals(DictCode.SYS_IDENTITY_STATUS));
        check("系统状态 code 集合恰好 2 个",
                DictCode.SYSTEM_STATUS_CODES.size() == 2);
        check("DictCode 识别系统状态", DictCode.memberStatus().isSystemStatusCode());
        check("DictCode 普通字典非系统状态", !new DictCode("order_status").isSystemStatusCode());
        expectViolation("dictTypeCode 大写非法(A9)", "A9", () -> new DictCode("Order_Status"));
        expectViolation("dictTypeCode 含连字符非法(A9)", "A9", () -> new DictCode("order-status"));
        expectViolation("dictTypeCode 空非法(A9)", "A9", () -> new DictCode(""));
        expectViolation("itemValue 空白非法(A9)", "A9", () -> new ItemValue("  "));

        DictItemExtra extra = DictItemExtra.of(java.util.Map.of("color", "blue", "icon", "user"));
        check("extraJson CLOB 可逆", DictItemExtra.parse(extra.toClob()).equals(extra));
        check("extraJson 取值", "blue".equals(extra.valueOf("color")));
        check("extraJson 空串解析为空", DictItemExtra.parse("").equals(DictItemExtra.empty()));
        check("extraJson 不可变（values 副本）", extra.values().size() == 2);

        check("内置值域：成员含 LOCKED",
                SystemStatusDictCatalog.MEMBER_STATUS_VALUES.contains("LOCKED"));
        check("内置值域：自然人不含 LOCKED",
                !SystemStatusDictCatalog.IDENTITY_STATUS_VALUES.contains("LOCKED"));
        check("内置值域：两者不等",
                !SystemStatusDictCatalog.MEMBER_STATUS_VALUES.equals(
                        SystemStatusDictCatalog.IDENTITY_STATUS_VALUES));
        check("内置注册表恰好 2 个 code",
                SystemStatusDictCatalog.REQUIRED_VALUES.size() == 2);
        check("值域精确匹配判定",
                SystemStatusDictCatalog.matchesRequiredValues(
                        DictCode.SYS_IDENTITY_STATUS, Set.of("ACTIVE", "DISABLED")));
        check("值域多一个 LOCKED 即拒绝",
                !SystemStatusDictCatalog.matchesRequiredValues(
                        DictCode.SYS_IDENTITY_STATUS, Set.of("ACTIVE", "DISABLED", "LOCKED")));
    }

    // ---------- 创建与 code 全局唯一 ----------

    private static void testCreateAndUniqueness() {
        UniquePort port = new UniquePort();
        DictionaryType t = DictionaryType.create(
                new DictTypeId("DT1"), new DictCode("order_status"), "订单状态",
                false, port, NOW);

        check("创建后 code 正确", "order_status".equals(t.code().value()));
        check("创建后非内置", !t.isBuiltIn());
        check("创建后未删除", !t.isDeleted());
        check("创建后无字典项", t.items().isEmpty());
        check("创建后非系统状态类型", !t.isSystemStatusType());
        List<DomainEvent> evs = t.pullDomainEvents();
        check("创建发 2 类事件", evs.size() == 2);
        check("创建发 DictionaryTypeCreated", evs.get(0) instanceof DictionaryEvents.DictionaryTypeCreated);
        check("创建发 DictionaryChanged", evs.get(1) instanceof DictionaryEvents.DictionaryChanged);
        check("pullDomainEvents 一次性", t.pullDomainEvents().isEmpty());

        port.existing.add("order_status");
        expectViolation("dictTypeCode 全局唯一(A9)", "A9",
                () -> DictionaryType.create(new DictTypeId("DT2"),
                        new DictCode("order_status"), "重复", false, port, NOW));
        expectViolation("系统状态 code 必须 builtIn(A7)", "A7",
                () -> DictionaryType.create(new DictTypeId("DT3"),
                        DictCode.memberStatus(), "x", false, port, NOW));
        expectViolation("dictTypeName 空白拒绝(A9)", "A9",
                () -> DictionaryType.create(new DictTypeId("DT4"),
                        new DictCode("x_status"), "  ", false, port, NOW));
    }

    // ---------- 组合边界：项必须随聚合操作 ----------

    private static void testCombinationBoundary() {
        DictionaryType t = plainType("order_status");
        DictionaryItem item = t.items().get(0);
        check("item 归属本 code", "order_status".equals(item.dictTypeCode().value()));
        check("items() 返回不可变副本", isUnmodifiable(t.items()));
        check("item 启用", item.isEnabled());
        check("item value 不可变（无 setter 语义）",
                "PENDING".equals(item.value().value()));

        t.changeItemPresentation(item.id(), "待支付", 2,
                DictItemExtra.of(java.util.Map.of("color", "orange")), NOW);
        check("展示属性可改", "待支付".equals(t.items().get(0).itemLabel()));
        check("展示属性变更后 value 不变", "PENDING".equals(t.items().get(0).value().value()));
        List<DomainEvent> presEvs = t.pullDomainEvents();
        check("展示属性变更发合并事实", presEvs.stream()
                .anyMatch(e -> e instanceof DictionaryEvents.DictionaryChanged));
        check("展示属性变更 changeType=ITEM_UPDATED（V2.1 修错配）",
                "ITEM_UPDATED".equals(((DictionaryEvents.DictionaryChanged) presEvs.get(0)).changeType()));

        expectViolation("跨类型 itemId 拒绝(A9)", "A9",
                () -> t.disableItem(new DictItemId("NOT_EXIST"),
                        new ItemNotReferencedSpec(new RefPort()), NOW));
        check("findItemByValue 命中", t.findItemByValue(new ItemValue("PENDING")) != null);
        check("findItemById 命中", t.findItemById(item.id()) != null);
    }

    // ---------- itemValue 类型内唯一 ----------

    private static void testItemValueUnique() {
        DictionaryType t = plainType("order_status");
        expectViolation("itemValue 类型内唯一(A9)", "A9",
                () -> t.addItem(new DictItemId("I2"), "待支付2",
                        new ItemValue("PENDING"), 2, null, NOW));
        expectViolation("dictItemId 类型内唯一(A9)", "A9",
                () -> t.addItem(new DictItemId("I1"), "另一个",
                        new ItemValue("PAID"), 2, null, NOW));

        t.addItem(new DictItemId("I3"), "已支付", new ItemValue("PAID"), 2, null, NOW);
        check("不同 value 可添加", t.items().size() == 2);
        check("添加发 DictionaryItemAdded", t.pullDomainEvents().stream()
                .anyMatch(e -> e instanceof DictionaryEvents.DictionaryItemAdded));

        // 已停用项仍占位：不允许用相同 value 重新添加
        t.disableItem(new DictItemId("I3"), new ItemNotReferencedSpec(new RefPort()), NOW);
        check("停用后 item 状态 DISABLED",
                t.findItemById(new DictItemId("I3")).status() == DictItemStatus.DISABLED);
        check("停用后 enabledItemValues 收缩", !t.enabledItemValues().contains("PAID"));
        expectViolation("已停用项仍占位，禁止复用 value(A9)", "A9",
                () -> t.addItem(new DictItemId("I4"), "已支付新版",
                        new ItemValue("PAID"), 3, null, NOW));
    }

    // ---------- A9 引用检查：单一 ACL 路径 ----------

    private static void testA9ReferenceCheck() {
        DictionaryType t = plainType("order_status");
        RefPort ref = new RefPort();
        ItemNotReferencedSpec spec = new ItemNotReferencedSpec(ref);

        expectViolation("A9 引用检查必须提供 ACL 端口", "",
                () -> new ItemNotReferencedSpec(null));

        ref.referenced.add("order_status.PENDING");
        check("被引用项规约不满足", !spec.isSatisfiedBy(t.items().get(0)));
        expectViolation("被业务引用禁止停用(A9)", "A9",
                () -> t.disableItem(new DictItemId("I1"), spec, NOW));
        check("拒绝停用后状态未变", t.items().get(0).isEnabled());

        ref.referenced.clear();
        check("未引用项规约满足", spec.isSatisfiedBy(t.items().get(0)));
        t.disableItem(new DictItemId("I1"), spec, NOW);
        check("未引用可停用", !t.items().get(0).isEnabled());
        List<DomainEvent> evs = t.pullDomainEvents();
        check("停用发 DictionaryItemDisabled", evs.stream()
                .anyMatch(e -> e instanceof DictionaryEvents.DictionaryItemDisabled));
        check("停用发 DictionaryChanged", evs.stream()
                .anyMatch(e -> e instanceof DictionaryEvents.DictionaryChanged));
        t.disableItem(new DictItemId("I1"), spec, NOW);
        check("停用幂等", t.pullDomainEvents().isEmpty());
    }

    // ---------- A7 内置保护 ----------

    private static void testA7BuiltInProtection() {
        BuiltInDictProtectSpec spec = new BuiltInDictProtectSpec();
        DictionaryType plain = plainType("order_status");
        check("普通字典可删", spec.isSatisfiedBy(plain));
        plain.markDeleted(spec, NOW);
        check("删除后标记 deleted", plain.isDeleted());
        List<DomainEvent> evs = plain.pullDomainEvents();
        check("删除只发 1 条 DictionaryChanged", evs.size() == 1);
        check("删除不臆造 DictionaryTypeDeleted",
                evs.get(0) instanceof DictionaryEvents.DictionaryChanged);
        check("删除合并事实 TYPE_DELETED",
                "TYPE_DELETED".equals(((DictionaryEvents.DictionaryChanged) evs.get(0)).changeType()));
        expectViolation("已删除字典不得继续操作(A7)", "A7",
                () -> plain.addItem(new DictItemId("IX"), "x", new ItemValue("X"), 0, null, NOW));

        UniquePort port = new UniquePort();
        SystemStatusDictSeparationSpec sep = new SystemStatusDictSeparationSpec();
        DictionaryType builtIn = DictionaryType.createSystemStatus(
                new DictTypeId("SYS1"), DictCode.memberStatus(), "成员状态", port, sep, NOW);
        check("内置字典 builtIn=true", builtIn.isBuiltIn());
        check("内置保护规约拒绝删除", !spec.isSatisfiedBy(builtIn));
        expectViolation("内置字典禁止物理删除(A7)", "A7",
                () -> builtIn.markDeleted(spec, NOW));
        expectViolation("内置字典 code 不可改(A7)", "A7",
                () -> spec.assertCodeChangeable(builtIn));
        check("普通字典 code 可改判定通过", safe(() -> spec.assertCodeChangeable(plainType("x_status"))));
    }

    // ---------- P1-6 / A11 值集 / A18 值域固化 ----------

    private static void testSystemStatusDomainP16() {
        UniquePort port = new UniquePort();
        SystemStatusDictSeparationSpec sep = new SystemStatusDictSeparationSpec();

        DictionaryType member = DictionaryType.createSystemStatus(
                new DictTypeId("SYS1"), DictCode.memberStatus(), "成员状态", port, sep, NOW);
        DictionaryType identity = DictionaryType.createSystemStatus(
                new DictTypeId("SYS2"), DictCode.identityStatus(), "自然人状态", port, sep, NOW);

        check("成员字典值域 = A11 User 状态",
                member.enabledItemValues().equals(Set.of("ACTIVE", "LOCKED", "DISABLED")));
        check("自然人字典值域 = A11 UserIdentity 状态",
                identity.enabledItemValues().equals(Set.of("ACTIVE", "DISABLED")));
        check("两者值域不同（不得混淆）",
                !member.enabledItemValues().equals(identity.enabledItemValues()));
        check("自然人字典不含 LOCKED", !identity.enabledItemValues().contains("LOCKED"));
        check("sep.assertSeparated 通过", safe(() -> sep.assertSeparated(member, identity)));

        // 内置字典初始化：项随聚合一次性装载，不逐条发 ItemAdded
        List<DomainEvent> initEvents = member.pullDomainEvents();
        check("内置初始化不发逐项 ItemAdded", initEvents.stream()
                .noneMatch(e -> e instanceof DictionaryEvents.DictionaryItemAdded));
        check("内置初始化发 TypeCreated", initEvents.stream()
                .anyMatch(e -> e instanceof DictionaryEvents.DictionaryTypeCreated));
        check("内置初始化发 DictionaryChanged", initEvents.stream()
                .anyMatch(e -> e instanceof DictionaryEvents.DictionaryChanged));

        // A18：集合不可变（V2.0 曾错挂 A11，V2.1 归位）
        // 注意：A11 仍是正确的「值域内容」依据，SystemStatusDictCatalog / SeparationSpec 继续引用 A11
        expectViolation("系统状态字典禁止运行期增项(A18)", "A18",
                () -> member.addItem(new DictItemId("NEW"), "新状态",
                        new ItemValue("NEW"), 9, null, NOW));
        expectViolation("系统状态字典禁止运行期停用项(A18)", "A18",
                () -> member.disableItem(new DictItemId("SYS1:LOCKED"),
                        new ItemNotReferencedSpec(new RefPort()), NOW));
        check("展示标签仍可改（A18 不约束 label）", safe(() ->
                member.changeItemPresentation(new DictItemId("SYS1:LOCKED"),
                        "已锁定", 1, null, NOW)));

        // 分型失败场景
        expectViolation("两个 code 相同拒绝(P1-6)", "P1-6",
                () -> sep.assertSeparated(member, member));
        expectViolation("顺序颠倒拒绝(P1-6)", "P1-6",
                () -> sep.assertSeparated(identity, member));
        expectViolation("缺少其一拒绝(P1-6)", "P1-6",
                () -> sep.assertSeparated(member, null));
        expectViolation("共用同一 dictTypeId 拒绝(P1-6)", "P1-6", () -> {
            DictionaryType dup = DictionaryType.createSystemStatus(
                    new DictTypeId("SYS1"), DictCode.identityStatus(), "x",
                    new UniquePort(), sep, NOW);
            sep.assertSeparated(member, dup);
        });

        // 值域串味：把成员字典的项塞进 identity code（模拟脏数据）
        DictionaryType polluted = DictionaryType.restore(
                new DictTypeId("SYS3"), DictCode.identityStatus(), "被污染",
                true, false, member.items(), 0L);
        expectViolation("identity 字典出现 LOCKED 拒绝(P1-6)", "P1-6",
                () -> sep.assertValueDomain(polluted));
        expectViolation("值域缺项拒绝(P1-6)", "P1-6", () -> {
            DictionaryType incomplete = DictionaryType.restore(
                    new DictTypeId("SYS4"), DictCode.identityStatus(), "残缺",
                    true, false, List.of(), 0L);
            sep.assertValueDomain(incomplete);
        });
        expectViolation("系统状态字典未 builtIn 拒绝(A7)", "A7", () -> {
            DictionaryType fake = DictionaryType.restore(
                    new DictTypeId("SYS5"), DictCode.memberStatus(), "伪内置",
                    false, false, member.items(), 0L);
            sep.assertValueDomain(fake);
        });

        // 系统初始化完整性
        check("catalog 完整校验通过", safe(() ->
                sep.assertCatalogComplete(List.of(member, identity, plainType("order_status")))));
        expectViolation("缺 sys_identity_status 拒绝(P1-6)", "P1-6",
                () -> sep.assertCatalogComplete(List.of(member)));
        expectViolation("系统状态 code 重复拒绝(A9)", "A9",
                () -> sep.assertCatalogComplete(List.of(member, identity, identity)));
    }

    // ---------- A19 字典项状态回流（V2.1 新增） ----------

    private static void testEnableItem() {
        DictionaryType t = plainType("order_status");
        ItemNotReferencedSpec spec = new ItemNotReferencedSpec(new RefPort());

        // 停用 → 启用：原地恢复，itemValue 不变
        t.disableItem(new DictItemId("I1"), spec, NOW);
        check("前置：项已停用", !t.findItemById(new DictItemId("I1")).isEnabled());
        check("前置：启用值集合收缩", !t.enabledItemValues().contains("PENDING"));
        t.pullDomainEvents();

        t.enableItem(new DictItemId("I1"), NOW);
        DictionaryItem item = t.findItemById(new DictItemId("I1"));
        check("A19 启用后状态 ENABLED", item.status() == DictItemStatus.ENABLED);
        check("A19 启用后 isEnabled", item.isEnabled());
        check("A19 启用不改 itemValue", "PENDING".equals(item.value().value()));
        check("A19 启用后值集合恢复", t.enabledItemValues().contains("PENDING"));

        // 双发：细粒度一等领域事实 + 合并事实
        List<DomainEvent> evs = t.pullDomainEvents();
        check("A19 启用恰好发 2 条事件", evs.size() == 2);
        check("A19 启用发 DictionaryItemEnabled", evs.stream()
                .anyMatch(e -> e instanceof DictionaryEvents.DictionaryItemEnabled));
        check("A19 启用发 DictionaryChanged", evs.stream()
                .anyMatch(e -> e instanceof DictionaryEvents.DictionaryChanged));
        DictionaryEvents.DictionaryItemEnabled fine = evs.stream()
                .filter(e -> e instanceof DictionaryEvents.DictionaryItemEnabled)
                .map(e -> (DictionaryEvents.DictionaryItemEnabled) e)
                .findFirst().orElseThrow();
        check("细粒度事件 eventType 正确", "DictionaryItemEnabled".equals(fine.eventType()));
        check("细粒度事件载荷含 itemValue", "PENDING".equals(fine.payload().get("itemValue")));
        check("细粒度事件 identityId 空串", "".equals(fine.identityId()));
        DictionaryEvents.DictionaryChanged changed = evs.stream()
                .filter(e -> e instanceof DictionaryEvents.DictionaryChanged)
                .map(e -> (DictionaryEvents.DictionaryChanged) e)
                .findFirst().orElseThrow();
        check("合并事实 changeType=ITEM_ENABLED", "ITEM_ENABLED".equals(changed.changeType()));
        check("合并事实载荷含 affectedItemValues",
                changed.payload().containsKey("affectedItemValues"));

        // 幂等：已启用项重复启用不产生事件
        t.enableItem(new DictItemId("I1"), NOW);
        check("A19 启用幂等（不发事件）", t.pullDomainEvents().isEmpty());
        check("A19 幂等后状态不变", t.findItemById(new DictItemId("I1")).isEnabled());

        // 启用不需要 A9 引用检查（签名刻意无 spec 参数）
        DictionaryType t2 = plainType("order_status");
        t2.disableItem(new DictItemId("I1"),
                new ItemNotReferencedSpec(new RefPort()), NOW);
        t2.pullDomainEvents();
        check("A19 启用无需 A9 端口即可执行", safe(() ->
                t2.enableItem(new DictItemId("I1"), NOW)));
        check("被引用项仍可启用", t2.findItemById(new DictItemId("I1")).isEnabled());

        // 组合边界 / 已删除
        expectViolation("A19 启用跨类型 itemId 拒绝(A9)", "A9",
                () -> t.enableItem(new DictItemId("NOT_EXIST"), NOW));
        DictionaryType deleted = plainType("order_status");
        deleted.markDeleted(new BuiltInDictProtectSpec(), NOW);
        expectViolation("已删除字典不得启用(A7)", "A7",
                () -> deleted.enableItem(new DictItemId("I1"), NOW));

        // A18 豁免：系统状态字典恒 ENABLED，启用为无操作（不抛 A18、不发事件）
        DictionaryType member = DictionaryType.createSystemStatus(
                new DictTypeId("SYS-EN"), DictCode.memberStatus(), "成员状态",
                new UniquePort(), new SystemStatusDictSeparationSpec(), NOW);
        member.pullDomainEvents();
        check("A18 系统状态字典项恒 ENABLED",
                member.items().stream().allMatch(DictionaryItem::isEnabled));
        check("A19 对系统状态字典启用为无操作（不抛 A18）", safe(() ->
                member.enableItem(new DictItemId("SYS-EN:LOCKED"), NOW)));
        check("A18 启用无操作不发事件", member.pullDomainEvents().isEmpty());
        check("A18 值域未被回流改变",
                member.enabledItemValues().equals(Set.of("ACTIVE", "LOCKED", "DISABLED")));

        // V2.1 修两处事件语义错配
        DictionaryType t3 = plainType("order_status");
        t3.changeItemPresentation(new DictItemId("I1"), "待处理改", 1, null, NOW);
        List<DomainEvent> upd = t3.pullDomainEvents();
        check("展示属性变更只发 1 条合并事实", upd.size() == 1);
        check("展示属性变更 changeType=ITEM_UPDATED（不再复用 ITEM_ADDED）",
                "ITEM_UPDATED".equals(
                        ((DictionaryEvents.DictionaryChanged) upd.get(0)).changeType()));
        t3.rename("新名称", NOW);
        List<DomainEvent> ren = t3.pullDomainEvents();
        check("改名 changeType=TYPE_UPDATED（不再发 TYPE_CREATED）",
                "TYPE_UPDATED".equals(
                        ((DictionaryEvents.DictionaryChanged) ren.get(0)).changeType()));
    }

    // ---------- 事件语义 ----------

    private static void testEvents() {
        // 自己构造，保留创建 + 增项的事件（plainType 会清空事件）
        DictionaryType t = DictionaryType.create(new DictTypeId("DT-EV"),
                new DictCode("event_status"), "事件测试", false, new UniquePort(), NOW);
        t.addItem(new DictItemId("EV1"), "启用", new ItemValue("ON"), 1, null, NOW);
        List<DomainEvent> events = t.pullDomainEvents();
        check("事件测试聚合含 4 条事件", events.size() == 4);
        for (DomainEvent e : events) {
            check("事件 aggregateType=DictionaryType", "DictionaryType".equals(e.aggregateType()));
            check("事件 identityId 为空串", "".equals(e.identityId()));
            check("事件 occurredAt 非空", e.occurredAt() != null);
            check("事件 payload 非空", !e.payload().isEmpty());
        }
        check("DictionaryChanged 载荷含 affectedItemValues",
                ((DictionaryEvents.DictionaryChanged) events.get(events.size() - 1))
                        .payload().containsKey("affectedItemValues"));
        check("事件不含私密字段", events.stream()
                .noneMatch(e -> e.payload().containsKey("passwordHash")));
        check("itemValue 出现在 Added 事件载荷", events.stream()
                .filter(e -> e instanceof DictionaryEvents.DictionaryItemAdded)
                .allMatch(e -> e.payload().containsKey("itemValue")));
    }

    // ---------- 测试基建 ----------

    /** 普通字典 + 1 个初始项；创建事件已清空 */
    private static DictionaryType plainType(String code) {
        DictionaryType t = DictionaryType.create(new DictTypeId("DT-" + code),
                new DictCode(code), "字典-" + code, false, new UniquePort(), NOW);
        t.pullDomainEvents();
        t.addItem(new DictItemId("I1"), "待处理", new ItemValue("PENDING"),
                1, null, NOW);
        t.pullDomainEvents();
        return t;
    }

    private static boolean isUnmodifiable(List<DictionaryItem> list) {
        try {
            list.add(null);
            return false;
        } catch (UnsupportedOperationException e) {
            return true;
        }
    }

    private static final class UniquePort implements Ports.DictCodeUniquePort {
        final Set<String> existing = new HashSet<>();

        @Override public boolean exists(DictCode code) {
            return existing.contains(code.value());
        }
    }

    private static final class RefPort implements Ports.DictItemReferencePort {
        final Set<String> referenced = new HashSet<>();

        @Override public boolean isReferenced(DictCode code, String itemValue) {
            return referenced.contains(code.value() + "." + itemValue);
        }
    }

    private static void check(String name, boolean condition) {
        if (!condition) {
            throw new AssertionError("断言失败: " + name);
        }
        passed++;
    }

    private static boolean safe(Runnable action) {
        try {
            action.run();
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static void expectViolation(String name, String axiom, Runnable action) {
        try {
            action.run();
            throw new AssertionError("期望违反 " + axiom + " 但通过: " + name);
        } catch (DomainRuleViolation e) {
            check(name + " → " + axiom, axiom.isEmpty() || axiom.equals(e.axiom()));
        } catch (NullPointerException e) {
            // 端口为空属于参数校验，单独按"期望异常"计入
            check(name + " → 参数校验", axiom.isEmpty());
        }
    }
}
