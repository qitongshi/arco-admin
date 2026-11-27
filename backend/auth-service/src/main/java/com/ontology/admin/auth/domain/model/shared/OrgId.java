package com.ontology.admin.auth.domain.model.shared;

import com.ontology.admin.common.domain.EntityId;

/**
 * orgId —— 组织 ID（本体 Organization.orgId）。
 * 平台域取 PLATFORM_ORG 哨兵（A15），保证 User.orgId 必填约束成立。
 */
public final class OrgId extends EntityId {

    public static final String PLATFORM_ORG = "PLATFORM_ORG";

    public OrgId(String value) { super(value); }

    public static OrgId platformRoot() { return new OrgId(PLATFORM_ORG); }

    public boolean isPlatformSentinel() { return PLATFORM_ORG.equals(value()); }
}
