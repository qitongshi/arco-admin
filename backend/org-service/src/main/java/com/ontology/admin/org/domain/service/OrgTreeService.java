package com.ontology.admin.org.domain.service;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.org.domain.model.Organization;
import com.ontology.admin.org.domain.model.shared.OrgId;
import com.ontology.admin.org.domain.model.shared.OrgPath;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * OrgTreeService —— 组织树移动领域服务（建模文档 §4 / **本体 A20** 不变量落点）。
 *
 * 【A20 根约束分层】组织树每租户唯一根：禁止 newParent=null、禁止根移动；
 * 菜单树按 A20 允许多个顶级节点，二者不得复用同一根约束实现。
 * 跨租户仍归 A1、平台哨兵仍归 A15，均不改挂 A20。
 *
 * 「移动节点 = 改 parentId + 重算整棵子树 orgPath，单事务完成」是跨聚合不变量。
 * 单聚合无法改写兄弟聚合，因此编排权放领域服务（domain 层），不外放 application：
 *  - 领域服务用 OrgPath.rebase() 一次算好所有节点新路径；
 *  - 对每个聚合调用 applyRebase() 落状态；
 *  - 返回 MoveResult(toSave)，application 只在同一本地事务里逐个 save，不得自行拼路径。
 *
 * 【防环 O(1)】OrgTreeCycleSpec 用物化路径前缀判定，无需逐层回溯 parentId。
 * 【事件风暴抑制】只有被移动节点发 OrgMoved + OrgTreeChanged，后代仅改路径不发事件，
 *   affectedOrgIds 已把整棵子树纳入合并事实，Permission 据此整体重建快照。
 */
public final class OrgTreeService {

    private final OrgTreeCycleSpec cycleSpec;
    private final OrgSameTenantSpec sameTenantSpec;

    public OrgTreeService(OrgTreeCycleSpec cycleSpec, OrgSameTenantSpec sameTenantSpec) {
        this.cycleSpec = Objects.requireNonNull(cycleSpec);
        this.sameTenantSpec = Objects.requireNonNull(sameTenantSpec);
    }

    public OrgTreeService() {
        this(new OrgTreeCycleSpec(), new OrgSameTenantSpec());
    }

    /**
     * @param moving     被移动节点（禁止为根节点；组织树有且仅有一个根）
     * @param newParent  新父节点（必须同租户、且不在 moving 子树内）
     * @param subtree    moving 的所有后代（由仓储 findSubtreeByPath(subtreeLikePrefix) 取出，不含 moving 自身）
     * @param now        事件发生时刻，由 application 显式传入（domain 不读系统时钟）
     */
    public MoveResult moveSubtree(Organization moving, Organization newParent,
                                  List<Organization> subtree, Instant now) {
        Objects.requireNonNull(moving, "moving 不能为空");
        Objects.requireNonNull(now, "now 不能为空");
        // newParent=null 是业务语义「移出树成为新根」，归 A20 唯一根约束，不用 NPE 掩盖领域规则
        if (newParent == null) {
            throw new DomainRuleViolation("A20",
                    "组织树必须有且仅有一个根，禁止把节点移出树成为新根");
        }
        List<Organization> descendants = subtree == null ? List.of() : List.copyOf(subtree);

        if (moving.isRoot()) {
            throw new DomainRuleViolation("A20",
                    "租户根组织不得移动（组织树有且仅有一个根）: " + moving.id().value());
        }
        if (moving.isPlatformSentinel() || newParent.isPlatformSentinel()) {
            throw new DomainRuleViolation("A15",
                    "平台哨兵组织不参与租户树移动");
        }
        cycleSpec.assertNoCycle(moving, newParent);
        sameTenantSpec.assertSameTenant(moving, newParent);

        // 防御脏数据：传入的后代必须真的落在 moving 子树内
        for (Organization d : descendants) {
            if (!moving.orgPath().contains(d.orgPath())) {
                throw new DomainRuleViolation("A20",
                        "子树节点不属于被移动节点，拒绝重算: " + d.id().value()
                                + " path=" + d.orgPath().value());
            }
            if (!d.tenantId().value().equals(moving.tenantId().value())) {
                throw new DomainRuleViolation("A1",
                        "子树节点跨租户，拒绝重算: " + d.id().value());
            }
        }

        OrgPath oldParentPath = moving.orgPath().parentPath();
        OrgPath newParentPath = newParent.orgPath();
        OrgPath movingOldPath = moving.orgPath();
        OrgPath movingNewPath = movingOldPath.rebase(oldParentPath, newParentPath);
        OrgId oldParentId = moving.parentId();
        String oldOrgPath = movingOldPath.value();

        // ① 被移动节点：旧父前缀 → 新父前缀，并改写 parentId
        moving.applyRebase(oldParentPath, newParentPath, newParent.id(), true);
        // ② 所有后代：以被移动节点的旧路径为前缀 → 新路径，parentId 不变
        for (Organization d : descendants) {
            d.applyRebase(movingOldPath, movingNewPath, null, false);
        }

        Set<String> affected = new LinkedHashSet<>();
        affected.add(moving.id().value());
        descendants.forEach(d -> affected.add(d.id().value()));
        int subtreeSize = affected.size();

        moving.registerMoved(oldParentId, newParent.id(), oldOrgPath,
                subtreeSize, affected, now);

        List<Organization> toSave = new ArrayList<>();
        toSave.add(moving);
        toSave.addAll(descendants);
        return new MoveResult(List.copyOf(toSave), oldOrgPath,
                movingNewPath.value(), Set.copyOf(affected));
    }

    /** 领域服务输出：单事务内需要保存的全部聚合 + 审计信息 */
    public record MoveResult(
            List<Organization> toSave,
            String oldOrgPath,
            String newOrgPath,
            Set<String> affectedOrgIds) {

        public MoveResult {
            toSave = List.copyOf(toSave);
            affectedOrgIds = Set.copyOf(affectedOrgIds);
        }

        public int size() {
            return affectedOrgIds.size();
        }
    }
}
