package com.ontology.admin.auth.application;

import com.ontology.admin.auth.application.support.SessionMaterializer;
import com.ontology.admin.auth.domain.repository.AuthRepositories;
import com.ontology.admin.auth.domain.service.CredentialVerifier;
import com.ontology.admin.auth.domain.service.DutySeparationSpec;
import com.ontology.admin.auth.domain.service.Ports;
import com.ontology.admin.auth.domain.service.SessionValiditySpec;
import com.ontology.admin.auth.domain.service.TenantSelector;
import com.ontology.admin.auth.domain.specification.AuthSpecifications;
import com.ontology.admin.common.domain.IdGenerator;
import com.ontology.admin.common.domain.OutboxPublisher;

import java.time.Clock;
import java.util.Objects;

/**
 * UseCaseDeps —— 应用服务的显式依赖集合（零框架依赖下的"构造器注入"载体）。
 *
 * 这里刻意不用 @Autowired / @Inject：Step 4 引入 Spring 时，把本 record 换成
 * 各 @Component 的构造器参数即可，UseCase 内部一行都不用改。
 */
public record UseCaseDeps(
        AuthRepositories.UserIdentityRepository identityRepo,
        AuthRepositories.UserRepository userRepo,
        AuthRepositories.SessionStateRepository sessionRepo,
        CredentialVerifier verifier,
        SessionValiditySpec validitySpec,
        TenantSelector tenantSelector,
        DutySeparationSpec dutySpec,
        Ports.TenantStatusPort tenantStatusPort,
        Ports.PermissionVersionPort versionPort,
        SessionMaterializer materializer,
        AuthSpecifications.IdentityContactUniqueSpec contactSpec,
        AuthSpecifications.UsernameUniqueInTenantSpec usernameSpec,
        AuthSpecifications.MemberOrgTenantMatchSpec orgSpec,
        ApplicationPorts.TransactionRunner tx,
        ApplicationPorts.TokenIssuer tokenIssuer,
        ApplicationPorts.LoginFailureRecorder failureRecorder,
        OutboxPublisher outbox,
        IdGenerator ids,
        Clock clock
) {
    public UseCaseDeps {
        Objects.requireNonNull(identityRepo, "identityRepo");
        Objects.requireNonNull(userRepo, "userRepo");
        Objects.requireNonNull(sessionRepo, "sessionRepo");
        Objects.requireNonNull(verifier, "verifier");
        Objects.requireNonNull(validitySpec, "validitySpec");
        Objects.requireNonNull(tenantSelector, "tenantSelector");
        Objects.requireNonNull(dutySpec, "dutySpec");
        Objects.requireNonNull(tenantStatusPort, "tenantStatusPort");
        Objects.requireNonNull(versionPort, "versionPort");
        Objects.requireNonNull(materializer, "materializer");
        Objects.requireNonNull(contactSpec, "contactSpec");
        Objects.requireNonNull(usernameSpec, "usernameSpec");
        Objects.requireNonNull(orgSpec, "orgSpec");
        Objects.requireNonNull(tx, "tx");
        Objects.requireNonNull(tokenIssuer, "tokenIssuer");
        Objects.requireNonNull(failureRecorder, "failureRecorder");
        Objects.requireNonNull(outbox, "outbox");
        Objects.requireNonNull(ids, "ids");
        Objects.requireNonNull(clock, "clock");
    }
}
