package com.ontology.admin.auth.infrastructure.acl;

import com.ontology.admin.auth.domain.model.shared.ActiveDuty;
import com.ontology.admin.auth.domain.model.shared.AdminDutyType;
import com.ontology.admin.auth.domain.model.shared.DutyScope;
import com.ontology.admin.auth.domain.model.shared.TenantId;
import com.ontology.admin.auth.domain.service.Ports;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 三员履职身份分配 ACL 适配器（内存实现）。
 *
 * Step 4 替换为 Permission 上下文的 Role/三员分配表查询：
 *  - 平台层：三员必须由 3 个不同自然人担任（静态互斥，DutySeparationMatrix 判定）；
 *  - 租户层：允许兼任，但需平台 SEC_ADMIN 审批（isConcurrentDutyApproved）。
 */
public final class InMemoryDutyAssignmentPort implements Ports.DutyAssignmentPort {

    private final Map<String, List<ActiveDuty>> duties = new LinkedHashMap<>();
    private final Set<String> approved = new HashSet<>();

    private static String key(String identityId, String tenantId) {
        return identityId + "|" + tenantId;
    }

    public InMemoryDutyAssignmentPort assign(String identityId, String tenantId,
                                             DutyScope scope, AdminDutyType duty) {
        duties.computeIfAbsent(key(identityId, tenantId), k -> new ArrayList<>())
                .add(new ActiveDuty(scope, duty, new TenantId(tenantId)));
        return this;
    }

    /** 平台 SEC_ADMIN 审批租户层兼任 */
    public InMemoryDutyAssignmentPort approveConcurrentDuty(String identityId, String tenantId) {
        approved.add(key(identityId, tenantId));
        return this;
    }

    @Override public List<ActiveDuty> dutiesOf(String identityId, String tenantId) {
        return List.copyOf(duties.getOrDefault(key(identityId, tenantId), List.of()));
    }

    @Override public boolean isConcurrentDutyApproved(String identityId, String tenantId) {
        return approved.contains(key(identityId, tenantId));
    }
}
