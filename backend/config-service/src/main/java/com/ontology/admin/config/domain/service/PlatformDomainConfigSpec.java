package com.ontology.admin.config.domain.service;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.config.domain.model.SystemConfig;
import com.ontology.admin.config.domain.model.shared.ConfigScope;

import java.util.Objects;

/**
 * PlatformDomainConfigSpec ——【A15】平台域配置隔离。
 *
 * 本体 A15 原文：PLATFORM 域成员只能访问 scope=PLATFORM 的配置与三员管理功能，
 * **不得访问任何真实租户的业务数据**。落到配置上下文即双向判定：
 *  - scope=PLATFORM 的配置：仅平台域可读写；
 *  - scope=TENANT 的配置：平台域不可读写（属真实租户业务数据）。
 *
 * 【重要边界：A10 覆盖解析不受本规约约束】
 * 本规约只管「直接读写配置实体的管理操作」。运行时按 A10 计算生效值
 * （`ConfigScopeSpec.resolveAll`）时，租户域**必须能读到** PLATFORM 层默认值，
 * 否则「TENANT 覆盖 PLATFORM」失去意义。若把本规约套到生效值解析上，
 * 会凭空造出本体没有的规则「租户不能读平台默认配置」——这是明确禁止的。
 * 两者分治：管理侧受 A15，解析侧受 A10。
 *
 * 【C08 / 方案 A · 签名刻意不变】本规约继续接收<strong>裸字符串</strong>
 * {@code requesterTenantId}（由聚合从 {@code CallContext.requesterTenantId()} 取出后传入）：
 * 统一的是<strong>调用上下文的注入载体</strong>，不是所有方法的参数形状。
 * 保留裸字符串使 A1 / A15 的 fail-closed 防御成为值对象之外的<strong>第二层</strong>，
 * 空串 / 空白 / {@code null} 仍在此被拒，不因引入 {@code CallContext} 而被绕过。
 */
public final class PlatformDomainConfigSpec {

    /** A4-2 系统保留 tenantId 哨兵；注意与 ConfigScope.PLATFORM 语义不同（一个是域，一个是 scope 值） */
    public static final String PLATFORM_TENANT_ID = "PLATFORM";

    public static boolean isPlatformDomain(String tenantId) {
        return PLATFORM_TENANT_ID.equals(tenantId);
    }

    public static void assertDomainPresent(String requesterTenantId) {
        if (requesterTenantId == null || requesterTenantId.isBlank()) {
            throw new DomainRuleViolation("A1", "请求方租户域不能为空（A1 租户隔离）");
        }
    }

    /** 聚合已存在时的管理侧读写前置 */
    public void assertAccessible(String requesterTenantId, SystemConfig config) {
        Objects.requireNonNull(config, "SystemConfig 不能为空");
        assertScopeAccessible(requesterTenantId, config.scope());
    }

    /** 创建前置（尚无需构造聚合） */
    public void assertScopeAccessible(String requesterTenantId, ConfigScope scope) {
        assertDomainPresent(requesterTenantId);
        Objects.requireNonNull(scope, "scope 不能为空");
        boolean requesterIsPlatform = isPlatformDomain(requesterTenantId);
        if (scope.isPlatform() && !requesterIsPlatform) {
            throw new DomainRuleViolation("A15",
                    "scope=PLATFORM 的配置仅平台域可读写，真实租户域不得访问: " + requesterTenantId);
        }
        if (scope.isTenant() && requesterIsPlatform) {
            throw new DomainRuleViolation("A15",
                    "PLATFORM 域不得访问真实租户业务数据（含 scope=TENANT 配置）");
        }
    }
}
