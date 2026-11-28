package com.ontology.admin.dict.domain.model;

import com.ontology.admin.common.domain.AggregateRoot;
import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.dict.domain.event.DictionaryEvents;
import com.ontology.admin.dict.domain.model.shared.*;
import com.ontology.admin.dict.domain.service.BuiltInDictProtectSpec;
import com.ontology.admin.dict.domain.service.ItemNotReferencedSpec;
import com.ontology.admin.dict.domain.service.Ports;
import com.ontology.admin.dict.domain.service.SystemStatusDictCatalog;
import com.ontology.admin.dict.domain.service.SystemStatusDictSeparationSpec;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * DictionaryType 聚合根（本体 §3 / 建模文档 §5）。
 *
 * 【组合边界】DictionaryItem 是聚合内实体（1:N 组合），禁止脱离类型直接操作项：
 * 所有 item 的创建 / 停用 / 展示属性变更必须经由本聚合的公开方法。
 *
 * 承载：A7 内置字典禁物理删除、A9 引用项禁停用 + code 全局唯一、
 *       A18 系统状态字典值域固化、A19 字典项状态回流、P1-6 状态字典分型。
 * 【平台级全局】无 tenantId 维度；DictionaryChanged 为合并事实，前端缓存单一订阅点失效。
 */
public final class DictionaryType extends AggregateRoot<DictTypeId> {

    private final DictCode code;                  // 不可变：code 一经创建不得修改（A7）
    private String name;
    private final boolean builtIn;
    private final List<DictionaryItem> items = new ArrayList<>();
    private boolean deleted;

    private DictionaryType(DictTypeId id, DictCode code, String name,
                           boolean builtIn, boolean deleted) {
        super(id);
        this.code = Objects.requireNonNull(code, "dictTypeCode 不能为空");
        this.name = requireName(name);
        this.builtIn = builtIn;
        this.deleted = deleted;
    }

    // ---------- 工厂 ----------

    /** 创建普通字典（A9 code 全局唯一由 ACL 端口前置校验） */
    public static DictionaryType create(DictTypeId id, DictCode code, String name,
                                        boolean builtIn,
                                        Ports.DictCodeUniquePort uniquePort,
                                        Instant now) {
        Objects.requireNonNull(id, "dictTypeId 不能为空");
        Objects.requireNonNull(code, "dictTypeCode 不能为空");
        Objects.requireNonNull(uniquePort, "DictCodeUniquePort 不能为空");
        if (uniquePort.exists(code)) {
            throw new DomainRuleViolation("A9",
                    "dictTypeCode 已存在（平台级全局唯一）: " + code.value());
        }
        if (DictCode.SYSTEM_STATUS_CODES.contains(code.value()) && !builtIn) {
            throw new DomainRuleViolation("A7",
                    "系统状态字典必须 builtIn=true: " + code.value());
        }
        DictionaryType type = new DictionaryType(id, code, name, builtIn, false);
        type.registerEvent(new DictionaryEvents.DictionaryTypeCreated(
                id.value(), code.value(), name, builtIn, now));
        type.registerEvent(new DictionaryEvents.DictionaryChanged(
                DictChangeType.TYPE_CREATED.name(), code.value(), Set.of(),
                "字典类型创建", now));
        return type;
    }

    /**
     * 创建系统内置状态字典 —— P1-6 / A11 的落地点。
     * 值域由 SystemStatusDictCatalog 一次性固化注入（不可变），并立即自检精确匹配；
     * 初始项不逐条发 DictionaryItemAdded（属于系统初始化装载，非业务逐项操作），
     * 统一由一条 DictionaryChanged 通知前端缓存。
     */
    public static DictionaryType createSystemStatus(
            DictTypeId id, DictCode code, String name,
            Ports.DictCodeUniquePort uniquePort,
            SystemStatusDictSeparationSpec separationSpec,
            Instant now) {

        Set<String> required = SystemStatusDictCatalog.requiredValuesOf(code.value());
        if (required == null) {
            throw new DomainRuleViolation("P1-6",
                    "非系统状态字典不得走内置工厂: " + code.value());
        }
        DictionaryType type = create(id, code, name, true, uniquePort, now);
        int order = 0;
        for (String value : required) {
            type.items.add(new DictionaryItem(
                    new DictItemId(id.value() + ":" + value), code,
                    value, new ItemValue(value), order++,
                    DictItemStatus.ENABLED, DictItemExtra.empty()));
        }
        separationSpec.assertValueDomain(type);      // 创建即自检，防止值域被裁剪
        return type;
    }

    /** infrastructure 从持久化重建整个聚合（含所有 item） */
    public static DictionaryType restore(DictTypeId id, DictCode code, String name,
                                         boolean builtIn, boolean deleted,
                                         List<DictionaryItem> items, long version) {
        DictionaryType type = new DictionaryType(id, code, name, builtIn, deleted);
        type.items.addAll(Objects.requireNonNull(items, "items 不能为空"));
        type.restoreVersion(version);
        return type;
    }

    // ---------- 聚合内实体的唯一操作入口 ----------

    /**
     * 添加字典项：itemValue **类型内唯一**（本体 §3 / A9）。
     * 【V2.1 修订】已停用项仍占位，不允许用相同 value 重新添加（避免二义性）；
     * 但「恢复语义」不再靠新增不同 value，而是走 A19 的 enableItem() 原地回流。
     */
    public void addItem(DictItemId itemId, String label, ItemValue value,
                        int sortOrder, DictItemExtra extra, Instant now) {
        assertNotDeleted();
        assertValueDomainImmutable();
        Objects.requireNonNull(itemId, "dictItemId 不能为空");
        Objects.requireNonNull(value, "itemValue 不能为空");
        if (findItemById(itemId) != null) {
            throw new DomainRuleViolation("A9", "dictItemId 类型内重复: " + itemId.value());
        }
        if (findItemByValue(value) != null) {
            throw new DomainRuleViolation("A9",
                    "itemValue 类型内必须唯一: " + code.value() + "." + value.value());
        }
        items.add(new DictionaryItem(itemId, code, label, value, sortOrder,
                DictItemStatus.ENABLED, extra));
        registerEvent(new DictionaryEvents.DictionaryItemAdded(
                id().value(), code.value(), itemId.value(), label, value.value(),
                sortOrder, now));
        registerEvent(new DictionaryEvents.DictionaryChanged(
                DictChangeType.ITEM_ADDED.name(), code.value(),
                Set.of(value.value()), "新增字典项", now));
    }

    /**
     * 停用字典项（A9 前置引用检查，统一走开放接口 ACL；A19 幂等）。
     * 系统状态字典由 A18 固化，禁止裁剪任何项（否则 P1-6 分型规约立即失配）。
     */
    public void disableItem(DictItemId itemId,
                            ItemNotReferencedSpec notReferencedSpec,
                            Instant now) {
        assertNotDeleted();
        assertValueDomainImmutable();
        DictionaryItem item = requireItem(itemId);
        if (!item.isEnabled()) {
            return;                                   // 幂等
        }
        notReferencedSpec.assertDisableAllowed(this, item);   // A9
        item.disable();
        registerEvent(new DictionaryEvents.DictionaryItemDisabled(
                id().value(), code.value(), itemId.value(), item.value().value(), now));
        registerEvent(new DictionaryEvents.DictionaryChanged(
                DictChangeType.ITEM_DISABLED.name(), code.value(),
                Set.of(item.value().value()), "字典项停用（A9 引用检查通过）", now));
    }

    /**
     * 启用字典项（A19 状态回流）：把已停用项原地恢复为 ENABLED。
     *
     * 【为什么不做 A9 引用检查】A9 约束的是「被业务引用禁止停用」；启用是放大可用性，
     * 不产生悬挂引用，故无需 ACL 端口（签名与 disableItem 刻意不同）。
     * 【为什么不做 A18 值域固化断言】启用既不新增也不裁剪 value，不改变启用项取值集合；
     * 且系统状态字典恒为 ENABLED（A18），不存在可启用项，本方法对其为无操作。
     * 【双发】与 disableItem 同构：细粒度 DictionaryItemEnabled + 合并事实 DictionaryChanged。
     */
    public void enableItem(DictItemId itemId, Instant now) {
        assertNotDeleted();
        DictionaryItem item = requireItem(itemId);
        if (item.isEnabled()) {
            return;                                   // A19 幂等
        }
        item.enable();
        registerEvent(new DictionaryEvents.DictionaryItemEnabled(
                id().value(), code.value(), itemId.value(), item.value().value(), now));
        registerEvent(new DictionaryEvents.DictionaryChanged(
                DictChangeType.ITEM_ENABLED.name(), code.value(),
                Set.of(item.value().value()), "字典项启用（A19 状态回流）", now));
    }

    /** 修改展示属性（itemValue 永不改，保证 A9 / A19 语义稳定） */
    public void changeItemPresentation(DictItemId itemId, String label,
                                       int sortOrder, DictItemExtra extra, Instant now) {
        assertNotDeleted();
        // A18 固化的是「有哪些 value」，不约束展示标签/排序/扩展，故允许修改
        DictionaryItem item = requireItem(itemId);
        item.changePresentation(label, sortOrder, extra);
        registerEvent(new DictionaryEvents.DictionaryChanged(
                DictChangeType.ITEM_UPDATED.name(), code.value(),
                Set.of(item.value().value()), "字典项展示属性变更", now));
    }

    public void rename(String newName, Instant now) {
        assertNotDeleted();
        this.name = requireName(newName);
        registerEvent(new DictionaryEvents.DictionaryChanged(
                DictChangeType.TYPE_UPDATED.name(), code.value(), Set.of(),
                "字典类型名称变更", now));
    }

    /**
     * 物理删除（A7 前置）。本体关系表：删除类型**级联删项**（1:N 组合）。
     * 事件表无 DictionaryTypeDeleted，删除事实并入 DictionaryChanged(TYPE_DELETED)。
     */
    public void markDeleted(BuiltInDictProtectSpec protectSpec, Instant now) {
        assertNotDeleted();
        protectSpec.assertDeletable(this);
        this.deleted = true;
        Set<String> affected = enabledItemValues();
        registerEvent(new DictionaryEvents.DictionaryChanged(
                DictChangeType.TYPE_DELETED.name(), code.value(), affected,
                "字典类型物理删除（级联删 " + items.size() + " 项）", now));
    }

    // ---------- 查询 ----------

    public DictionaryItem findItemById(DictItemId itemId) {
        return items.stream()
                .filter(i -> i.id().value().equals(itemId.value()))
                .findFirst().orElse(null);
    }

    public DictionaryItem findItemByValue(ItemValue value) {
        return items.stream()
                .filter(i -> i.value().equals(value))
                .findFirst().orElse(null);
    }

    /** 供 P1-6 分型规约：当前启用项的取值集合 */
    public Set<String> enabledItemValues() {
        Set<String> result = new LinkedHashSet<>();
        items.stream().filter(DictionaryItem::isEnabled)
                .forEach(i -> result.add(i.value().value()));
        return Set.copyOf(result);
    }

    /** 不可变副本：组合边界不允许外部拿到可写集合 */
    public List<DictionaryItem> items() {
        return List.copyOf(items);
    }

    private DictionaryItem requireItem(DictItemId itemId) {
        DictionaryItem item = findItemById(itemId);
        if (item == null) {
            throw new DomainRuleViolation("A9",
                    "字典项不存在于本类型（组合边界）: " + itemId.value());
        }
        return item;
    }

    /**
     * A18 系统状态字典值域固化：禁止任何运行期增删/停用项。
     * V2.0 挂 A11 属依据不完整——A11 只定义状态机取值集，不含「集合不可变」；V2.1 改挂 A18。
     * 这是 "不可变内置值对象" 口径在聚合根上的体现（同 DutySeparationMatrix）。
     */
    private void assertValueDomainImmutable() {
        if (code.isSystemStatusCode()) {
            throw new DomainRuleViolation("A18",
                    "系统状态字典值域由 A18 固化，禁止运行期增删或停用字典项: " + code.value());
        }
    }

    private void assertNotDeleted() {
        if (deleted) {
            throw new DomainRuleViolation("A7",
                    "字典类型已删除，不得继续操作: " + code.value());
        }
    }

    private static String requireName(String name) {
        Objects.requireNonNull(name, "dictTypeName 不能为空");
        if (name.isBlank()) {
            throw new DomainRuleViolation("A9", "dictTypeName 不能为空白");
        }
        return name;
    }

    // ---------- 只读访问 ----------

    public DictCode code() { return code; }
    public String name() { return name; }
    public boolean isBuiltIn() { return builtIn; }
    public boolean isDeleted() { return deleted; }
    public boolean isSystemStatusType() { return code.isSystemStatusCode(); }
}
