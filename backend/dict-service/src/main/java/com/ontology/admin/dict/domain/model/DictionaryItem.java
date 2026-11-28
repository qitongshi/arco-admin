package com.ontology.admin.dict.domain.model;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.dict.domain.model.shared.*;

import java.util.Objects;

/**
 * DictionaryItem —— 聚合内实体（本体 DictionaryItem，建模文档 §5 类图）。
 *
 * 【组合边界】DictionaryType 是唯一聚合根，本类是 1:N 组合中的实体：
 *  - 不继承 AggregateRoot、不注册领域事件、不单独有 Repository；
 *  - 构造器与状态变更方法均为**包私有**，禁止脱离类型在 application / interfaces 层直接操作；
 *  - 状态变更入口只有 DictionaryType.disableItem()（前置 A9 引用检查）
 *    与 DictionaryType.enableItem()（A19 状态回流，无需 A9 检查）；
 *  - A19：ENABLED ↔ DISABLED 双向幂等，itemValue 永不可改。
 *
 * 字段严格对齐本体：dictItemId / dictTypeId / itemLabel / itemValue / sortOrder / status / extraJson。
 */
public final class DictionaryItem {

    private final DictItemId id;
    private final DictCode dictTypeCode;      // 冗余持有，供 A9 开放接口查询（语义同源，非新概念）
    private String itemLabel;
    private final ItemValue itemValue;        // 不可变：取值不允许修改（A9 / A19）
    private int sortOrder;
    private DictItemStatus status;
    private DictItemExtra extra;

    /** 包私有：只能由 DictionaryType 创建 */
    DictionaryItem(DictItemId id, DictCode dictTypeCode, String itemLabel,
                   ItemValue itemValue, int sortOrder, DictItemStatus status,
                   DictItemExtra extra) {
        this.id = Objects.requireNonNull(id, "dictItemId 不能为空");
        this.dictTypeCode = Objects.requireNonNull(dictTypeCode, "dictTypeCode 不能为空");
        this.itemLabel = requireLabel(itemLabel);
        this.itemValue = Objects.requireNonNull(itemValue, "itemValue 不能为空");
        this.sortOrder = sortOrder;
        this.status = Objects.requireNonNull(status, "status 不能为空");
        this.extra = extra == null ? DictItemExtra.empty() : extra;
    }

    /** infrastructure 从同一聚合的持久化行重建（仍为包私有） */
    static DictionaryItem restore(DictItemId id, DictCode dictTypeCode, String itemLabel,
                                  ItemValue itemValue, int sortOrder, DictItemStatus status,
                                  DictItemExtra extra) {
        return new DictionaryItem(id, dictTypeCode, itemLabel, itemValue,
                sortOrder, status, extra);
    }

    /** 包私有：由 DictionaryType 在 A9 引用检查通过后调用（幂等） */
    void disable() {
        if (status == DictItemStatus.DISABLED) {
            return;                                  // 幂等
        }
        this.status = DictItemStatus.DISABLED;
    }

    /** 包私有：A19 状态回流，原地恢复为 ENABLED（幂等，不改 itemValue） */
    void enable() {
        if (status == DictItemStatus.ENABLED) {
            return;                                  // A19 幂等
        }
        this.status = DictItemStatus.ENABLED;
    }

    /** 包私有：仅允许改展示属性，itemValue 永不改（A9 语义稳定） */
    void changePresentation(String label, int order, DictItemExtra extra) {
        this.itemLabel = requireLabel(label);
        this.sortOrder = order;
        this.extra = extra == null ? DictItemExtra.empty() : extra;
    }

    private static String requireLabel(String label) {
        Objects.requireNonNull(label, "itemLabel 不能为空");
        if (label.isBlank()) {
            throw new DomainRuleViolation("A9", "itemLabel 不能为空白");
        }
        return label;
    }

    // ---------- 只读访问 ----------

    public DictItemId id() { return id; }
    public DictCode dictTypeCode() { return dictTypeCode; }
    public String itemLabel() { return itemLabel; }
    public ItemValue value() { return itemValue; }
    public int sortOrder() { return sortOrder; }
    public DictItemStatus status() { return status; }
    public DictItemExtra extra() { return extra; }
    public boolean isEnabled() { return status.isEnabled(); }
}
