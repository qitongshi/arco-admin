package com.ontology.admin.tenant.domain.model;

import com.ontology.admin.common.domain.AggregateRoot;
import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.tenant.domain.event.TenantEvents;
import com.ontology.admin.tenant.domain.model.shared.*;
import com.ontology.admin.tenant.domain.service.TenantCodeUniqueSpec;

import java.time.Instant;
import java.util.Objects;
import java.util.Set;

/**
 * Tenant 聚合根（本体 §3 / 建模文档 §2）。
 *
 * 承载：A2 登录前置有效性、A4-2 平台域哨兵、A13 tenantCode 全局唯一、
 * A14 停用/到期使会话失效的事件来源、A15 平台域隔离、Package 外部引用、
 * **A21 Saga 完整性（未全部 ACK 不得启用）与生命周期事件完备性（状态/有效期变化必发事件）**。
 *
 * 【Saga 不变量内聚】建模文档 §2「全部成功才发 TenantCreated」是业务规则（V2.2 起编号 A21），
 * 由本聚合的 TenantInitProgress + acknowledgeXxx() 保证，application 层 Saga 只负责编排与补偿，
 * 不得绕过聚合直接把 status 改成 ENABLED。
 *
 * 【状态机口径】本体 status 只有 ENABLED / DISABLED：初始化中 = DISABLED（天然被 A2 拒绝登录），
 * 到期是 ExpirePolicy 的时间事实而非状态迁移，均不擅自新增枚举。
 */
public final class Tenant extends AggregateRoot<TenantId> {

    private final TenantCode code;
    private String name;
    private TenantStatus status;
    private ExpirePolicy expirePolicy;
    private PackageId packageId;              // 可空：平台哨兵域恒为 null
    private OrgId rootOrgId;                  // Saga 回填
    private DutyRoleIds dutyRoleIds;          // Saga 回填
    private Set<String> dutyAssignmentIds;    // Saga 回填，3 个履职身份
    private TenantInitProgress initProgress;
    private boolean initialized;
    private boolean initFailed;
    private boolean expiredNotified;

    private Tenant(TenantId id, TenantCode code, String name, TenantStatus status,
                   ExpirePolicy expirePolicy, PackageId packageId, OrgId rootOrgId,
                   DutyRoleIds dutyRoleIds, Set<String> dutyAssignmentIds,
                   TenantInitProgress initProgress, boolean initialized,
                   boolean initFailed, boolean expiredNotified) {
        super(id);
        this.code = Objects.requireNonNull(code);
        this.name = Objects.requireNonNull(name);
        this.status = Objects.requireNonNull(status);
        this.expirePolicy = Objects.requireNonNull(expirePolicy);
        this.packageId = packageId;
        this.rootOrgId = rootOrgId;
        this.dutyRoleIds = dutyRoleIds;
        this.dutyAssignmentIds = dutyAssignmentIds == null ? Set.of() : Set.copyOf(dutyAssignmentIds);
        this.initProgress = Objects.requireNonNull(initProgress);
        this.initialized = initialized;
        this.initFailed = initFailed;
        this.expiredNotified = expiredNotified;
    }

    /**
     * 创建真实租户：初始 status = DISABLED（初始化中，A2 拒绝登录），且**不发任何事件**。
     * 只有 4 步 Saga 全部 ACK 后才发 TenantCreated。
     */
    public static Tenant create(TenantId id, TenantCode code, String name,
                                ExpirePolicy expirePolicy, PackageId packageId,
                                TenantCodeUniqueSpec uniqueSpec, Instant now) {
        Objects.requireNonNull(id, "tenantId 不能为空");
        Objects.requireNonNull(now, "now 不能为空");
        if (id.isPlatformDomain()) {
            throw new DomainRuleViolation("A4-2",
                    "平台哨兵域须用 platformSentinel() 构造，不得走普通创建流程");
        }
        code.assertNotReserved();                       // A4-2
        uniqueSpec.check(code, "A13");                  // A13 全局唯一
        Objects.requireNonNull(packageId, "packageId 不能为空");
        if (expirePolicy.isExpired(now)) {
            throw new DomainRuleViolation("A2", "创建租户时 expireAt 不得早于当前时刻");
        }
        return new Tenant(id, code, name, TenantStatus.DISABLED, expirePolicy,
                packageId, null, null, Set.of(), TenantInitProgress.initial(),
                false, false, false);
    }

    /** A4-2 / A15：系统内置平台域，不经过 Saga、永不过期、不受套餐策略约束 */
    public static Tenant platformSentinel() {
        return new Tenant(TenantId.platform(), TenantCode.platformReserved(),
                "平台管理域", TenantStatus.ENABLED, ExpirePolicy.never(), null,
                OrgId.platformRoot(), null, Set.of(),
                TenantInitProgress.completedAll(), true, false, false);
    }

    /** infrastructure 从持久化重建聚合 */
    public static Tenant restore(TenantId id, TenantCode code, String name,
                                 TenantStatus status, ExpirePolicy expirePolicy,
                                 PackageId packageId, OrgId rootOrgId,
                                 DutyRoleIds dutyRoleIds, Set<String> dutyAssignmentIds,
                                 TenantInitProgress progress, boolean initialized,
                                 boolean initFailed, boolean expiredNotified, long version) {
        Tenant tenant = new Tenant(id, code, name, status, expirePolicy, packageId,
                rootOrgId, dutyRoleIds, dutyAssignmentIds, progress,
                initialized, initFailed, expiredNotified);
        tenant.restoreVersion(version);
        return tenant;
    }

    // ---------- Saga 步骤 ACK（不变量在聚合内） ----------

    public void acknowledgeRootOrg(String rootOrgId, Instant now) {
        assertInitInProgress();
        if (rootOrgId == null || rootOrgId.isBlank()) {
            throw new DomainRuleViolation("A21", "根组织 ID 不能为空");
        }
        this.rootOrgId = new OrgId(rootOrgId);
        advance(TenantInitStep.ROOT_ORG, now);
    }

    public void acknowledgeDutyRoles(Set<String> roleIds, Instant now) {
        assertInitInProgress();
        this.dutyRoleIds = new DutyRoleIds(roleIds);
        advance(TenantInitStep.DUTY_ROLES, now);
    }

    public void acknowledgeDutyAssignments(Set<String> assignmentIds, Instant now) {
        assertInitInProgress();
        Set<String> normalized = assignmentIds == null ? Set.of() : Set.copyOf(assignmentIds);
        if (normalized.size() != DutyRoleIds.REQUIRED) {
            throw new DomainRuleViolation("A21",
                    "租户初始化必须产出 3 个履职身份，实际: " + normalized.size());
        }
        this.dutyAssignmentIds = normalized;
        advance(TenantInitStep.DUTY_ASSIGNMENTS, now);
    }

    private void advance(TenantInitStep step, Instant now) {
        this.initProgress = initProgress.acknowledge(step);
        if (initProgress.isComplete()) {
            completeInitialization(now);
        }
    }

    private void completeInitialization(Instant now) {
        if (rootOrgId == null || dutyRoleIds == null
                || dutyAssignmentIds.size() != DutyRoleIds.REQUIRED) {
            throw new DomainRuleViolation("A21",
                    "Saga 步骤全部 ACK 但根组织/三员角色/履职身份产出不完整");
        }
        this.status = TenantStatus.ENABLED;
        this.initialized = true;
        registerEvent(new TenantEvents.TenantCreated(id().value(), code.value(),
                packageId.value(), rootOrgId.value(), dutyRoleIds.values(), now));
    }

    /** Saga 任一步失败：标记终态并发补偿事件；status 保持 DISABLED */
    public void failInit(TenantInitStep failedStep, String reason, Instant now) {
        Objects.requireNonNull(failedStep, "failedStep 不能为空");
        assertInitInProgress();
        this.initFailed = true;
        registerEvent(new TenantEvents.TenantInitFailed(id().value(),
                failedStep.name(), reason == null ? "" : reason, now));
    }

    private void assertInitInProgress() {
        if (initialized || initFailed) {
            throw new DomainRuleViolation("A21",
                    "初始化已结束（成功或失败），不得继续 ACK 步骤");
        }
    }

    // ---------- 状态机与业务方法 ----------

    /** 停用 → A14：Auth 消费 TenantDisabled 后使存量会话失效 */
    public void disable(Instant now) {
        assertRealTenant();
        if (status == TenantStatus.DISABLED) {
            return;                                  // 幂等
        }
        this.status = TenantStatus.DISABLED;
        registerEvent(new TenantEvents.TenantDisabled(id().value(), now));
    }

    /**
     * 重新启用（A21 Saga 完整性 + 事件完备性）。
     * 初始化未完成 / 已失败的租户不得启用；只有 DISABLED → ENABLED 才发 TenantEnabled，
     * 重复启用为幂等无操作。下游 ACL 快照按 eventType 重建可用态，禁止主动拉取补偿。
     */
    public void enable(Instant now) {
        assertRealTenant();
        if (!initialized || initFailed) {
            throw new DomainRuleViolation("A21",
                    "租户初始化未完成或已失败，不得启用（禁止绕过 Saga）");
        }
        if (status == TenantStatus.ENABLED) {
            return;
        }
        this.status = TenantStatus.ENABLED;
        registerEvent(new TenantEvents.TenantEnabled(id().value(), now));
    }

    /** 到期定时任务：只登记一次事件，不改 status（到期是时间事实） */
    public void markExpired(Instant now) {
        assertRealTenant();
        if (!expirePolicy.isExpired(now) || expiredNotified) {
            return;
        }
        this.expiredNotified = true;
        registerEvent(new TenantEvents.TenantExpired(id().value(),
                expirePolicy.expireAt().toString(), now));
    }

    /**
     * 续期（A21 事件完备性）。新到期时间须晚于当前时刻且不早于原到期时间（ExpirePolicy.extendTo）。
     * 续期到相同 expireAt 为**幂等无操作、不发事件**；成功后复位 expiredNotified 并发
     * TenantExpireExtended，供下游按 eventType 重建有效期快照。
     * oldExpireAt 为空串表示原为永不过期（payload 不接受 null）。
     */
    public void extendExpire(Instant newExpireAt, Instant now) {
        assertRealTenant();
        Objects.requireNonNull(newExpireAt, "newExpireAt 不能为空");
        Instant old = expirePolicy.expireAt();
        if (newExpireAt.equals(old)) {
            return;                                  // A21 幂等
        }
        this.expirePolicy = expirePolicy.extendTo(newExpireAt, now);
        this.expiredNotified = false;                // 续期后允许再次到期通知
        registerEvent(new TenantEvents.TenantExpireExtended(
                id().value(),
                old == null ? "" : old.toString(),
                expirePolicy.expireAt().toString(), now));
    }

    /** changePackage()：Package 保持引用，只换 ID；配额由下游订阅 PackageChanged 重载 */
    public void changePackage(PackageId newId, Instant now) {
        assertRealTenant();
        Objects.requireNonNull(newId, "newPackageId 不能为空");
        PackageId old = this.packageId;
        if (old.equals(newId)) {
            return;
        }
        this.packageId = newId;
        registerEvent(new TenantEvents.PackageChanged(
                id().value(), old.value(), newId.value(), now));
    }

    /** A2：登录前置有效性 = 已初始化 ∧ ENABLED ∧ 未过期 */
    public boolean isAvailable(Instant now) {
        return status.isEnabled() && initialized && !initFailed
                && !expirePolicy.isExpired(now);
    }

    private void assertRealTenant() {
        if (id().isPlatformDomain()) {
            throw new DomainRuleViolation("A15",
                    "平台哨兵域不受停用 / 到期 / 套餐策略约束");
        }
    }

    // ---------- 只读访问 ----------

    public TenantCode code() { return code; }
    public String name() { return name; }
    public TenantStatus status() { return status; }
    public ExpirePolicy expirePolicy() { return expirePolicy; }
    public PackageId packageId() { return packageId; }
    public OrgId rootOrgId() { return rootOrgId; }
    public DutyRoleIds dutyRoleIds() { return dutyRoleIds; }
    public Set<String> dutyAssignmentIds() { return dutyAssignmentIds; }
    public TenantInitProgress initProgress() { return initProgress; }
    public boolean isInitialized() { return initialized; }
    public boolean isInitFailed() { return initFailed; }
    public boolean isExpiredNotified() { return expiredNotified; }
    public boolean isPlatformDomain() { return id().isPlatformDomain(); }
}
