package com.ontology.admin.auth.application.support;

import com.ontology.admin.auth.domain.model.session.SessionId;
import com.ontology.admin.auth.domain.model.session.SessionState;
import com.ontology.admin.auth.domain.model.shared.ActiveDuty;
import com.ontology.admin.auth.domain.model.shared.AdminDutyType;
import com.ontology.admin.auth.domain.model.shared.IdentityId;
import com.ontology.admin.auth.domain.model.shared.PermKey;
import com.ontology.admin.auth.domain.model.shared.UserId;
import com.ontology.admin.auth.domain.service.DutySeparationSpec;
import com.ontology.admin.auth.domain.service.Ports;
import com.ontology.admin.common.domain.IdGenerator;

import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * SessionMaterializer —— 应用层会话装配器（只编排，不写业务判定）。
 *
 * 三项输入分别委托给领域端口/领域服务，本类不自行拼装任何规则：
 *  - A16 履职身份判定 → DutySeparationSpec.resolveOnLogin
 *  - A3  权限并集     → PermissionGrantCollector（Permission 上下文的 PermissionGrantSpec）
 *  - A14 permVersion  → PermissionVersionPort
 *
 * 这样"贫血应用服务"不会变成"把领域规则抄一遍的胖 Service"。
 */
public final class SessionMaterializer {

    private final Ports.PermissionGrantCollector grants;
    private final Ports.PermissionVersionPort versions;
    private final Ports.DutyAssignmentPort duties;
    private final DutySeparationSpec dutySpec;
    private final Ports.ThreeAdminFeaturePort feature;
    private final IdGenerator ids;

    public SessionMaterializer(Ports.PermissionGrantCollector grants,
                               Ports.PermissionVersionPort versions,
                               Ports.DutyAssignmentPort duties,
                               DutySeparationSpec dutySpec,
                               Ports.ThreeAdminFeaturePort feature,
                               IdGenerator ids) {
        this.grants = Objects.requireNonNull(grants);
        this.versions = Objects.requireNonNull(versions);
        this.duties = Objects.requireNonNull(duties);
        this.dutySpec = Objects.requireNonNull(dutySpec);
        this.feature = Objects.requireNonNull(feature);
        this.ids = Objects.requireNonNull(ids);
    }

    /** A16：登录时确定唯一 ActiveDuty；普通成员返回 null */
    public ActiveDuty resolveDuty(IdentityId identityId, AdminDutyType requested) {
        if (!feature.enabled()) return null;
        return dutySpec.resolveOnLogin(identityId.value(), requested);
    }

    /** 前端履职切换器数据源（不含未持有的身份）；CFG-01 关闭时恒为空 */
    public List<String> availableDuties(IdentityId identityId) {
        if (!feature.enabled()) return List.of();
        return duties.dutiesOf(identityId.value()).stream()
                .map(d -> d.duty().name())
                .distinct()
                .toList();
    }

    /** A3：权限并集，Auth 上下文不自行计算 */
    public Set<PermKey> collectPermissions(UserId userId) {
        return grants.collect(userId.value());
    }

    public long currentVersion() {
        return versions.current();
    }

    /** 一次性签发服务端会话态：无半成品状态，签发后即可被 A14 复核 */
    public SessionState issue(IdentityId identityId, UserId userId,
                              AdminDutyType requestedDuty) {
        ActiveDuty active = resolveDuty(identityId, requestedDuty);
        return SessionState.issue(new SessionId(ids.nextId()), identityId, userId,
                active, collectPermissions(userId), currentVersion());
    }
}
