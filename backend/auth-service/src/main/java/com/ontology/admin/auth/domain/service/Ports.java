package com.ontology.admin.auth.domain.service;

import com.ontology.admin.auth.domain.model.identity.Email;
import com.ontology.admin.auth.domain.model.identity.Mobile;
import com.ontology.admin.auth.domain.model.shared.ActiveDuty;
import com.ontology.admin.auth.domain.model.shared.PermKey;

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

    /** A13：成员登录名全局查重 */
    public interface UsernameUniquenessPort {
        boolean exists(String username);
    }

    /** A3：权限并集由 Permission 上下文聚合后返回（PermissionGrantSpec 领域服务） */
    public interface PermissionGrantCollector {
        Set<PermKey> collect(String userId);
    }

    /** A16：查询某自然人已持有的履职身份，用于职责分离校验 */
    public interface DutyAssignmentPort {
        List<ActiveDuty> dutiesOf(String identityId);
    }

    /** CFG-01：三员管理功能开关（配置上下文下发，关闭时不签发履职身份） */
    public interface ThreeAdminFeaturePort {
        boolean enabled();
    }

    /** A14 / 决策2：服务端版本号，Redis INCR 单调递增 */
    public interface PermissionVersionPort {
        long current();
        boolean isStale(long sessionVersion);
        void increment();
    }
}
