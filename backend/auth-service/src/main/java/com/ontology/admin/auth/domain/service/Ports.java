package com.ontology.admin.auth.domain.service;

import com.ontology.admin.auth.domain.model.identity.Email;
import com.ontology.admin.auth.domain.model.identity.Mobile;
import com.ontology.admin.auth.domain.model.shared.ActiveDuty;
import com.ontology.admin.auth.domain.model.shared.PermKey;
import com.ontology.admin.auth.domain.model.shared.TenantId;

import java.util.List;
import java.util.Set;

/**
 * 领域层端口集合（Ports）：接口定义在 domain，实现全部在 infrastructure 的 ACL 适配器。
 * 这些端口是防腐层的内边界，保证 domain 不依赖 Spring / Feign / Redis / MyBatis。
 */
public final class Ports {

    private Ports() {}

    /** 口令哈希与校验（infrastructure 用 BCrypt 等实现） */
    public interface PasswordHasher {
        String hash(String raw);
        boolean matches(String raw, String hash);
    }

    /** A13：自然人凭证全局查重（DB 唯一索引兜底） */
    public interface IdentityUniquenessPort {
        boolean existsByEmail(Email email);
        boolean existsByMobile(Mobile mobile);
    }

    /** A13：成员登录名租户内查重 */
    public interface UsernameUniquenessPort {
        boolean existsInTenant(TenantId tenantId, String username);
    }

    /** A2 / A14：租户状态 ACL 本地快照（高优先级事件通道维护） */
    public interface TenantStatusPort {
        boolean isAvailable(TenantId tenantId);      // ENABLED ∧ 未过期
        boolean isPlatformDomain(TenantId tenantId); // A15
        /** 登录三段式解析：按 tenantCode 反查 tenantId；找不到返回 null */
        TenantId resolveTenantId(String tenantCode);
    }

    /** A1：组织归属校验（跨上下文经 Org ACL，不直连组织库） */
    public interface OrgTenantPort {
        boolean belongsToTenant(String orgId, TenantId tenantId);
        List<String> subtreeOrgIds(String orgPath);   // A6 DEPT_AND_CHILD 展开
    }

    /** A3：权限并集由 Permission 上下文聚合后返回（PermissionGrantSpec 领域服务） */
    public interface PermissionGrantCollector {
        Set<PermKey> collect(String userId, TenantId tenantId);
    }

    /** A16：查询某自然人已持有的履职身份，用于职责分离校验 */
    public interface DutyAssignmentPort {
        List<ActiveDuty> dutiesOf(String identityId, String tenantId);
        /** 租户层兼任是否已获平台 SEC_ADMIN 审批 */
        boolean isConcurrentDutyApproved(String identityId, String tenantId);
    }

    /** A14 / 决策2：服务端版本号，Redis INCR 单调递增 */
    public interface PermissionVersionPort {
        long current(TenantId tenantId);
        boolean isStale(TenantId tenantId, long sessionVersion);
        void increment(TenantId tenantId);
    }
}
