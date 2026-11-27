package com.ontology.admin.auth.infrastructure.persistence;

import com.ontology.admin.auth.domain.model.session.SessionId;
import com.ontology.admin.auth.domain.model.session.SessionState;
import com.ontology.admin.auth.domain.model.shared.IdentityId;
import com.ontology.admin.auth.domain.repository.AuthRepositories;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * SessionState 聚合仓储（内存适配器）。
 *
 * !!! 生产替换点 !!! Step 4 替换为 Redis：
 *   key   = auth:session:{sessionId}
 *   value = 服务端会话态（permKeys / activeDuty / permVersion 全在这里）
 *   TTL   = 与 token 有效期一致
 * invalidateByIdentityId 需维护 identityId → sessionId 的反向索引，
 * 或依赖 A14 每次请求复核 identity 状态（本实现采用后者 + 显式批量失效）。
 */
public final class InMemorySessionStateRepository
        implements AuthRepositories.SessionStateRepository {

    private final Map<String, SessionState> byId = new LinkedHashMap<>();

    @Override public Optional<SessionState> findById(SessionId id) {
        return Optional.ofNullable(byId.get(id.value()));
    }

    @Override public SessionState save(SessionState aggregate) {
        byId.put(aggregate.id().value(), aggregate);
        return aggregate;
    }

    @Override public void invalidateByIdentityId(IdentityId identityId) {
        byId.values().stream()
                .filter(s -> s.identityId().equals(identityId))
                .forEach(SessionState::invalidate);
    }

    @Override public List<SessionState> findActiveSessions(IdentityId identityId) {
        return byId.values().stream()
                .filter(s -> s.identityId().equals(identityId))
                .filter(s -> !s.invalidated())
                .toList();
    }
}
