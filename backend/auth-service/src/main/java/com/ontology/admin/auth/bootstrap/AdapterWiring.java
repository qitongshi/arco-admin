package com.ontology.admin.auth.bootstrap;

import com.ontology.admin.auth.application.ApplicationPorts;
import com.ontology.admin.auth.application.UseCaseDeps;
import com.ontology.admin.auth.application.UseCases;
import com.ontology.admin.auth.application.support.SessionMaterializer;
import com.ontology.admin.auth.application.usecase.AssertSessionValidUseCase;
import com.ontology.admin.auth.application.usecase.DisableIdentityUseCase;
import com.ontology.admin.auth.application.usecase.InviteMemberUseCase;
import com.ontology.admin.auth.application.usecase.LoginUseCase;
import com.ontology.admin.auth.application.usecase.LogoutUseCase;
import com.ontology.admin.auth.application.usecase.SwitchDutyUseCase;
import com.ontology.admin.auth.application.usecase.SwitchTenantUseCase;
import com.ontology.admin.auth.domain.model.session.DutySeparationMatrix;
import com.ontology.admin.auth.domain.model.shared.AdminDutyType;
import com.ontology.admin.auth.domain.model.shared.DutyScope;
import com.ontology.admin.auth.domain.model.shared.TenantId;
import com.ontology.admin.auth.domain.service.CredentialVerifier;
import com.ontology.admin.auth.domain.service.DutySeparationSpec;
import com.ontology.admin.auth.domain.service.SessionValiditySpec;
import com.ontology.admin.auth.domain.service.TenantSelector;
import com.ontology.admin.auth.domain.specification.AuthSpecifications;
import com.ontology.admin.auth.infrastructure.acl.InMemoryDutyAssignmentPort;
import com.ontology.admin.auth.infrastructure.acl.InMemoryOrgTenantPort;
import com.ontology.admin.auth.infrastructure.acl.InMemoryPermissionGrantCollector;
import com.ontology.admin.auth.infrastructure.acl.InMemoryPermissionVersionPort;
import com.ontology.admin.auth.infrastructure.acl.InMemoryTenantStatusPort;
import com.ontology.admin.auth.infrastructure.crypto.InMemoryPasswordHasher;
import com.ontology.admin.auth.infrastructure.outbox.InMemoryOutbox;
import com.ontology.admin.auth.infrastructure.persistence.InMemorySessionStateRepository;
import com.ontology.admin.auth.infrastructure.persistence.InMemoryUserIdentityRepository;
import com.ontology.admin.auth.infrastructure.persistence.InMemoryUserRepository;
import com.ontology.admin.auth.infrastructure.session.InMemoryLoginFailureRecorder;
import com.ontology.admin.auth.infrastructure.session.InMemoryTokenIssuer;
import com.ontology.admin.auth.infrastructure.support.InMemoryIdGenerator;
import com.ontology.admin.auth.infrastructure.tx.InMemoryTransactionRunner;
import com.ontology.admin.auth.interfaces.AuthApi;
import com.ontology.admin.auth.interfaces.AuthApiImpl;

import java.time.Clock;
import java.util.Set;

/**
 * AdapterWiring —— 组合根（Composition Root）。
 *
 * 零框架依赖下用普通 Java 手工装配；等价于 Step 4 的 Spring @Configuration：
 * 届时把各 InMemory* 换成 @Component（MyBatis-Plus 仓储 / Redis 会话 / Feign ACL /
 * RocketMQ Outbox / BCrypt / TransactionTemplate / JWT），
 * 然后把本类改成 @Bean 声明即可 —— **application / domain / interfaces 一行都不用改**。
 *
 * 这正是六边形架构相对"Service 里直接 new RedisTemplate"的价值。
 */
public final class AdapterWiring {

    public final Clock clock = Clock.systemUTC();

    // ----- infrastructure -----
    public final InMemoryIdGenerator ids = new InMemoryIdGenerator();
    public final InMemoryPasswordHasher hasher = new InMemoryPasswordHasher();
    public final InMemoryUserIdentityRepository identityRepo = new InMemoryUserIdentityRepository();
    public final InMemoryUserRepository userRepo = new InMemoryUserRepository();
    public final InMemorySessionStateRepository sessionRepo = new InMemorySessionStateRepository();
    public final InMemoryTenantStatusPort tenantPort = new InMemoryTenantStatusPort();
    public final InMemoryOrgTenantPort orgPort = new InMemoryOrgTenantPort();
    public final InMemoryPermissionVersionPort versionPort = new InMemoryPermissionVersionPort();
    public final InMemoryPermissionGrantCollector grantPort = new InMemoryPermissionGrantCollector();
    public final InMemoryDutyAssignmentPort dutyPort = new InMemoryDutyAssignmentPort();
    public final InMemoryTransactionRunner tx = new InMemoryTransactionRunner();
    public final InMemoryTokenIssuer tokenIssuer = new InMemoryTokenIssuer();
    public final InMemoryLoginFailureRecorder failures = new InMemoryLoginFailureRecorder();
    public final InMemoryOutbox outbox = new InMemoryOutbox();

    // ----- application + interfaces -----
    public final UseCases useCases;
    public final AuthApi authApi;

    public AdapterWiring() {
        CredentialVerifier verifier = new CredentialVerifier(hasher);
        DutySeparationSpec dutySpec =
                new DutySeparationSpec(DutySeparationMatrix.platformDefault(), dutyPort);
        SessionValiditySpec validitySpec = new SessionValiditySpec(tenantPort, versionPort);
        TenantSelector tenantSelector = new TenantSelector(userRepo, tenantPort);
        SessionMaterializer materializer =
                new SessionMaterializer(grantPort, versionPort, dutyPort, dutySpec, ids);

        UseCaseDeps deps = new UseCaseDeps(
                identityRepo, userRepo, sessionRepo,
                verifier, validitySpec, tenantSelector, dutySpec,
                tenantPort, versionPort, materializer,
                new AuthSpecifications.IdentityContactUniqueSpec(identityRepo),
                new AuthSpecifications.UsernameUniqueInTenantSpec(userRepo),
                new AuthSpecifications.MemberOrgTenantMatchSpec(orgPort),
                tx, tokenIssuer, failures, outbox, ids, clock);

        useCases = new UseCases(
                new LoginUseCase(deps),
                new InviteMemberUseCase(deps),
                new SwitchTenantUseCase(deps),
                new SwitchDutyUseCase(deps),
                new AssertSessionValidUseCase(deps),
                new DisableIdentityUseCase(deps),
                new LogoutUseCase(deps));
        authApi = new AuthApiImpl(useCases, clock);
    }

    // ----- 测试/演示用种子方法（生产由 Step 4 配置与数据库初始化替代） -----

    public AdapterWiring seedTenant(String code, String tenantId) {
        tenantPort.register(code, tenantId);
        return this;
    }

    public AdapterWiring disableTenant(String tenantId) {
        tenantPort.disable(tenantId);
        return this;
    }

    public AdapterWiring seedOrg(String orgId, String tenantId) {
        orgPort.register(orgId, tenantId);
        return this;
    }

    public AdapterWiring seedPermissions(String userId, String tenantId, Set<String> keys) {
        grantPort.grant(userId, tenantId, keys);
        return this;
    }

    public AdapterWiring revokeAllPermissions(String userId, String tenantId) {
        grantPort.revokeAll(userId, tenantId);
        return this;
    }

    public AdapterWiring bumpPermissionVersion(String tenantId) {
        versionPort.increment(new TenantId(tenantId));
        return this;
    }

    public AdapterWiring seedDuty(String identityId, String tenantId,
                                  DutyScope scope, AdminDutyType duty) {
        dutyPort.assign(identityId, tenantId, scope, duty);
        return this;
    }

    public AdapterWiring approveConcurrentDuty(String identityId, String tenantId) {
        dutyPort.approveConcurrentDuty(identityId, tenantId);
        return this;
    }

    /** 暴露端口类型，便于验证"应用服务只依赖接口、不依赖具体实现" */
    public ApplicationPorts.TransactionRunner txPort() { return tx; }
}
