package com.ontology.admin.auth.domain.repository;

import com.ontology.admin.auth.domain.model.identity.Email;
import com.ontology.admin.auth.domain.model.identity.Mobile;
import com.ontology.admin.auth.domain.model.identity.UserIdentity;
import com.ontology.admin.auth.domain.model.member.User;
import com.ontology.admin.auth.domain.model.session.SessionId;
import com.ontology.admin.auth.domain.model.session.SessionState;
import com.ontology.admin.auth.domain.model.shared.IdentityId;
import com.ontology.admin.auth.domain.model.shared.TenantId;
import com.ontology.admin.auth.domain.model.shared.UserId;
import com.ontology.admin.common.domain.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Auth 上下文仓储契约（domain 层接口，实现在 infrastructure）。
 * 按聚合边界存取完整聚合，不是表映射 DAO。
 */
public final class AuthRepositories {

    private AuthRepositories() {}

    public interface UserIdentityRepository extends Repository<UserIdentity, IdentityId> {
        Optional<UserIdentity> findByEmail(Email email);
        Optional<UserIdentity> findByMobile(Mobile mobile);
        /** A13 全局查重由 IdentityUniquenessPort 复用本仓储实现 */
    }

    public interface UserRepository extends Repository<User, UserId> {
        /** 登录时列出自然人的全部可用成员关系（TenantSelector 使用） */
        List<User> findAvailableByIdentityId(IdentityId identityId);
        Optional<User> findByTenantAndUsername(TenantId tenantId, String username);
        Optional<User> findByTenantAndId(TenantId tenantId, UserId userId);
    }

    public interface SessionStateRepository extends Repository<SessionState, SessionId> {
        /** A14：identity 停用/改密时批量失效该自然人的全部会话 */
        void invalidateByIdentityId(IdentityId identityId);
        List<SessionState> findActiveSessions(IdentityId identityId);
    }
}
