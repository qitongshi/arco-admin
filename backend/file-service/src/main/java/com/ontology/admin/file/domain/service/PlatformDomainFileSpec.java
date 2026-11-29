package com.ontology.admin.file.domain.service;

import com.ontology.admin.common.domain.DomainRuleViolation;

import java.util.Objects;

/**
 * PlatformDomainFileSpec ——【A15 + A1】平台域文件隔离。
 *
 * 建模 §6 不变量原文：「平台域不得访问真实租户文件 (A15)」；
 * 本体 A15「PLATFORM 域成员…不得访问任何真实租户的业务数据」、
 * A1「隔离边界 = User，租户值域 = {真实租户ID} ∪ {PLATFORM}」。
 *
 * 判定三分支：
 *  - 请求方 PLATFORM、文件属真实租户 → **A15 拒绝**（平台域越权读租户数据）；
 *  - 请求方真实租户、文件属 PLATFORM → **A15 拒绝**（平台域文件不对外）；
 *  - 双方均真实租户但不相等 → **A1 拒绝**（跨租户访问）。
 *
 * 【边界】本规约只管「文件实体的直接读写」。异步物理清理订阅
 * {@code FileDeleted} 属 infrastructure 内部行为，不经过请求方域鉴权，
 * 不受本规约约束（否则会凭空造出「清理器无法删除租户文件」的规则）。
 *
 * 【C08 / 方案 A · 签名刻意不变】本规约继续接收<strong>裸字符串</strong>
 * {@code requesterTenantId}（由聚合从 {@code CallContext.requesterTenantId()} 取出后传入）：
 * 统一的是<strong>调用上下文的注入载体</strong>，不是所有方法的参数形状。
 * 保留裸字符串使 A1 / A15 的 fail-closed 防御成为值对象之外的<strong>第二层</strong>，
 * 空串 / 空白 / {@code null} 仍在此被拒，不因引入 {@code CallContext} 而被绕过。
 */
public final class PlatformDomainFileSpec {

    /** A4-2 系统保留 tenantId 哨兵 */
    public static final String PLATFORM_TENANT_ID = "PLATFORM";

    public static boolean isPlatformDomain(String tenantId) {
        return PLATFORM_TENANT_ID.equals(tenantId);
    }

    public static void assertDomainPresent(String tenantId) {
        if (tenantId == null || tenantId.isBlank()) {
            throw new DomainRuleViolation("A1", "请求方租户域不能为空（A1 租户隔离）");
        }
    }

    /** 上传前置：请求方域必须与文件归属域一致 */
    public void assertAccessible(String requesterTenantId, String ownerTenantId) {
        assertDomainPresent(requesterTenantId);
        Objects.requireNonNull(ownerTenantId, "文件归属租户不能为空");
        if (ownerTenantId.isBlank()) {
            throw new DomainRuleViolation("A1", "文件归属租户不能为空白");
        }
        boolean requesterIsPlatform = isPlatformDomain(requesterTenantId);
        boolean ownerIsPlatform = isPlatformDomain(ownerTenantId);
        if (requesterIsPlatform && !ownerIsPlatform) {
            throw new DomainRuleViolation("A15",
                    "PLATFORM 域不得访问真实租户业务数据（含文件）: " + ownerTenantId);
        }
        if (!requesterIsPlatform && ownerIsPlatform) {
            throw new DomainRuleViolation("A15",
                    "PLATFORM 域文件仅平台域可访问: " + requesterTenantId);
        }
        if (!requesterTenantId.equals(ownerTenantId)) {
            throw new DomainRuleViolation("A1",
                    "跨租户访问文件被拒: 请求方=" + requesterTenantId + ", 归属=" + ownerTenantId);
        }
    }
}
