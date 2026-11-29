import com.ontology.admin.common.domain.CallContext;
import com.ontology.admin.common.domain.DomainEvent;
import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.config.domain.event.ConfigEvents;
import com.ontology.admin.config.domain.model.SystemConfig;
import com.ontology.admin.config.domain.model.shared.ConfigChangeType;
import com.ontology.admin.config.domain.model.shared.ConfigId;
import com.ontology.admin.config.domain.model.shared.ConfigKey;
import com.ontology.admin.config.domain.model.shared.ConfigScope;
import com.ontology.admin.config.domain.model.shared.TypedValue;
import com.ontology.admin.config.domain.model.shared.ValueType;
import com.ontology.admin.config.domain.repository.ConfigRepositories;
import com.ontology.admin.config.domain.service.*;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * config-service domain 层冒烟测试（纯 main，不依赖 JUnit / Spring）。
 *
 * 覆盖：A1（域参数）/ A10（类型匹配 + 覆盖顺序）/ A15（平台域隔离）/ A16（矩阵禁令）、
 * A22（V2.6 写幂等：同值不发事件 / 不改 version / 前置校验不得跳过）、
 * 建模 §8 聚合与事件契约，以及【裁决 A】三处运维留白的策略注入与「零硬编码」禁令。
 */
public final class ConfigDomainSmokeTest {

    private static int passed = 0;
    private static final Instant NOW = Instant.parse("2026-11-29T09:00:00Z");

    public static void main(String[] args) {
        testValueObjects();
        testA10TypeMatch();
        testPolicyInjectionAdjudicationA();
        testA16MatrixGuard();
        testA15PlatformDomain();
        testA10ScopeOverride();
        testAggregateCreate();
        testAggregateChange();
        testEvents();
        testNoHardcodedBusinessRules();
        testRepositoryContract();
        testC08CallContext();

        System.out.println("ConfigDomainSmokeTest: " + passed + " 项断言全部通过");
    }

    // ---------- 值对象 ----------

    private static void testValueObjects() {
        check("ConfigId 非空", "C1".equals(new ConfigId("C1").value()));
        expectViolation("ConfigId 空白拒绝", "", () -> new ConfigId(" "));
        expectViolation("ConfigId null 拒绝", "", () -> new ConfigId(null));
        check("ConfigId 相等按值", new ConfigId("C1").equals(new ConfigId("C1")));
        check("ConfigId 跨类型不等", !new ConfigId("C1").equals(new ConfigKey("C1")));

        check("ConfigKey 取值", "login.captcha.enabled".equals(new ConfigKey("login.captcha.enabled").value()));
        check("ConfigKey 相等按值", new ConfigKey("a").equals(new ConfigKey("a")));
        check("ConfigKey hashCode 一致", new ConfigKey("a").hashCode() == new ConfigKey("a").hashCode());
        check("ConfigKey toString", "a".equals(new ConfigKey("a").toString()));
        expectViolation("ConfigKey 空串拒绝(A10)", "A10", () -> new ConfigKey(""));
        expectViolation("ConfigKey 空白拒绝(A10)", "A10", () -> new ConfigKey("   "));
        expectViolation("ConfigKey 含空格拒绝(A10)", "A10", () -> new ConfigKey("a b"));
        expectViolation("ConfigKey 含制表符拒绝(A10)", "A10", () -> new ConfigKey("a\tb"));
        expectViolation("ConfigKey 超长拒绝(A10)", "A10", () -> new ConfigKey("x".repeat(129)));
        check("ConfigKey 128 位边界可建", new ConfigKey("x".repeat(128)).value().length() == 128);
        expectViolation("ConfigKey null 拒绝", "", () -> new ConfigKey(null));

        check("ConfigScope 值域恰好 2 个", ConfigScope.values().length == 2);
        check("ConfigScope.PLATFORM.isPlatform", ConfigScope.PLATFORM.isPlatform());
        check("ConfigScope.TENANT.isTenant", ConfigScope.TENANT.isTenant());
        check("PLATFORM 不是 TENANT", !ConfigScope.PLATFORM.isTenant());
        check("TENANT 不是 PLATFORM", !ConfigScope.TENANT.isPlatform());
        check("ValueType 值域恰好 4 个（建模 §8）", ValueType.values().length == 4);

        // TypedValue：构造即 A10 自检
        TypedValue str = new TypedValue(ValueType.STRING, "hello");
        check("TypedValue.STRING parse", "hello".equals(str.parse()));
        check("TypedValue.STRING 允许空串", "".equals(new TypedValue(ValueType.STRING, "").parse()));
        check("TypedValue.NUMBER parse BigDecimal",
                new BigDecimal("12.50").equals(new TypedValue(ValueType.NUMBER, " 12.50 ").parse()));
        check("TypedValue.BOOLEAN parse true", Boolean.TRUE.equals(
                new TypedValue(ValueType.BOOLEAN, "true").parse()));
        check("TypedValue.BOOLEAN parse false", Boolean.FALSE.equals(
                new TypedValue(ValueType.BOOLEAN, "false").parse()));
        check("TypedValue.JSON parse 规范化",
                "{\"a\":1}".equals(new TypedValue(ValueType.JSON, " {\"a\":1} ").parse()));
        check("TypedValue 相等按 (type, raw)",
                new TypedValue(ValueType.NUMBER, "1").equals(new TypedValue(ValueType.NUMBER, "1")));
        check("TypedValue 同值不同类型不等",
                !new TypedValue(ValueType.STRING, "1").equals(new TypedValue(ValueType.NUMBER, "1")));
        check("TypedValue 不可变（字段全 final）", allFieldsFinal(TypedValue.class));
        expectViolation("NUMBER 传非数字拒绝(A10)", "A10",
                () -> new TypedValue(ValueType.NUMBER, "abc"));
        expectViolation("NUMBER 传空白拒绝(A10)", "A10",
                () -> new TypedValue(ValueType.NUMBER, "  "));
        expectViolation("BOOLEAN 传 TRUE 拒绝(A10)", "A10",
                () -> new TypedValue(ValueType.BOOLEAN, "TRUE"));
        expectViolation("BOOLEAN 传 1 拒绝(A10)", "A10",
                () -> new TypedValue(ValueType.BOOLEAN, "1"));
        expectViolation("JSON 传裸字符串拒绝(A10)", "A10",
                () -> new TypedValue(ValueType.JSON, "abc"));
        expectViolation("JSON 括号不配对拒绝(A10)", "A10",
                () -> new TypedValue(ValueType.JSON, "{\"a\":1"));
        expectViolation("JSON 传 null 拒绝(A10)", "A10",
                () -> new TypedValue(ValueType.JSON, null));
        expectViolation("STRING 传 null 拒绝(A10)", "A10",
                () -> new TypedValue(ValueType.STRING, null));
        expectViolation("valueType null 拒绝", "",
                () -> new TypedValue(null, "x"));
        check("JSON 数组形状通过", ValueType.JSON.accepts("[1,2]"));
        check("ValueType.assertAccepts 合法不抛", safe(() -> ValueType.NUMBER.assertAccepts("3.14")));

        // ConfigChangeType 只是事件载荷分类
        check("ConfigChangeType 恰好 3 个", ConfigChangeType.values().length == 3);
        check("ConfigChangeType.CREATED 命名", "CREATED".equals(ConfigChangeType.CREATED.name()));
    }

    // ---------- A10 类型匹配规约 ----------

    private static void testA10TypeMatch() {
        ConfigTypeMatchSpec spec = new ConfigTypeMatchSpec();
        check("A10 规约：合法 NUMBER 满足",
                spec.isSatisfiedBy(new TypedValue(ValueType.NUMBER, "42")));
        check("A10 规约：null 不满足", !spec.isSatisfiedBy(null));
        check("A10 静态 matches 合法", ConfigTypeMatchSpec.matches(ValueType.BOOLEAN, "true"));
        check("A10 静态 matches 非法", !ConfigTypeMatchSpec.matches(ValueType.BOOLEAN, "yes"));
        check("A10 静态 matches null type", !ConfigTypeMatchSpec.matches(null, "x"));
        check("A10 assertMatched 合法不抛", safe(() ->
                spec.assertMatched(new TypedValue(ValueType.STRING, "ok"))));
        expectViolation("A10 assertMatched 拒绝", "A10",
                () -> spec.assertMatched(null));
    }

    // ---------- 裁决 A：策略注入，domain 零硬编码 ----------

    private static void testPolicyInjectionAdjudicationA() {
        FakeCatalog allowAll = new FakeCatalog(Set.of(), true, true);
        ConfigKeyCatalogSpec open = new ConfigKeyCatalogSpec(allowAll);
        check("裁决A：策略放行任意 key", open.isSatisfiedBy(new ConfigKey("any.key")));
        check("裁决A：null key 不满足", !open.isSatisfiedBy(null));
        check("裁决A：assertCreatable 放行", safe(() -> open.assertCreatable(new ConfigKey("any.key"))));
        expectViolation("裁决A：端口为 null 拒绝", "", () -> new ConfigKeyCatalogSpec(null));

        // 换一个策略：只允许特定集合 → domain 行为随之改变，证明没有硬编码白名单
        FakeCatalog restricted = new FakeCatalog(Set.of("login.captcha.enabled"), false, true);
        ConfigKeyCatalogSpec closed = new ConfigKeyCatalogSpec(restricted);
        check("裁决A：目录内 key 满足", closed.isSatisfiedBy(new ConfigKey("login.captcha.enabled")));
        check("裁决A：目录外 key 不满足", !closed.isSatisfiedBy(new ConfigKey("other.key")));
        expectViolation("裁决A：目录外 key 创建拒绝(A10)", "A10",
                () -> closed.assertCreatable(new ConfigKey("other.key")));
        check("裁决A：目录内 key 创建放行", safe(() ->
                closed.assertCreatable(new ConfigKey("login.captcha.enabled"))));

        // 「是否允许运行时新增」也是策略，不是本体条文
        FakeCatalog noRuntime = new FakeCatalog(Set.of(), true, false);
        ConfigKeyCatalogSpec locked = new ConfigKeyCatalogSpec(noRuntime);
        expectViolation("裁决A：运行时新增开关关闭则拒绝(A10)", "A10",
                () -> locked.assertCreatable(new ConfigKey("any.key")));
        check("裁决A：开关关闭但已存在 key 仍可复核通过", safe(() ->
                locked.assertKnown(new ConfigKey("any.key"))));

        // 策略收紧后（目录不再收录该 key），已存在聚合也不得改值
        SystemConfig cfg = create("C-POL", "login.captcha.enabled", ConfigScope.TENANT, "t1", open);
        cfg.pullDomainEvents();
        ConfigKeyCatalogSpec tightened = new ConfigKeyCatalogSpec(
                new FakeCatalog(Set.of("unrelated.key"), false, true));
        expectViolation("裁决A：策略收紧后 changeValue 被拒(A10)", "A10",
                () -> cfg.changeValue(new TypedValue(ValueType.BOOLEAN, "false"),
                        cc("t1"), tightened, new PlatformDomainConfigSpec(), NOW));
        check("裁决A：拒绝改值后原值未变", "true".equals(cfg.rawValue()));
    }

    // ---------- A16：矩阵不落在 SystemConfig ----------

    private static void testA16MatrixGuard() {
        DutySeparationMatrixGuardSpec guard = new DutySeparationMatrixGuardSpec();
        check("A16：普通 key 放行", guard.isSatisfiedBy(new ConfigKey("login.captcha.enabled")));
        check("A16：null key 不满足", !guard.isSatisfiedBy(null));
        for (String forbidden : List.of("dutySeparationMatrix", "DUTY_SEPARATION_MATRIX",
                "duty.separation.matrix", "duty-separation-matrix", "sys.dutySeparationMatrix.v1")) {
            check("A16：术语变体被识别 " + forbidden, !guard.isSatisfiedBy(new ConfigKey(forbidden)));
        }
        expectViolation("A16：矩阵键抛 A16", "A16",
                () -> guard.assertNotMatrix(new ConfigKey("duty.separation.matrix")));
        check("A16：普通键断言不抛", safe(() -> guard.assertNotMatrix(new ConfigKey("a.b"))));

        // 即使目录策略全部放行，create 仍必须被 A16 拦下（禁令优先级最高）
        ConfigKeyCatalogSpec open = new ConfigKeyCatalogSpec(new FakeCatalog(Set.of(), true, true));
        expectViolation("A16：目录放行也拦下矩阵键", "A16",
                () -> create("C-M", "DUTY_SEPARATION_MATRIX", ConfigScope.PLATFORM, "PLATFORM", open));
    }

    // ---------- A15：平台域配置隔离 ----------

    private static void testA15PlatformDomain() {
        PlatformDomainConfigSpec spec = new PlatformDomainConfigSpec();
        check("A15：PLATFORM 哨兵识别", PlatformDomainConfigSpec.isPlatformDomain("PLATFORM"));
        check("A15：真实租户不是平台域", !PlatformDomainConfigSpec.isPlatformDomain("t1"));
        check("A15：null 不是平台域", !PlatformDomainConfigSpec.isPlatformDomain(null));

        check("A15：平台域写 PLATFORM 配置放行", safe(() ->
                spec.assertScopeAccessible("PLATFORM", ConfigScope.PLATFORM)));
        check("A15：租户域写 TENANT 配置放行", safe(() ->
                spec.assertScopeAccessible("t1", ConfigScope.TENANT)));
        expectViolation("A15：租户域写 PLATFORM 配置拒绝", "A15",
                () -> spec.assertScopeAccessible("t1", ConfigScope.PLATFORM));
        expectViolation("A15：平台域写 TENANT 配置拒绝", "A15",
                () -> spec.assertScopeAccessible("PLATFORM", ConfigScope.TENANT));
        expectViolation("A15：请求方域为空拒绝(A1)", "A1",
                () -> spec.assertScopeAccessible("", ConfigScope.PLATFORM));
        expectViolation("A15：请求方域为空白拒绝(A1)", "A1",
                () -> spec.assertScopeAccessible("  ", ConfigScope.TENANT));
        expectViolation("A15：scope 为 null 拒绝", "",
                () -> spec.assertScopeAccessible("t1", null));

        ConfigKeyCatalogSpec open = new ConfigKeyCatalogSpec(new FakeCatalog(Set.of(), true, true));
        SystemConfig platformCfg = create("C-A15P", "a.b", ConfigScope.PLATFORM, "PLATFORM", open);
        SystemConfig tenantCfg = create("C-A15T", "a.b", ConfigScope.TENANT, "t1", open);
        check("A15：聚合级平台域读自身放行", safe(() ->
                spec.assertAccessible("PLATFORM", platformCfg)));
        expectViolation("A15：聚合级租户域读平台配置拒绝", "A15",
                () -> spec.assertAccessible("t1", platformCfg));
        expectViolation("A15：聚合级平台域读租户配置拒绝", "A15",
                () -> spec.assertAccessible("PLATFORM", tenantCfg));
        expectViolation("A15：config 为 null 拒绝", "", () -> spec.assertAccessible("t1", null));

        // create 全链路的 A15 前置
        expectViolation("A15：create 域不匹配拒绝", "A15",
                () -> create("C-X", "x.y", ConfigScope.PLATFORM, "t1", open));
        expectViolation("A15：create 平台域写租户配置拒绝", "A15",
                () -> create("C-X2", "x.y", ConfigScope.TENANT, "PLATFORM", open));
    }

    // ---------- A10：覆盖顺序（解析侧，不受 A15 约束） ----------

    private static void testA10ScopeOverride() {
        ConfigKeyCatalogSpec open = new ConfigKeyCatalogSpec(new FakeCatalog(Set.of(), true, true));
        ConfigScopeSpec spec = new ConfigScopeSpec();
        ConfigKey k = new ConfigKey("login.captcha.enabled");

        SystemConfig platformLayer = create("C-P", "login.captcha.enabled",
                ConfigScope.PLATFORM, "PLATFORM", open);
        SystemConfig tenantLayer = SystemConfig.create(
                new ConfigId("C-T"), k, new TypedValue(ValueType.BOOLEAN, "false"),
                ConfigScope.TENANT, "租户覆盖", cc("t1"), open,
                new DutySeparationMatrixGuardSpec(), new ConfigTypeMatchSpec(),
                new PlatformDomainConfigSpec(), NOW);

        List<SystemConfig> both = List.of(platformLayer, tenantLayer);
        check("A10：候选集合可解析", spec.isSatisfiedBy(both));
        check("A10：TENANT 覆盖 PLATFORM（单键）",
                spec.resolve(k, both).orElseThrow() == tenantLayer);
        check("A10：resolve 返回租户值 false",
                "false".equals(spec.resolve(k, both).orElseThrow().rawValue()));
        check("A10：仅有 PLATFORM 层时取默认值",
                spec.resolve(k, List.of(platformLayer)).orElseThrow() == platformLayer);
        check("A10：仅有 TENANT 层时取租户值",
                spec.resolve(k, List.of(tenantLayer)).orElseThrow() == tenantLayer);
        check("A10：无匹配键返回空", spec.resolve(new ConfigKey("not.exists"), both).isEmpty());
        check("A10：空候选集合可解析", spec.isSatisfiedBy(List.of()));
        check("A10：空候选 resolve 为空", spec.resolve(k, List.of()).isEmpty());

        // 覆盖顺序与输入顺序无关（先铺 PLATFORM 再覆盖 TENANT 是纯算法，不依赖 List 次序）
        check("A10：候选逆序结果不变",
                spec.resolve(k, List.of(tenantLayer, platformLayer)).orElseThrow() == tenantLayer);

        ConfigKey other = new ConfigKey("page.size");
        SystemConfig otherPlatform = create("C-P2", "page.size", ConfigScope.PLATFORM, "PLATFORM", open);
        Map<ConfigKey, SystemConfig> all = spec.resolveAll(
                List.of(otherPlatform, platformLayer, tenantLayer));
        check("A10：resolveAll 键数 = 2", all.size() == 2);
        check("A10：resolveAll 覆盖键命中租户层", all.get(k) == tenantLayer);
        check("A10：resolveAll 未覆盖键留平台默认", all.get(other) == otherPlatform);
        check("A10：resolveAll 返回不可变 Map", isUnmodifiableMap(all));

        // 数据损坏：同层同键重复
        SystemConfig dup = create("C-DUP", "login.captcha.enabled",
                ConfigScope.TENANT, "t1", open);
        List<SystemConfig> corrupted = List.of(platformLayer, tenantLayer, dup);
        check("A10：同层同键重复不可解析", !spec.isSatisfiedBy(corrupted));
        expectViolation("A10：脏数据 resolve 拒绝", "A10", () -> spec.resolve(k, corrupted));
        expectViolation("A10：脏数据 resolveAll 拒绝", "A10", () -> spec.resolveAll(corrupted));
        check("A10：null 候选集合不可解析", !spec.isSatisfiedBy(null));
        expectViolation("A10：null 候选集合拒绝", "A10", () -> spec.resolveAll(null));
        List<SystemConfig> withNull = new ArrayList<>(both);
        withNull.add(null);
        check("A10：含 null 元素不可解析", !spec.isSatisfiedBy(withNull));
    }

    // ---------- 聚合：create ----------

    private static void testAggregateCreate() {
        ConfigKeyCatalogSpec open = new ConfigKeyCatalogSpec(new FakeCatalog(Set.of(), true, true));
        SystemConfig cfg = SystemConfig.create(
                new ConfigId("C-1"), new ConfigKey("login.captcha.enabled"),
                new TypedValue(ValueType.BOOLEAN, "true"), ConfigScope.PLATFORM,
                "登录验证码开关", cc("PLATFORM"), open,
                new DutySeparationMatrixGuardSpec(), new ConfigTypeMatchSpec(),
                new PlatformDomainConfigSpec(), NOW);

        check("create：id 正确", "C-1".equals(cfg.id().value()));
        check("create：configKey 正确", "login.captcha.enabled".equals(cfg.configKey().value()));
        check("create：valueType 正确", "BOOLEAN".equals(cfg.valueType()));
        check("create：rawValue 正确", "true".equals(cfg.rawValue()));
        check("create：scope 正确", cfg.scope() == ConfigScope.PLATFORM);
        check("create：description 正确", "登录验证码开关".equals(cfg.description()));
        check("create：version 自增为 1", cfg.version() == 1L);

        List<DomainEvent> events = cfg.pullDomainEvents();
        check("create：发 1 条事件", events.size() == 1);
        check("create：事件为 ConfigChanged", events.get(0) instanceof ConfigEvents.ConfigChanged);
        ConfigEvents.ConfigChanged ev = (ConfigEvents.ConfigChanged) events.get(0);
        check("create：changeType=CREATED", "CREATED".equals(ev.changeType()));
        check("create：pullDomainEvents 一次性", cfg.pullDomainEvents().isEmpty());

        // description 允许省略
        SystemConfig noDesc = create("C-2", "a.b", ConfigScope.TENANT, "t1", open);
        check("create：description 省略归空串", "".equals(noDesc.description()));

        // 参数校验
        expectViolation("create：configId 空拒绝", "", () -> SystemConfig.create(
                null, new ConfigKey("a.b"), new TypedValue(ValueType.STRING, "x"),
                ConfigScope.TENANT, "", cc("t1"), open, new DutySeparationMatrixGuardSpec(),
                new ConfigTypeMatchSpec(), new PlatformDomainConfigSpec(), NOW));
        expectViolation("create：configKey 空拒绝", "", () -> SystemConfig.create(
                new ConfigId("C"), null, new TypedValue(ValueType.STRING, "x"),
                ConfigScope.TENANT, "", cc("t1"), open, new DutySeparationMatrixGuardSpec(),
                new ConfigTypeMatchSpec(), new PlatformDomainConfigSpec(), NOW));
        expectViolation("create：catalogSpec 空拒绝", "", () -> SystemConfig.create(
                new ConfigId("C"), new ConfigKey("a.b"), new TypedValue(ValueType.STRING, "x"),
                ConfigScope.TENANT, "", cc("t1"), null, new DutySeparationMatrixGuardSpec(),
                new ConfigTypeMatchSpec(), new PlatformDomainConfigSpec(), NOW));
        expectViolation("create：matrixGuard 空拒绝", "", () -> SystemConfig.create(
                new ConfigId("C"), new ConfigKey("a.b"), new TypedValue(ValueType.STRING, "x"),
                ConfigScope.TENANT, "", cc("t1"), open, null,
                new ConfigTypeMatchSpec(), new PlatformDomainConfigSpec(), NOW));
        expectViolation("create：typeMatchSpec 空拒绝", "", () -> SystemConfig.create(
                new ConfigId("C"), new ConfigKey("a.b"), new TypedValue(ValueType.STRING, "x"),
                ConfigScope.TENANT, "", cc("t1"), open, new DutySeparationMatrixGuardSpec(),
                null, new PlatformDomainConfigSpec(), NOW));
        expectViolation("create：domainSpec 空拒绝", "", () -> SystemConfig.create(
                new ConfigId("C"), new ConfigKey("a.b"), new TypedValue(ValueType.STRING, "x"),
                ConfigScope.TENANT, "", cc("t1"), open, new DutySeparationMatrixGuardSpec(),
                new ConfigTypeMatchSpec(), null, NOW));

        // restore 不发事件
        SystemConfig restored = SystemConfig.restore(new ConfigId("C-R"),
                new ConfigKey("a.b"), new TypedValue(ValueType.NUMBER, "7"),
                ConfigScope.TENANT, "重建", 9L);
        check("restore：version 回填", restored.version() == 9L);
        check("restore：值正确", "7".equals(restored.rawValue()));
        check("restore：不发事件", restored.peekDomainEvents().isEmpty());
    }

    // ---------- 聚合：改值 / 改描述 ----------

    private static void testAggregateChange() {
        ConfigKeyCatalogSpec open = new ConfigKeyCatalogSpec(new FakeCatalog(Set.of(), true, true));
        PlatformDomainConfigSpec domain = new PlatformDomainConfigSpec();
        SystemConfig cfg = create("C-CH", "login.captcha.enabled", ConfigScope.TENANT, "t1", open);
        cfg.pullDomainEvents();

        cfg.changeValue(new TypedValue(ValueType.BOOLEAN, "false"), cc("t1"), open, domain, NOW);
        check("changeValue：值已更新", "false".equals(cfg.rawValue()));
        check("changeValue：version 自增", cfg.version() == 2L);
        List<DomainEvent> evs = cfg.pullDomainEvents();
        check("changeValue：发 1 条事件", evs.size() == 1);
        check("changeValue：changeType=VALUE_CHANGED",
                "VALUE_CHANGED".equals(((ConfigEvents.ConfigChanged) evs.get(0)).changeType()));
        check("changeValue：事件 valueType 随新值",
                "BOOLEAN".equals(((ConfigEvents.ConfigChanged) evs.get(0)).valueType()));

        cfg.changeDescription("新描述", cc("t1"), open, domain, NOW);
        check("changeDescription：描述已更新", "新描述".equals(cfg.description()));
        check("changeDescription：changeType=DESCRIPTION_CHANGED",
                "DESCRIPTION_CHANGED".equals(((ConfigEvents.ConfigChanged)
                        cfg.pullDomainEvents().get(0)).changeType()));
        cfg.changeDescription(null, cc("t1"), open, domain, NOW);
        check("changeDescription：null 归空串", "".equals(cfg.description()));

        // ---------- A22 / V2.6：值未变即幂等，前置校验不得跳过 ----------
        cfg.pullDomainEvents();
        long baseVersion = cfg.version();

        cfg.changeValue(new TypedValue(ValueType.BOOLEAN, "false"), cc("t1"), open, domain, NOW);
        check("A22：同值写入不发事件", cfg.pullDomainEvents().isEmpty());
        check("A22：同值写入不改 version", cfg.version() == baseVersion);
        check("A22：同值写入不改状态", "false".equals(cfg.rawValue()));

        // 判等按 TypedValue 的 valueType + rawValue：同值不同实例仍幂等，换类型不算同值
        cfg.changeValue(new TypedValue(ValueType.BOOLEAN, "false"), cc("t1"), open, domain, NOW);
        check("A22：同值不同实例仍幂等", cfg.pullDomainEvents().isEmpty());
        cfg.changeValue(new TypedValue(ValueType.STRING, "false"), cc("t1"), open, domain, NOW);
        check("A22：valueType 变化不算同值，仍发事件", cfg.pullDomainEvents().size() == 1);
        check("A22：valueType 变化 version 自增", cfg.version() == baseVersion + 1);

        long beforeDifferentValue = cfg.version();
        cfg.changeValue(new TypedValue(ValueType.BOOLEAN, "true"), cc("t1"), open, domain, NOW);
        check("A22：不同值写入仍发 VALUE_CHANGED",
                "VALUE_CHANGED".equals(((ConfigEvents.ConfigChanged)
                        cfg.pullDomainEvents().get(0)).changeType()));
        check("A22：不同值写入 version 自增", cfg.version() == beforeDifferentValue + 1);
        cfg.changeValue(new TypedValue(ValueType.BOOLEAN, "false"), cc("t1"), open, domain, NOW);
        cfg.pullDomainEvents();                     // 复位到 "false"，保持后续既有断言前提

        // description 同属显式写命令；A22 判定口径为 null → "" 归一化后比较
        cfg.changeDescription("幂等描述", cc("t1"), open, domain, NOW);
        cfg.pullDomainEvents();
        long descVersion = cfg.version();
        cfg.changeDescription("幂等描述", cc("t1"), open, domain, NOW);
        check("A22：同描述写入不发事件", cfg.pullDomainEvents().isEmpty());
        check("A22：同描述写入不改 version", cfg.version() == descVersion);
        cfg.changeDescription(null, cc("t1"), open, domain, NOW);
        check("A22：null 归一化为 \"\"，与当前描述不同仍发事件",
                cfg.pullDomainEvents().size() == 1);
        check("A22：null 归空串", "".equals(cfg.description()));
        long emptyDescVersion = cfg.version();
        cfg.changeDescription(null, cc("t1"), open, domain, NOW);
        check("A22：描述为 \"\" 时再传 null 幂等不发事件",
                cfg.pullDomainEvents().isEmpty());
        cfg.changeDescription("", cc("t1"), open, domain, NOW);
        check("A22：描述空串同值幂等不发事件", cfg.pullDomainEvents().isEmpty());
        check("A22：描述连续幂等不改 version", cfg.version() == emptyDescVersion);

        // A22 明文：幂等分支也必须完整执行前置校验，否则同值写会变成跨租户探测通道
        expectViolation("A22：同值 + 平台域仍执行 A15 校验(A15)", "A15",
                () -> cfg.changeValue(new TypedValue(ValueType.BOOLEAN, "false"),
                        cc("PLATFORM"), open, domain, NOW));
        expectViolation("A22：同描述 + 平台域仍执行 A15 校验(A15)", "A15",
                () -> cfg.changeDescription("", cc("PLATFORM"), open, domain, NOW));
        ConfigKeyCatalogSpec closedForIdempotent = new ConfigKeyCatalogSpec(
                new FakeCatalog(Set.of("other.key"), false, true));
        expectViolation("A22：同值 + 收紧目录仍执行目录策略校验(A10)", "A10",
                () -> cfg.changeValue(new TypedValue(ValueType.BOOLEAN, "false"),
                        cc("t1"), closedForIdempotent, domain, NOW));
        expectViolation("A22：同描述 + 收紧目录仍执行目录策略校验(A10)", "A10",
                () -> cfg.changeDescription("", cc("t1"), closedForIdempotent, domain, NOW));
        check("A22：幂等前置校验拒绝后状态与 version 不变",
                "false".equals(cfg.rawValue()) && "".equals(cfg.description())
                        && cfg.version() == emptyDescVersion);

        // A15 在改值前拦截，状态不变。
        // 【边界声明】本体 SystemConfig 无 tenantId 属性，domain 层只能区分「平台域 / 真实租户域」，
        // 无法也不应判定「哪个真实租户」；跨租户隔离属 A1，由 Step 4 查询上下文与 ACL 兜底。
        expectViolation("changeValue：平台域改租户配置拒绝(A15)", "A15",
                () -> cfg.changeValue(new TypedValue(ValueType.BOOLEAN, "true"),
                        cc("PLATFORM"), open, domain, NOW));
        check("changeValue：A15 拒绝后值未变", "false".equals(cfg.rawValue()));
        check("A1 边界：另一真实租户域写命令不在 domain 层拦截（Step 4 ACL 兜底；A22 下同值写幂等早退）",
                safe(() -> cfg.changeValue(new TypedValue(ValueType.BOOLEAN, "false"),
                        cc("other-tenant"), open, domain, NOW)));
        cfg.pullDomainEvents();
        expectViolation("changeDescription：平台域改租户配置拒绝(A15)", "A15",
                () -> cfg.changeDescription("x", cc("PLATFORM"), open, domain, NOW));
        check("changeDescription：A15 拒绝后描述未变", "".equals(cfg.description()));

        // 策略收紧后拒绝改值
        ConfigKeyCatalogSpec closed = new ConfigKeyCatalogSpec(
                new FakeCatalog(Set.of("other.key"), false, true));
        expectViolation("changeValue：目录策略收紧后拒绝(A10)", "A10",
                () -> cfg.changeValue(new TypedValue(ValueType.BOOLEAN, "true"),
                        cc("t1"), closed, domain, NOW));
        expectViolation("changeDescription：目录策略收紧后拒绝(A10)", "A10",
                () -> cfg.changeDescription("x", cc("t1"), closed, domain, NOW));

        // 参数校验
        expectViolation("changeValue：新值 null 拒绝", "",
                () -> cfg.changeValue(null, cc("t1"), open, domain, NOW));
        expectViolation("changeValue：catalogSpec null 拒绝", "",
                () -> cfg.changeValue(new TypedValue(ValueType.BOOLEAN, "true"),
                        cc("t1"), null, domain, NOW));
        expectViolation("changeDescription：domainSpec null 拒绝", "",
                () -> cfg.changeDescription("x", cc("t1"), open, null, NOW));
    }

    // ---------- 事件契约 ----------

    private static void testEvents() {
        ConfigKeyCatalogSpec open = new ConfigKeyCatalogSpec(new FakeCatalog(Set.of(), true, true));
        SystemConfig platformCfg = create("C-EP", "a.b", ConfigScope.PLATFORM, "PLATFORM", open);
        SystemConfig tenantCfg = create("C-ET", "a.b", ConfigScope.TENANT, "t-7788", open);

        ConfigEvents.ConfigChanged pe =
                (ConfigEvents.ConfigChanged) platformCfg.pullDomainEvents().get(0);
        ConfigEvents.ConfigChanged te =
                (ConfigEvents.ConfigChanged) tenantCfg.pullDomainEvents().get(0);

        check("事件：eventType 固定 ConfigChanged", "ConfigChanged".equals(pe.eventType()));
        check("事件：aggregateType=SystemConfig", "SystemConfig".equals(pe.aggregateType()));
        check("事件：aggregateId=configId", "C-EP".equals(pe.aggregateId()));
        check("事件：平台配置 tenantId=PLATFORM 哨兵", "PLATFORM".equals(pe.tenantId()));
        check("事件：租户配置 tenantId=真实租户", "t-7788".equals(te.tenantId()));
        check("事件：identityId 恒空串（A8 由 Step 4 trace 补齐）", "".equals(pe.identityId()));
        check("事件：dutyScope 恒空串", "".equals(pe.dutyScope()));
        check("事件：occurredAt 非空", pe.occurredAt() != null);
        check("事件：scope 载荷正确", "PLATFORM".equals(pe.scope()));
        check("事件：valueType 载荷正确", "BOOLEAN".equals(pe.valueType()));

        check("事件：payload 含 configKey", pe.payload().containsKey("configKey"));
        check("事件：payload 含 changeType", pe.payload().containsKey("changeType"));
        check("事件：payload 不含 configValue（敏感值不扩散）",
                !pe.payload().containsKey("configValue"));
        check("事件：payload 不含 tenantId 字段（走信封契约）",
                !pe.payload().containsKey("tenantId"));
        check("事件：payload 不含私密字段", !pe.payload().containsKey("passwordHash"));
        check("事件：payload 恰好 5 个键", pe.payload().size() == 5);

        // ConfigEvents 只暴露 1 类事件，不臆造新事件
        check("事件：ConfigEvents 仅 1 个 record 成员",
                ConfigEvents.class.getDeclaredClasses().length == 1);
        check("事件：无 ConfigCreated 类", !hasNested(ConfigEvents.class, "ConfigCreated"));
        check("事件：无 ConfigDeleted 类", !hasNested(ConfigEvents.class, "ConfigDeleted"));
    }

    // ---------- 「零硬编码 / 不臆造」禁令 ----------

    private static void testNoHardcodedBusinessRules() {
        check("禁令：SystemConfig 无 tenantId 字段（本体 §3 未定义）",
                !hasField(SystemConfig.class, "tenantId"));
        check("禁令：SystemConfig 无 deleted/status 字段",
                !hasField(SystemConfig.class, "deleted") && !hasField(SystemConfig.class, "status"));
        check("禁令：SystemConfig 无 DutySeparationMatrix 字段",
                !hasFieldIgnoreCase(SystemConfig.class, "dutySeparationMatrix"));
        check("禁令：SystemConfig 字段全 final 或聚合允许的可变字段仅 2 个",
                countNonFinalFields(SystemConfig.class) == 2);

        check("禁令：无 changeKey 方法", !hasMethod(SystemConfig.class, "changeKey"));
        check("禁令：无 changeScope 方法", !hasMethod(SystemConfig.class, "changeScope"));
        check("禁令：无 enable 方法", !hasMethod(SystemConfig.class, "enable"));
        check("禁令：无 disable 方法", !hasMethod(SystemConfig.class, "disable"));
        check("禁令：无 markDeleted 方法", !hasMethod(SystemConfig.class, "markDeleted"));
        check("禁令：无 setter 方法", noSetterMethods(SystemConfig.class));

        check("禁令：ConfigKey 无集合类型字段（零白名单硬编码）",
                noCollectionField(ConfigKey.class));
        check("禁令：ConfigKeyCatalogSpec 无集合类型字段（零白名单硬编码）",
                noCollectionField(ConfigKeyCatalogSpec.class));
        check("禁令：ConfigKey 字段全 final", allFieldsFinal(ConfigKey.class));
        check("禁令：TypedValue 字段全 final", allFieldsFinal(TypedValue.class));

        // A16 归一化判据来自本体术语，不是业务键白名单
        check("禁令：矩阵守卫仅 1 个常量字段",
                countStaticFinalStringFields(DutySeparationMatrixGuardSpec.class) == 1);
    }

    // ---------- 仓储契约 ----------

    private static void testRepositoryContract() {
        check("仓储：SystemConfigRepository 是 Repository 子接口",
                com.ontology.admin.common.domain.Repository.class.isAssignableFrom(
                        ConfigRepositories.SystemConfigRepository.class));
        check("仓储：findByScopeAndKey 存在",
                hasMethod(ConfigRepositories.SystemConfigRepository.class, "findByScopeAndKey"));
        check("仓储：findAllEffective 存在",
                hasMethod(ConfigRepositories.SystemConfigRepository.class, "findAllEffective"));
        check("仓储：无 delete 方法（本体未定义配置删除）",
                !hasMethod(ConfigRepositories.SystemConfigRepository.class, "delete"));
        check("仓储：接口自身声明 2 个方法（findById / save 继承自 Repository）",
                ConfigRepositories.SystemConfigRepository.class.getDeclaredMethods().length == 2);
    }

    // ---------- C08：统一调用上下文协议（方案 A + 子决策 1 A） ----------

    private static void testC08CallContext() {
        ConfigKeyCatalogSpec open = new ConfigKeyCatalogSpec(new FakeCatalog(Set.of(), true, true));
        PlatformDomainConfigSpec domain = new PlatformDomainConfigSpec();

        // ① 三个 domain 入口统一接收 CallContext（唯一注入通道）
        check("C08：SystemConfig.create 第 6 参为 CallContext",
                paramType(SystemConfig.class, "create", 11, 5) == CallContext.class);
        check("C08：changeValue 第 2 参为 CallContext",
                paramType(SystemConfig.class, "changeValue", 5, 1) == CallContext.class);
        check("C08：changeDescription 第 2 参为 CallContext",
                paramType(SystemConfig.class, "changeDescription", 5, 1) == CallContext.class);
        // ② 规约签名刻意不变：保留裸字符串的第二层 fail-closed 防御
        check("C08：PlatformDomainConfigSpec.assertAccessible 仍收 String",
                paramType(PlatformDomainConfigSpec.class, "assertAccessible", 2, 0) == String.class);
        check("C08：PlatformDomainConfigSpec.assertScopeAccessible 仍收 String",
                paramType(PlatformDomainConfigSpec.class, "assertScopeAccessible", 2, 0) == String.class);

        // ③ 三个入口都拒绝 null CallContext（唯一注入通道不可绕过）
        expectViolation("C08：create 的 CallContext 为 null 拒绝", "", () -> SystemConfig.create(
                new ConfigId("C-N1"), new ConfigKey("a.b"), new TypedValue(ValueType.STRING, "x"),
                ConfigScope.TENANT, "", null, open, new DutySeparationMatrixGuardSpec(),
                new ConfigTypeMatchSpec(), new PlatformDomainConfigSpec(), NOW));
        SystemConfig cfg = create("C-C08", "a.b", ConfigScope.TENANT, "t1", open);
        cfg.pullDomainEvents();
        expectViolation("C08：changeValue 的 CallContext 为 null 拒绝", "", () ->
                cfg.changeValue(new TypedValue(ValueType.BOOLEAN, "false"), null, open, domain, NOW));
        expectViolation("C08：changeDescription 的 CallContext 为 null 拒绝", "", () ->
                cfg.changeDescription("x", null, open, domain, NOW));
        check("C08：null 上下文拒绝后聚合状态不变",
                "true".equals(cfg.rawValue()) && 1L == cfg.version());

        // ④ C04 错配闭环：批量改 / 重放 / 补偿用 forSystemOperation 显式指定目标租户
        CallContext sys = CallContext.forSystemOperation(CallContext.TENANT, "t-7788");
        SystemConfig batch = SystemConfig.create(
                new ConfigId("C-SYS"), new ConfigKey("a.b"),
                new TypedValue(ValueType.BOOLEAN, "true"), ConfigScope.TENANT, "", sys,
                open, new DutySeparationMatrixGuardSpec(), new ConfigTypeMatchSpec(),
                new PlatformDomainConfigSpec(), NOW);
        ConfigEvents.ConfigChanged ev = (ConfigEvents.ConfigChanged) batch.pullDomainEvents().get(0);
        check("C08/C04：显式目标租户决定 ConfigChanged.tenantId", "t-7788".equals(ev.tenantId()));
        check("C08/C04：系统态不隐式取当前登录态", sys.isSystemTriggered());

        // ⑤ 事件契约红线：CallContext 带完整身份字段，第 1~12 组事件仍恒空串
        CallContext rich = CallContext.of("id-9", "u-9", "bob", "SYS_ADMIN",
                CallContext.PLATFORM, CallContext.PLATFORM);
        SystemConfig platform = SystemConfig.create(
                new ConfigId("C-RICH"), new ConfigKey("a.b"),
                new TypedValue(ValueType.BOOLEAN, "true"), ConfigScope.PLATFORM, "", rich,
                open, new DutySeparationMatrixGuardSpec(), new ConfigTypeMatchSpec(),
                new PlatformDomainConfigSpec(), NOW);
        ConfigEvents.ConfigChanged richEv =
                (ConfigEvents.ConfigChanged) platform.pullDomainEvents().get(0);
        check("C08：带完整身份上下文不改事件 identityId 恒空串", "".equals(richEv.identityId()));
        check("C08：带完整身份上下文不改事件 dutyScope 恒空串", "".equals(richEv.dutyScope()));
        check("C08：平台配置事件 tenantId 仍取 A4-2 哨兵", "PLATFORM".equals(richEv.tenantId()));
        check("C08：事件载荷仍恰好 5 个键", richEv.payload().size() == 5);

        // ⑥ A15 判定只取 requesterTenantId，不受 dutyScope 影响（规约单点判定）
        expectViolation("C08：A15 只取 CallContext.requesterTenantId()", "A15", () ->
                SystemConfig.create(new ConfigId("C-A15C08"), new ConfigKey("a.b"),
                        new TypedValue(ValueType.BOOLEAN, "true"), ConfigScope.PLATFORM, "",
                        CallContext.of("id", "u", "a", "SYS_ADMIN",
                                CallContext.PLATFORM, "t1"),
                        open, new DutySeparationMatrixGuardSpec(), new ConfigTypeMatchSpec(),
                        new PlatformDomainConfigSpec(), NOW));
    }

    /** 反射取指定 arity 方法的第 index 个参数类型，钉死 C08 的签名形状 */
    private static Class<?> paramType(Class<?> type, String method, int arity, int index) {
        for (Method m : type.getDeclaredMethods()) {
            if (m.getName().equals(method) && m.getParameterCount() == arity) {
                return m.getParameterTypes()[index];
            }
        }
        return null;
    }

    // ---------- 测试基建 ----------

    /** 【C08 / 方案 A】测试夹具：把裸租户域字符串组装为统一调用上下文。
     *  身份与作用域字段在本上下文的 domain 规约中不参与判定（只有 requesterTenantId
     *  被 A1 / A15 消费），这里显式给出完整值，证明统一载体的形状。 */
    private static CallContext cc(String tenantId) {
        return CallContext.of("id-cfg", "u-cfg", "cfg-tester", "SYS_ADMIN",
                "PLATFORM".equals(tenantId) ? CallContext.PLATFORM : CallContext.TENANT,
                tenantId);
    }

    private static SystemConfig create(String id, String key, ConfigScope scope,
                                       String domain, ConfigKeyCatalogSpec catalog) {
        return SystemConfig.create(new ConfigId(id), new ConfigKey(key),
                new TypedValue(ValueType.BOOLEAN, "true"), scope, "", cc(domain),
                catalog, new DutySeparationMatrixGuardSpec(), new ConfigTypeMatchSpec(),
                new PlatformDomainConfigSpec(), NOW);
    }

    /** 裁决 A 的假策略：具体取值由测试注入，domain 无从得知 */
    private static final class FakeCatalog implements Ports.ConfigKeyCatalogPort {
        private final Set<String> known;
        private final boolean allowAll;
        private final boolean allowsRuntimeCreation;

        FakeCatalog(Set<String> known, boolean allowAll, boolean allowsRuntimeCreation) {
            this.known = new HashSet<>(known);
            this.allowAll = allowAll;
            this.allowsRuntimeCreation = allowsRuntimeCreation;
        }

        @Override public boolean isKnown(ConfigKey key) {
            return allowAll || known.contains(key.value());
        }

        @Override public boolean allowsRuntimeCreation() {
            return allowsRuntimeCreation;
        }
    }

    private static boolean allFieldsFinal(Class<?> type) {
        for (Field f : type.getDeclaredFields()) {
            if (!java.lang.reflect.Modifier.isFinal(f.getModifiers())) return false;
        }
        return true;
    }

    private static int countNonFinalFields(Class<?> type) {
        int n = 0;
        for (Field f : type.getDeclaredFields()) {
            if (!java.lang.reflect.Modifier.isFinal(f.getModifiers())) n++;
        }
        return n;
    }

    private static boolean hasField(Class<?> type, String name) {
        for (Field f : type.getDeclaredFields()) {
            if (f.getName().equals(name)) return true;
        }
        return false;
    }

    private static boolean hasFieldIgnoreCase(Class<?> type, String name) {
        for (Field f : type.getDeclaredFields()) {
            if (f.getName().equalsIgnoreCase(name)) return true;
        }
        return false;
    }

    private static boolean noCollectionField(Class<?> type) {
        for (Field f : type.getDeclaredFields()) {
            Class<?> c = f.getType();
            if (Set.class.isAssignableFrom(c) || List.class.isAssignableFrom(c)
                    || Map.class.isAssignableFrom(c) || c.isArray()) {
                return false;
            }
        }
        return true;
    }

    private static int countStaticFinalStringFields(Class<?> type) {
        int n = 0;
        for (Field f : type.getDeclaredFields()) {
            int m = f.getModifiers();
            if (java.lang.reflect.Modifier.isStatic(m) && java.lang.reflect.Modifier.isFinal(m)
                    && f.getType() == String.class) {
                n++;
            }
        }
        return n;
    }

    private static boolean hasMethod(Class<?> type, String name) {
        for (Method m : type.getDeclaredMethods()) {
            if (m.getName().equals(name)) return true;
        }
        return false;
    }

    private static boolean noSetterMethods(Class<?> type) {
        for (Method m : type.getDeclaredMethods()) {
            if (m.getName().startsWith("set")) return false;
        }
        return true;
    }

    private static boolean hasNested(Class<?> type, String simpleName) {
        for (Class<?> c : type.getDeclaredClasses()) {
            if (c.getSimpleName().equals(simpleName)) return true;
        }
        return false;
    }

    private static boolean isUnmodifiableMap(Map<ConfigKey, SystemConfig> map) {
        try {
            map.put(new ConfigKey("x.y"), null);
            return false;
        } catch (UnsupportedOperationException e) {
            return true;
        }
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
            // EntityId 空白等基座参数校验按同一口径计入
            check(name + " → 参数校验", axiom.isEmpty());
        }
    }
}
