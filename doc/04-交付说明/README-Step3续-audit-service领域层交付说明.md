# Step 3 续 · audit-service 领域层交付说明

> 本体版本：**V2.4（零改动）** ｜ 交付日期：2026-11-29 ｜ 对应建模文档 §7 审计日志上下文 Audit
> 只交付 **domain 层**。零框架依赖、零跨上下文编译依赖、零硬编码业务取值。
> 上下文序列：`auth` → `permission` → `tenant` → `org` → `dict` → `config` → `file` → **`audit`（本轮）**
> **D 组全部闭环**：Step 3 八个上下文 domain 至此交付完毕。
> 本轮全部改动以**一次本地 commit** 交付，不 push、不改写远程历史。

---

## 一、前置裁决（逐项拍板后才有本轮）

| # | 待决项 | 裁决 | 落地方式 |
|---|---|---|---|
| 1 | D 组开工前本体要不要升版 | **A：不升版** | 领域语义在 V2.0 本体与建模 §6~§8 已齐备；缺的只是运维级取值，不进本体 |
| 2 | 三个服务先做哪个 | **A：先 `config-service`** | 已闭环 |
| 3 | D 组剩两个先做哪个 | **A：先 `file-service`** | 已闭环 |
| 4 | **`AuditLogAccessed` 自身 append 防递归口径** | **A：终止型事实**（本轮） | 事实不实现 `DomainEvent`、不进聚合事件注册、不进 Outbox、不广播；递归由「不产生可订阅事件」结构性消除 |

**裁决 4 的两个方案（本轮拍板 A）：**

| | **A：终止型事实（采纳）** | B：一等广播事件（否决） |
|---|---|---|
| 做法 | 查询侧产生事实 → 直接 append 落库，全链路零可订阅事件 | 走标准 Outbox 异步发布、Audit 自订阅 append，消费端用来源标记截断递归 |
| 依据 | A8 要的是「读必留痕」，不是「留痕必须可再订阅」；建模 §7「仅 Audit 内部落库，不向其他上下文广播」已是终止语义 | 与事件总表第 13 组「异步 / 幂等 是」字面完全一致 |
| 代价 | 需把第 13 组「异步」解释为「查询与落库不同链路」，且写库由 application 编排 | 得引入 `source` / `isSelfAccess` 之类判别字段，而 `OperationLog` 本体属性没有这些字段，**加字段即违反裁决 1「不升版、不自行假设业务规则」**；自引用链靠 infrastructure 记得加判断，比结构性终止脆 |
| 风险 | 若将来要「审计访问日志被风控实时消费」，A 需改；建模明确本版本不广播 | 直接撞「不向其他上下文广播」，并把 C 组幂等消费提前拽进 Step 3 |

> **可靠性论证**：A17「防监守自盗」的可靠实现是「读动作必然产生一条**不可再产生事件**的日志」，
> 而不是「产生事件后再靠白名单拦住自己」。B 看似管道统一，实际要用一个本体无据的判别字段
> 去补自引用链路的洞——正是本项目一路在避开的「自行假设业务规则」。

**裁决 1 的 Audit 唯一运维留白，本轮闭环：**

| 本体留白 | 策略端口（domain 定义形状） | 承载规约 | 具体值去处 |
|---|---|---|---|
| A8「敏感字段写入前脱敏」——**哪些字段敏感、如何脱敏**本体未定义 | `Ports.SanitizationPolicyPort.sanitize(fieldName, rawValue)` | `SanitizationSpec`（A8） | Step 4 配置化 |

> 端口刻意是**纯字符串函数**：infrastructure 只回答「这个字段该不该脱敏、脱成什么」，
> 不反向构造 domain 值对象；`SanitizedRequest` 由 `SanitizationSpec` 统一组装。
> 测试用 3 组不同策略（严格 / 全放行 / 只脱敏 httpMethod）验证「换策略即换行为」，
> 并反射断言所有 domain 类型**无 `Set` / `List` / `Map` 字段**：脱敏清单没有落进领域层。

---

## 二、交付清单

| 层 | 文件 | 内容 |
|---|---|---|
| `pom.xml` × 2 | 父 POM 追加 `audit-service` module；模块 POM | 只依赖 `common-domain`，版本随 `2.4.0-SNAPSHOT` |
| `model/shared` | `LogId` | 实体 ID，对应本体 `logId`（两个聚合共享 ID 类型，但各自独立聚合 / 仓储） |
| | `RawRequest` | **写入前原始载荷** record（输入载体，非本体概念）；绝不持久化、绝不进事件载荷 |
| | `SanitizedRequest` | 脱敏后不可变值对象（建模 §7）；字段全 final、唯一构造入口 `of` |
| | `AuditReadContext` | A17 判定上下文（规约输入载体，非本体概念）；C 组来源顺延 |
| `model` | **`OperationLog`** | append-only 聚合：本体 §3 属性 + `errorMsg` 截断 2000；`create` / `appendFromAccess` / `restore` |
| | **`LoginLog`** | append-only 聚合：本体 §3 属性，不变量 `identityId + userId + activeDuty` 三者齐备 |
| `event` | **`AuditLogAccessed`** | **终止型事实 record**：刻意不实现 `DomainEvent`，零广播 |
| `service` | `SanitizationSpec` | A8 脱敏规约：`sanitize(RawRequest)` / `apply` / `assertSanitized` |
| | `AppendOnlySpec` | A8 契约守卫：反射校验仓储只暴露 append、聚合无变更方法、聚合不广播 |
| | `AuditReadPermissionSpec` | A17 独占读，`implements Specification<AuditReadContext>` |
| | `AuditQueryService` | 只读查询服务：只做 A17 鉴权 + 产生终止型事实，不查库 / 不 append / 不发事件 |
| | `Ports` | 1 个部署级策略端口 |
| `repository` | `AuditRepositories` | `OperationLogRepository.append()` / `LoginLogRepository.append()`；**刻意不继承**带 `save` 的 `Repository<T,ID>` 基类 |
| `test` | `AuditDomainSmokeTest` | **203 项断言**，纯 `main`，不依赖 JUnit / Spring |

> 建模 §7 的 3 个具名规约全部落地。其中只有 `AuditReadPermissionSpec` 是
> 「单一入参布尔判定」，实现 `Specification<T>`；另两个是「转换器 + 复核器」与
> 「契约级守卫」，按 `config-service` / `file-service` 同款作为普通 final 规约类存在。

---

## 三、写死的禁令（裁决 4=A 与裁决 1 的落地，已用测试钉住）

> 裁决 4 的最大风险是「后续有人把 `AuditLogAccessed` 改成广播事件，重新打开递归」；
> 裁决 1 的最大风险是「把脱敏字段清单硬编码进 domain，绕过本体」。两条都用反射锁死。

1. **禁止 `AuditLogAccessed` 实现 `DomainEvent`、禁止出现 `eventType` / `payload` / `aggregateId`**。
   测试断言 `!DomainEvent.class.isAssignableFrom(AuditLogAccessed.class)`；编译期更强——
   它是 final record 且不实现该接口，Java 甚至不允许写 `fact instanceof DomainEvent`（不兼容类型），
   本轮测试里这条编译错误本身就成为「不广播」的硬证据。
2. **禁止两个日志聚合调用领域事件注册**。反射断言 `peekDomainEvents()` / `pullDomainEvents()`
   恒空；`AppendOnlySpec.assertNeverBroadcasts` 用「注册了事件的反例聚合」验证守卫有效。
   源码扫描 `implements DomainEvent` **0 处**、`registerEvent(` **0 处**（仅注释描述，已改措辞）。
3. **禁止仓储暴露 append 之外的能力**。`OperationLogRepository` / `LoginLogRepository`
   各自只声明 1 个 `append` 方法，且不继承 `Repository` 基类；`assertAppendOnlyRepository`
   用「含 delete / findById / 无 append / 非接口」四类反例验证。
4. **禁止聚合出现变更方法**。字段全 final；`assertImmutableAggregate` 按 Modifier 排除静态工厂后
   逐名检查实例方法前缀；9 个臆造方法（`changeResultStatus` / `delete` / `markDeleted` /
   `setRequest` / `updateRequest` / `enable` / `disable` / `restoreDeleted` / `registerAccessEvent`）
   逐项断言在两个聚合上都不存在。
5. **禁止引入本体无据的递归判别字段**：`AuditLogAccessed` 无 `source` / `isSelfAccess` /
   `eventId` / `traceId` 字段，逐名断言不存在。
6. **禁止硬编码脱敏清单**：所有 domain 类型无 `Set` / `List` / `Map` 字段；
   `audit-service/src/main/java` 中 `Set.of` / `List.of` / `Map.of` **0 次**。

---

## 四、五个架构判断（有主张的默认执行，均留痕）

### ① 终止型事实：递归由「不产生可订阅事件」结构性消除

本体 A17 只要求「审计员读取日志的行为本身也入日志」，**从未要求这条留痕可再被订阅**。
建模 §7 更明确写「仅 Audit 内部落库，不向其他上下文广播」。因此本版链路是：

```
AuditQueryService.query()  ──A17 鉴权──▶  AuditLogAccessed（终止型事实，非 DomainEvent）
        │ 鉴权失败即终止，不产生事实
        ▼
application 编排 ──▶ OperationLog.appendFromAccess(fact) ──▶ OperationLogRepository.append()
                                                              （落库即终止）
```

两个日志聚合**全程不注册领域事件**（事件总表第 1~12 组中 Audit 是订阅方而非发布方；
曾登记为「第 13 组」的 `AuditLogAccessed` 已由 C03 / 方案 B 移出事件总表、定性为终止型事实），
所以「读日志 → 发事件 → 落日志 → 再发事件」
的自引用链在**源头**就不存在，不需要任何运行时判别。A17「读必留痕」由
「查询成功必然返回事实、application 必然 append 一条日志」保证。

### ② A8 的三重结构性保证，而非注释禁令

| 层 | 保证 |
|---|---|
| 仓储 | 刻意**不继承** `Repository<T,ID>`（基类带 `save`，语义允许更新已存在聚合，与 A8 冲突）；只留 `append()` |
| 聚合 | 字段全 final、无变更方法、不注册事件；`create` / `appendFromAccess` 创建即终态 |
| 规约 | `AppendOnlySpec` 把上面两条做成**可执行契约守卫**（反射），测试用反例逐条验证 |

`restore` 是静态工厂，只用于「只读投影重建 / 版本回填」，不是变更方法；
`assertImmutableAggregate` 按 `Modifier.isStatic` 正确排除它。查询与写入分离：
建模 §7 要求「查询走独立的只读服务」，故仓储**不含任何查询方法**，
只读投影由 application / infrastructure 的独立通道在 Step 4 提供。

### ③ `AuditQueryService` 是只读服务，写库由 application 编排

裁决 4=A 明确「`AuditQueryService` 是只读领域服务，写库要由 application 编排而非它自己 append」。
本版该服务只做两件事：① A17 独占鉴权；② 产生 `AuditLogAccessed` 事实（含按策略脱敏的查询条件摘要）。
它**不查库、不 append、不注册事件、不发布**。

domain 层仍然必须有它，是因为 A17 是领域规则（鉴权不能外移到 Controller），
且「查询必然产生一条留痕事实」是领域不变量，必须由 domain 保证——
而不是指望 application 记得调一次日志写入。另提供 `assertCanRead(ctx)` 轻量入口，
供「只判权限、不读明细」的场景（如前端是否展示审计菜单）使用，此时不产生留痕
（并未发生日志读取行为）。

### ④ A17 判定用字符串协议，`requesterDuty` 来源整体顺延 C 组

`AUDIT_ADMIN` / `PLATFORM` / `TENANT` 是本体 A4-1 三员枚举与 A4-2 平台哨兵的
**字符串协议**（零跨上下文编译依赖，不 import `permission-service` 的 `AdminDutyType` /
`DutyScope`）；它们属于领域语义，不是部署时可调参数，故可在本规约内以常量表达，
**不违反裁决 1「运维取值外置」**。

判定三分支：非 `AUDIT_ADMIN` 一律拒绝（SYS/SEC 零读权限）；
`dutyScope=PLATFORM` **仅读 `PLATFORM` 哨兵域自身日志、不得读任何真实租户日志**；
`dutyScope=TENANT` 仅本租户，且平台域不得冒充租户审计员。

> **V2.5 刷新**：本段原写「`dutyScope=PLATFORM` 读全平台」，是 V2.4 按 A17 字面落地的当时口径。
> C01 由用户裁决方案 **B（A15 优先）** 后，本体 A15 补限定词「审计日志属隔离约束范围、A17 不构成豁免通道」、
> A17 收紧读范围，本规约第②支与冒烟测试同步收紧。详见 `../02-本体变更单/10-本体变更单-V2.4至V2.5.md`
> 与 `README-V2.5-A17收紧与A15边界交付说明.md`。
`requesterDuty` / `dutyScope` 的**取值来源**（A16 `identityIdOf(userId)` 映射、会话态 `ActiveDuty`）
属 C 组 Step 4 前置待办，由 application 解析后写入 `AuditReadContext`，本轮不提前裁决、不开端口。

### ⑤ 事件总表口径：C03 / 方案 B 已闭环（V2.6 修订）

D 组裁决 4=A 当时把「第 13 组」的「异步」解释为**「查询链路与留痕落库链路分离」**，
「幂等」落在 application / infrastructure 的 `logId` 唯一约束，domain 不引入 `eventId`；
之所以需要解释，是因为 V2.0 建模的事件总表把 `AuditLogAccessed` 列成了
「异步 / 幂等 是」的一等领域事件。

**C03 已由用户拍板方案 B 闭环**：建模文档事件总表移除该行、收敛为第 1~12 组，
并新增「终止型事实（非领域事件）」小节，把「不实现 `DomainEvent` / 不进 Outbox /
不广播 / 无 `eventId` 幂等表」写成明文化口径；§7 不变量行、领域事件行与上下文交互图同步刷新。
因此**不再需要把「异步」解释成别的链路**，文档与代码零张力。

【历史留痕】本文件 D 组裁决表、① 段、`audit-service` 源码注释与本体 V2.0 上下文表中出现的
「第 13 组」均为当时的历史编号，不代表现行语义；建模文档新增小节已给出编号映射。
本次修订**不改任何 `.java`、不动本体**，见
`README-C03-终止型事实移出事件总表交付说明.md`。

---

## 五、本轮登记的待确认项（不自行假设业务规则）

| # | 事项 | 现状 | 建议 |
|---|---|---|---|
| Q1 | **A17 与 A15 的边界**：A17「平台审计员读全平台」vs A15「PLATFORM 域成员不得访问任何真实租户业务数据」 | ✅ **已裁决 B（A15 优先），V2.5 已闭环**：A15 补限定词、A17 收紧为「平台审计员仅读 PLATFORM 哨兵域自身日志」，规约与测试同步收紧 | 见 `../02-本体变更单/10-本体变更单-V2.4至V2.5.md`；跨租户追溯能力缺失已入册为已接受取舍，不自行补流程 |
| Q2 | **事件总表第 13 组「异步 / 幂等 是」与终止型事实的口径张力** | ✅ **已裁决方案 B / C03 闭环**：建模事件总表移除该行、收敛为 1~12 组，新增「终止型事实（非领域事件）」小节；**本体零改动、代码零改动** | 见 `README-C03-终止型事实移出事件总表交付说明.md` 与 `../01-本体与建模/02-DDD建模-聚合图与领域事件清单.md` 第三部分 |
| Q3 | **`requesterDuty` / `dutyScope` 来源**（A16 `identityIdOf` 映射、会话态） | application 传入字符串，domain 不假设 | 纳入 C 组 Step 4 前置清单 |
| Q4 | `resultStatus` / `loginType` / `module` / `operation` / `activeDuty` 值域 | 本体未定义为受控枚举，按自由非空字符串处理 | 如需约束按裁决 1 模式补端口 / 字典，不进本体、不硬编码 |
| Q5 | **只读查询投影的返回模型与查询仓储** | domain 不含查询契约（建模要求读写分离） | Step 4 定义只读投影，A17 鉴权复用本轮 `AuditReadPermissionSpec` |
| Q6 | **`AuditLogAccessed` 留痕日志的 `module` / `operation` / `resultStatus` 取值** | 由 application 传入，domain 不硬编码 | Step 4 统一审计术语后固定，仍不进本体 |
| Q7 | **`costMs` 非负** | ✅ **已裁决方案 A / V2.7 闭环**：C05 第 2 拍选 A，本体新增 **A23 款 2** 明确 `costMs ∈ {-1} ∪ [0,+∞)`，`-1` = 未知 / 未采集哨兵且不得参与耗时聚合 / P99 / 排序 / 告警，`0` = 真实瞬时，`< -1` 按 A8 拒绝；`OperationLog` 校验改名为 `requireValidCostMs`，冒烟测试反转并新增 9 条断言 | 见 `../02-本体变更单/12-本体变更单-V2.6至V2.7.md`；异常码沿用 A8、不新增；`-1` 的报表过滤登记为 Step 4 已接受取舍 |

> `config-service` Q1~Q4、`file-service` Q1~Q5 未被 D 组改动，仍挂 C 组。
> **V2.5 刷新**：Q1 已由本体变更单闭环（属**公理条文修订**，故升版 V2.5，非新增概念）。
> **C03 / 方案 B 刷新**：Q2 已闭环（建模文档级修订，本体未升版、代码零改动）。
> **V2.7 刷新**：Q7 已由 C05 第 2 拍 **方案 A** 闭环——升本体 V2.7、新增 **A23 款 2**，
> `OperationLog` 放行 `-1`、仍拒 `< -1`，异常码沿用 A8。Q7 当时的「技术约束，按 A8 拒绝负值 /
> 若允许 -1 哨兵需另行升版」口径只作历史留痕，现行值域语义一律以本体 V2.7 / A23 为准。
> Q3~Q6 仍挂 C 组 Step 4 前置清单，逐项按「本体 → DDD 模型 → 代码」处理。（**本行只作历史留痕**）
>
> **【C08 修订注记 · 历史留痕】** **Q3 已由 C08 方案 A 闭环**：`requesterDuty` / `dutyScope` /
> `requesterTenantId` 等「谁在调用」六字段统一由 application **单一装配点**从会话态解析为
> `common-domain` 的不可变 `CallContext` 后显式传入；`AuditReadContext` 改为组合
> `CallContext + targetTenantId` 并保留 7 参便利重载；domain **不读会话 / 不读 ThreadLocal /
> 不开放新端口**，`AuditReadPermissionSpec` 仍是 A17 / A15 一致性判定的唯一落点
> （C08 子决策 2 · 规约单点判定）。领域事件 `identityId()` / `dutyScope()` 恒空串 +
> A8 trace 补齐口径**不变**。**本体零改动（仍 V2.8）**，详见
> `README-C08-调用上下文协议交付说明.md`。**Q4~Q6 仍挂 C 组**，不在本项闭环。

---

## 六、验证结果

```
javac --release 17 -Xlint:all   main 194 文件 → 313 class   0 error / 0 warning
                                test   9 文件 →  33 class   0 error / 0 warning
九套冒烟测试合计 1094 项断言全部通过：
  DomainSmokeTest              21 项 ✓（基线未回归）
  LayeredSmokeTest             37 项 ✓（基线未回归）
  PermissionDomainSmokeTest    64 项 ✓（基线未回归）
  TenantDomainSmokeTest        79 项 ✓（基线未回归）
  OrgDomainSmokeTest          173 项 ✓（基线未回归）
  DictDomainSmokeTest         138 项 ✓（基线未回归）
  ConfigDomainSmokeTest       187 项 ✓（基线未回归）
  FileDomainSmokeTest         192 项 ✓（基线未回归）
  AuditDomainSmokeTest        203 项 ✓（本轮新增）
mvn -q -DskipTests compile → EXIT=0（10 POM / 9 模块）
源码扫描：框架 import 0 / 跨上下文 import 0 / 外部 import 0
          2.3.0 POM 残留 0 / 2.4.0 POM 10
          Set.of|List.of|Map.of 在 main 中 0 / implements DomainEvent 0 / registerEvent( 0
```

`AuditDomainSmokeTest` 的 203 项分布（约）：值对象 ~18、裁决 1 脱敏策略注入 ~16、
A8 append-only 契约守卫 ~40、A17 独占读全分支 ~16、终止型事实 ~10、
访问留痕闭环 ~24、OperationLog ~25、LoginLog ~20、零硬编码与无臆造字段 ~24、
测试基建反例 ~10。

硬证据包括：`AuditLogAccessed` **不实现 `DomainEvent`**（编译期 + 反射双重）、
两个仓储**不继承 `Repository` 基类且只声明 `append`**、两个聚合**字段全 final + 零事件**、
`AppendOnlySpec` 用「含 delete / findById / 无 append / 非接口 / 含 setter / 已注册事件」
六类反例验证守卫有效、3 组脱敏策略证明「换策略即换行为」、
9 个臆造方法全部不存在、无 `source` / `isSelfAccess` / `eventId` / `traceId` 判别字段。

---

## 七、剩余待办与下一项

| 组 | 内容 | 状态 |
|---|---|---|
| C | Step 4 前置：独立 Outbox、A16 `identityIdOf(userId)` 映射、`hasMembers` 快照时效、Saga 幂等、`DomainRuleViolation → HTTP` 映射、ACL 快照时效、查询侧收敛 5 参 `moveSubtree`、config Q2~Q4、file Q2~Q5、**audit Q3~Q6（config Q1 / file Q1 已由 V2.6 闭环，audit Q1 已由 V2.5 闭环，audit Q2 已由 C03 闭环，file Q2 / audit Q7 已由 V2.7 / A23 闭环）** | ⏳ Step 4 前 |
| C′ | R1 第③项「禁止向有效停用分支挂载新成员」 | ⏳ Step 4 |
| D | `config-service` / `file-service` / **`audit-service`（本轮）** | ✅ **D 组已全部闭环** |
| E | 历史留痕清理（非真实待办） | ⏳ |
| — | GitHub 推送（待办清零 + 写权限） | ⏸ 未执行 |

13 处历史 README / 变更单中的 D 组待办表述已统一刷新为「D 组已全部闭环」。

**D 组清零 = Step 3 八个上下文 domain 全部交付完毕。** 下一项按「一项一项来」
单独拍板方向（Step 3 收口后如何推进），本交付说明不预设结论。
