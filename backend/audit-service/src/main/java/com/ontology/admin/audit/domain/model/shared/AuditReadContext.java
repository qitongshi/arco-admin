package com.ontology.admin.audit.domain.model.shared;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.common.domain.ValueObject;

import java.util.Objects;

/**
 * AuditReadContext —— A17 独占读的**判定上下文**（规约输入载体，不是本体领域概念）。
 *
 * 建模 §7 {@code AuditQueryService.query(requesterDuty, tenantScope, condition)} 把
 * 三个判定入参编组为一个不可变值对象，便于规约实现 {@code Specification<T>} 并让
 * 「鉴权通过」与「访问留痕」拿到同一份上下文（避免两处传参漂移）。
 *
 * 【C 组来源顺延 —— 本版最重要的边界】
 * {@code requesterDuty} / {@code dutyScope} 的**取值来源**是 A16 的
 * {@code identityIdOf(userId)} 映射与服务端会话态 {@code ActiveDuty}（本体 V2.4 已收紧
 * 判定主体到 identityId），属 C 组 Step 4 前置待办。本版**不自行假设映射规则**：
 * 由 application 从会话态解析后以字符串形式传入，domain 只按本体 A4-1 / A4-2
 * 的语义做判定（见 {@link com.ontology.admin.audit.domain.service.AuditReadPermissionSpec}）。
 *
 * 【零跨上下文依赖】三员枚举与平台哨兵一律用字符串协议，不 import
 * permission-service 的 {@code AdminDutyType} / {@code DutyScope}。
 */
public final class AuditReadContext implements ValueObject {

    private final String requesterIdentityId;
    private final String requesterUserId;
    private final String requesterUsername;
    private final String requesterDuty;
    private final String dutyScope;
    private final String requesterTenantId;
    private final String targetTenantId;

    public AuditReadContext(String requesterIdentityId, String requesterUserId,
                            String requesterUsername, String requesterDuty, String dutyScope,
                            String requesterTenantId, String targetTenantId) {
        this.requesterIdentityId = requireText(requesterIdentityId, "requesterIdentityId");
        this.requesterUserId = requireText(requesterUserId, "requesterUserId");
        this.requesterUsername = requireText(requesterUsername, "requesterUsername");
        this.requesterDuty = requireText(requesterDuty, "requesterDuty");
        this.dutyScope = requireText(dutyScope, "dutyScope");
        this.requesterTenantId = requireText(requesterTenantId, "requesterTenantId");
        this.targetTenantId = requireText(targetTenantId, "targetTenantId");
    }

    private static String requireText(String raw, String name) {
        Objects.requireNonNull(raw, name + " 不能为空");
        if (raw.isBlank()) {
            throw new DomainRuleViolation("A17", name + " 不能为空白");
        }
        return raw;
    }

    public String requesterIdentityId() { return requesterIdentityId; }
    public String requesterUserId() { return requesterUserId; }
    public String requesterUsername() { return requesterUsername; }
    public String requesterDuty() { return requesterDuty; }
    public String dutyScope() { return dutyScope; }
    public String requesterTenantId() { return requesterTenantId; }
    public String targetTenantId() { return targetTenantId; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AuditReadContext c)) return false;
        return requesterIdentityId.equals(c.requesterIdentityId)
                && requesterUserId.equals(c.requesterUserId)
                && requesterUsername.equals(c.requesterUsername)
                && requesterDuty.equals(c.requesterDuty)
                && dutyScope.equals(c.dutyScope)
                && requesterTenantId.equals(c.requesterTenantId)
                && targetTenantId.equals(c.targetTenantId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(requesterIdentityId, requesterUserId, requesterUsername,
                requesterDuty, dutyScope, requesterTenantId, targetTenantId);
    }

    @Override
    public String toString() {
        return "AuditReadContext[" + requesterDuty + "@" + dutyScope + "]";
    }
}
