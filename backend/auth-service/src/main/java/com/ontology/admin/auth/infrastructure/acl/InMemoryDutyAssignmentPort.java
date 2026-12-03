package com.ontology.admin.auth.infrastructure.acl;

import com.ontology.admin.auth.domain.model.shared.ActiveDuty;
import com.ontology.admin.auth.domain.model.shared.AdminDutyType;
import com.ontology.admin.auth.domain.service.Ports;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 三员履职身份分配 ACL 适配器（内存实现）。
 *
 * Step 4 替换为 Permission 上下文的 Role/三员分配表查询：
 * 全局静态互斥，同一自然人不得兼任两员（DutySeparationMatrix 判定）。
 */
public final class InMemoryDutyAssignmentPort implements Ports.DutyAssignmentPort {

    private final Map<String, List<ActiveDuty>> duties = new LinkedHashMap<>();

    public InMemoryDutyAssignmentPort assign(String identityId, AdminDutyType duty) {
        duties.computeIfAbsent(identityId, k -> new ArrayList<>())
                .add(new ActiveDuty(duty));
        return this;
    }

    @Override public List<ActiveDuty> dutiesOf(String identityId) {
        return List.copyOf(duties.getOrDefault(identityId, List.of()));
    }
}
