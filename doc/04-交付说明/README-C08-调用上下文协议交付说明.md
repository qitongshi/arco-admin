# C08 · 调用上下文协议交付说明（方案 A + 子决策 1 A）

> 生成时间：2026-11-29（C07 / V2.8 之后，L1 第 3 项闭环）
> 对应台账：`../03-审计与台账/09-Step4前置-C组待办台账.md` **C08**
> 对应建模条款：`../01-本体与建模/02-DDD建模-聚合图与领域事件清单.md` §第一部分2「调用上下文协议」、第三部分实现约定第 8 条、决策记录 C08 行、风险说明第 14 条
> **本体版本：仍 V2.8 / A1~A23，零改动、不占 A24、不升 V2.9、不出本体变更单；10 个 POM 仍 `2.8.0-SNAPSHOT`**
> 提交纪律：本次变更一次本地 commit，**不 push**（推送条件仍为「待办清零 + GitHub 写权限解决」）

---

## 一、裁决链（如实留痕）

| 拍 | 提问 | 用户裁决 | 与助手倾向的关系 |
|---|---|---|---|
| 主方向 | 调用上下文由谁注入、用什么载体 | **A：统一上下文值对象 + application 单一装配点** | **采纳助手倾向 A**（否决 B「只定文档规约」、C「下沉隐式上下文」） |
| 子决策 1 | 统一 `CallContext` 的字段集边界 | **A：带完整身份字段** `identityId / userId / username / requesterDuty / dutyScope / requesterTenantId` | **否决助手倾向 B「只带判定最小集」**，按 A 执行，不坚持 B |
| 执行授权 | 后续子决策是否逐拍问 | **「A ，按照你的推荐，完成整个方案，别一个一个问了，除非遇到重大问题决策」** | 用户显式放宽「一项一项来」，但保留「重大问题决策」回问口 |

子决策 1 拍板后，助手按授权**一次性走完全链路**，并对分叉项作如下处置、不回问：

| 分叉项 | 处置 | 为何不判定为「重大问题决策」 |
|---|---|---|
| 子决策 2 · 一致性校验归属 | 按助手倾向定为 **规约单点判定**：`CallContext` 构造只保证结构性自洽与不可变；`dutyScope` 值域、`dutyScope ↔ requesterTenantId ↔ targetTenantId` 的业务一致性仍**单点在** `AuditReadPermissionSpec`（A17 / `Axiom: AuditIsolation`）与 `PlatformDomain*Spec`（A1 / A15），application 只解析、不重复实现、不省略 | 不改变任何本体条文与领域行为，只钉死「判定代码放哪一层」，属实现分工 |
| 无会话态（系统 / 定时 / 批量 / 事件重放 / Saga 补偿）上下文 | 新增 `forSystemOperation(dutyScope, requesterTenantId)` 显式构造，身份三字段与 `requesterDuty` 复用 **V2.1 / V2.2 已登记的空串口径**（「平台级 / 系统触发事件无操作人身份，A8 追溯由 infrastructure 从 trace 补齐，Step 4 落地」） | 沿用既有登记口径，不新增枚举 / 哨兵 / 异常码 / 公理 / 事件字段，不构成新业务规则 |
| **事件契约是否顺势带上身份** | **刻意不动**：第 1~12 组 `DomainEvent` 的 `identityId()` / `dutyScope()` **仍恒空串** | 改事件契约会动 V2.1 / V2.2 已登记的 A8 trace 补齐口径，属**重大决策**，本次明确不碰；已在 `02` 风险说明第 14 条登记「双轨」 |

> **纪律核对**：本次没有把被否决的 B「只带判定最小集」偷偷塞回实现；也没有借「上下文已带身份」顺手改事件契约。用户放宽的是提问节奏，不是「可自行假设业务规则」。

---

## 二、方案取舍（主方向）

| 方案 | 内容 | 利 | 弊 | 结论 |
|---|---|---|---|---|
| **A（已选）** | `common-domain` 新增不可变 `CallContext`；各 domain 入口统一接收；application 设**唯一装配点**从服务端会话态解析 | 注入通道唯一，杜绝「各服务各写一套」；跨上下文零编译依赖（全字符串协议）；domain 不读会话 / ThreadLocal / 不开新端口；测试可用同一夹具证明形状 | 需改三处 domain 入口签名与四套冒烟测试；新增一个共享值对象 | ✅ |
| B（否决） | 维持现状裸字符串形状，只在文档里写规约 | 代码零改动 | 无编译期约束，Step 4 各服务仍会各写一套解析；`ConfigChanged.tenantId` 错配风险无落点 | ❌ |
| C（否决） | 下沉为隐式上下文（ThreadLocal / 会话读取端口） | 调用方不传参 | domain 反向依赖基础设施；破坏「零框架 / 零跨上下文」红线；后台任务无会话态会退化为隐式兜底 | ❌ |

**子决策 1 的 A/B/C**：A 带完整身份字段（已选）；B 只带判定最小集（助手倾向，被否决）；C 带身份且顺势取消事件恒空串（**同时踩事件契约红线**，否决）。按用户裁决执行 **A**：`CallContext` 六字段齐备，但**事件契约一字不动**。

---

## 三、定性：技术载体，不是本体概念

`CallContext` 与 `RawRequest` / `SanitizedRequest` / `AuditReadContext` 同款：把「谁在调用」这组字符串编组为一份不可变输入，供各上下文 domain 入口消费。

| 判据 | 结论 |
|---|---|
| 本体 §3 有无 `CallContext` 这个 Class | **无**（`01` 全文 `CallContext` 命中 **0**） |
| 本体 §4 关系 / §5 公理 | **无**，A1~A23 一字未动 |
| 是否升版 / 占公理号 / 出变更单 | **否**：仍 V2.8、不占 A24、不升 V2.9、不出本体变更单 |
| POM | 10 个 POM 仍 `2.8.0-SNAPSHOT`，零改动 |
| 实现 `ValueObject` / 继承 `AggregateRoot` | 实现 `ValueObject`；不是聚合、不是事件、不实现 `DomainEvent` |
| 是否新增枚举 / 异常码 / 事件 / 事件字段 / 状态流转方法 | **零新增**；`PLATFORM` / `TENANT` 是既有 A4-2 / A4-1 的**字符串协议常量**，不是新枚举 |

**统一 `CallContext` 的形状**：

```java
public final class CallContext implements ValueObject {
    public static final String PLATFORM = "PLATFORM";
    public static final String TENANT  = "TENANT";

    private final String identityId;
    private final String userId;
    private final String username;
    private final String requesterDuty;
    private final String dutyScope;
    private final String requesterTenantId;

    public static CallContext of(...);                                   // 六字段通用构造
    public static CallContext forSystemOperation(String dutyScope,
                                                 String requesterTenantId); // 无会话态：身份三字段 + duty 空串
    public boolean isSystemTriggered();                                  // 技术判定，不参与 A1/A15/A17
}
```

> **构造期刻意不做值域 / 跨字段一致性判定**：`CallContext.of(..., "WEIRD", "t1")` 可以构造成功，`PLATFORM ↔ t1` 也能构造成功；拦不拦由 `AuditReadPermissionSpec` / `PlatformDomain*Spec` 决定。测试用两条断言把这条「规约单点判定」钉死，避免 Step 4 把领域规则复制进 application 装配点。

---

## 四、逐层影响矩阵（严格「建模 → 代码」）

| 层 | 文件 | 改动 |
|---|---|---|
| 本体 | `../01-本体与建模/01-通用后台基础领域本体与限界上下文.md` | **零改动**（仍 V2.8 / A1~A23） |
| 建模 | `../01-本体与建模/02-DDD建模-聚合图与领域事件清单.md` | 头部补 C08 裁决注记；§第一部分2 新增「调用上下文协议」正式条款；§8 C04「事件分区代价」行改为 C08 已闭环；第三部分实现约定补第 8 条；决策记录补 C08 行；风险说明补第 14 条「调用上下文与事件契约的双轨」 |
| common-domain | `common-domain/.../CallContext.java` | **新建**：不可变值对象 + `of` / `forSystemOperation` / `isSystemTriggered` / `equals` / `hashCode` / `toString` |
| config domain | `config-service/.../SystemConfig.java` | `create` / `changeValue` / `changeDescription` / 私有 `changed` 的参数从 `String requesterTenantId` 改为 `CallContext`；`Objects.requireNonNull` 守住唯一注入通道；A15 取 `callContext.requesterTenantId()` |
| config 规约 | `config-service/.../PlatformDomainConfigSpec.java` | **仅注释**：签名刻意保持裸字符串 `requesterTenantId`（第二层 fail-closed 防御），逻辑零改动 |
| file domain | `file-service/.../FileResource.java` | `create` / `markDeleted` 改为接收 `CallContext`；A15 / A1 取 `callContext.requesterTenantId()` |
| file 规约 | `file-service/.../PlatformDomainFileSpec.java` | **仅注释**：同 config，签名不变 |
| audit 值对象 | `audit-service/.../AuditReadContext.java` | 重写为 **`CallContext + targetTenantId`** 组合；新增 `AuditReadContext(CallContext, String)` 首选构造 + `callContext()`；**保留 7 参便利重载**（内部组装 `CallContext`）与 A17 专用的非空白校验；getter 全部委派 |
| audit 规约 | `audit-service/.../AuditReadPermissionSpec.java` | **仅注释**：明确一致性判定单点在本规约 ②③ 分支，逻辑零改动 |
| audit 端口 | `audit-service/.../Ports.java` | **仅注释**：「刻意不设的端口」由「待办顺延」升格为 **C08 正式裁决**（domain 不读会话 / ThreadLocal / 不开新端口），端口数量不变（仍 1 个） |
| 测试 | `DomainSmokeTest` / `ConfigDomainSmokeTest` / `FileDomainSmokeTest` / `AuditDomainSmokeTest` | 两套适配调用点（config **34** 处、file **10** 处）并新增 `cc(...)` 夹具；四套共新增 **72 条 C08 断言**（分布见 §六） |
| 构建 | 10 个 `pom.xml` | **零改动** |
| 来源留痕 | audit / file / config 三份 Step 3 交付说明 + C04 交付说明 | 各加一条「C08 修订注记 · 历史留痕」，历史表格原文保留；明确 config Q3 的 A1 兜底与 file Q4 的 A1 兜底**仍属 C09**，本项未提前裁决 |

---

## 五、刻意不动清单（红线）

1. **事件契约**：第 1~12 组 `DomainEvent` 的 `identityId()` / `dutyScope()` 恒空串不变；`ConfigEvents` / `FileEvents` 的 6 处 `@Override` 一字未改；`DomainEvent.java` 未修改；A8 追溯仍由 Step 4 infrastructure 从 trace 补齐。`CallContext` 带完整身份字段 ≠ 事件带身份。
2. **事件总表**：仍第 1~12 组，第 13 组 0 处；`AuditLogAccessed` 仍是终止型事实、不实现 `DomainEvent`（C03 裁决保持）。
3. **规约签名**：`PlatformDomain*Spec` 继续接收裸字符串，由聚合从 `CallContext.requesterTenantId()` 取出后传入。统一的是**注入载体**，不是所有方法的参数形状。
4. **零新增**：零新增事件 / 载荷字段 / 异常码 / 枚举 / 公理号 / 概念 / 状态流转方法 / 端口 / 跨上下文 import / 框架 import。
5. **C07 边界**：C07 / V2.8 的 `userId → identityId` 事件驱动本地映射快照只服务 Permission 授权链路（`DutyAssignmentPort`）。已认证请求的 `identityId` 本就在会话态内，`CallContext` **不依赖该映射**、不把 `identityId` 抬进授权端口签名（C07 第 1 拍已否决 C）。
6. **C09 边界**：跨真实租户 A1 兜底落地层、`(tenantId, scope, configKey)` 唯一性、候选集合按租户过滤 **仍由 C09 承接**，本次未提前裁决。
7. **C10 边界**：`DomainRuleViolation → HTTP` 映射表未触碰；本次未新增任何异常码，不提前触发 C10。

### C04 错配风险在本次闭环

C04 方案 A 明确登记过：本体 `SystemConfig` 无 `tenantId` 属性，`ConfigChanged.tenantId` 取自调用上下文，批量改 / 事件重放 / Saga 补偿时存在错配风险，移交 C08。本次落点：

```java
private ConfigEvents.ConfigChanged changed(ConfigChangeType changeType,
                                            CallContext callContext, Instant now) {
    String eventTenantId = scope.isPlatform()
            ? PlatformDomainConfigSpec.PLATFORM_TENANT_ID   // A4-2 哨兵
            : callContext.requesterTenantId();              // 唯一来源
    ...
}
```

- 已认证请求：application 单一装配点从会话态解析 `requesterTenantId`；
- 无会话态：application **必须**用 `forSystemOperation(dutyScope, targetTenantId)` 显式指定目标租户，**禁止取「当前登录态」隐式兜底**；
- 测试用 `forSystemOperation(TENANT, "t-7788")` 断言 `ConfigChanged.tenantId == "t-7788"`，把这条闭环钉死。

---

## 六、验证结果

### 6.1 编译与冒烟

```text
javac --release 17 -Xlint:all（main 195 源文件）  JAVAC_MAIN_EXIT=0  MAIN_CLASSES=314  MAIN_WARN_ERR=0
javac --release 17 -Xlint:all（test   9 源文件）  JAVAC_TEST_EXIT=0  TEST_CLASSES=34   TEST_WARN_ERR=0
mvn -q -DskipTests compile                        MVN_EXIT=0
TOTAL_ASSERTIONS_EXACT                           = 1215
```

> `MAIN_CLASSES` 由 C07 的 313 → **314**，唯一增量是新建的 `CallContext.class`；`TEST_CLASSES` 仍 34，未新增测试类。

| 冒烟测试 | C07 基线 | C08 | 增量 |
|---|---:|---:|---:|
| `DomainSmokeTest`（通用基座，新增 `CallContext` 自身断言） | 21 | **52** | +31 |
| `LayeredSmokeTest` | 37 | 37 | 0 |
| `PermissionDomainSmokeTest` | 73 | 73 | 0 |
| `TenantDomainSmokeTest` | 79 | 79 | 0 |
| `OrgDomainSmokeTest` | 173 | 173 | 0 |
| `DictDomainSmokeTest` | 138 | 138 | 0 |
| `ConfigDomainSmokeTest` | 206 | **222** | +16 |
| `FileDomainSmokeTest` | 199 | **210** | +11 |
| `AuditDomainSmokeTest` | 217 | **231** | +14 |
| **合计** | **1143** | **1215** | **+72** |

新增断言覆盖：六字段 getter / 不可变 / `equals` / `hashCode` / `ValueObject` / 非 `DomainEvent` / 字符串协议常量 / 零集合字段 / 六字段逐一 null 拒绝 / 系统态空串与 `isSystemTriggered` / 构造期不判值域与跨字段一致性（规约单点判定）/ 三处入口签名反射 / 规约签名刻意不变 / null `CallContext` 三入口拒绝 / C04 显式目标租户决定事件分区 / 事件恒空串与 5 键载荷不变 / A15·A1 只取 `requesterTenantId` / `AuditReadContext` 组合构造与 7 参重载同值相等 / 系统态上下文由 A17 规约单点拒绝 / 终止型事实仍不实现 `DomainEvent`。

### 6.2 口径扫描

| 扫描项 | 结果 |
|---|---|
| 本体 `01` 是否改动 | **零改动**；`CallContext` 命中 0；`V2.9` 命中 0 |
| 公理号 | A1~A23 连续；`DomainRuleViolation("A24"` **0** 处；全文 `A24` 8 处均为「仍空 / 从 A24 顺延 / 不占 A24」表述 |
| 10 个 POM | 10/10 仍 `2.8.0-SNAPSHOT`；`2.7.0-SNAPSHOT` 残留 0；`2.9.0` 0 |
| 事件总表（`02`） | 第 1~12 组各 1 处 = **12**；`^| 13 |` **0** 处 |
| 事件契约 | `ConfigEvents` 2 处 + `FileEvents` 4 处 `identityId()` / `dutyScope()` 均 `return "";`；事件类 `CallContext` 命中 **0**；`DomainEvent.java` 未修改 |
| 零框架 / 零跨上下文 import | `FRAMEWORK_IMPORTS=0`、`CROSS_CONTEXT_IMPORTS=0`（精确按「本上下文包 + `common`」口径解析） |
| 端口 | audit `Ports.java` 仍 **1** 个 `public interface`，零新增 |
| `CallContext` 定义 | 全仓 **1** 处（`common-domain`）；各服务只 import `com.ontology.admin.common.domain.CallContext` |
| 改动范围 | 仅 `.md` / `.java` / 无 `pom.xml` / 无本体 `01`；`git status --short` 复核 |

---

## 七、已接受代价与 Step 4 落地清单（不提前实现）

1. **application 单一装配点尚未落地**：本次只把 domain 入口改到「接收 `CallContext`」，真正的会话态解析（`SessionState` / `ActiveDuty` / 薄 token 的 `identityId`，本体 A14）在 Step 4 application 层实现，且必须**全域唯一**；任何服务另写一套解析即回退到方案 B 的坏味道。
2. **A8 trace 补齐仍是双轨**：`CallContext` 带身份字段供 application / 留痕 / ACL 使用，但领域事件信封仍恒空串；Step 4 Outbox 发布时从 trace 补齐，**不得**顺手把 `callContext.identityId()` 塞进事件信封（属重大决策，须另行拍板）。
3. **无会话态调用方必须显式指定目标租户**：这是调用方义务，domain 无兜底；若 Step 4 允许「取当前登录态」隐式兜底，将重新打开 C04 错配风险。
4. **跨真实租户 A1 兜底 / 唯一性 / 候选集合过滤仍属 C09**：本次 `A1 边界` 测试断言（例如「另一真实租户域写命令不在 domain 层拦截」）保持原状，未收紧、未放宽。
5. **一致性窗口**：C06 / C07 的事件驱动本地快照窗口期内，会话态解析出的身份字段与授权侧映射快照可能短暂不同步；本次不改变 C06 / C07 已接受的取舍，不引入实时 Feign 复核。

---

## 八、纪律核对

| 长期纪律 | 本次执行 |
|---|---|
| 本体 → DDD 建模 → 代码 | ✅ 先改 `02` 建模条款，再新建 `common-domain` 值对象，最后改三处 domain 入口与测试 |
| 不自行假设业务规则 | ✅ 三个分叉项（子决策 2 / 系统态 / 事件契约）均按**既有裁决或既有登记口径**处置，未新造业务语义；事件契约变更被判定为重大决策而**刻意不动** |
| 争议点给 A/B/C + 利弊 + 倾向，用户拍板后再动笔 | ✅ 主方向与子决策 1 均如此；子决策 1 用户否决助手倾向 B，按 A 执行并留痕 |
| 用户授权「别一个一个问了，除非遇到重大问题决策」 | ✅ 按授权一次性完成；未遇到需要回问的重大决策（事件契约主动规避） |
| 每次变更一次本地 commit | ✅ 本次一次提交 |
| 暂不 push | ✅ 推送条件仍为「待办清零 + 解决 GitHub 写权限」 |
| 不重跑已完成任务 | ✅ 未重跑 C01~C07；九套冒烟为回归 + 新增断言 |
| 不改历史留痕 | ✅ 四份来源说明只加「C08 修订注记」，历史表格原文保留 |

---

## 九、闭环后的待办状态

- **C08 ✅ 闭环**（本轮）。
- L1 剩 **2 项**：**C09**（跨真实租户 A1 兜底落地层）、**C10**（`DomainRuleViolation → HTTP` 统一映射表），仍待拍板。
- L2 **9 项**（C11~C19）按已裁决架构主张在 Step 4 批量执行，不再逐项问。
- **下一项按台账顺序为 C09**，恢复「一次只提一项、给利弊与倾向、等拍板再动笔」；除非用户再次授予「一次性完成」的授权。
