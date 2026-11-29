import com.ontology.admin.audit.domain.event.AuditLogAccessed;
import com.ontology.admin.audit.domain.model.LoginLog;
import com.ontology.admin.audit.domain.model.OperationLog;
import com.ontology.admin.audit.domain.model.shared.AuditReadContext;
import com.ontology.admin.audit.domain.model.shared.LogId;
import com.ontology.admin.audit.domain.model.shared.RawRequest;
import com.ontology.admin.audit.domain.model.shared.SanitizedRequest;
import com.ontology.admin.audit.domain.repository.AuditRepositories;
import com.ontology.admin.audit.domain.service.AppendOnlySpec;
import com.ontology.admin.audit.domain.service.AuditQueryService;
import com.ontology.admin.audit.domain.service.AuditReadPermissionSpec;
import com.ontology.admin.audit.domain.service.Ports;
import com.ontology.admin.audit.domain.service.SanitizationSpec;
import com.ontology.admin.common.domain.AggregateRoot;
import com.ontology.admin.common.domain.CallContext;
import com.ontology.admin.common.domain.DomainEvent;
import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.common.domain.Repository;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.time.Instant;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * audit-service domain 层冒烟测试（纯 main，不依赖 JUnit / Spring）。
 *
 * 覆盖本体 A1 / A8（脱敏 + append-only）/ A17（独占读 + 防监守自盗）与建模 §7
 * 全部不变量；**V2.5 / C01=B 起，A17 读范围按 A15 优先收紧**（平台审计员仅读 PLATFORM 域）；
 * **V2.7 / A23 款 2 起，`costMs ∈ {-1} ∪ [0,+∞)`，`-1` 为未知耗时哨兵**。
 * 并重点用反射把【裁决 4=A：终止型事实】的三条结构性保证钉死：
 *  ① AuditLogAccessed 不实现 DomainEvent；
 *  ② 两个日志聚合全程不产生可订阅事件；
 *  ③ 两个仓储只暴露 append、聚合无变更方法。
 * 以及【裁决 1 复用】脱敏策略可注入、domain 零硬编码清单。
 */
public final class AuditDomainSmokeTest {

    private static final Instant NOW = Instant.parse("2026-11-29T01:00:00Z");
    private static int passed = 0;

    public static void main(String[] args) {
        testValueObjects();
        testSanitizationStrategy();
        testAppendOnlyContract();
        testA17ReadPermission();
        testTerminalFact();
        testAccessTraceLoop();
        testOperationLog();
        testLoginLog();
        testZeroHardcoding();
        testC08CallContext();

        System.out.println("AuditDomainSmokeTest: " + passed + " 项断言全部通过");
    }

    // ---------- 值对象 ----------

    private static void testValueObjects() {
        LogId id = new LogId("LOG-1");
        check("LogId：value 可读", "LOG-1".equals(id.value()));
        check("LogId：同值相等", id.equals(new LogId("LOG-1")));
        check("LogId：不同值不等", !id.equals(new LogId("LOG-2")));
        expectParam("LogId：空白拒绝", () -> new LogId("  "));

        SanitizedRequest req = SanitizedRequest.of("/api/x", "POST", "k=v", "1.2.3.4", "UA", "CN");
        check("SanitizedRequest：requestUri", "/api/x".equals(req.requestUri()));
        check("SanitizedRequest：httpMethod", "POST".equals(req.httpMethod()));
        check("SanitizedRequest：requestParams", "k=v".equals(req.requestParams()));
        check("SanitizedRequest：ip", "1.2.3.4".equals(req.ip()));
        check("SanitizedRequest：userAgent", "UA".equals(req.userAgent()));
        check("SanitizedRequest：location", "CN".equals(req.location()));
        check("SanitizedRequest：同值相等", req.equals(SanitizedRequest.of("/api/x", "POST", "k=v", "1.2.3.4", "UA", "CN")));
        check("SanitizedRequest：异值不等", !req.equals(SanitizedRequest.of("/api/y", "POST", "k=v", "1.2.3.4", "UA", "CN")));
        check("SanitizedRequest：null 归一为空串", "".equals(SanitizedRequest.of(null, null, null, null, null, null).requestParams()));
        check("SanitizedRequest：字段全 final", allFieldsFinal(SanitizedRequest.class));
        check("SanitizedRequest：无 setter", noMethodStartsWith(SanitizedRequest.class, "set"));

        RawRequest raw = new RawRequest("/api/x", "POST", "password=abc", "1.2.3.4", "UA", "CN");
        check("RawRequest：record 不可变", allFieldsFinal(RawRequest.class));
        check("RawRequest：原始值保持", "password=abc".equals(raw.requestParams()));
        check("RawRequest：是 ValueObject", raw instanceof com.ontology.admin.common.domain.ValueObject);

        // 值对象字段透传测试：此处只构造上下文，不经过 AuditReadPermissionSpec 鉴权
        AuditReadContext ctx = ctx("AUDIT_ADMIN", "PLATFORM", "PLATFORM", "t1");
        check("AuditReadContext：duty", "AUDIT_ADMIN".equals(ctx.requesterDuty()));
        check("AuditReadContext：scope", "PLATFORM".equals(ctx.dutyScope()));
        check("AuditReadContext：target", "t1".equals(ctx.targetTenantId()));
        check("AuditReadContext：字段全 final", allFieldsFinal(AuditReadContext.class));
        check("AuditReadContext：同值相等", ctx.equals(ctx("AUDIT_ADMIN", "PLATFORM", "PLATFORM", "t1")));
        expectViolation("AuditReadContext：空白 duty 拒绝(A17)", "A17",
                () -> ctx("", "PLATFORM", "PLATFORM", "t1"));
    }

    // ---------- 裁决 1 复用：脱敏策略注入 ----------

    private static void testSanitizationStrategy() {
        FakePolicy strict = new FakePolicy(Set.of("requestParams", "ip", "userAgent"));
        SanitizationSpec s = new SanitizationSpec(strict);
        RawRequest raw = new RawRequest("/api/x", "POST", "password=abc", "1.2.3.4", "UA", "CN");

        SanitizedRequest sanitized = s.sanitize(raw);
        check("A8：requestParams 已脱敏", "***".equals(sanitized.requestParams()));
        check("A8：ip 已脱敏", "***".equals(sanitized.ip()));
        check("A8：userAgent 已脱敏", "***".equals(sanitized.userAgent()));
        check("A8：requestUri 按策略保留", "/api/x".equals(sanitized.requestUri()));
        check("A8：httpMethod 按策略保留", "POST".equals(sanitized.httpMethod()));
        check("A8：location 按策略保留", "CN".equals(sanitized.location()));

        // 换策略即换行为 —— 证明没有硬编码脱敏清单
        SanitizationSpec loose = new SanitizationSpec(new FakePolicy(Set.of()));
        SanitizedRequest looseOut = loose.sanitize(raw);
        check("裁决A：换策略后 requestParams 不脱敏", "password=abc".equals(looseOut.requestParams()));
        check("裁决A：换策略后 ip 不脱敏", "1.2.3.4".equals(looseOut.ip()));

        SanitizationSpec other = new SanitizationSpec(new FakePolicy(Set.of("httpMethod")));
        SanitizedRequest otherOut = other.sanitize(raw);
        check("裁决A：策略只脱敏 httpMethod", "***".equals(otherOut.httpMethod()));
        check("裁决A：策略不脱敏 requestParams", "password=abc".equals(otherOut.requestParams()));

        check("A8：assertSanitized 放行合规值", safe(() -> s.assertSanitized("requestParams", "password=abc", "***")));
        expectViolation("A8：assertSanitized 拒绝残留明文", "A8",
                () -> s.assertSanitized("requestParams", "password=abc", "password=abc"));
        check("A8：apply 单字段通道可用", "***".equals(s.apply("ip", "1.2.3.4")));
        expectParam("SanitizationSpec：空策略拒绝", () -> new SanitizationSpec(null));
        expectParam("SanitizationSpec：空 fieldName 拒绝", () -> s.apply(null, "x"));
        expectParam("SanitizationSpec：空 RawRequest 拒绝", () -> s.sanitize(null));

        check("端口：SanitizationPolicyPort 只有 1 个纯字符串方法",
                Ports.SanitizationPolicyPort.class.getDeclaredMethods().length == 1);
        check("端口：返回类型为 String",
                Ports.SanitizationPolicyPort.class.getDeclaredMethods()[0].getReturnType() == String.class);
    }

    // ---------- A8：append-only 契约守卫 ----------

    private static void testAppendOnlyContract() {
        check("A8：OperationLogRepository 不继承 Repository 基类",
                !Repository.class.isAssignableFrom(AuditRepositories.OperationLogRepository.class));
        check("A8：LoginLogRepository 不继承 Repository 基类",
                !Repository.class.isAssignableFrom(AuditRepositories.LoginLogRepository.class));
        check("A8：OperationLogRepository 只声明 1 个方法",
                AuditRepositories.OperationLogRepository.class.getDeclaredMethods().length == 1);
        check("A8：OperationLogRepository 方法名恒为 append",
                "append".equals(AuditRepositories.OperationLogRepository.class.getDeclaredMethods()[0].getName()));
        check("A8：LoginLogRepository 方法名恒为 append",
                "append".equals(AuditRepositories.LoginLogRepository.class.getDeclaredMethods()[0].getName()));

        check("A8：真实仓储通过契约守卫", safe(() ->
                AppendOnlySpec.assertAppendOnlyRepository(AuditRepositories.OperationLogRepository.class)));
        check("A8：真实仓储 2 通过契约守卫", safe(() ->
                AppendOnlySpec.assertAppendOnlyRepository(AuditRepositories.LoginLogRepository.class)));
        expectViolation("A8：含 delete 的仓储被契约守卫拒绝", "A8",
                () -> AppendOnlySpec.assertAppendOnlyRepository(BadRepo.class));
        expectViolation("A8：含 findById 的仓储被契约守卫拒绝", "A8",
                () -> AppendOnlySpec.assertAppendOnlyRepository(BadRepo2.class));
        expectViolation("A8：无 append 的仓储被契约守卫拒绝", "A8",
                () -> AppendOnlySpec.assertAppendOnlyRepository(EmptyRepo.class));
        expectViolation("A8：非接口被契约守卫拒绝", "A8",
                () -> AppendOnlySpec.assertAppendOnlyRepository(OperationLog.class));

        check("A8：OperationLog 聚合通过不可变守卫", safe(() ->
                AppendOnlySpec.assertImmutableAggregate(OperationLog.class)));
        check("A8：LoginLog 聚合通过不可变守卫", safe(() ->
                AppendOnlySpec.assertImmutableAggregate(LoginLog.class)));
        expectViolation("A8：含实例 setter 的聚合被不可变守卫拒绝", "A8",
                () -> AppendOnlySpec.assertImmutableAggregate(BadMutable.class));

        OperationLog log = operationLog(newLogId("L-1"), strictSpec());
        check("A8：OperationLog 字段全 final", allFieldsFinal(OperationLog.class));
        check("A8：LoginLog 字段全 final", allFieldsFinal(LoginLog.class));
        check("A8：聚合无 registerEvent 调用（peek 恒空）", log.peekDomainEvents().isEmpty());
        check("A8：聚合 pullDomainEvents 恒空", log.pullDomainEvents().isEmpty());
        check("A8：assertNeverBroadcasts 放行真实聚合", safe(() ->
                AppendOnlySpec.assertNeverBroadcasts(log)));
        expectViolation("A8：assertNeverBroadcasts 拒绝注册了事件的聚合", "A8",
                () -> AppendOnlySpec.assertNeverBroadcasts(new BroadcastingLog()));

        // 臆造的变更 / 事件方法一个都不存在
        String[] forbidden = {"changeResultStatus", "delete", "markDeleted", "setRequest",
                "updateRequest", "enable", "disable", "restoreDeleted", "registerAccessEvent"};
        for (String m : forbidden) {
            check("A8：OperationLog 无臆造方法 " + m, !hasMethod(OperationLog.class, m));
            check("A8：LoginLog 无臆造方法 " + m, !hasMethod(LoginLog.class, m));
        }
    }

    // ---------- A17：独占读全分支 ----------

    private static void testA17ReadPermission() {
        AuditReadPermissionSpec spec = new AuditReadPermissionSpec();

        // V2.5 / C01=B：A15 优先，平台审计员不得读任何真实租户日志
        check("A17：平台审计员读真实租户日志拒绝（A15 优先）",
                !spec.isSatisfiedBy(ctx("AUDIT_ADMIN", "PLATFORM", "PLATFORM", "t1")));
        check("A17：平台审计员读另一真实租户日志同样拒绝",
                !spec.isSatisfiedBy(ctx("AUDIT_ADMIN", "PLATFORM", "PLATFORM", "t2")));
        check("A17：平台审计员读 PLATFORM 哨兵域日志放行",
                spec.isSatisfiedBy(ctx("AUDIT_ADMIN", "PLATFORM", "PLATFORM", "PLATFORM")));
        check("A17：租户审计员读本租户放行", spec.isSatisfiedBy(ctx("AUDIT_ADMIN", "TENANT", "t1", "t1")));
        check("A17：租户审计员读他租户拒绝", !spec.isSatisfiedBy(ctx("AUDIT_ADMIN", "TENANT", "t1", "t2")));
        check("A17：租户审计员读 PLATFORM 域拒绝", !spec.isSatisfiedBy(ctx("AUDIT_ADMIN", "TENANT", "t1", "PLATFORM")));
        check("A17：SYS_ADMIN 零读权限", !spec.isSatisfiedBy(ctx("SYS_ADMIN", "PLATFORM", "PLATFORM", "PLATFORM")));
        check("A17：SEC_ADMIN 零读权限", !spec.isSatisfiedBy(ctx("SEC_ADMIN", "TENANT", "t1", "t1")));
        check("A17：平台域冒充租户审计员拒绝", !spec.isSatisfiedBy(ctx("AUDIT_ADMIN", "TENANT", "PLATFORM", "PLATFORM")));
        check("A17：未知 scope 拒绝", !spec.isSatisfiedBy(ctx("AUDIT_ADMIN", "WEIRD", "t1", "t1")));
        check("A17：null 上下文拒绝", !spec.isSatisfiedBy(null));

        check("A17：assertPermitted 放行平台审计员读 PLATFORM 域", safe(() ->
                spec.assertPermitted(ctx("AUDIT_ADMIN", "PLATFORM", "PLATFORM", "PLATFORM"))));
        expectViolation("A17：assertPermitted 拒绝平台审计员读真实租户（A15 优先）", "A17",
                () -> spec.assertPermitted(ctx("AUDIT_ADMIN", "PLATFORM", "PLATFORM", "t1")));
        expectViolation("A17：assertPermitted 拒绝 SYS_ADMIN", "A17",
                () -> spec.assertPermitted(ctx("SYS_ADMIN", "PLATFORM", "PLATFORM", "PLATFORM")));
        expectViolation("A17：assertPermitted 拒绝租户越界", "A17",
                () -> spec.assertPermitted(ctx("AUDIT_ADMIN", "TENANT", "t1", "t2")));
        expectViolation("A17：assertPermitted 拒绝冒充", "A17",
                () -> spec.assertPermitted(ctx("AUDIT_ADMIN", "TENANT", "PLATFORM", "PLATFORM")));

        check("A17：AUDIT_ADMIN 常量对齐本体 A4-1", "AUDIT_ADMIN".equals(AuditReadPermissionSpec.AUDIT_ADMIN));
        check("A17：PLATFORM 哨兵对齐本体 A4-2", "PLATFORM".equals(AuditReadPermissionSpec.PLATFORM));
        check("A17：TENANT 作用域常量", "TENANT".equals(AuditReadPermissionSpec.TENANT));
        check("A17：规约实现 Specification",
                com.ontology.admin.common.domain.Specification.class.isAssignableFrom(AuditReadPermissionSpec.class));
    }

    // ---------- 裁决 4=A：终止型事实 ----------

    private static void testTerminalFact() {
        check("裁决A：AuditLogAccessed 是 record", AuditLogAccessed.class.isRecord());
        check("裁决A：AuditLogAccessed 不实现 DomainEvent",
                !DomainEvent.class.isAssignableFrom(AuditLogAccessed.class));
        check("裁决A：AuditLogAccessed 字段全 final", allFieldsFinal(AuditLogAccessed.class));
        check("裁决A：无 eventType 方法", !hasMethod(AuditLogAccessed.class, "eventType"));
        check("裁决A：无 payload 方法", !hasMethod(AuditLogAccessed.class, "payload"));
        check("裁决A：无 aggregateId 方法", !hasMethod(AuditLogAccessed.class, "aggregateId"));
        check("裁决A：无 registerEvent 痕迹（事实不是聚合）",
                !AggregateRoot.class.isAssignableFrom(AuditLogAccessed.class));

        // 测试夹具直接构造终止型事实（不经鉴权），用于验证 record 字段透传；
        // 真实查询路径的合法 target 已由 testAccessTraceLoop 用 PLATFORM 域钉住。
        AuditLogAccessed fact = fact("F-1");
        check("事实：logId", "F-1".equals(fact.logId()));
        check("事实：identityId", "id-1".equals(fact.identityId()));
        check("事实：module", "audit".equals(fact.module()));
        check("事实：operation", "query".equals(fact.operation()));
        check("事实：dutyScope", "PLATFORM".equals(fact.dutyScope()));
        check("事实：targetTenantId", "t1".equals(fact.targetTenantId()));
        check("事实：request 已脱敏", "***".equals(fact.request().requestParams()));
        check("事实：occurredAt", NOW.equals(fact.occurredAt()));
        expectParam("事实：logId 空拒绝", () -> fact(null));
    }

    // ---------- A17 防监守自盗：访问留痕闭环 ----------

    private static void testAccessTraceLoop() {
        AuditQueryService svc = auditQueryService();
        // V2.5：合法的平台侧查询上下文 = 读 PLATFORM 哨兵域自身日志
        AuditReadContext ok = ctx("AUDIT_ADMIN", "PLATFORM", "PLATFORM", "PLATFORM");
        RawRequest cond = new RawRequest("/api/logs", "GET", "password=abc", "1.2.3.4", "UA", "CN");

        AuditLogAccessed fact = svc.query("F-9", ok, cond, "audit", "query", "SUCCESS", 12L, NOW);
        check("留痕：查询成功必产生事实", fact != null);
        check("留痕：条件摘要已脱敏", "***".equals(fact.request().requestParams()));
        check("留痕：URI 按策略保留", "/api/logs".equals(fact.request().requestUri()));
        check("留痕：costMs 透传", 12L == fact.costMs());
        // A23 款2：query 传入 -1 未知耗时仍能产生终止型事实（值域校验在落库构造单点）
        AuditLogAccessed unknownQuery = svc.query("F-9u", ok, cond, "audit", "query", "SUCCESS", -1L, NOW);
        check("A23 款2：query 的 -1 未知耗时透传到事实", -1L == unknownQuery.costMs());
        check("A23 款2：query 的 -1 经 appendFromAccess 落库保持",
                -1L == OperationLog.appendFromAccess(unknownQuery).costMs());
        check("留痕：scope 透传", "PLATFORM".equals(fact.dutyScope()));
        check("留痕：target 透传", "PLATFORM".equals(fact.targetTenantId()));
        check("留痕：读取者 tenant 透传", "PLATFORM".equals(fact.tenantId()));
        // 编译期已证明：AuditLogAccessed 是 final record 且不实现 DomainEvent，
        // Java 甚至不允许写 `fact instanceof DomainEvent`（不兼容类型转换）。此处用反射复核。
        check("留痕：事实运行期也不是 DomainEvent", !DomainEvent.class.isAssignableFrom(fact.getClass()));

        OperationLog trace = OperationLog.appendFromAccess(fact);
        check("留痕：事实可落成 OperationLog", trace != null);
        check("留痕：落库日志 logId 同源", "F-9".equals(trace.id().value()));
        check("留痕：落库日志 identityId 同源", "id-1".equals(trace.identityId()));
        check("留痕：落库日志 module 同源", "audit".equals(trace.module()));
        check("留痕：落库日志 operation 同源", "query".equals(trace.operation()));
        check("留痕：落库日志 request 同源（已脱敏）", "***".equals(trace.request().requestParams()));
        check("留痕：落库日志不广播", trace.peekDomainEvents().isEmpty());
        check("留痕：落库日志通过不可变守卫", safe(() ->
                AppendOnlySpec.assertImmutableAggregate(trace.getClass())));
        check("留痕：转换过程零事件", trace.pullDomainEvents().isEmpty());

        // A17 失败 → 不产生事实、不产生日志
        expectViolation("留痕：SYS_ADMIN 查询被拒且不产事实", "A17", () ->
                svc.query("F-10", ctx("SYS_ADMIN", "PLATFORM", "PLATFORM", "PLATFORM"),
                        cond, "audit", "query", "SUCCESS", 1L, NOW));
        expectViolation("留痕：平台审计员读真实租户被拒且不产事实（A15 优先）", "A17", () ->
                svc.query("F-10b", ctx("AUDIT_ADMIN", "PLATFORM", "PLATFORM", "t1"),
                        cond, "audit", "query", "SUCCESS", 1L, NOW));
        expectViolation("留痕：租户越界查询被拒", "A17", () ->
                svc.query("F-11", ctx("AUDIT_ADMIN", "TENANT", "t1", "t2"),
                        cond, "audit", "query", "SUCCESS", 1L, NOW));

        check("留痕：assertCanRead 放行平台审计员读 PLATFORM 域", safe(() ->
                svc.assertCanRead(ctx("AUDIT_ADMIN", "PLATFORM", "PLATFORM", "PLATFORM"))));
        expectViolation("留痕：assertCanRead 拒绝平台审计员读真实租户", "A17", () ->
                svc.assertCanRead(ctx("AUDIT_ADMIN", "PLATFORM", "PLATFORM", "t1")));
        expectViolation("留痕：assertCanRead 拒绝 SEC_ADMIN", "A17", () ->
                svc.assertCanRead(ctx("SEC_ADMIN", "TENANT", "t1", "t1")));
        expectParam("留痕：空 accessLogId 拒绝", () ->
                svc.query(null, ok, cond, "audit", "query", "SUCCESS", 1L, NOW));
        expectParam("留痕：空上下文拒绝", () ->
                svc.query("F-12", null, cond, "audit", "query", "SUCCESS", 1L, NOW));

        // 反向：换脱敏策略后，同一查询的留痕内容随之变化
        AuditQueryService looseSvc = new AuditQueryService(
                new AuditReadPermissionSpec(), new SanitizationSpec(new FakePolicy(Set.of())));
        AuditLogAccessed looseFact = looseSvc.query("F-13", ok, cond, "audit", "query", "SUCCESS", 1L, NOW);
        check("裁决A：换策略后留痕条件摘要随之变化", "password=abc".equals(looseFact.request().requestParams()));
    }

    // ---------- OperationLog ----------

    private static void testOperationLog() {
        SanitizationSpec spec = strictSpec();
        RawRequest raw = new RawRequest("/api/users", "POST", "token=secret", "9.9.9.9", "UA-1", "SH");

        OperationLog log = OperationLog.create(new LogId("OP-1"), "t1", "id-1", "u-1", "alice",
                "user", "create", raw, "SUCCESS", "", 8L, spec, NOW);
        check("OperationLog：tenantId", "t1".equals(log.tenantId()));
        check("OperationLog：identityId", "id-1".equals(log.identityId()));
        check("OperationLog：userId", "u-1".equals(log.userId()));
        check("OperationLog：username", "alice".equals(log.username()));
        check("OperationLog：module", "user".equals(log.module()));
        check("OperationLog：operation", "create".equals(log.operation()));
        check("OperationLog：resultStatus", "SUCCESS".equals(log.resultStatus()));
        check("OperationLog：costMs", 8L == log.costMs());
        check("OperationLog：occurredAt", NOW.equals(log.occurredAt()));
        check("OperationLog：requestParams 已脱敏", "***".equals(log.request().requestParams()));
        check("OperationLog：ip 已脱敏", "***".equals(log.request().ip()));
        check("OperationLog：userAgent 已脱敏", "***".equals(log.request().userAgent()));
        check("OperationLog：requestUri 保留", "/api/users".equals(log.request().requestUri()));
        check("OperationLog：不广播", log.peekDomainEvents().isEmpty());

        // tenantId 本体可空（平台级操作日志）
        OperationLog platform = operationLog(newLogId("OP-2"), spec);
        check("OperationLog：tenantId 本体可空", platform.tenantId() == null);

        // errorMsg 截断 2000
        String longMsg = "x".repeat(2500);
        OperationLog truncated = OperationLog.create(new LogId("OP-3"), "t1", "id-1", "u-1", "alice",
                "user", "create", raw, "FAIL", longMsg, 1L, spec, NOW);
        check("OperationLog：errorMsg 截断到 2000", truncated.errorMsg().length() == 2000);
        check("OperationLog：errorMsg 短值不截断",
                "boom".equals(OperationLog.create(new LogId("OP-4"), "t1", "id-1", "u-1", "alice",
                        "user", "create", raw, "FAIL", "boom", 1L, spec, NOW).errorMsg()));

        // A23 款2 / V2.7：值域 {-1} ∪ [0,+∞)，-1 = 未知/未采集，0 = 真实瞬时
        OperationLog unknown = OperationLog.create(new LogId("OP-U1"), "t1", "id-1", "u-1", "alice",
                "user", "create", raw, "SUCCESS", "", -1L, spec, NOW);
        check("A23 款2：costMs=-1 未知哨兵放行", -1L == unknown.costMs());
        check("A23 款2：costMs=0 真实瞬时放行",
                0L == OperationLog.create(new LogId("OP-U2"), "t1", "id-1", "u-1", "alice",
                        "user", "create", raw, "SUCCESS", "", 0L, spec, NOW).costMs());
        check("A23 款2：costMs 正值放行（既有行为不变）", 8L == log.costMs());
        expectViolation("A23 款2：costMs < -1 拒绝(A8)", "A8", () ->
                OperationLog.create(new LogId("OP-5"), "t1", "id-1", "u-1", "alice",
                        "user", "create", raw, "SUCCESS", "", -2L, spec, NOW));
        expectViolation("A23 款2：更小负值拒绝(A8)", "A8", () ->
                OperationLog.create(new LogId("OP-5b"), "t1", "id-1", "u-1", "alice",
                        "user", "create", raw, "SUCCESS", "", -999L, spec, NOW));
        expectViolation("A23 款2：restore 的 costMs < -1 同样拒绝(A8)", "A8", () ->
                OperationLog.restore(new LogId("OP-5c"), "t1", "id-1", "u-1", "alice",
                        "user", "create", SanitizedRequest.of("/api/users", "POST", "***", "***", "***", "SH"),
                        "SUCCESS", "", -2L, NOW, 1L));
        // 终止型事实不重复校验，唯一落点是私有构造；-1 可穿透事实 → 落库链路
        AuditLogAccessed unknownFact = new AuditLogAccessed("F-U", "PLATFORM", "id-1", "u-1", "alice",
                "audit", "query", SanitizedRequest.of("/api/logs", "GET", "***", "***", "***", "CN"),
                "SUCCESS", -1L, "PLATFORM", "PLATFORM", NOW);
        check("A23 款2：终止型事实携带 -1 不提前校验", -1L == unknownFact.costMs());
        check("A23 款2：appendFromAccess 落库后 -1 保持",
                -1L == OperationLog.appendFromAccess(unknownFact).costMs());
        expectViolation("OperationLog：identityId 空白拒绝(A8)", "A8", () ->
                OperationLog.create(new LogId("OP-6"), "t1", " ", "u-1", "alice",
                        "user", "create", raw, "SUCCESS", "", 1L, spec, NOW));
        expectParam("OperationLog：空 logId 拒绝", () ->
                OperationLog.create(null, "t1", "id-1", "u-1", "alice",
                        "user", "create", raw, "SUCCESS", "", 1L, spec, NOW));
        expectParam("OperationLog：空 spec 拒绝", () ->
                OperationLog.create(new LogId("OP-7"), "t1", "id-1", "u-1", "alice",
                        "user", "create", raw, "SUCCESS", "", 1L, null, NOW));

        // restore 只读重建：不发事件、回填版本
        OperationLog restored = OperationLog.restore(new LogId("OP-8"), "t1", "id-1", "u-1", "alice",
                "user", "create", SanitizedRequest.of("/api/users", "POST", "***", "***", "***", "SH"),
                "SUCCESS", "", 1L, NOW, 42L);
        check("OperationLog：restore 回填 version", restored.version() == 42L);
        check("OperationLog：restore 不发事件", restored.peekDomainEvents().isEmpty());
        check("OperationLog：restore 是静态工厂", isStaticMethod(OperationLog.class, "restore"));
    }

    // ---------- LoginLog ----------

    private static void testLoginLog() {
        SanitizationSpec spec = strictSpec();
        LoginLog log = LoginLog.create(new LogId("LG-1"), "id-1", "u-1", "alice", "t1",
                "AUDIT_ADMIN", "PASSWORD", "1.2.3.4", "UA-1", "SH", "SUCCESS", spec, NOW);
        check("LoginLog：identityId", "id-1".equals(log.identityId()));
        check("LoginLog：userId", "u-1".equals(log.userId()));
        check("LoginLog：username", "alice".equals(log.username()));
        check("LoginLog：tenantId", "t1".equals(log.tenantId()));
        check("LoginLog：activeDuty", "AUDIT_ADMIN".equals(log.activeDuty()));
        check("LoginLog：loginType", "PASSWORD".equals(log.loginType()));
        check("LoginLog：resultStatus", "SUCCESS".equals(log.resultStatus()));
        check("LoginLog：occurredAt", NOW.equals(log.occurredAt()));
        check("LoginLog：ip 已脱敏", "***".equals(log.ip()));
        check("LoginLog：userAgent 已脱敏", "***".equals(log.userAgent()));
        check("LoginLog：location 按策略保留", "SH".equals(log.location()));
        check("LoginLog：不广播", log.peekDomainEvents().isEmpty());
        check("LoginLog：不变量三字段齐备",
                log.identityId() != null && log.userId() != null && log.activeDuty() != null);

        // 换策略即换行为
        LoginLog loose = LoginLog.create(new LogId("LG-2"), "id-1", "u-1", "alice", "t1",
                "SYS_ADMIN", "PASSWORD", "1.2.3.4", "UA-1", "SH", "SUCCESS",
                new SanitizationSpec(new FakePolicy(Set.of())), NOW);
        check("裁决A：换策略后 LoginLog ip 不脱敏", "1.2.3.4".equals(loose.ip()));

        expectViolation("LoginLog：identityId 空白拒绝(A8)", "A8", () ->
                LoginLog.create(new LogId("LG-3"), " ", "u-1", "alice", "t1",
                        "SYS_ADMIN", "PASSWORD", "1.2.3.4", "UA", "SH", "SUCCESS", spec, NOW));
        expectViolation("LoginLog：userId 空白拒绝(A8)", "A8", () ->
                LoginLog.create(new LogId("LG-4"), "id-1", " ", "alice", "t1",
                        "SYS_ADMIN", "PASSWORD", "1.2.3.4", "UA", "SH", "SUCCESS", spec, NOW));
        expectViolation("LoginLog：activeDuty 空白拒绝(A8)", "A8", () ->
                LoginLog.create(new LogId("LG-5"), "id-1", "u-1", "alice", "t1",
                        " ", "PASSWORD", "1.2.3.4", "UA", "SH", "SUCCESS", spec, NOW));
        expectViolation("LoginLog：tenantId 空白拒绝(A1)", "A1", () ->
                LoginLog.create(new LogId("LG-6"), "id-1", "u-1", "alice", " ",
                        "SYS_ADMIN", "PASSWORD", "1.2.3.4", "UA", "SH", "SUCCESS", spec, NOW));

        LoginLog restored = LoginLog.restore(new LogId("LG-7"), "id-1", "u-1", "alice", "t1",
                "SYS_ADMIN", "PASSWORD", "***", "***", "SH", "SUCCESS", NOW, 7L);
        check("LoginLog：restore 回填 version", restored.version() == 7L);
        check("LoginLog：restore 不发事件", restored.peekDomainEvents().isEmpty());
        check("LoginLog：restore 是静态工厂", isStaticMethod(LoginLog.class, "restore"));
    }

    // ---------- 裁决 1：零硬编码清单 / 零框架 / 零跨上下文 ----------

    private static void testZeroHardcoding() {
        Class<?>[] domainTypes = {SanitizationSpec.class, Ports.class, Ports.SanitizationPolicyPort.class,
                SanitizedRequest.class, AuditReadPermissionSpec.class, AuditQueryService.class,
                AppendOnlySpec.class, OperationLog.class, LoginLog.class, AuditLogAccessed.class};
        for (Class<?> t : domainTypes) {
            check("裁决A：" + t.getSimpleName() + " 无集合类型字段（脱敏清单不落 domain）",
                    noCollectionFields(t));
        }

        // 常量数组是「契约守卫词表」，不是业务白名单；确保它不是 Set/List/Map
        check("AppendOnlySpec：守卫词表是 String[] 而非集合字段", noCollectionFields(AppendOnlySpec.class));

        // 两个聚合只有本体属性，没有臆造状态字段
        check("OperationLog 无 deleted 字段", !hasField(OperationLog.class, "deleted"));
        check("OperationLog 无 status 字段", !hasField(OperationLog.class, "status"));
        check("LoginLog 无 deleted 字段", !hasField(LoginLog.class, "deleted"));
        check("AuditLogAccessed 无 source/isSelfAccess 判别字段",
                !hasField(AuditLogAccessed.class, "source") && !hasField(AuditLogAccessed.class, "isSelfAccess"));
        check("AuditLogAccessed 无 eventId 字段", !hasField(AuditLogAccessed.class, "eventId"));
        check("AuditLogAccessed 无 tenantId 之外的广播信封字段",
                !hasField(AuditLogAccessed.class, "traceId"));

        // 所有值对象不可变
        for (Class<?> t : new Class<?>[]{SanitizedRequest.class, RawRequest.class,
                AuditReadContext.class, AuditLogAccessed.class}) {
            check("不可变：" + t.getSimpleName() + " 字段全 final", allFieldsFinal(t));
        }
    }

    // ---------- C08：统一调用上下文协议（方案 A + 子决策 1 A） ----------

    private static void testC08CallContext() {
        CallContext full = CallContext.of("id-1", "u-1", "alice", "AUDIT_ADMIN", "PLATFORM", "PLATFORM");
        AuditReadContext composed = new AuditReadContext(full, "PLATFORM");
        AuditReadContext legacy = ctx("AUDIT_ADMIN", "PLATFORM", "PLATFORM", "PLATFORM");

        // ① 组合构造与 7 参便利重载是同一注入通道，不是第二套上下文
        check("C08：组合构造与 7 参便利重载同值相等（同一注入通道）", composed.equals(legacy));
        check("C08：组合构造暴露同一份 CallContext", full.equals(composed.callContext()));
        check("C08：组合构造 getter 全量委派",
                "id-1".equals(composed.requesterIdentityId())
                        && "u-1".equals(composed.requesterUserId())
                        && "alice".equals(composed.requesterUsername())
                        && "AUDIT_ADMIN".equals(composed.requesterDuty())
                        && "PLATFORM".equals(composed.dutyScope())
                        && "PLATFORM".equals(composed.requesterTenantId()));
        check("C08：组合构造声明字段恰好 2 个（CallContext + targetTenantId）",
                AuditReadContext.class.getDeclaredFields().length == 2);
        check("C08：targetTenantId 仍留在 A17 专用上下文",
                "t1".equals(new AuditReadContext(full, "t1").targetTenantId()));
        expectParam("C08：组合构造 null CallContext 拒绝", () -> new AuditReadContext(null, "t1"));
        expectViolation("C08：组合构造空白 targetTenantId 拒绝(A17)", "A17",
                () -> new AuditReadContext(full, " "));

        // ② 子决策 2「规约单点判定」：一致性判定仍在 A17 / A15 规约，不在载体
        AuditReadPermissionSpec spec = new AuditReadPermissionSpec();
        check("C08：组合构造上下文经 A17 放行平台域读平台域", spec.isSatisfiedBy(composed));
        check("C08：组合构造上下文经 A15 优先拒绝读真实租户",
                !spec.isSatisfiedBy(new AuditReadContext(full, "t1")));
        CallContext sys = CallContext.forSystemOperation(CallContext.PLATFORM, "PLATFORM");
        AuditReadContext sysCtx = new AuditReadContext(sys, "PLATFORM");
        check("C08：系统态上下文可由载体构造（结构性自洽）", sys.isSystemTriggered());
        check("C08：系统态上下文由 A17 规约单点拒绝（requesterDuty 空串）",
                !spec.isSatisfiedBy(sysCtx));
        check("C08：CallContext 无集合 / Map 字段（零硬编码）", noCollectionFields(CallContext.class));

        // ③ 事件契约红线：终止型事实带身份，但第 1~12 组领域事件仍恒空串
        check("C08：DomainEvent 契约 identityId()/dutyScope() 恒空串（StubEvent 反证）",
                "".equals(new StubEvent().identityId()) && "".equals(new StubEvent().dutyScope()));
        check("C08：终止型事实仍不实现 DomainEvent",
                !DomainEvent.class.isAssignableFrom(AuditLogAccessed.class));
    }

    // ---------- 测试基建 ----------

    private static AuditReadContext ctx(String duty, String scope, String requesterTenant, String targetTenant) {
        return new AuditReadContext("id-1", "u-1", "alice", duty, scope, requesterTenant, targetTenant);
    }

    private static LogId newLogId(String v) {
        return new LogId(v);
    }

    private static SanitizationSpec strictSpec() {
        return new SanitizationSpec(new FakePolicy(Set.of("requestParams", "ip", "userAgent")));
    }

    private static AuditQueryService auditQueryService() {
        return new AuditQueryService(new AuditReadPermissionSpec(), strictSpec());
    }

    private static OperationLog operationLog(LogId id, SanitizationSpec spec) {
        return OperationLog.create(id, null, "id-1", "u-1", "alice", "user", "create",
                new RawRequest("/api/users", "POST", "token=secret", "9.9.9.9", "UA", "CN"),
                "SUCCESS", "", 1L, spec, NOW);
    }

    private static AuditLogAccessed fact(String id) {
        return new AuditLogAccessed(id, "PLATFORM", "id-1", "u-1", "alice",
                "audit", "query", SanitizedRequest.of("/api/logs", "GET", "***", "***", "***", "CN"),
                "SUCCESS", 3L, "PLATFORM", "t1", NOW);
    }

    /** 裁决 1 的假策略：哪些字段脱敏完全由构造参数决定 */
    private static final class FakePolicy implements Ports.SanitizationPolicyPort {
        private final Set<String> sensitive;

        private FakePolicy(Set<String> sensitive) {
            this.sensitive = new HashSet<>(sensitive);
        }

        @Override
        public String sanitize(String fieldName, String rawValue) {
            String v = rawValue == null ? "" : rawValue;
            return sensitive.contains(fieldName) ? "***" : v;
        }
    }

    /** 反例：契约外方法 */
    private interface BadRepo {
        void append(OperationLog log);
        void delete(OperationLog log);
    }

    private interface BadRepo2 {
        void append(OperationLog log);
        OperationLog findById(String id);
    }

    private interface EmptyRepo {
        void nothing(OperationLog log);
    }

    /** 反例：可变聚合 */
    private static final class BadMutable {
        public void setResult(String s) {}
    }

    /** 反例：注册了领域事件的日志聚合（证明 assertNeverBroadcasts 有效） */
    private static final class BroadcastingLog extends AggregateRoot<LogId> {
        private BroadcastingLog() {
            super(new LogId("BAD"));
            registerEvent(new StubEvent());
        }
    }

    private static final class StubEvent implements DomainEvent {
        @Override public String eventType() { return "Stub"; }
        @Override public String aggregateType() { return "Stub"; }
        @Override public String aggregateId() { return "BAD"; }
        @Override public String tenantId() { return ""; }
        @Override public String identityId() { return ""; }
        @Override public String dutyScope() { return ""; }
        @Override public Instant occurredAt() { return NOW; }
        @Override public Map<String, Object> payload() { return Map.of(); }
    }

    private static boolean allFieldsFinal(Class<?> type) {
        for (Field f : type.getDeclaredFields()) {
            if (!f.isSynthetic() && !Modifier.isFinal(f.getModifiers())) {
                return false;
            }
        }
        return true;
    }

    private static boolean noCollectionFields(Class<?> type) {
        for (Field f : type.getDeclaredFields()) {
            Class<?> ft = f.getType();
            if (Set.class.isAssignableFrom(ft) || java.util.List.class.isAssignableFrom(ft)
                    || Map.class.isAssignableFrom(ft)) {
                return false;
            }
        }
        return true;
    }

    private static boolean hasMethod(Class<?> type, String name) {
        for (Method m : type.getDeclaredMethods()) {
            if (m.getName().equals(name)) {
                return true;
            }
        }
        return false;
    }

    private static boolean noMethodStartsWith(Class<?> type, String prefix) {
        for (Method m : type.getDeclaredMethods()) {
            if (m.getName().startsWith(prefix)) {
                return false;
            }
        }
        return true;
    }

    private static boolean hasField(Class<?> type, String name) {
        for (Field f : type.getDeclaredFields()) {
            if (f.getName().equals(name)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isStaticMethod(Class<?> type, String name) {
        for (Method m : type.getDeclaredMethods()) {
            if (m.getName().equals(name) && Modifier.isStatic(m.getModifiers())) {
                return true;
            }
        }
        return false;
    }

    private static void check(String name, boolean condition) {
        if (!condition) {
            throw new AssertionError("断言失败: " + name);
        }
        passed++;
    }

    private static boolean safe(Runnable action) {
        try {
            action.run();
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static void expectViolation(String name, String axiom, Runnable action) {
        try {
            action.run();
            throw new AssertionError("期望违反 " + axiom + " 但通过: " + name);
        } catch (DomainRuleViolation e) {
            check(name + " → " + axiom, axiom.isEmpty() || axiom.equals(e.axiom()));
        } catch (NullPointerException e) {
            check(name + " → 参数校验", axiom.isEmpty());
        } catch (IllegalArgumentException e) {
            check(name + " → 参数校验", axiom.isEmpty());
        }
    }

    private static void expectParam(String name, Runnable action) {
        expectViolation(name, "", action);
    }
}
