package com.ontology.admin.org.domain.repository;

import com.ontology.admin.common.domain.Repository;
import com.ontology.admin.org.domain.model.Organization;
import com.ontology.admin.org.domain.model.shared.OrgId;

import java.util.List;
import java.util.Optional;

/**
 * Organization 仓储契约（建模文档 §4：findTree / findSubtreeByPath / findById / save）。
 *
 * 【A20 物化路径完整性 / 达梦兼容 / Step 4 硬要求】findSubtreeByPath 入参是
 * {@link com.ontology.admin.org.domain.model.shared.OrgPath#subtreeLikePrefix()} 产出的
 * '/1/5/%'，实现层必须生成
 * {@code LIKE ? ESCAPE '\'}，不得使用 MySQL 专有路径函数，也不能省略 ESCAPE
 * （省略则 '_' 变单字符通配，会跨组织误匹配）。
 *
 * 【V2.4 派生链取数口径，不新增端口】`effectiveStatus` 是只读派生值，**不落库**；
 * 查询侧用 `findTree()` 取回整棵组织树，按目标 `orgPath` 的祖先段
 * 从根到直接父筛出祖先链，交给 `OrgEffectiveStatusResolver` 做 AND 派生（A7 / A20）。
 * 祖先链必须与路径段逐一对应，缺段 / 乱序一律按数据损坏拒绝；
 * 严禁把派生值写入事件载荷或 DTO 可编辑字段。
 */
public final class OrgRepositories {

    private OrgRepositories() {}

    public interface OrganizationRepository extends Repository<Organization, OrgId> {

        /** 完整组织树 */
        List<Organization> findTree();

        /** 子树：LIKE 前缀匹配，返回以给定路径为前缀的所有后代（不含路径自身的父节点） */
        List<Organization> findSubtreeByPath(String likePrefix);

        /** 全局唯一根组织（幂等检查：整棵树只能有一个根） */
        Optional<Organization> findRoot();

        boolean existsById(OrgId orgId);
    }
}
