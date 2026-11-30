# Step 3 续 · config-service 领域层交付说明

> 本体版本：**V2.4（零改动）** ｜ 交付日期：2026-11-29 ｜ 对应建模文档 §8 系统配置上下文 Config
> 只交付 **domain 层**。零框架依赖、零跨上下文编译依赖、零硬编码业务取值。
> 上下文序列：`auth` → `permission` → `tenant` → `org` → `dict` → **`config`（本轮）** → file / audit
> 本轮全部改动以**一次本地 commit** 交付，不 push、不改写远程历史。

---

## 一、两条前置裁决（本轮开工前逐项拍板）

| # | 待决项 | 裁决 | 落地方式 |
|---|---|---|---|
| 1 | D 组开工前本体要不要升版 | **A：不升版，直接按建模落代码** | 领域语义（Class / 属性 / 关系 / 公理 / 事件 / 规约）在 V2.0 本体与建模 §6~§8 已齐备；缺的只是**部署时可调的运维级取值**，不进本体 |
| 2 | 三个服务先做哪个 | **A：先 `config-service`** | 三个服务在 domain 层零依赖、无拓扑顺序；Config 零 C 组耦合，用它同时验证「新建 module 骨架」与「裁决 1 的策略注入模式」 |

**裁决 1 的三处留白**及本轮处理（禁令见 §三）：

| 上下文 | 本体留白 | 处理 |
|---|---|---|
| Config | `configKey` 取值集合 / 命名规范、是否允许运行时新增配置项 | `Ports.ConfigKeyCatalogPort` 注入策略，`ConfigKeyCatalogSpec` 收口，具体值留 Step 4 配置化 |
| File | MIME 白名单、文件大小上限、配额键名 | ✅ 已闭环（`README-Step3续-file-service领域层交付说明.md`），按同一策略注入模式处理 |
| Audit | 脱敏字段清单、`AuditLogAccessed` 防递归口径 | ⏳ 未动，同上 |

> `valueType` 值域、`ConfigScope` 值域**不是留白**：`STRING/NUMBER/BOOLEAN/JSON` 由建模 §8 明确，
> `PLATFORM/TENANT` 由 A10 / A15 明确，属跨产品统一的领域语义，故在 domain 固化为枚举。

---

## 二、交付清单

| 层 | 文件 | 内容 |
|---|---|---|
| `pom.xml` × 2 | 父 POM 追加 `config-service` module；模块 POM | 只依赖 `common-domain`，版本随 `2.4.0-SNAPSHOT` |
| `model/shared` | `ConfigId` | 实体 ID（继承 `EntityId`） |
| | `ConfigKey` | 配置键值对象；**只做结构性校验**（非空 / 无空白 / ≤128），零业务白名单 |
| | `ConfigScope` | `{PLATFORM, TENANT}`（A10 / A15） |
| | `ValueType` | `{STRING, NUMBER, BOOLEAN, JSON}` + `accepts()` / `parse()`（建模 §8） |
| | `TypedValue` | 不可变值对象，构造即 A10 自检；`parse()` 返回 JDK 原生值 |
| | `ConfigChangeType` | 事件载荷技术分类（非本体枚举，与 `DictChangeType` 同构） |
| `model` | **`SystemConfig`** | 聚合根：本体 6 属性一个不多；`create` / `changeValue` / `changeDescription` / `restore` |
| `event` | `ConfigEvents` | **仅 `ConfigChanged` 一类**（建模 §8 / 事件总表第 12 组），零新增事件 |
| `service` | `ConfigTypeMatchSpec` | A10 `configValue ↔ valueType` 匹配 |
| | `ConfigScopeSpec` | A10 **TENANT 覆盖 PLATFORM**；`resolve` / `resolveAll` / 脏数据拒绝 |
| | `PlatformDomainConfigSpec` | A15 平台域双向隔离 |
| | `ConfigKeyCatalogSpec` | **裁决 1 的策略收口点**：目录 + 运行时新增开关 |
| | `DutySeparationMatrixGuardSpec` | A16 + 建模 §8 不变量「矩阵不落在 SystemConfig」 |
| | `Ports` | `ConfigKeyCatalogPort`（部署级策略供给端口，**不是跨上下文 ACL**） |
| `repository` | `ConfigRepositories` | `findByScopeAndKey` / `findAllEffective(tenantId)` / 继承 `findById` / `save` |
| `test` | `ConfigDomainSmokeTest` | **187 项断言**，纯 `main`，不依赖 JUnit / Spring |

---

## 三、写死的禁令（裁决 1 的落地，已用测试钉住）

> 裁决 1 采纳 A 的最大风险是「后续有人把具体值硬编码进 domain，从而绕过本体」。
> 因此本轮把禁令写进交付说明并用反射断言锁死，违反即测试失败。

1. **禁止在 `ConfigKey` / `ConfigKeyCatalogSpec` 中硬编码任何业务键名、白名单、前缀**。
   测试断言两者都**没有集合 / 数组类型字段**；`ConfigKeyCatalogSpec` 只有一个端口引用。
   换一个策略实现，domain 行为必须随之改变（测试用 4 组不同策略验证了这点）。
2. **禁止给 `SystemConfig` 补 `tenantId` / `deleted` / `status` 字段**。本体 §3 只有 6 个属性；
   测试用反射断言这些字段不存在。**【C04 / 方案 A】** 该禁令已由用户拍板正式确认：
   租户归属不落聚合，Step 4 存储层 `tenant_id` 物理列**不得反向推导为聚合字段**。
3. **禁止臆造未定义的业务能力**：不提供 `changeKey` / `changeScope` / `enable` / `disable` /
   `markDeleted` / 任何 setter；测试逐项断言方法不存在。
4. **禁止新增领域事件**：`ConfigEvents` 只有 1 个 record；测试断言无 `ConfigCreated` / `ConfigDeleted`。
5. **禁止把 `DutySeparationMatrix` 变成可运行期修改的配置**：`DutySeparationMatrixGuardSpec`
   在 `create()` 中优先级最高，即使目录策略放行也必须抛 `A16`。测试覆盖 5 种命名变体。
6. **禁止把 A10 覆盖逻辑下沉到 SQL / 缓存**：`findAllEffective` 的 infrastructure 实现必须调用
   `ConfigScopeSpec.resolveAll(candidates)`，仓储注释已写明。

源码扫描佐证：`config-service/src/main/java` 中 `Set.of / List.of / Map.of` 只出现 1 次，
是 `ConfigEvents.payload()` 的事件载荷构造，**不是白名单**。

---

## 四、四个架构判断（有主张的默认执行，均留痕）

### ① 聚合不带 `tenantId`：租户维度只走查询 / 事件上下文（C04 / 方案 A 已闭环）

> **【C04 修订注记 · 正式裁决口径】** 本段在 D 组交付时是「有主张的默认执行」；
> 用户已在 **C04 拍板方案 A（不持久化租户归属）**，正式升格为建模层口径并同步写入
> `02` §8「租户归属不落聚合」条款。**本体 V2.6 / 六属性零改动、代码零改动、不升版、不出本体变更单**；
> 决策链与三方案取舍见 `README-C04-租户归属不落聚合交付说明.md`。

本体 §3 `SystemConfig` 属性是 `configId / configKey / configValue / valueType / scope / description`，
**没有 tenantId**；但建模 §8 的仓储是 `findAllEffective(tenantId)`，A15 又要区分平台域与租户域。

处理：聚合严格 6 属性，不新增字段（硬性约束「任何新增字段先在本体增加定义」）。
租户信息出现在三处**上下文**而非聚合状态：`findByScopeAndKey(..., tenantId)` 的查询参数、
`findAllEffective(tenantId)` 的查询参数、`ConfigChanged.tenantId()` 的事件分区字段
（`scope=PLATFORM` → A4-2 哨兵 `PLATFORM`；`scope=TENANT` → 真实租户 ID）。

`PlatformDomainConfigSpec` 因此只能判定「平台域 / 真实租户域」这一层，
**无法也不应判定「哪个真实租户」**——跨真实租户隔离属 A1，由 Step 4 查询上下文与 ACL 兜底。
测试显式断言了这条边界，避免被误读为「domain 已实现租户隔离」。

**C04 明确登记的代价（不自行补机制）**：`(tenantId, scope, configKey)` 唯一性与
`ConfigChanged.tenantId` 事件分区的正确性都不在 domain 内，由台账 **C08**（调用上下文协议）与
**C09**（跨真实租户 A1 兜底落地层）承接；Step 4 实现 `findAllEffective` 时，候选集合
**必须先按 `tenantId` 过滤**为单一租户视角，再交给 `ConfigScopeSpec.resolveAll`，否则同键多租户
会被判为「同层同键重复」而误抛 A10。**不得顺手给聚合补 `tenantId` 字段**。

**【C08 修订注记 · 历史留痕】** 上段中 **`ConfigChanged.tenantId` 事件分区的正确性已由 C08 方案 A 闭环**：
唯一来源为 `CallContext.requesterTenantId()`（`scope=PLATFORM` 仍取 A4-2 哨兵）；批量改 /
事件重放 / Saga 补偿由 application 用 `forSystemOperation(dutyScope, targetTenantId)`
**显式指定目标租户**，禁止取「当前登录态」隐式兜底。`SystemConfig` 的 `create` / `changeValue` /
`changeDescription` 已统一接收 `CallContext`，`PlatformDomainConfigSpec` 签名刻意不变。
**`(tenantId, scope, configKey)` 唯一性、A1 跨真实租户隔离与候选集合按 `tenantId` 过滤仍由 C09 承接**，
本项未提前裁决；Q3 / Q4 的其余部分仍挂 C 组。详见 `README-C08-调用上下文协议交付说明.md`。

### ② A10 与 A15 分治：管理侧受 A15，解析侧受 A10

A15 字面是「`scope=PLATFORM` 仅平台域可读写」，而 A10 是「TENANT 覆盖 PLATFORM」——
租户读生效配置时**必然要读到** PLATFORM 层默认值，否则覆盖公理失去意义。

处理：`PlatformDomainConfigSpec` 只约束「直接读写配置实体的管理操作」；
`ConfigScopeSpec` 的生效值解析**不做请求方域鉴权**。若把 A15 套到解析侧，会凭空造出
本体没有的规则「租户不能读平台默认配置」。两者分治已在两个类的注释里互相交叉引用。

### ③ `configValue` 不进事件载荷

配置值可能含密钥。事件只携带 `configId / configKey / valueType / scope / changeType`，
订阅方按 `configKey` 回查刷新快照，避免敏感值扩散到 MQ 与审计日志。
测试断言 payload 恰好 5 个键且不含 `configValue`。

### ④ JSON 只做形状校验，完整语法留 infrastructure

domain 层零框架依赖，`ValueType.JSON.accepts()` 只校验首尾括号配对，
`parse()` 返回规范化字符串；完整 JSON 语法与对象映射由 Step 4 的解析器兜底。
`NUMBER` 用 JDK `BigDecimal`、`BOOLEAN` 严格小写 `true/false`，都不引第三方库。

---

## 五、本轮暴露的待确认项（不自行假设业务规则，登记待拍板）

| # | 事项 | 现状 | 建议 |
|---|---|---|---|
| Q1 | **「写入相同 `configValue` 是否应幂等」** | ✅ **已裁决方案 B / V2.6 闭环**：新增 **A22**（写操作幂等与领域事件产生公理）；`changeValue` / `changeDescription` 在前置校验后同值早退，不注册事件、不递增 `version`，`description` 按 `null → ""` 归一化判等 | 已闭环，见 `../02-本体变更单/11-本体变更单-V2.5至V2.6.md` 与 `README-V2.6-写幂等与事件产生公理交付说明.md` |
| Q2 | **`SystemConfig` 是否应持久化租户归属** | ✅ **已裁决方案 A / C04 闭环**：不持久化，维持本体 §3 六属性；租户维度正式定性为查询 / 事件 / 存储上下文，不得反向补为聚合字段 | 已闭环，见 `README-C04-租户归属不落聚合交付说明.md` 与 `02` §8「租户归属不落聚合」条款 |
| Q3 | **跨真实租户隔离的落地层** | domain 只到「平台域 vs 真实租户域」；A1 的租户间隔离由 Step 4 查询上下文 / ACL 兜底 | 纳入 C 组 Step 4 前置清单 |
| Q4 | **`configKey` 目录策略的具体值** | 由 `ConfigKeyCatalogPort` 注入，Step 4 配置化（Nacos / 达梦配置表 / 启动参数皆可） | 纳入 C 组；domain 不关心来源 |

> 以上 Q1~Q4 **都不是本轮新增的本体概念**，故未升版。Q2 已由 C04 方案 A 闭环
> （结论是「不持久化」，因此**不需要**改本体，也无需升版）。
>
> **【V2.6 修订注记 · 历史留痕】** Q1 在 D 组交付当时的原文口径是「每次写操作都是
> 一等事实、不静默去重、必然发 `ConfigChanged`」，并明确标注「本体未定义、待拍板」；
> 该口径**只作历史留痕保留**，现行语义一律以 `../01-本体与建模/01-通用后台基础领域本体与限界上下文.md`
> （V2.6 / A22）为准。
>
> **【C04 修订注记】** Q2 原建议「若需持久化，须先走本体变更」属**条件式前瞻**，现已拍板
> 不持久化，该条件未触发；§三禁令 2 与 §四① 段已升格为正式裁决口径。Q3~Q4 仍挂 C 组，
> 权威状态见 `../03-审计与台账/09-Step4前置-C组待办台账.md`。

---

## 六、验证结果

```
javac --release 17 -Xlint:all   main 169 文件 → 279 class   0 error / 0 warning
                                test   7 文件 →  24 class   0 error / 0 warning
七套冒烟测试合计 699 项断言全部通过：
  DomainSmokeTest              21 项 ✓（基线未回归）
  LayeredSmokeTest             37 项 ✓（基线未回归）
  PermissionDomainSmokeTest    64 项 ✓（基线未回归）
  TenantDomainSmokeTest        79 项 ✓（基线未回归）
  OrgDomainSmokeTest          173 项 ✓（基线未回归）
  DictDomainSmokeTest         138 项 ✓（基线未回归）
  ConfigDomainSmokeTest       187 项 ✓（本轮新增）
mvn -q -DskipTests compile → EXIT=0（8 POM / 7 模块）
源码扫描：框架 import 0 / 跨上下文 import 0 / 2.3.0 POM 残留 0 / 2.4.0 POM 8
```

`ConfigDomainSmokeTest` 的 187 项分布：值对象与类型匹配 ~50、裁决 1 策略注入 ~13、
A16 矩阵禁令 ~10、A15 平台域 ~24、A10 覆盖顺序 ~22、聚合创建/改值 ~40、
事件契约 ~17、零硬编码与无臆造方法 ~13、仓储契约 ~5。

---

## 七、剩余待办与下一项

| 组 | 内容 | 状态 |
|---|---|---|
| C | Step 4 前置：独立 Outbox、A16 `identityIdOf(userId)` 映射、`hasMembers` 快照时效、Saga 幂等、`DomainRuleViolation → HTTP` 映射、ACL 快照时效、查询侧收敛 5 参 `moveSubtree`、Q3 跨租户 A1 兜底、Q4 `configKey` 目录策略实现；**Q1 已由 V2.6 / A22 闭环、Q2 已由 C04 方案 A 闭环** | ⏳ Step 4 前 |
| C′ | R1 第③项「禁止向有效停用分支挂载新成员」 | ⏳ Step 4 |
| D | `config-service` ✅ **本轮闭环**、`file-service` / `audit-service` ✅ 均已闭环 | ✅ **D 组已全部闭环** |
| E | 历史留痕清理（非真实待办） | ⏳ |
| — | GitHub 推送（待办清零 + 写权限） | ⏸ 未执行 |

6 份历史 README + 4 份历史变更单中的 D 组待办表述已随后续交付同步刷新；D 组最终全部闭环。

后续已按「一项一项来」依次拍板 `file-service`（见 `README-Step3续-file-service领域层交付说明.md`）
与 `audit-service`（见 `README-Step3续-audit-service领域层交付说明.md`，含防递归口径裁决 4=A）；
**D 组现全部闭环**。本上下文 Q1（相同值写入幂等性）已由用户拍板 **方案 B**，
随本体 **V2.6 / A22** 闭环；Q2（租户归属是否持久化）已由用户拍板 **方案 A**，
随 **C04 文档级裁决**闭环（本体 / 代码零改动、不升版）；Q3~Q4 仍挂 C 组，
权威状态见 `../03-审计与台账/09-Step4前置-C组待办台账.md`。
