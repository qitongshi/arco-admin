package com.ontology.admin.permission.domain.model.shared;

import com.ontology.admin.common.domain.ValueObject;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * DataScopeDecision —— A6 数据可见性判定结果。
 *
 * 【对建模文档的关键修正】建模文档把 DataScopeResolver 输出简写为 visibleOrgIds，
 * 但 A6 明确 SELF = 仅本人（userId 维度）。若只输出组织集合，SELF 必然被隐式
 * 降级成「主属组织」（DEPT 语义），正是进度审计 P0-1 的根因。
 * 因此本对象同时保留「本人维度」与「组织维度」，并提供唯一的判定入口 canSee()。
 */
public final class DataScopeDecision implements ValueObject {

    private final boolean allData;
    private final String selfUserId;          // 非 null 表示包含「仅本人」维度
    private final Set<String> visibleOrgIds;

    private DataScopeDecision(boolean allData, String selfUserId, Set<String> visibleOrgIds) {
        this.allData = allData;
        this.selfUserId = selfUserId;
        this.visibleOrgIds = Set.copyOf(visibleOrgIds);
    }

    /** A6：无规则时的最小权限，只看自己，绝不落到组织维度 */
    public static DataScopeDecision self(String userId) {
        return new DataScopeDecision(false, Objects.requireNonNull(userId, "userId 不能为空"), Set.of());
    }

    public static DataScopeDecision all() {
        return new DataScopeDecision(true, null, Set.of());
    }

    public static DataScopeDecision orgs(Set<String> orgIds) {
        return new DataScopeDecision(false, null, orgIds);
    }

    /** 多角色取并集（权限只扩不缩）；ALL 为最大范围直接短路 */
    public static DataScopeDecision merge(Collection<DataScopeDecision> decisions, String userId) {
        Objects.requireNonNull(decisions, "decisions 不能为空");
        if (decisions.isEmpty()) {
            return self(Objects.requireNonNull(userId, "userId 不能为空"));
        }
        if (decisions.stream().anyMatch(DataScopeDecision::allData)) {
            return all();
        }
        Set<String> orgIds = new LinkedHashSet<>();
        boolean includeSelf = false;
        for (DataScopeDecision d : decisions) {
            orgIds.addAll(d.visibleOrgIds);
            includeSelf |= d.selfUserId != null;
        }
        return new DataScopeDecision(false, includeSelf ? userId : null, orgIds);
    }

    /** 唯一的数据可见性判定入口；SELF 只比 userId，绝不与组织维度混淆 */
    public boolean canSee(String ownerUserId, String ownerOrgId) {
        if (allData) {
            return true;
        }
        if (selfUserId != null && selfUserId.equals(ownerUserId)) {
            return true;
        }
        return ownerOrgId != null && visibleOrgIds.contains(ownerOrgId);
    }

    public boolean allData() {
        return allData;
    }

    public boolean isSelfOnly() {
        return !allData && visibleOrgIds.isEmpty() && selfUserId != null;
    }

    public String selfUserId() {
        return selfUserId;
    }

    public Set<String> visibleOrgIds() {
        return visibleOrgIds;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof DataScopeDecision d
                && allData == d.allData
                && Objects.equals(selfUserId, d.selfUserId)
                && visibleOrgIds.equals(d.visibleOrgIds);
    }

    @Override
    public int hashCode() {
        return Objects.hash(allData, selfUserId, visibleOrgIds);
    }

    @Override
    public String toString() {
        return "DataScopeDecision{all=" + allData + ", self=" + selfUserId
                + ", orgs=" + visibleOrgIds + "}";
    }
}
