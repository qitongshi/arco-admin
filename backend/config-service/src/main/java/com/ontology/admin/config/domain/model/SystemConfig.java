package com.ontology.admin.config.domain.model;

import com.ontology.admin.common.domain.AggregateRoot;
import com.ontology.admin.config.domain.event.ConfigEvents;
import com.ontology.admin.config.domain.model.shared.ConfigChangeType;
import com.ontology.admin.config.domain.model.shared.ConfigId;
import com.ontology.admin.config.domain.model.shared.ConfigKey;
import com.ontology.admin.config.domain.model.shared.ConfigScope;
import com.ontology.admin.config.domain.model.shared.TypedValue;
import com.ontology.admin.config.domain.service.ConfigKeyCatalogSpec;
import com.ontology.admin.config.domain.service.ConfigTypeMatchSpec;
import com.ontology.admin.config.domain.service.DutySeparationMatrixGuardSpec;
import com.ontology.admin.config.domain.service.PlatformDomainConfigSpec;

import java.time.Instant;
import java.util.Objects;

/**
 * SystemConfig 聚合根（本体 §3 / 建模文档 §8 系统配置上下文 Config）。
 *
 * 【属性严格同源本体，一个不多】configId / configKey / configValue / valueType / scope /
 * description。本体**没有 tenantId**，故聚合不持有租户字段；租户维度只在
 * 查询与事件上下文出现（见 ConfigRepositories / ConfigEvents 注释）。
 * valueType 与 configValue 由不可变值对象 {@link TypedValue} 一并承载。
 *
 * 承载公理：
 *  - A10：configValue 必须与 valueType 匹配（TypedValue 构造自检）；
 *  - A10：TENANT 覆盖 PLATFORM（解析侧由 ConfigScopeSpec 承担，本聚合只保证 scope 不可变）；
 *  - A15：scope=PLATFORM 仅平台域可读写、平台域不得碰 TENANT 配置；
 *  - A16：DutySeparationMatrix 不得作为配置项运行期修改（建模 §8 不变量）；
 *  - A22（V2.6）：目标值 / 状态未变的写命令幂等——不改状态、不递增 {@code version}、
 *    不产生领域事件；但前置校验（A1 / A15 / A10 等）仍须完整执行；
 *  - 裁决 A：configKey 目录 / 命名规范 / 运行时新增开关全部由策略端口注入。
 *
 * 【刻意不提供的方法】changeKey / changeScope / enable / disable / markDeleted：
 * 键与作用域变更会绕过 A10 覆盖与 A15 隔离语义，本体也未定义配置删除事件，
 * 不臆造业务能力。业务校验与状态流转全部封装在聚合内部，禁止外移到 application。
 */
public final class SystemConfig extends AggregateRoot<ConfigId> {

    private final ConfigKey configKey;        // 不可变：键是覆盖与快照失效的锚点
    private final ConfigScope scope;          // 不可变：A10 / A15 的判定依据
    private TypedValue configValue;
    private String description;

    private SystemConfig(ConfigId id, ConfigKey configKey, TypedValue configValue,
                         ConfigScope scope, String description) {
        super(id);
        this.configKey = Objects.requireNonNull(configKey, "configKey 不能为空");
        this.configValue = Objects.requireNonNull(configValue, "configValue 不能为空");
        this.scope = Objects.requireNonNull(scope, "scope 不能为空");
        this.description = description == null ? "" : description;
    }

    // ---------- 工厂：创建即完成全部前置校验 ----------

    /**
     * 新建配置项。校验顺序刻意固定：
     * ① A16 本体禁令 → ② 裁决 A 目录策略 → ③ A10 类型匹配 → ④ A15 域隔离 → ⑤ 发事实。
     * 任一失败都不产生聚合、不发事件。
     */
    public static SystemConfig create(
            ConfigId id,
            ConfigKey key,
            TypedValue value,
            ConfigScope scope,
            String description,
            String requesterTenantId,
            ConfigKeyCatalogSpec catalogSpec,
            DutySeparationMatrixGuardSpec matrixGuard,
            ConfigTypeMatchSpec typeMatchSpec,
            PlatformDomainConfigSpec domainSpec,
            Instant now) {

        Objects.requireNonNull(id, "configId 不能为空");
        Objects.requireNonNull(key, "configKey 不能为空");
        Objects.requireNonNull(value, "configValue 不能为空");
        Objects.requireNonNull(scope, "scope 不能为空");
        Objects.requireNonNull(catalogSpec, "ConfigKeyCatalogSpec 不能为空");
        Objects.requireNonNull(matrixGuard, "DutySeparationMatrixGuardSpec 不能为空");
        Objects.requireNonNull(typeMatchSpec, "ConfigTypeMatchSpec 不能为空");
        Objects.requireNonNull(domainSpec, "PlatformDomainConfigSpec 不能为空");
        Objects.requireNonNull(now, "occurredAt 不能为空");

        matrixGuard.assertNotMatrix(key);          // A16：即使目录放行也拒绝
        catalogSpec.assertCreatable(key);          // 裁决 A：策略注入，不硬编码
        typeMatchSpec.assertMatched(value);        // A10
        domainSpec.assertScopeAccessible(requesterTenantId, scope);   // A15

        SystemConfig config = new SystemConfig(id, key, value, scope, description);
        config.registerEvent(config.changed(
                ConfigChangeType.CREATED, requesterTenantId, now));
        return config;
    }

    /**
     * 修改配置值。A15 域隔离 + 裁决 A 目录复核先于状态变更；
     * A10 类型匹配由新的 {@link TypedValue} 在构造时自检。
     *
     * 【A22 / V2.6 已裁决：值未变即幂等】目标值与当前值相同时早退：
     * 不赋值、不注册事件、不递增 {@code version}（{@code registerEvent} 会自增版本，
     * 故早退必须发生在注册事件之前）。
     *
     * 幂等分支刻意放在**前置校验之后**：A15 与目录策略每次调用都要执行，
     * 否则「同值写入」会变成绕过域隔离的探测通道。重复调用这一操作事实由
     * A8 的 {@code OperationLog} 留痕，不靠重复的领域事件承载。
     * 判定按 {@link TypedValue#equals(Object)} 的 {@code valueType + rawValue}。
     */
    public void changeValue(TypedValue newValue, String requesterTenantId,
                            ConfigKeyCatalogSpec catalogSpec,
                            PlatformDomainConfigSpec domainSpec, Instant now) {
        Objects.requireNonNull(newValue, "configValue 不能为空");
        Objects.requireNonNull(catalogSpec, "ConfigKeyCatalogSpec 不能为空");
        Objects.requireNonNull(domainSpec, "PlatformDomainConfigSpec 不能为空");
        Objects.requireNonNull(now, "occurredAt 不能为空");

        domainSpec.assertAccessible(requesterTenantId, this);   // A15
        catalogSpec.assertKnown(configKey);                     // 策略收紧后不得再改值
        if (configValue.equals(newValue)) {                     // A22：同值幂等
            return;                                             // 不发事件 ⇒ 不 bumpVersion
        }
        this.configValue = newValue;
        registerEvent(changed(ConfigChangeType.VALUE_CHANGED, requesterTenantId, now));
    }

    /**
     * 修改描述（本体 description 属性）；与改值同受 A15 与目录策略约束。
     *
     * 【A22 / V2.6】{@code null} 归一化为 {@code ""} 后与当前描述比较，相同则幂等早退；
     * 该判定口径由 A22「值未变即幂等」直接给出，不是新增业务规则。
     */
    public void changeDescription(String newDescription, String requesterTenantId,
                                  ConfigKeyCatalogSpec catalogSpec,
                                  PlatformDomainConfigSpec domainSpec, Instant now) {
        Objects.requireNonNull(catalogSpec, "ConfigKeyCatalogSpec 不能为空");
        Objects.requireNonNull(domainSpec, "PlatformDomainConfigSpec 不能为空");
        Objects.requireNonNull(now, "occurredAt 不能为空");

        domainSpec.assertAccessible(requesterTenantId, this);
        catalogSpec.assertKnown(configKey);
        String normalized = newDescription == null ? "" : newDescription;
        if (description.equals(normalized)) {                   // A22：同描述幂等
            return;                                             // 不发事件 ⇒ 不 bumpVersion
        }
        this.description = normalized;
        registerEvent(changed(ConfigChangeType.DESCRIPTION_CHANGED, requesterTenantId, now));
    }

    /** infrastructure 从持久化重建完整聚合；重建不是业务事实，不发事件 */
    public static SystemConfig restore(ConfigId id, ConfigKey key, TypedValue value,
                                       ConfigScope scope, String description, long version) {
        SystemConfig config = new SystemConfig(id, key, value, scope, description);
        config.restoreVersion(version);
        return config;
    }

    private ConfigEvents.ConfigChanged changed(ConfigChangeType changeType,
                                                String requesterTenantId, Instant now) {
        String eventTenantId = scope.isPlatform()
                ? PlatformDomainConfigSpec.PLATFORM_TENANT_ID
                : requesterTenantId;
        return new ConfigEvents.ConfigChanged(
                id().value(), configKey.value(), configValue.valueType().name(),
                scope.name(), changeType.name(), eventTenantId, now);
    }

    // ---------- 只读访问 ----------

    public ConfigKey configKey() { return configKey; }
    public TypedValue configValue() { return configValue; }
    public String rawValue() { return configValue.rawValue(); }
    public String valueType() { return configValue.valueType().name(); }
    public ConfigScope scope() { return scope; }
    public String description() { return description; }
}
