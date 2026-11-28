import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.tenant.domain.event.TenantEvents;
import com.ontology.admin.tenant.domain.model.Tenant;
import com.ontology.admin.tenant.domain.model.shared.*;
import com.ontology.admin.tenant.domain.service.*;

import java.time.Instant;
import java.util.*;

/** tenant-service domain 层冒烟测试（纯 main，不依赖 JUnit / Spring）。
 *  本体 V2.2：A21 Saga 完整性 + 生命周期事件完备性（TenantEnabled / TenantExpireExtended）。 */
public final class TenantDomainSmokeTest {

    private static int passed = 0;

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
    private static final Instant EXPIRE = Instant.parse("2027-01-01T00:00:00Z");
    private static final Instant LATE = Instant.parse("2028-01-01T00:00:00Z");

    public static void main(String[] args) {
        CodePort codePort = new CodePort();
        TenantCodeUniqueSpec uniqueSpec = new TenantCodeUniqueSpec(codePort);

        // ---------- 值对象 / A4-2 / A13 / A1 / A15 ----------
        expectIllegal("tenantCode 格式校验", () -> new TenantCode("Bad-Code"));
        expectViolation("A4-2 PLATFORM 保留字禁止普通租户占用", "A4-2",
                () -> TenantCode.platformReserved().assertNotReserved());
        check("平台哨兵 TenantCode 可构造", TenantCode.platformReserved().value().equals("PLATFORM"));
        expectViolation("A1 跨租户访问被拒", "A1",
                () -> new TenantId("T1").assertAccessible(new TenantId("T2")));
        expectViolation("A15 平台域不得访问真实租户数据", "A15",
                () -> TenantId.platform().assertAccessible(new TenantId("T1")));
        check("同租户访问放行", safe(() -> new TenantId("T1").assertAccessible(new TenantId("T1"))));
        expectViolation("A4-2 不得用 PLATFORM 作为 tenantId 走普通创建", "A4-2",
                () -> Tenant.create(TenantId.platform(), new TenantCode("fake"),
                        "假租户", ExpirePolicy.never(), new PackageId("basic"),
                        uniqueSpec, NOW));
        expectViolation("A13 tenantCode 全局重复被拒", "A13", () -> {
            codePort.existing.add("acme");
            Tenant.create(new TenantId("T-1"), new TenantCode("acme"), "ACME",
                    ExpirePolicy.never(), new PackageId("basic"), uniqueSpec, NOW);
        });
        codePort.existing.clear();
        expectViolation("A2 创建时 expireAt 早于当前时刻被拒", "A2",
                () -> Tenant.create(new TenantId("T-1"), new TenantCode("acme"), "ACME",
                        ExpirePolicy.at(NOW.minusSeconds(3600)), new PackageId("basic"),
                        uniqueSpec, NOW));

        // ---------- Saga 初始化不变量 ----------
        Tenant tenant = newTenant("T-1", "acme", ExpirePolicy.at(EXPIRE), uniqueSpec);
        check("创建后 status=DISABLED（初始化中，A2 天然拒绝登录）",
                tenant.status() == TenantStatus.DISABLED);
        check("创建阶段不发任何事件（Saga 未完成）", tenant.peekDomainEvents().isEmpty());
        check("创建阶段租户不可用", !tenant.isAvailable(NOW));
        check("初始进度已完成 TENANT 步骤",
                tenant.initProgress().isAcknowledged(TenantInitStep.TENANT)
                        && !tenant.initProgress().isComplete());
        expectViolation("A21 禁止绕过 Saga 直接 enable", "A21",
                () -> tenant.enable(NOW));

        tenant.acknowledgeRootOrg("ORG-ROOT", NOW);
        check("ACK 根组织后仍未完成、仍无事件",
                !tenant.initProgress().isComplete() && tenant.peekDomainEvents().isEmpty());
        tenant.acknowledgeDutyRoles(Set.of("R-SYS", "R-SEC", "R-AUDIT"), NOW);
        check("ACK 三员角色后仍未完成、仍无事件",
                !tenant.initProgress().isComplete() && tenant.peekDomainEvents().isEmpty());
        check("根组织已回填", tenant.rootOrgId() != null
                && tenant.rootOrgId().value().equals("ORG-ROOT"));
        check("三员角色 ID 恰好 3 个", tenant.dutyRoleIds().values().size() == 3);

        tenant.acknowledgeDutyAssignments(Set.of("D-1", "D-2", "D-3"), NOW);
        check("4 步全部 ACK 后 status=ENABLED", tenant.status() == TenantStatus.ENABLED);
        check("4 步全部 ACK 后租户可用", tenant.isAvailable(NOW));
        check("4 步全部 ACK 后发 TenantCreated",
                tenant.peekDomainEvents().stream()
                        .anyMatch(e -> e instanceof TenantEvents.TenantCreated));
        TenantEvents.TenantCreated created = (TenantEvents.TenantCreated)
                tenant.peekDomainEvents().stream()
                        .filter(e -> e instanceof TenantEvents.TenantCreated)
                        .findFirst().orElseThrow();
        check("TenantCreated payload 含根组织与 3 个三员角色",
                "ORG-ROOT".equals(created.payload().get("rootOrgId"))
                        && ((Set<?>) created.payload().get("dutyRoleIds")).size() == 3);
        check("TenantCreated 不含技术信封字段", created.eventType().equals("TenantCreated")
                && created.aggregateType().equals("Tenant"));
        check("TenantInitializationSpec 判定完成",
                new TenantInitializationSpec().isComplete(tenant));
        expectViolation("A21 初始化完成后不得继续 ACK", "A21",
                () -> tenant.acknowledgeRootOrg("ORG-2", NOW));

        expectViolation("A21 三员角色不足 3 个被拒", "A21",
                () -> newTenant("T-2", "beta", ExpirePolicy.never(), uniqueSpec)
                        .acknowledgeDutyRoles(Set.of("R1", "R2"), NOW));
        expectViolation("A21 履职身份不足 3 个被拒", "A21",
                () -> newTenant("T-3", "gamma", ExpirePolicy.never(), uniqueSpec)
                        .acknowledgeDutyAssignments(Set.of("D-1"), NOW));

        Tenant failed = newTenant("T-4", "delta", ExpirePolicy.never(), uniqueSpec);
        failed.acknowledgeRootOrg("ORG-ROOT", NOW);
        failed.failInit(TenantInitStep.DUTY_ROLES, "角色服务超时", NOW);
        check("failInit 发 TenantInitFailed", failed.peekDomainEvents().stream()
                .anyMatch(e -> e instanceof TenantEvents.TenantInitFailed));
        check("failInit 后 status 保持 DISABLED 且不可用",
                failed.status() == TenantStatus.DISABLED && !failed.isAvailable(NOW));
        expectViolation("A21 初始化失败后不得继续 ACK", "A21",
                () -> failed.acknowledgeDutyRoles(Set.of("R1", "R2", "R3"), NOW));
        TenantEvents.TenantInitFailed failEvent = (TenantEvents.TenantInitFailed)
                failed.peekDomainEvents().stream()
                        .filter(e -> e instanceof TenantEvents.TenantInitFailed)
                        .findFirst().orElseThrow();
        check("TenantInitFailed payload 含失败步骤与原因",
                "DUTY_ROLES".equals(failEvent.payload().get("failedStep"))
                        && "角色服务超时".equals(failEvent.payload().get("reason")));

        TenantInitProgress p0 = TenantInitProgress.initial();
        TenantInitProgress p1 = p0.acknowledge(TenantInitStep.ROOT_ORG);
        check("TenantInitProgress 不可变（ack 返回新实例）",
                !p0.isAcknowledged(TenantInitStep.ROOT_ORG)
                        && p1.isAcknowledged(TenantInitStep.ROOT_ORG));
        check("TenantInitProgress 缺失步骤可枚举", p0.missing().size() == 3);

        // ---------- 状态机与事件 ----------
        Tenant machine = initializedTenant("T-10", "omega", uniqueSpec);
        machine.disable(NOW);
        check("停用后 status=DISABLED 且不可用",
                machine.status() == TenantStatus.DISABLED && !machine.isAvailable(NOW));
        long disabledEvents = machine.peekDomainEvents().stream()
                .filter(e -> e instanceof TenantEvents.TenantDisabled).count();
        check("停用发 TenantDisabled", disabledEvents == 1);
        machine.disable(NOW);
        check("重复停用幂等，不重复发事件", machine.peekDomainEvents().stream()
                .filter(e -> e instanceof TenantEvents.TenantDisabled).count() == 1);
        machine.enable(NOW);
        check("已初始化租户可重新启用", machine.status() == TenantStatus.ENABLED
                && machine.isAvailable(NOW));

        // ---------- A21 事件完备性：启用 ----------
        TenantEvents.TenantEnabled enabled = (TenantEvents.TenantEnabled)
                machine.peekDomainEvents().stream()
                        .filter(e -> e instanceof TenantEvents.TenantEnabled)
                        .findFirst().orElseThrow();
        check("A21 重新启用发 TenantEnabled",
                "TenantEnabled".equals(enabled.eventType())
                        && "Tenant".equals(enabled.aggregateType())
                        && "T-10".equals(enabled.aggregateId()));
        check("TenantEnabled 载荷为 tenantId",
                "T-10".equals(enabled.payload().get("tenantId"))
                        && enabled.payload().size() == 1);
        check("TenantEnabled 租户级 tenantId 有值、操作人身份留空",
                "T-10".equals(enabled.tenantId())
                        && enabled.identityId().isEmpty()
                        && enabled.dutyScope().isEmpty());
        long enabledCount = machine.peekDomainEvents().stream()
                .filter(e -> e instanceof TenantEvents.TenantEnabled).count();
        machine.enable(NOW);
        check("A21 重复启用幂等，不重复发事件", machine.peekDomainEvents().stream()
                .filter(e -> e instanceof TenantEvents.TenantEnabled).count() == enabledCount);
        check("停用 / 启用事件成对可区分",
                machine.peekDomainEvents().stream()
                        .anyMatch(e -> e instanceof TenantEvents.TenantDisabled));

        check("A2 停用期间 TenantAvailableSpec 拒绝",
                !new TenantAvailableSpec(NOW).isSatisfiedBy(
                        disabledTenant("T-11", "theta", uniqueSpec)));
        check("TenantDisableSpec 放行真实启用租户",
                new TenantDisableSpec().isSatisfiedBy(machine));

        machine.changePackage(new PackageId("enterprise"), NOW);
        TenantEvents.PackageChanged pkg = (TenantEvents.PackageChanged)
                machine.peekDomainEvents().stream()
                        .filter(e -> e instanceof TenantEvents.PackageChanged)
                        .findFirst().orElseThrow();
        check("changePackage 发 PackageChanged 且含 old/new",
                "basic".equals(pkg.payload().get("oldPackageId"))
                        && "enterprise".equals(pkg.payload().get("newPackageId")));
        long pkgCount = machine.peekDomainEvents().stream()
                .filter(e -> e instanceof TenantEvents.PackageChanged).count();
        machine.changePackage(new PackageId("enterprise"), NOW);
        check("相同套餐幂等，不重复发事件", machine.peekDomainEvents().stream()
                .filter(e -> e instanceof TenantEvents.PackageChanged).count() == pkgCount);

        // ---------- 有效期 / 到期 / 续期 ----------
        Tenant expiring = initializedTenant("T-20", "zeta", uniqueSpec,
                ExpirePolicy.at(EXPIRE));
        check("未到期时可用", expiring.isAvailable(NOW));
        check("到期后不可用", !expiring.isAvailable(LATE));
        expiring.markExpired(LATE);
        check("到期发 TenantExpired", expiring.peekDomainEvents().stream()
                .anyMatch(e -> e instanceof TenantEvents.TenantExpired));
        long expiredCount = expiring.peekDomainEvents().stream()
                .filter(e -> e instanceof TenantEvents.TenantExpired).count();
        expiring.markExpired(LATE);
        check("到期事件只发一次", expiring.peekDomainEvents().stream()
                .filter(e -> e instanceof TenantEvents.TenantExpired).count() == expiredCount);
        expiring.extendExpire(Instant.parse("2029-01-01T00:00:00Z"), LATE);
        check("续期后恢复可用", expiring.isAvailable(LATE));
        check("续期后允许再次到期通知", !expiring.isExpiredNotified());

        // ---------- A21 事件完备性：续期 ----------
        TenantEvents.TenantExpireExtended ext = (TenantEvents.TenantExpireExtended)
                expiring.peekDomainEvents().stream()
                        .filter(e -> e instanceof TenantEvents.TenantExpireExtended)
                        .findFirst().orElseThrow();
        check("A21 续期发 TenantExpireExtended",
                "TenantExpireExtended".equals(ext.eventType())
                        && "Tenant".equals(ext.aggregateType())
                        && "T-20".equals(ext.aggregateId()));
        check("TenantExpireExtended 载荷含 old/new 到期时间",
                EXPIRE.toString().equals(ext.payload().get("oldExpireAt"))
                        && "2029-01-01T00:00:00Z".equals(ext.payload().get("newExpireAt"))
                        && "T-20".equals(ext.payload().get("tenantId")));
        check("TenantExpireExtended 租户级 tenantId 有值、操作人身份留空",
                "T-20".equals(ext.tenantId())
                        && ext.identityId().isEmpty()
                        && ext.dutyScope().isEmpty());
        long extCount = expiring.peekDomainEvents().stream()
                .filter(e -> e instanceof TenantEvents.TenantExpireExtended).count();
        expiring.extendExpire(Instant.parse("2029-01-01T00:00:00Z"), LATE);
        check("A21 续期到相同 expireAt 幂等，不重复发事件",
                expiring.peekDomainEvents().stream()
                        .filter(e -> e instanceof TenantEvents.TenantExpireExtended)
                        .count() == extCount);
        Tenant neverTenant = initializedTenant("T-21", "eta", uniqueSpec);
        neverTenant.extendExpire(Instant.parse("2030-01-01T00:00:00Z"), NOW);
        TenantEvents.TenantExpireExtended fromNever = (TenantEvents.TenantExpireExtended)
                neverTenant.peekDomainEvents().stream()
                        .filter(e -> e instanceof TenantEvents.TenantExpireExtended)
                        .findFirst().orElseThrow();
        check("原为永不过期时 oldExpireAt 为空串（payload 不接受 null）",
                "".equals(fromNever.payload().get("oldExpireAt")));
        check("永不过期 → 有限期 的 newExpireAt 正确",
                "2030-01-01T00:00:00Z".equals(fromNever.payload().get("newExpireAt")));

        expectIllegal("续期不得早于当前时刻",
                () -> expiring.extendExpire(LATE.minusSeconds(1), LATE));
        expectIllegal("续期不得早于原到期时间",
                () -> expiring.extendExpire(Instant.parse("2028-06-01T00:00:00Z"), LATE));

        // ---------- A15 平台哨兵域 ----------
        Tenant platform = Tenant.platformSentinel();
        check("平台域初始 ENABLED 且永不过期",
                platform.status() == TenantStatus.ENABLED
                        && platform.expirePolicy().isNever());
        check("平台域无套餐引用且组织为哨兵",
                platform.packageId() == null && platform.rootOrgId().isPlatformOrg());
        check("平台域始终可用", platform.isAvailable(LATE));
        expectViolation("A15 平台域禁止停用", "A15", () -> platform.disable(NOW));
        expectViolation("A15 平台域禁止改套餐", "A15",
                () -> platform.changePackage(new PackageId("enterprise"), NOW));
        expectViolation("A15 平台域禁止到期", "A15", () -> platform.markExpired(LATE));
        expectViolation("A15 平台域禁止续期", "A15", () -> platform.extendExpire(LATE, NOW));
        check("A15/A21 平台域不产生任何生命周期事件",
                platform.peekDomainEvents().isEmpty());
        PlatformDomainFilterSpec filter = new PlatformDomainFilterSpec();
        check("A15 租户列表过滤哨兵域",
                filter.excludePlatform(List.of(platform, machine, expiring)).size() == 2);
        check("A15 审计统计过滤哨兵域",
                filter.countVisible(List.of(platform, machine, expiring)) == 2);

        // ---------- 达梦 CLOB 兼容 / 外部引用 ----------
        CapabilityQuota quota = CapabilityQuota.parse("maxUsers=100;maxFiles=500;storageGb=20");
        check("CLOB 解析出 3 项配额", quota.values().size() == 3);
        check("CLOB 序列化可逆", CapabilityQuota.parse(quota.toClob()).equals(quota));
        check("数值配额读取", quota.quotaOf("maxUsers", -1) == 100L);
        check("缺失配额返回默认值", quota.quotaOf("unknown", 7L) == 7L);
        check("空 CLOB 视为空配额", CapabilityQuota.parse("  ").values().isEmpty());
        QuotaPort quotaPort = new QuotaPort();
        PackageReference ref = quotaPort.resolve(new PackageId("basic"));
        check("CapabilityQuotaPort 返回外部引用快照",
                ref.packageId().value().equals("basic")
                        && ref.capabilityQuota().quotaOf("maxUsers", 0) == 100L);
        check("CapabilityQuotaPort.exists", quotaPort.exists(new PackageId("basic"))
                && !quotaPort.exists(new PackageId("missing")));

        // ---------- 仓储重建 ----------
        Tenant restored = Tenant.restore(new TenantId("T-99"), new TenantCode("restored"),
                "重建租户", TenantStatus.ENABLED, ExpirePolicy.never(),
                new PackageId("basic"), OrgId.platformRoot(), null, Set.of(),
                TenantInitProgress.completedAll(), true, false, false, 7L);
        check("restore 回填版本号", restored.version() == 7L);
        check("restore 后无待发布事件", restored.peekDomainEvents().isEmpty());

        System.out.println("TenantDomainSmokeTest: " + passed + " 项断言全部通过");
    }

    // ---------------- 辅助 ----------------

    private static Tenant newTenant(String id, String code, ExpirePolicy policy,
                                    TenantCodeUniqueSpec uniqueSpec) {
        return Tenant.create(new TenantId(id), new TenantCode(code), code.toUpperCase(),
                policy, new PackageId("basic"), uniqueSpec, NOW);
    }

    private static Tenant initializedTenant(String id, String code,
                                            TenantCodeUniqueSpec uniqueSpec) {
        return initializedTenant(id, code, uniqueSpec, ExpirePolicy.never());
    }

    private static Tenant initializedTenant(String id, String code,
                                            TenantCodeUniqueSpec uniqueSpec,
                                            ExpirePolicy policy) {
        Tenant t = newTenant(id, code, policy, uniqueSpec);
        t.acknowledgeRootOrg("ORG-" + id, NOW);
        t.acknowledgeDutyRoles(Set.of("R1-" + id, "R2-" + id, "R3-" + id), NOW);
        t.acknowledgeDutyAssignments(Set.of("D1-" + id, "D2-" + id, "D3-" + id), NOW);
        t.pullDomainEvents();   // 清掉初始化事件，便于后续只断言状态机事件
        return t;
    }

    private static Tenant disabledTenant(String id, String code,
                                         TenantCodeUniqueSpec uniqueSpec) {
        Tenant t = initializedTenant(id, code, uniqueSpec);
        t.disable(NOW);
        return t;
    }

    private static boolean safe(Runnable action) {
        try {
            action.run();
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static void check(String name, boolean condition) {
        if (!condition) {
            throw new AssertionError("断言失败: " + name);
        }
        passed++;
    }

    private static void expectIllegal(String name, Runnable action) {
        try {
            action.run();
        } catch (IllegalArgumentException e) {
            passed++;
            return;
        }
        throw new AssertionError("期望参数异常但通过了: " + name);
    }

    private static void expectViolation(String name, String axiom, Runnable action) {
        try {
            action.run();
        } catch (DomainRuleViolation e) {
            if (!axiom.equals(e.axiom())) {
                throw new AssertionError("公理编号不符，期望 " + axiom + " 实际 " + e.axiom()
                        + ": " + name);
            }
            passed++;
            return;
        }
        throw new AssertionError("期望被拒绝但通过了: " + name);
    }

    // ---------------- 桩 ----------------

    private static final class CodePort implements Ports.TenantCodeUniquenessPort {
        final Set<String> existing = new HashSet<>();

        @Override
        public boolean existsByCode(TenantCode code) {
            return existing.contains(code.value());
        }
    }

    private static final class QuotaPort implements Ports.CapabilityQuotaPort {
        private final CapabilityQuota quota =
                CapabilityQuota.parse("maxUsers=100;maxFiles=500");

        @Override
        public boolean exists(PackageId packageId) {
            return "basic".equals(packageId.value());
        }

        @Override
        public PackageReference resolve(PackageId packageId) {
            if (!exists(packageId)) {
                throw new IllegalArgumentException("套餐不存在: " + packageId);
            }
            return new PackageReference(packageId, "基础版", quota);
        }
    }
}
