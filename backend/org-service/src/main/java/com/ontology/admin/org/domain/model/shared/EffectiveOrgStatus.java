package com.ontology.admin.org.domain.model.shared;

import com.ontology.admin.common.domain.ValueObject;

import java.util.List;
import java.util.Objects;

/**
 * EffectiveOrgStatus —— 组织**有效状态**派生只读值对象（本体 V2.4 §3 / A7）。
 *
 * 【为什么需要它】待办 4 裁决「停用父节点即整支下线」（方案 B），但采用 **B2 派生有效态**：
 * 不把父节点的停用写入子树 {@code status}，而是沿 {@link OrgPath} 祖先链做 AND 派生。
 * 这样既给出级联的语义观感，又不需要 {@code enable()}、状态回流公理、
 * {@code OrganizationEnabled} 事件或任何补偿动作。
 *
 * 【本体三条硬约束】
 *  1. **只读派生**：不持久化、不发事件、不参与状态流转、不出现在 DTO 可编辑字段；
 *  2. **祖先链完整性**：由 {@code OrgEffectiveStatusResolver} 强制校验（A20 / A1）；
 *  3. **R1 仅结构层**：只用于「能否挂新子 / 能否移入 / 树灰显」，**不影响 A2 登录 / A6 数据权限 / A14 会话复核**。
 *
 * 【不可变】record + {@code List.copyOf}，无 setter。
 *
 * @param status               派生结果（ENABLED / DISABLED）
 * @param disabledAncestorIds  导致有效停用的祖先 ID（按路径从根到父排序，不含自身）；
 *                             自身被停用时此列表为空，便于前端区分「自停」与「被祖先连带停用」
 */
public record EffectiveOrgStatus(OrgStatus status, List<String> disabledAncestorIds)
        implements ValueObject {

    public EffectiveOrgStatus {
        Objects.requireNonNull(status, "status 不能为空");
        Objects.requireNonNull(disabledAncestorIds, "disabledAncestorIds 不能为空");
        disabledAncestorIds = List.copyOf(disabledAncestorIds);
    }

    /** 全链路启用 */
    public static EffectiveOrgStatus enabled() {
        return new EffectiveOrgStatus(OrgStatus.ENABLED, List.of());
    }

    /** 无祖先上下文时使用（根组织、或调用方尚未加载祖先链）——等价于按本节点 status 判定 */
    public static EffectiveOrgStatus ofSelf(OrgStatus selfStatus) {
        return new EffectiveOrgStatus(selfStatus, List.of());
    }

    /**
     * 由 Resolver 组装：自身 status 与祖先链做 AND。
     * 只要自身停用或任一祖先停用，结果即为 DISABLED。
     */
    public static EffectiveOrgStatus derive(OrgStatus selfStatus, List<String> disabledAncestors) {
        List<String> ids = List.copyOf(Objects.requireNonNull(disabledAncestors, "disabledAncestors 不能为空"));
        OrgStatus result = (!selfStatus.isEnabled() || !ids.isEmpty())
                ? OrgStatus.DISABLED : OrgStatus.ENABLED;
        return new EffectiveOrgStatus(result, ids);
    }

    public boolean isEnabled() {
        return status.isEnabled();
    }

    public boolean isDisabled() {
        return !isEnabled();
    }

    /** 供领域异常与前端灰显提示使用，不落库、不入事件 */
    public String reason() {
        if (status.isEnabled()) {
            return "本组织及祖先链均为 ENABLED";
        }
        if (disabledAncestorIds.isEmpty()) {
            return "本组织自身已停用";
        }
        return "祖先链停用: " + String.join(" / ", disabledAncestorIds);
    }
}
