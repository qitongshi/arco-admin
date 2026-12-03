package com.ontology.admin.auth.domain.model.shared;

import com.ontology.admin.common.domain.EntityId;

/**
 * orgId —— 组织 ID（本体 Organization.orgId）。
 * 单租户下允许以根组织哨兵作为默认值，保证 User.orgId 必填约束成立。
 */
public final class OrgId extends EntityId {

    public static final String ROOT_ORG = "ROOT_ORG";

    public OrgId(String value) { super(value); }

    public static OrgId root() { return new OrgId(ROOT_ORG); }
}
