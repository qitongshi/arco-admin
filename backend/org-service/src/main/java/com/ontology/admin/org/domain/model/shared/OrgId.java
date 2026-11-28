package com.ontology.admin.org.domain.model.shared;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.common.domain.EntityId;

/**
 * 组织标识（本体 Organization.orgId）。
 * A4-2：PLATFORM_ORG 为平台域组织哨兵，保证 User.orgId 必填约束成立。
 *
 * 【A20 物化路径完整性】orgId 是 OrgPath 的一个路径段，禁止含 '/' 与首尾空白，
 * 否则 '/1/5/12/' 的段边界会被破坏，子树查询与防环判定全部失效。
 * LIKE 通配符（'_' / '%'）不在此禁止：A4-2 哨兵含下划线，由 OrgPath.subtreeLikePrefix()
 * 统一转义输出，避免与本体字符集冲突。
 */
public final class OrgId extends EntityId {

    public static final String PLATFORM_ORG = "PLATFORM_ORG";

    public OrgId(String value) {
        super(value);
        String v = value();
        if (v.indexOf('/') >= 0 || v.trim().length() != v.length()) {
            throw new DomainRuleViolation("A20",
                    "orgId 不得含 '/' 或首尾空白（会破坏 OrgPath）: " + v);
        }
    }

    public static OrgId platformRoot() {
        return new OrgId(PLATFORM_ORG);
    }

    public boolean isPlatformOrg() {
        return PLATFORM_ORG.equals(value());
    }
}
