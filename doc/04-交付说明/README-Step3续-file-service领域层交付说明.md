# Step 3 续 · file-service 领域层交付说明

> 本体版本：**V2.4（零改动）** ｜ 交付日期：2026-11-29 ｜ 对应建模文档 §6 文件资源上下文 File
> 只交付 **domain 层**。零框架依赖、零跨上下文编译依赖、零硬编码业务取值。
> 上下文序列：`auth` → `permission` → `tenant` → `org` → `dict` → `config` → **`file`（本轮）** → audit
> 本轮全部改动以**一次本地 commit** 交付，不 push、不改写远程历史。

---

## 一、前置裁决（逐项拍板后才有本轮）

| # | 待决项 | 裁决 | 落地方式 |
|---|---|---|---|
| 1 | D 组开工前本体要不要升版 | **A：不升版** | 领域语义（Class / 属性 / 关系 / 公理 / 事件 / 规约）在 V2.0 本体与建模 §6~§8 已齐备；缺的只是**部署时可调的运维级取值**，不进本体 |
| 2 | 三个服务先做哪个 | **A：先 `config-service`** | 已闭环（`README-Step3续-config-service领域层交付说明.md`） |
| 3 | D 组剩两个先做哪个 | **A：先 `file-service`（本轮）** | 三处留白与 `configKey` 完全同构，用来验证「策略注入模式可复用」；把 Audit 的防递归语义留到最后一轮单独拍板 |

**裁决 1 的 File 三处留白，本轮全部闭环：**

| 本体留白 | 策略端口（domain 定义形状） | 承载规约 | 具体值去处 |
|---|---|---|---|
| MIME 白名单具体集合 | `Ports.FileTypePolicyPort.isAllowed(MimeType)` | `FileTypeWhitelistSpec`（A12） | Step 4 配置化 |
| 文件大小上限 / `capabilityQuota` 配额键名 / Tenant 快照 | `Ports.FileQuotaPort.maxFileSizeBytes(tenantId, bizModule)` | `FileSizeLimitSpec`（A12） | Step 4 **ACL 适配器** |
| `storageKey` 含租户前缀的**具体格式** | `Ports.StorageKeyPolicyPort.isTenantPrefixCompliant(objectKey, tenantId)` | `StorageKeyTenantPrefixSpec`（A1/A15） | Step 4 配置化 |

> **刻意没把 `bizModule` 取值集合算作第四处留白**：本体未要求它是受控枚举，
> 按自由非空字符串处理，登记为 Q3；若 Step 4 需要约束，按同一模式补一个端口即可。
>
> 三个端口都是**部署级策略供给端口**，不是跨上下文 ACL（不引用任何其它上下文类型）。
> 唯一涉及跨上下文的数据（Tenant 套餐配额快照）被 `FileQuotaPort` 完全封装在实现侧，
> domain 只看一个 `long`，因此 `file-service` 的跨上下文 import 为 0。

---

## 二、交付清单

| 层 | 文件 | 内容 |
|---|---|---|
| `pom.xml` × 2 | 父 POM 追加 `file-service` module；模块 POM | 只依赖 `common-domain`，版本随 `2.4.0-SNAPSHOT` |
| `model/shared` | `FileId` | 实体 ID（继承 `EntityId`），对应本体 `fileId` |
| | `MimeType` | 不可变值对象；**只做非空 / 无空白校验**，零白名单 |
| | `FileSize` | 不可变值对象；只拒绝负值，零业务上限常量 |
| | `StorageKey` | `bucket + objectKey`；禁止路径穿越 `..` 与前导 `/`；**不含前缀模板** |
| `model` | **`FileResource`** | 聚合根：本体 8 属性（`fileId` 在基类）+ 1 个 `deleted` 标记；`create` / `markDeleted` / `restore` |
| `event` | `FileEvents` | **仅 `FileUploaded` / `FileDeleted` 两类**（建模 §6 / 事件总表第 11 组），零新增事件 |
| `service` | `FileTypeWhitelistSpec` | A12 类型白名单；建模具名规约，判定委托策略端口 |
| | `FileSizeLimitSpec` | A12 大小上限；建模具名规约，配额来自注入端口 |
| | `PlatformDomainFileSpec` | A15 + A1 平台域 / 跨租户隔离（建模 §6 不变量） |
| | `StorageKeyTenantPrefixSpec` | A1/A15 `storageKey` 含租户前缀（建模 §6 不变量） |
| | `Ports` | 3 个部署级策略端口 |
| `repository` | `FileRepositories` | `findByTenantAndBiz(tenantId, bizModule)`；继承 `findById` / `save`；**无 delete** |
| `test` | `FileDomainSmokeTest` | **192 项断言**，纯 `main`，不依赖 JUnit / Spring |

> 规约数为 4 而非 2：建模 §6 具名规约只有 `FileTypeWhitelistSpec` / `FileSizeLimitSpec` 两个，
> 另两条「A15 平台域隔离」「storageKey 含租户前缀」是**不变量**，按 `config-service`
> 的同款做法落成规约承载，避免把业务校验散落在聚合方法里。

---

## 三、写死的禁令（裁决 1 复用的落地，已用测试钉住）

> 裁决 1 采纳 A 的最大风险是「后续有人把具体值硬编码进 domain，从而绕过本体」。
> 本轮把禁令写进交付说明并用反射断言锁死，违反即测试失败。

1. **禁止硬编码 MIME 白名单 / 大小上限 / 配额键名 / 前缀模板**。
   测试断言聚合、4 个值对象、4 个规约、2 个事件类**都无 `Collection` / `Map` 字段**；
   `MimeType` 无静态集合常量、`FileSize` 无静态上限常量、`StorageKey` 无静态前缀模板常量。
   「换策略即换行为」用 3 组不同策略（白名单、上限、两种前缀模板）逐项验证。
2. **禁止给 `FileResource` 补本体之外的字段**。声明字段恰好 8 个 =
   7 个本体属性（`fileId` 在基类）+ 1 个 `deleted`；反射逐名比对字段集合。
   `deleted` 是 A12「逻辑删除」的**实现状态**，与本体 A7「物理删除沿用 `deleted` 布尔标记」
   同款口径，不是新增领域概念。
3. **禁止臆造未定义的业务能力**：`changeName` / `changeStorageKey` / `changeTenant` /
   `changeMimeType` / `delete` / `purge` / `enable` / `disable` / `restoreDeleted` /
   `setDeleted` / `markUploaded` / `upload` / `setStatus` 共 13 个方法逐项断言不存在。
4. **禁止新增领域事件**：`FileEvents` 只有 2 个 record；载荷键数、身份字段恒空均有断言。
5. **禁止仓储提供物理删除 / 恢复契约**：`FileResourceRepository` 只多一个
   `findByTenantAndBiz`；物理清理由 `FileDeleted` 事件在 Step 4 异步驱动。
6. **禁止把配额组合规则写进 domain**：见 §四②。

源码扫描佐证：`file-service/src/main/java` 中 `Map.of` 只出现 2 次（两个事件的 `payload()` 构造），
`Set.of` / `List.of` **0 次**；无任何具体 MIME 值或上限常量。

---

## 四、五个架构判断（有主张的默认执行，均留痕）

### ① 属性严格同源本体，一个不多

本体 §3 `FileResource` 是 `fileId / tenantId / fileName / storageKey / mimeType / fileSize /
bizModule / uploadedBy` 八个属性。建模类图额外写了 `markDeleted()`，A12 要求「逻辑删除」，
故只加 `deleted` 布尔标记；没有 `status` / `effectiveStatus` / `version` 等臆造状态。

`fileName` / `bizModule` / `uploadedBy` 采用「`String` + 聚合内非空自检」，
与 `config-service` 的 `description` 同款，不为凑值对象数量造无语义的包装类。

### ② 配额端口直接返回**最终允许上限** —— 正面绕开 C 组快照时效

建模 §6 明确「`FileSizeLimitSpec` 配额来自 Tenant 快照」。若把配额快照、键名、全局上限
分别暴露给 domain，就必然要在 domain 里选一种**组合规则**（取 min？覆盖？白名单豁免？）——
本体一个字都没定义，选哪种都是「自行假设业务规则」；而**快照的时效 / 刷新策略正是 C 组待办**，
在 Step 3 提前裁决会把运行时决策拖进领域层。

处理：`FileQuotaPort.maxFileSizeBytes(tenantId, bizModule)` 直接返回最终上限，
键名解析、全局上限、Tenant 快照读取与组合规则**全部收敛在 Step 4 的 ACL 适配器**；
domain 只剩 `fileSize <= max` 这一条 A12 比较。端口返回负值视为策略配置错误，
`fail-closed` 一律拒绝。测试用「按 (tenantId, bizModule) 变化」的假快照验证了形状，
同时断言负配额下连最小合法值 1 字节也被拒。

> **【V2.7 / A23 口径刷新】** 本规约只管 **C15 侧配额上界**；`fileSize > 0` 的本体下界
> 由 `FileSize` 值对象构造期保证（A23 款 1，`0` 字节空文件按 A12 拒绝），二者正交。
> 原「连 0 字节也被拒」的断言已改为 1 字节——0 在新值域下根本无法构造 `FileSize`。
> 本轮 `FileSizeLimitSpec` **逻辑零改动**，仅刷新口径注释。

> 这是本轮与 C 组的**唯一接触点**，且被隔离在端口之外：没有新增待办、没有提前拍板。

### ③ A15/A1 域隔离三分支，且明确「管理侧 vs 异步清理」边界

`PlatformDomainFileSpec.assertAccessible(requester, owner)`：
平台域 → 真实租户文件抛 `A15`；真实租户 → 平台域文件抛 `A15`；
两个不同真实租户抛 `A1`；同域放行。

刻意注明：订阅 `FileDeleted` 的异步物理清理属 infrastructure 内部行为，
**不经过请求方域鉴权**——否则会凭空造出「清理器无法删除租户文件」的规则
（与 config 的「A10 解析侧不受 A15 约束」是同一种分治）。

### ④ 逻辑删除取幂等，但域校验不省

D 组交付当时按「单向终态幂等」实现：已删除时直接返回、不再发事件，避免重复
`FileDeleted` 触发重复物理清理（与 A7 组织停用同款口径，但 A7 并未覆盖文件，
故当时登记为 Q1 待拍板）。**V2.6 / A22 已把该语义正式确立为跨上下文通则**：
目标状态未变的写命令不改写状态、不递增 `version`、不产生领域事件；
本聚合代码逻辑因此**零改动**，仅刷新口径注释。

即便走幂等分支，`assertAccessible` 仍照常执行（A22 明文要求前置校验不得跳过），
避免删除接口被用作跨租户探测。V2.6 新增断言钉住「已删除后跨租户调用仍抛 A1」。

### ⑤ 事件载荷：`FileDeleted` 必须带 storageKey 两段，`FileUploaded` 不带

`FileDeleted` 的订阅方是存储清理，缺 `bucket / objectKey` 就无从定位对象，
故这两段是**事件契约的必要字段**（不是敏感信息，A12 只存元数据）。
`FileUploaded` 载荷只含 6 个本体属性，不含二进制、不含 `storageKey`。
两者 `identityId` / `dutyScope` 恒空串（本体 `FileResource` 无操作人 / 三员属性），
A8 所需操作人上下文由 infrastructure 从 trace 补齐（与 config / dict 同款，Step 4 落地）。

---

## 五、本轮登记 / 承接的待确认项（不自行假设业务规则）

| # | 事项 | 现状 | 建议 |
|---|---|---|---|
| Q1 | **重复 `markDeleted` 语义** | ✅ **已裁决方案 B / V2.6 闭环**：A22「写操作幂等与领域事件产生公理」把单向终态幂等正式确立为通则；本聚合代码逻辑零改动，前置校验不跳过（已删除后跨租户仍抛 A1） | 已闭环，见 `../02-本体变更单/11-本体变更单-V2.5至V2.6.md` 与 `README-V2.6-写幂等与事件产生公理交付说明.md` |
| Q2 | **0 字节文件是否允许** | ✅ **已裁决方案 B / V2.7 闭环**：C05 第 1 拍选 B，本体新增 **A23 款 1** 明确 `fileSize > 0`，0 字节空文件为非法值；`FileSize` 构造期按 A12 拒绝，冒烟测试反转并新增 4 条断言 | 见 `../02-本体变更单/12-本体变更单-V2.6至V2.7.md`；**空文件业务禁令不再有策略空间**，C15 配额策略不得放宽该下界 |
| Q3 | **`bizModule` 取值集合 / 命名规范** | 自由非空字符串 | 如需约束按裁决 1 模式补端口，不进本体 |
| Q4 | **`requesterTenantId` 作为调用上下文 / 跨真实租户 A1 兜底** | 本体 `FileResource` 无「操作人」属性，与 config Q3 同款 | 纳入 C 组 Step 4 前置清单 |
| Q5 | **配额键名 / 全局上限 / 组合规则 / Tenant 快照时效** | ✅ **已裁决方案 A / C06 闭环**：三处跨上下文读统一「事件驱动本地快照」，配额侧复用 A21 高优先级通道、由第 6 组 `PackageChanged` 触发重载；**键名 / 全局上限 / 组合规则仍全在 Step 4 ACL 适配器内，domain 不定义**，禁止实时拉取 Tenant 套餐 | 见 `README-C06-ACL快照时效统一策略交付说明.md`；配额一致性窗口属已接受取舍，C15 不得借「运维取值注入」把实时拉取补回来 |

> `config-service` 登记的 Q1 / Q3 / Q4 仍挂 C 组；其 Q1（写入相同 `configValue`）
> 与本文件 Q1 已合并为 **C02**，由 V2.6 / A22 一并闭环。
> 本轮 Q1~Q5 在 D 组交付当时都不是新增本体概念，故当时未升版；若将来 Q2 等需要改本体，
> 再按「本体 → DDD 模型 → 代码」顺序单独走一轮。
>
> **【V2.6 修订注记 · 历史留痕】** Q1 当时的「本体未定义、待拍板、不冒充本体已定义」
> 口径只作历史留痕保留；现行语义一律以 `../01-本体与建模/01-通用后台基础领域本体与限界上下文.md`
> （V2.6 / A22）为准。
>
> **【V2.7 修订注记】** Q2 已由 C05 第 1 拍 **方案 B** 闭环：升本体 V2.7、新增
> **A23 款 1**（`fileSize > 0`），`FileSize` 由 `bytes < 0` 收紧为 `bytes <= 0`，
> 违反仍报 A12、不新增异常码。Q2 当时的「保守放行 0、留 Step 4 拍板」口径只作历史留痕。
> **【C06 修订注记】** Q5 已由 **C06 方案 A** 闭环（快照时效统一为事件驱动本地快照，见
> `02` §第一部分2 条款）；Q3 / Q4 仍挂 C 组。Q5 当时的「纳入 C 组、不在 Step 3 提前裁决」
> 口径只作历史留痕。**本轮不改任何 `.java`、不升本体**；现行值域语义仍以本体 V2.7 / A23 为准，
> 现行快照语义以 `02` §第一部分2 为准。
>
> **【C08 修订注记 · 历史留痕】** **Q4 的「调用上下文」部分已由 C08 方案 A 闭环**：
> 本体 `FileResource` 无「操作人」属性，`requesterTenantId` 现由 application 单一装配点解析为
> `common-domain` 的不可变 `CallContext` 后显式传入 `create` / `markDeleted`；
> A15 / A1 判定只取 `CallContext.requesterTenantId()`，`PlatformDomainFileSpec` 签名刻意不变。
> **Q4 的「跨真实租户 A1 兜底落地层」仍挂 C09，本项未提前裁决**；Q3 仍挂 C15。
> 详见 `README-C08-调用上下文协议交付说明.md`。上方 C06 注记中「Q3 / Q4 仍挂 C 组」一句
> 只作历史留痕，现行口径以本注记与 `09` 台账为准。

---

## 六、验证结果

```
javac --release 17 -Xlint:all   main 181 文件 → 297 class   0 error / 0 warning
                                test   8 文件 →  25 class   0 error / 0 warning
八套冒烟测试合计 891 项断言全部通过：
  DomainSmokeTest              21 项 ✓（基线未回归）
  LayeredSmokeTest             37 项 ✓（基线未回归）
  PermissionDomainSmokeTest    64 项 ✓（基线未回归）
  TenantDomainSmokeTest        79 项 ✓（基线未回归）
  OrgDomainSmokeTest          173 项 ✓（基线未回归）
  DictDomainSmokeTest         138 项 ✓（基线未回归）
  ConfigDomainSmokeTest       187 项 ✓（基线未回归）
  FileDomainSmokeTest         192 项 ✓（本轮新增）
mvn -q -DskipTests compile → EXIT=0（9 POM / 8 模块）
源码扫描：框架 import 0 / 跨上下文 import 0 / 外部 import 0 / 2.3.0 POM 残留 0 / 2.4.0 POM 9
```

`FileDomainSmokeTest` 的 192 项分布（约）：值对象 ~40、裁决 1 策略注入 ~30、
A15/A1 域隔离 ~25、A12 类型与大小 ~15、聚合创建 / 重建 ~15、逻辑删除 ~15、
事件契约 ~20、零硬编码与无臆造方法 ~25、仓储契约 ~5。

硬证据包括：反射确认聚合**只有 8 个字段且逐名同源本体**、值对象与规约**无集合类型字段**、
13 个臆造方法**全部不存在**、事件 payload 键数精确且不含二进制 / 配置值、
删除事件**必带 `bucket` / `objectKey`**、幂等删除**不发重复事件**。

---

## 七、剩余待办与下一项

| 组 | 内容 | 状态 |
|---|---|---|
| C | Step 4 前置：独立 Outbox、A16 `identityIdOf(userId)` 映射、Saga 幂等、`DomainRuleViolation → HTTP` 映射、查询侧收敛 5 参 `moveSubtree`、config Q3/Q4、**file Q3/Q4**（Q1 已由 V2.6 / A22 闭环、Q2 已由 V2.7 / A23 款 1 闭环、**Q5 与 `hasMembers` / ACL 快照时效已由 C06 方案 A 闭环**） | ⏳ Step 4 前 |
| C′ | R1 第③项「禁止向有效停用分支挂载新成员」 | ⏳ Step 4 |
| D | `config-service` / `file-service` ✅ 已闭环、`audit-service` ✅ 已闭环 | ✅ **D 组已全部闭环** |
| E | 历史留痕清理（非真实待办） | ⏳ |
| — | GitHub 推送（待办清零 + 写权限） | ⏸ 未执行 |

13 处历史 README / 变更单中的 D 组待办表述已随后续交付同步刷新；D 组最终全部闭环。

后续已按「一项一项来」拍板 `audit-service` 的 **`AuditLogAccessed` 防递归口径 = A：终止型事实**
（见 `README-Step3续-audit-service领域层交付说明.md`）；A17 `requesterDuty` 口径仍顺延 C 组，
**写幂等口径已由用户拍板方案 B 并在 V2.6 / A22 闭环**、**值域口径已由用户三拍裁决
B+B+A 在 V2.7 / A23 闭环**（Q2 由「保守放行 0」收紧为「0 字节空文件非法」，未在 Step 3 提前裁决）。
**D 组至此全部闭环**。
