package com.ontology.admin.org.domain.service;

import com.ontology.admin.org.domain.model.shared.OrgId;
import com.ontology.admin.org.domain.model.shared.TenantId;

/**
 * Org 上下文 ACL 端口（接口在 domain，实现全部在 infrastructure）。
 * 与 auth / permission / tenant 的 Ports 完全独立，跨上下文一律走字符串协议。
 *
 * 【V2.4】`effectiveStatus` 由本上下文内的 `orgPath` 祖先链派生，**不跨上下文取数、
 * 不新增端口**；R1 第③项「禁止向有效停用分支挂载新成员」属于 Auth 上下文职责，
 * 留待 Step 4 由 Auth ACL 落地（domain 层无成员聚合，本版只定义边界）。
 */
public final class Ports {

    private Ports() {}

    /**
     * A7 删除前置的引用检查。
     * 建模文档 §5 已定口径：引用检查统一走开放接口 ACL，消除 V1.1 的"或"字歧义。
     * hasMembers 需跨 Auth 上下文（成员隶属组织），Step 4 由 Feign + 本地快照实现。
     */
    public interface OrgReferencePort {
        boolean hasChildren(OrgId orgId, TenantId tenantId);

        boolean hasMembers(OrgId orgId, TenantId tenantId);
    }

    /**
     * A4-2 / A15：平台域哨兵组织校验。
     * 平台域根组织恒为 PLATFORM_ORG，不参与租户树的移动/停用/删除。
     */
    public interface PlatformOrgPort {
        boolean isPlatformDomain(TenantId tenantId);
    }
}
