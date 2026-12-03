package com.ontology.admin.config.domain.model;

import com.ontology.admin.common.domain.AggregateRoot;
import com.ontology.admin.common.domain.CallContext;
import com.ontology.admin.config.domain.event.ConfigEvents;
import com.ontology.admin.config.domain.model.shared.ConfigChangeType;
import com.ontology.admin.config.domain.model.shared.ConfigId;
import com.ontology.admin.config.domain.model.shared.ConfigKey;
import com.ontology.admin.config.domain.model.shared.TypedValue;
import com.ontology.admin.config.domain.service.ConfigKeyCatalogSpec;
import com.ontology.admin.config.domain.service.ConfigTypeMatchSpec;
import com.ontology.admin.config.domain.service.DutySeparationMatrixGuardSpec;

import java.time.Instant;
import java.util.Objects;

/**
 * SystemConfig 聚合根（本体 §3 / 建模文档 §8 系统配置上下文 Config）。
 *
 * 【属性严格同源本体，一个不多】configId / configKey / configValue / valueType / description。
 * valueType 与 configValue 由不可变值对象 {@link TypedValue} 一并承载。
 *
 * 承载公理：
 *  - A10：configValue 必须与 valueType 匹配（TypedValue 构造自检）；
 *  - A16：DutySeparationMatrix 不得作为配置项运行期修改（建模 §8 不变量）；
 *  - A22（V2.6）：目标值 / 状态未变的写命令幂等——不改状态、不递增 {@code version}、
 *    不产生领域事件；但前置校验（A10 / A16 等）仍须完整执行；
 *  - 裁决 A：configKey 目录 / 命名规范 / 运行时新增开关全部由策略端口注入。
 *
 * 【刻意不提供的方法】changeKey / enable / disable / markDeleted：
 * 键变更会绕过 A10 语义，本体也未定义配置删除事件，不臆造业务能力。
 * 业务校验与状态流转全部封装在聚合内部，禁止外移到 application。
 */
public final class SystemConfig extends AggregateRoot<ConfigId> {

    private final ConfigKey configKey;        // 不可变：键是快照失效的锚点
    private TypedValue configValue;
    private String description;

    private SystemConfig(ConfigId id, ConfigKey configKey, TypedValue configValue,
                         String description) {
        super(id);
        this.configKey = Objects.requireNonNull(configKey, "configKey 不能为空");
        this.configValue = Objects.requireNonNull(configValue, "configValue 不能为空");
        this.description = description == null ? "" : description;
    }

    // ---------- 工厂：创建即完成全部前置校验 ----------

    /**
     * 新建配置项。校验顺序刻意固定：
     * ① A16 本体禁令 → ② 裁决 A 目录策略 → ③ A10 类型匹配 → ④ 发事实。
     * 任一失败都不产生聚合、不发事件。
     *
     * 【C08 / 方案 A】{@link CallContext} 由 <strong>application 单一装配点</strong>从会话态
     * 解析后显式传入；其余身份字段供 application / A8 留痕 / Step 4 ACL 使用，
     * domain 不假设来源、不读会话、不开放端口。批量改 / 重放 / 补偿由
     * {@link CallContext#forSystemOperation()} 显式构造。
     */
    public static SystemConfig create(
            ConfigId id,
            ConfigKey key,
            TypedValue value,
            String description,
            CallContext callContext,
            ConfigKeyCatalogSpec catalogSpec,
            DutySeparationMatrixGuardSpec matrixGuard,
            ConfigTypeMatchSpec typeMatchSpec,
            Instant now) {

        Objects.requireNonNull(id, "configId 不能为空");
        Objects.requireNonNull(key, "configKey 不能为空");
        Objects.requireNonNull(value, "configValue 不能为空");
        Objects.requireNonNull(catalogSpec, "ConfigKeyCatalogSpec 不能为空");
        Objects.requireNonNull(matrixGuard, "DutySeparationMatrixGuardSpec 不能为空");
        Objects.requireNonNull(typeMatchSpec, "ConfigTypeMatchSpec 不能为空");
        Objects.requireNonNull(now, "occurredAt 不能为空");
        Objects.requireNonNull(callContext, "CallContext 不能为空（C08 唯一注入通道）");

        matrixGuard.assertNotMatrix(key);          // A16：即使目录放行也拒绝
        catalogSpec.assertCreatable(key);          // 裁决 A：策略注入，不硬编码
        typeMatchSpec.assertMatched(value);        // A10

        SystemConfig config = new SystemConfig(id, key, value, description);
        config.registerEvent(config.changed(ConfigChangeType.CREATED, now));
        return config;
    }

    /**
     * 修改配置值。裁决 A 目录复核先于状态变更；
     * A10 类型匹配由新的 {@link TypedValue} 在构造时自检。
     *
     * 【A22 / V2.6 已裁决：值未变即幂等】目标值与当前值相同时早退：
     * 不赋值、不注册事件、不递增 {@code version}（{@code registerEvent} 会自增版本，
     * 故早退必须发生在注册事件之前）。
     *
     * 幂等分支刻意放在**前置校验之后**：目录策略每次调用都要执行，
     * 否则「同值写入」会变成绕过策略的探测通道。重复调用这一操作事实由
     * A8 的 {@code OperationLog} 留痕，不靠重复的领域事件承载。
     * 判定按 {@link TypedValue#equals(Object)} 的 {@code valueType + rawValue}。
     */
    public void changeValue(TypedValue newValue, CallContext callContext,
                            ConfigKeyCatalogSpec catalogSpec, Instant now) {
        Objects.requireNonNull(newValue, "configValue 不能为空");
        Objects.requireNonNull(catalogSpec, "ConfigKeyCatalogSpec 不能为空");
        Objects.requireNonNull(now, "occurredAt 不能为空");
        Objects.requireNonNull(callContext, "CallContext 不能为空（C08 唯一注入通道）");

        catalogSpec.assertKnown(configKey);
        if (configValue.equals(newValue)) {                     // A22：同值幂等
            return;                                             // 不发事件 ⇒ 不 bumpVersion
        }
        this.configValue = newValue;
        registerEvent(changed(ConfigChangeType.VALUE_CHANGED, now));
    }

    /**
     * 修改描述（本体 description 属性）；与改值同受目录策略约束。
     *
     * 【A22 / V2.6】{@code null} 归一化为 {@code ""} 后与当前描述比较，相同则幂等早退；
     * 该判定口径由 A22「值未变即幂等」直接给出，不是新增业务规则。
     */
    public void changeDescription(String newDescription, CallContext callContext,
                                  ConfigKeyCatalogSpec catalogSpec, Instant now) {
        Objects.requireNonNull(catalogSpec, "ConfigKeyCatalogSpec 不能为空");
        Objects.requireNonNull(now, "occurredAt 不能为空");
        Objects.requireNonNull(callContext, "CallContext 不能为空（C08 唯一注入通道）");

        catalogSpec.assertKnown(configKey);
        String normalized = newDescription == null ? "" : newDescription;
        if (description.equals(normalized)) {                   // A22：同描述幂等
            return;                                             // 不发事件 ⇒ 不 bumpVersion
        }
        this.description = normalized;
        registerEvent(changed(ConfigChangeType.DESCRIPTION_CHANGED, now));
    }

    /** infrastructure 从持久化重建完整聚合；重建不是业务事实，不发事件 */
    public static SystemConfig restore(ConfigId id, ConfigKey key, TypedValue value,
                                       String description, long version) {
        SystemConfig config = new SystemConfig(id, key, value, description);
        config.restoreVersion(version);
        return config;
    }

    /** 事件契约（identityId 恒空串）一字不变；A8 所需操作人身份由 infrastructure 从 trace 补齐 */
    private ConfigEvents.ConfigChanged changed(ConfigChangeType changeType, Instant now) {
        return new ConfigEvents.ConfigChanged(
                id().value(), configKey.value(), configValue.valueType().name(),
                changeType.name(), now);
    }

    // ---------- 只读访问 ----------

    public ConfigKey configKey() { return configKey; }
    public TypedValue configValue() { return configValue; }
    public String rawValue() { return configValue.rawValue(); }
    public String valueType() { return configValue.valueType().name(); }
    public String description() { return description; }
}
