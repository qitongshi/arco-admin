# Step 4 前置 —— C 组待办台账（本体 V2.8 / Step 3 收官）

> 生成时间：2026-11-29（C08 刷新）
> 触发：第 5 项决策用户选 **A（进入 Step 4，先清 C 组）**，暂不走 B（补 7 服务三层贯通）与 C（直接落运行时骨架）。
> 性质：**只读盘查 + 收敛登记 + 逐项裁决状态跟踪**。台账本身不含业务裁决；每项裁决另走「本体 → DDD 模型 → 代码」并出变更单。
> 权威声明：本台账是 C / C′ 组待办的**唯一权威清单**；散落在历史交付说明 / 变更单中的 C 组行均为**来源留痕**，不重复维护、不再逐份刷新，避免待办扫描误命中。
> 当前基线：本轮（C08）交付前 `HEAD=e5c1485`，领先 `origin/main` 21 个提交，**未 push**。
> **进度（C10 刷新）：19 项中 C01~C10 全部闭环 —— C01（V2.5 / B）、C02（V2.6 / B）、C03（方案 B）、C04（方案 A）、C05（V2.7 / B+B+A）、C06（方案 A）、C07（V2.8 / A+A）、C08（方案 A + 子决策 1 A）、C09（方案 A）、C10（方案 A）。L0 五项全清零、L1 五项全清零；L2 九项（C11~C19）为已裁决 Step 4 实现清单，按口径批量执行、不再逐项问。C 组裁决全部清零。**

---

## 一、C 组从哪来（合并去重）

C 组并非单一清单，而是「Step 4 前置依赖」在历次交付中逐条登记、又被顺延多次的集合：

| 来源 | 登记内容 |
|---|---|
| `backend/README-Step3续-三层交付说明.md` §六 | 12 项生产适配器替换点；§三 异常→HTTP 映射表 |
| `backend/README-Step3续-tenant-service领域层交付说明.md` §五 | 独立 Outbox、Saga 补偿顺序与幂等、A16 `identityIdOf` |
| `backend/README-Step3续-permission-service领域层交付说明.md` §五 | A16 判定主体、`DutyConflictRejected` 独立发布、三员矩阵细粒度约束（**A16 映射落点已由 C07 / V2.8 闭环**，本行只作来源留痕） |
| `backend/README-Step3续-org-service领域层交付说明.md` §五 | `OrgReferencePort.hasMembers` 快照时效（**已由 C06 方案 A 闭环**，本行只作来源留痕） |
| `backend/README-Step3续-dict-service领域层交付说明.md` §四 | `isReferenced` 必须走 OHS 开放接口，**不得**改事件快照（已裁决，属约束非待办） |
| `backend/README-Step3续-config-service领域层交付说明.md` §五 | Q1~Q4（幂等 / 租户归属 / 隔离落地层 / configKey 目录）；**Q1 已由 V2.6 / A22 闭环、Q2 已由 C04 方案 A 闭环、C04 移交的 `ConfigChanged.tenantId` 错配风险已由 C08 闭环**（Q3 的 A1 兜底仍属 C09） |
| `backend/README-Step3续-file-service领域层交付说明.md` §五 | Q1~Q5（幂等 / 0 字节 / bizModule / 调用上下文 / 配额与快照）；**Q1 已由 V2.6、Q2 已由 C05 / V2.7、Q5 已由 C06 方案 A、Q4 的调用上下文部分已由 C08 闭环**（Q4 的 A1 兜底仍属 C09） |
| `backend/README-Step3续-audit-service领域层交付说明.md` §五 | Q1~Q7（A17×A15 / 文档口径 / 调用上下文 / 值域 / 只读投影 / 审计术语 / costMs）；**Q1 已由 V2.5、Q2 已由 C03、Q7 已由 C05 / V2.7、Q3 已由 C08 闭环** |
| `07-本体变更单-V2.2至V2.3.md` §八、`README-V2.3` §四 | A20 的 `DomainRuleViolation → HTTP` 统一（本阶段仍为 400 `DOMAIN_A20`） |
| `08-本体变更单-V2.3至V2.4.md` §七、`README-V2.4` §五 | C 组汇总行；C′：R1 第③项由 Step 4 Auth ACL 落地；查询侧收敛到 5 参重载 |
| `10-本体变更单-V2.4至V2.5.md` | C01 方案 B 的完整裁决与逐层影响矩阵 |
| `11-本体变更单-V2.5至V2.6.md` | C02 方案 B 的完整裁决与逐层影响矩阵（新增 A22） |
| `backend/README-C03-终止型事实移出事件总表交付说明.md` | C03 方案 B 的完整裁决与逐层影响矩阵（本体 / 代码零改动） |
| `backend/README-C04-租户归属不落聚合交付说明.md` | C04 方案 A 的完整裁决与逐层影响矩阵（本体 / 代码零改动、不升版）；**事件分区代价已由 C08 闭环并加修订注记** |
| `12-本体变更单-V2.6至V2.7.md` | C05 三拍 `B + B + A` 的完整裁决、A23 精确条文、OWL 增量与逐层影响矩阵 |
| `backend/README-V2.7-数值值域公理交付说明.md` | C05 / V2.7 的条文、两处代码落点、验证结果与「不动清单」 |
| `backend/README-C05-数值值域裁决交付说明.md` | C05 三拍决策链、各拍取舍与倾向被否决留痕、L0 清零、纪律核对 |
| `backend/README-C06-ACL快照时效统一策略交付说明.md` | C06 方案 A 的完整裁决、三方案取舍、三个刻意不改动、逐层影响矩阵、已接受代价与不得回退红线（本体 / 代码零改动） |
| `13-本体变更单-V2.7至V2.8.md` | C07 两拍 `A + A` 的完整裁决、A16 补充款精确条文、OWL 增量、空集方向辨析、与 C06 边界、逐层影响矩阵 |
| `backend/README-V2.8-A16映射不可用fail-closed交付说明.md` | C07 / V2.8 的条文、代码落点（domain 逻辑零改动）、验证结果（1143 项断言）与红线 |
| `backend/README-C07-identityId映射落点裁决交付说明.md` | C07 两拍决策链、各拍取舍、两拍均采纳倾向、成本披露与纪律核对 |
| `backend/README-C08-调用上下文协议交付说明.md` | C08 主方向 A + 子决策 1 A 的完整裁决链、三方案取舍、分叉项处置与授权留痕、`CallContext` 定性、逐层影响矩阵、刻意不动清单、C04 错配闭环、验证结果（1215 项断言）与已接受代价 |

去重后共 **19 项**，按「是否需要用户拍板」分三层：

| 层 | 含义 | 项数 | 处置方式 |
|---|---|---|---|
| **L0** | 本体 / 业务语义疑问，改了会影响领域行为或需升本体 | 5（**5 已闭环 / 全清零**） | **逐项拍板**（项目规则：边界模糊业务优先提出本体公理疑问，不自行假设）；本层已清空 |
| **L1** | 跨上下文统一机制，一个决策解多处 | 5（**5 已闭环 / 全清零**） | **逐项拍板**（技术取舍，给利弊与倾向）；C06 / C07 / C08 / C09 / C10 已全部闭环 |
| **L2** | 已有裁决口径的 Step 4 实现清单 | 9 | 按已裁决架构主张执行，**不再逐项问** |

---

## 二、L0 · 本体 / 业务语义裁决（5 项：C01~C05 ✅ 全部闭环 / L0 清零）

| 编号 | 事项 | 来源 | 状态 / 为何必须先拍板 |
|---|---|---|---|
| **C01** | **A17 与 A15 的张力**：A17「平台审计员读全平台」vs A15「PLATFORM 域成员不得访问任何真实租户业务数据」 | audit Q1 | ✅ **V2.5 闭环（方案 B / A15 优先）**：A15 补限定词、A17 收紧为「平台审计员仅读 PLATFORM 哨兵域自身日志」；`AuditReadPermissionSpec` 与冒烟测试同步收紧。详见 `10-本体变更单-V2.4至V2.5.md` |
| **C02** | **写操作幂等口径**：`configValue` 重复写是否发事件、`markDeleted` 重复调用是否算新事实 | config Q1 + file Q1（合并） | ✅ **V2.6 闭环（方案 B / 值未变即幂等、不发事件）**：新增 **A22**「写操作幂等与领域事件产生公理」，升 V2.6；`changeValue` / `changeDescription` 在前置校验后同值早退（不改状态 / 不递增 `version` / 不发事件，前置校验不跳过）；`FileResource.markDeleted` 逻辑零改动、仅刷新口径。详见 `11-本体变更单-V2.5至V2.6.md` |
| **C03** | **「终止型事实」在事件总表的文档口径**：第 13 组仍写「异步 / 幂等 是」，但 `AuditLogAccessed` 已裁决为不实现 `DomainEvent`、不广播、不进 Outbox | audit Q2 | ✅ **方案 B 闭环（建模文档级修订）**：`AuditLogAccessed` 移出事件总表（收敛为第 1~12 组），新增「终止型事实（非领域事件）」小节并给出编号映射；§7 不变量行 / 领域事件行、上下文交互图、实现约定第 6 条同步刷新。**本体仍 V2.6 / A1~A22 零改动，代码零改动**，详见 `backend/README-C03-终止型事实移出事件总表交付说明.md` |
| **C04** | **`SystemConfig` 是否持久化租户归属**：本体无 `tenantId` 属性，现靠查询上下文承载 | config Q2 | ✅ **方案 A 闭环（文档级裁决 + 口径明文化）**：**不持久化**，维持本体 §3 六属性；租户维度正式定性为「查询 / 事件 / 存储上下文」，不得反向补为聚合字段。`02` §8 新增「租户归属不落聚合」条款，config 交付说明 §三禁令 2 / §四① / Q2 升格为正式裁决口径；唯一性与 A1 兜底移交 C08 / C09。**本体 / 代码 / POM 零改动、不升版、不出变更单、不新增待办**；其中 `ConfigChanged.tenantId` 错配风险已由 **C08** 闭环，详见 `backend/README-C04-租户归属不落聚合交付说明.md` |
| **C05** | **值域边界**：0 字节文件是否允许；`costMs` 未知耗时是否允许 -1 哨兵 | file Q2 + audit Q7（合并） | ✅ **V2.7 闭环（三拍 `B + B + A`）**：主方向 **B**（升 V2.7 写入本体，否决助手倾向 A 与 C）；第 1 拍 **B**（`fileSize > 0`，0 字节空文件为非法值，否决助手倾向 C）；第 2 拍 **A**（`costMs ∈ {-1} ∪ [0,+∞)`，`-1` = 未知 / 未采集哨兵）。新增 **A23**（数值值域公理，两款）：`FileSize` 构造期按 A12 拒 `<= 0`；`OperationLog.requireValidCostMs` 放行 `-1`、拒 `< -1` 按 A8；`-1` 不得参与耗时聚合 / P99 / 排序 / 告警阈值计算。**异常码沿用 A12 / A8、不新增**；与 C15 运维取值边界已划清。**L0 五项全清零**。详见 `12-本体变更单-V2.6至V2.7.md`、`backend/README-C05-数值值域裁决交付说明.md` |

> **C05 拆两拍的原因**：主方向 B 要求本体条文填具体取值，会分叉出两个从未裁决的业务规则；按「不自行假设业务规则 / 一项一项来」，取值必须逐拍等用户拍板，三拍合并为一次 V2.7 交付、一次提交。

---

## 三、L1 · 跨上下文统一机制（5 项：C06 / C07 / C08 / C09 / C10 ✅ 全部闭环 / L1 清零）

| 编号 | 事项 | 来源 | 影响面 |
|---|---|---|---|
| **C06** | **ACL 快照时效统一策略**：`OrgReferencePort.hasMembers` 快照、`TenantStatusPort` 本地快照、file 配额快照用同一套刷新口径 | org §五3 / tenant §五1 / file Q5 / V2.3 §八 | ✅ **方案 A 闭环（建模文档级技术机制统一）**：三处跨上下文读统一「事件驱动本地快照」，复用 A21 高优先级通道（partition key = `tenantId` + 失败重试 + 死信告警 + `eventId` SETNX 幂等），**禁止下游主动拉取补偿、禁止在 domain 前置校验里实时 Feign 复核**；字典 `isReferenced` 的 OHS 实时查为**唯一已裁决例外**。事件源均为既有事件（第 3 组 `MemberJoined`/`MemberLeft`、第 6 组 Tenant 4 事件 + `PackageChanged`），**零新增事件 / 零载荷变更 / 事件总表仍 1~12 组**。`02` §第一部分2 新增正式条款、实现约定补第 7 条、事件总表第 3 / 6 组订阅方补 Org / File、决策记录与风险第 12 条同步；org / tenant / file 三份交付说明刷新。**用户否决助手倾向 B**（分层混合）与 C（一律实时 OHS）；A7 禁删与配额的一致性窗口属**已接受取舍**，不得在 ACL 适配器里偷偷加实时复核回退到 B。**本体零改动（仍 V2.7 / A1~A23）、`.java` 零改动、POM 零改动、不升版、不出变更单、不新增待办**，详见 `backend/README-C06-ACL快照时效统一策略交付说明.md` |
| **C07** | **A16 `identityIdOf(userId)` 映射落点**：V2.4 已把互斥判定主体收紧到 `identityId` 并入条文，Step 4 需定 ACL 映射由谁提供 | V2.4 条文 / permission §五2 / tenant §五5 | ✅ **V2.8 闭环（两拍 `A + A`）**：主方向 **A**（沿用 C06 方案 A 的事件驱动本地映射快照，映射源为第 3 组 `MemberJoined` / `MemberLeft` 既有载荷自带的 `userId, identityId`，否决 B OHS 实时查 / C 调用上下文传入）+ 第 2 拍 **A**（映射不可用 ⇒ **fail-closed 拒绝授权**，否决 B 按 `userId` 降级 / C 人工核验升级）。**两拍均采纳助手倾向 A**。因第 2 拍改变了 **A16 的领域行为**（V2.7 零定义），按「本体优先」**升 V2.8、出 `13` 号变更单**，在 **A16 增补款、不占 A24**：映射未命中 / 事件延迟 / 死信 / 历史缺映射 ⇒ 抛既有 `DomainRuleViolation("A16")` 阻断授权，**禁止降级返回 `dutiesOf` 空集**（空集只表示「确实无履职身份」，冲突检测会当作无冲突放行 = 静默 fail-open，漏判跨租户兼任）；拒绝后经既有独立 Outbox 发 `DutyConflictRejected`（空集 `conflictDuties`、载荷不变）。C06 条款统一范围由三处扩为**四处**、事件总表第 3 组订阅方补 Permission、风险补第 13 条。**零新增事件 / 零载荷变更 / 零新增异常码 / 零新增概念 / 不改端口签名 / 不改事件契约 / domain 逻辑零改动**；POM 升 `2.8.0-SNAPSHOT`。详见 `13-本体变更单-V2.7至V2.8.md`、`backend/README-C07-identityId映射落点裁决交付说明.md` |
| **C08** | **调用上下文协议**：`requesterDuty` / `dutyScope` / `requesterTenantId` 从会话态还是 application 显式传入 | audit Q3 / file Q4 / config Q2 移交 | ✅ **方案 A + 子决策 1 A 闭环（建模 + 代码，本体零改动）**：主方向 **A**（统一上下文值对象 + application 单一装配点，采纳助手倾向 A，否决 B「只定文档规约」/ C「隐式上下文」）；子决策 1 **A**（**带完整身份字段** `identityId / userId / username / requesterDuty / dutyScope / requesterTenantId`，**否决助手倾向 B「只带判定最小集」**）；用户随后授权「按你的推荐完成整个方案，别一个一个问了，除非遇到重大问题决策」，故子决策 2 按助手倾向定为 **规约单点判定**，无会话态复用 V2.1 / V2.2 既有空串口径，均不回问。`common-domain` 新增不可变 `CallContext`（**技术载体 / 规约输入，非本体概念**）；`SystemConfig` / `FileResource` 写入口统一接收；`AuditReadContext` 改为组合 `CallContext + targetTenantId` 并保留 7 参便利重载；`PlatformDomain*Spec` 签名刻意不变。**本体仍 V2.8 / A1~A23、不占 A24、不升 V2.9、不出本体变更单、POM 仍 `2.8.0-SNAPSHOT`**；**领域事件 `identityId()` / `dutyScope()` 恒空串 + trace 补齐口径不变**（改事件契约属重大决策，本次刻意不动）；零新增事件 / 载荷字段 / 异常码 / 枚举 / 公理号 / 端口 / 跨上下文与框架 import。**C04 移交的 `ConfigChanged.tenantId` 错配风险在此闭环**：唯一来源为 `CallContext.requesterTenantId()`，无会话态由 `forSystemOperation(dutyScope, targetTenantId)` 显式指定目标租户，禁止取当前登录态隐式兜底。四套冒烟新增 72 条断言。**C09 / C10 仍为待拍板**。详见 `backend/README-C08-调用上下文协议交付说明.md` |
| **C09** | **跨真实租户 A1 兜底落地层**：查询上下文、ACL 适配器还是网关 | config Q3 / file Q4 | ✅ **方案 A 闭环（建模文档级裁决）**：A1 硬隔离最终兜底落 **infrastructure 查询/仓储层**——一切接收 `tenantId` 的仓储查询由统一基类/模板强制注入租户谓词、业务代码无法省略、禁止裸查询绕过（CI 静态扫描）；**否决 B**（ACL 适配器兜底——快照窗口期越权、与 C06「禁止实时复核」冲突）与 **C**（网关兜底——不懂 A15 哨兵 / configKey 唯一性、Feign 可绕过），ACL / 网关只作辅助不作最终兜底。domain 签名与规约职责不变，「哪个真实租户」由查询层兜底，延续 C04「租户归属不落聚合」。建模 `02` §第一部分2 新增正式条款 + 实现约定第 9 条 + 决策记录 C09 行 + 风险第 15 条；config / file 仓储契约加 C09 注记。**本体零改动（仍 V2.8 / A1~A23、不占 A24、不升 V2.9、不出变更单）、domain 签名零改动、零新异常码 / 事件、POM 仍 `2.8.0-SNAPSHOT`**。详见 `backend/README-C09-A1兜底落地层裁决交付说明.md` |
| **C10** | **`DomainRuleViolation → HTTP` 统一映射表**：A20 是否升 409、A18 / A19 / A21 是否同步、8 个上下文各建 `@RestControllerAdvice` 还是共享内核 | V2.3 §八 / 08 §七 / 三层 §三 | ✅ **方案 A 闭环（建模 + interfaces 层代码）**：映射表上提 `common-domain` 的 `DomainErrorMapping`（`HttpError` record + `statusOf`），供 8 服务共享单点复用，auth `ApiErrors` 退为委托门面、`ApiException` 改引用共享类型；**A20 / A21 升 409**（与 A11 / A13 同为状态冲突族，原 default 400），A18 / A19 保持 400；**否决 B**（A20 保 400 留口径不自洽）与 **C**（各建 advice 8 份漂移）。错误码 `DOMAIN_` 前缀与公理编号不变、不新增异常码。建模 `02` §第一部分2 新增正式条款 + 实现约定第 10 条 + 决策记录 C10 行 + 风险第 15 条；`LayeredSmokeTest` 新增 20 条断言。**本体零改动（仍 V2.8 / A1~A23、不占 A24、不出变更单）、POM 仍 `2.8.0-SNAPSHOT`**；A20 / A21 对外 400→409 是已接受的 API 契约变更（当前无前端未上线，成本≈0）。详见 `backend/README-C10-异常HTTP统一映射交付说明.md` |

---

## 四、L2 · Step 4 实现清单（9 项，按已裁决主张执行）

| 编号 | 事项 | 已裁决口径 / 来源 |
|---|---|---|
| **C11** | 独立 Outbox 发布 `TenantInitFailed` / `DutyConflictRejected`（Saga 失败、A16 拒绝时事务回滚会吞掉聚合事件） | tenant §五2 / permission §五3；`AuditLogAccessed` **不广播、不进 Outbox**（D 组裁决 A + C03 方案 B） |
| **C12** | Saga 补偿倒序（履职身份 → 三员角色 → 根组织 → Tenant）+ 补偿幂等 + 到期任务幂等 | tenant §五3 / §五4；`Tenant.isInitFailed()` 已就绪 |
| **C13** | 三员矩阵细粒度约束用策略配置实现，不硬编码 `permKey` 命名 | permission §五4；D 组裁决 1「运维级取值不进本体」 |
| **C14** | 只读查询投影与查询仓储（读写分离，domain 不含查询契约），A17 鉴权复用 `AuditReadPermissionSpec` | audit Q5 |
| **C15** | 运维级取值注入：`configKey` 目录、配额键名 / 全局上限 / 组合规则、`bizModule` 命名、审计术语与值域、字典值域 | config Q4 / file Q3·Q5 / audit Q4·Q6；D 组裁决 1 + 裁决 2。**V2.7 / A23 边界（已划清，非新待办）**：C15 只管运维级、可随部署变化的取值，「审计术语与值域」指 Q4 / Q6 的枚举与术语取值，**不含 Q7 的数值值域**；不得覆盖或放宽 `fileSize > 0` 与 `costMs` 哨兵定义，`FileSizeLimitSpec` 的 `<= max` 上界与 A23 下界正交 |
| **C16** | 查询侧收敛到 5 参 `moveSubtree` / 6 参 `createChild` 重载，使 R1 有效停用判定真正生效 | V2.4 §五；代码已备好重载，**原 4 参 / 5 参签名行为不变**，当前测试仍走旧签名 |
| **C17** | C′：R1 第③项「禁止向有效停用分支挂载新成员」由 Step 4 Auth ACL 落地 | 08 §七；domain 层无成员聚合，V2.4 只定义边界 |
| **C18** | 12 项生产适配器替换：MyBatis-Plus 仓储、Redis 会话 / permVersion、BCrypt、Feign ACL、RocketMQ Outbox、JWT 薄契约、`@Configuration` 装配、`@RestController` | 三层交付说明 §六；接口签名不变、业务代码零改动；**C08 的 application 单一装配点亦在此项落地**（见 `README-C08` §七） |
| **C19** | 全量 Spring Cloud Alibaba 化：Nacos / Sentinel / Seata Saga / Gateway A14 复核链、OpenAPI、MySQL + 达梦 DDL 兼容验证 | 项目五阶段法 Step 4；`README-Step3-领域层交付说明.md` §七；**V2.7 / A23 的 `file_size > 0` / `cost_ms >= -1` CHECK 亦在本项 DDL 落地** |

---

## 五、处置顺序与纪律

1. **顺序**：L0（逐项）→ L1（逐项）→ L2（批量）。按用户「一项一项来」的习惯，每轮只提**一项**决策，给选项、利弊与倾向，等拍板后再动笔。**L0 已全清零、L1 已闭环 5 项全清零（C06 / C07 / C08 / C09 / C10）；C 组裁决层面已无待拍板项，余下 L2 九项（C11~C19）按已裁决口径批量执行，不再逐项问**。
2. **每项裁决仍走「本体 → DDD 模型 → 代码」**：L0 已全部闭环 —— **C01 升 V2.5（A15 优先）、C02 升 V2.6（A22）、C05 升 V2.7（A23）**；**C03 / C04 属文档口径裁决，本体零改动，故不升版、不出本体变更单、不改 `.java`**（C04 结论「不持久化租户归属」，条件式升版路径未触发）。L1 / L2 多为技术取舍或实现清单，**但 C07 第 2 拍「映射不可用 ⇒ fail-closed」改变了 A16 的领域行为，触发了本条预留的升版流程**：已按「本体 → 建模 → 代码」升 **V2.8**、出 `13` 号变更单，**A16 增补款、不占 A24**，A1~A23 序列连续、A24 仍空，下一版新公理仍从 **A24** 顺延。**C06 方案 A 与 C08 方案 A 均为技术机制 / 技术载体裁决，未改任何公理条文**：C06 当时本体仍 V2.7 / A1~A23、`.java` / POM 零改动；**C08 本体仍 V2.8 / A1~A23 零改动、不占 A24、不升 V2.9、不出变更单、POM 零改动**，但**改了三处 domain 入口签名与四套冒烟测试**（`CallContext` 是技术载体，不进本体）。
3. **不改历史留痕**：本台账为唯一权威源，历史文档中的 C 组行不再逐份刷新；确需澄清的只加「历史留痕」注记（如 `04` 变更单的 V2.5 注记、audit 交付说明的 C03 / C08 修订注记、config 交付说明的 C04 / C08 修订注记、file 交付说明的 V2.7 / C06 / C08 修订注记、C04 交付说明的 C08 修订注记、org / tenant / file 交付说明的 C06 修订注记、permission / tenant 交付说明的 C07 修订注记）。`README-V2.3` §八 C 组汇总行按本纪律**保持原状**，不逐份刷新。
4. **提交纪律**：每次变更一次本地 commit；**不 push**。推送条件不变 —— 待办清零 + 解决 GitHub 写权限。
5. **裁决进度（C10 刷新）**：台账建立轮零业务裁决；**C01 `B` / V2.5、C02 `B` / V2.6、C03 `B` / 建模文档修订、C04 `A` / 文档口径裁决、C05 `B + B + A` / V2.7、C06 `A` / 建模文档级技术机制统一、C07 `A + A` / V2.8 升版、C08 `A + A` / 建模 + 代码（本体零改动）、C09 `A` / 建模文档级裁决（A1 兜底落查询/仓储层）、C10 `A` / 建模 + interfaces 代码（共享映射表 + A20 升 409）** 已依次闭环，**L0 五项全清零、L1 五项全清零**；余 **9 项**（L2 / C11~C19）为已裁决 Step 4 实现清单，按口径批量执行。**C07 主方向拍板后单独再问一拍「映射不可用 fail-open 还是 fail-closed」，未自行假设业务规则**；**C08 子决策 1 拍板后用户授权「别一个一个问了，除非遇到重大问题决策」，助手按授权一次性完成，并把「改事件契约」判定为重大决策而刻意规避，未回问**；**C09 / C10 本轮用户要求「一次性确认后都去完成」，但助手仍把两项踩 A1 安全边界 / API 契约的决策点单列利弊与倾向请用户拍板，用户拍 `A/A` 后一次性落地，未自行假设**。C 组裁决层面已全部清零。

---

## 六、组外状态（不在 C 组范围）

| 组 | 内容 | 状态 |
|---|---|---|
| B | `OrgStatus` 值域、组织停用级联语义、`hasMembers` 快照时效 | 前两项 V2.4 已闭环；快照时效已并入 C06 |
| C01 | A17 × A15 张力 | ✅ **V2.5 闭环**（方案 B）；跨租户追溯能力缺失已入册为已接受取舍 |
| C02 | 写操作幂等口径 | ✅ **V2.6 闭环**（方案 B / A22）；重复操作改由 A8 `OperationLog` 留痕 |
| C03 | 终止型事实在事件总表的文档口径 | ✅ **方案 B 闭环**（移出第 13 组，单列小节 + 编号映射；本体 / 代码零改动） |
| C04 | `SystemConfig` 是否持久化租户归属 | ✅ **方案 A 闭环**（不落聚合，租户维度定性为查询 / 事件 / 存储上下文；本体 / 代码零改动、不升版）；事件分区错配风险已由 C08 闭环 |
| C05 | 0 字节文件 / `costMs` 未知耗时值域 | ✅ **V2.7 闭环**（三拍 `B + B + A` / A23 / 本体升版）；**L0 五项全清零**，空文件禁令与 `-1` 哨兵过滤代价已入本体风险表 |
| C06 | ACL 快照时效统一策略 | ✅ **方案 A 闭环**（三处统一事件驱动本地快照；字典 OHS 实时查为唯一例外；A7 / 配额一致性窗口属已接受取舍）；**本体 / 代码 / POM 零改动、不升版** |
| C07 | A16 `identityIdOf(userId)` 映射落点 | ✅ **V2.8 闭环**（两拍 `A + A`；统一范围由三处扩为四处；映射不可用 fail-closed 拒绝授权）；**A16 增补款、不占 A24**；三员授权在快照窗口期被阻断属已接受取舍 |
| C08 | 调用上下文协议 | ✅ **方案 A + 子决策 1 A 闭环**（统一 `CallContext` + application 单一装配点；带完整身份字段；规约单点判定）；**本体零改动 / 不升版 / 不出变更单**，事件恒空串双轨口径登记为风险第 14 条 |
| C09 | 跨真实租户 A1 兜底落地层 | ✅ **方案 A 闭环**（A1 硬隔离兜底落查询/仓储层，强制租户谓词 + 禁裸查询；ACL / 网关只作辅助）；**本体零改动 / domain 签名零改动 / 不出变更单** |
| C10 | `DomainRuleViolation → HTTP` 统一映射表 | ✅ **方案 A 闭环**（共享 `DomainErrorMapping` + A20/A21 升 409；A18/A19 保持 400）；**本体零改动 / 不新增异常码 / 不出变更单**，API 契约变更已接受 |
| D | `config-service` / `file-service` / `audit-service` domain | ✅ 已全部闭环，Step 3 八上下文 domain 收官 |
| E | 历史留痕清理（三层 §八、`03-进度审计报告.md`） | 非真实待办 |
| — | GitHub 推送 | ⏸ 未执行（待办清零 + 写权限） |

---

## 七、验证留痕

- **台账建立轮**（`1886d1b`）：纯文档盘查，未改动任何 `.java` / `pom.xml` / 本体 / 建模文档；只读复核 `OrgTreeService` 4 参 / 5 参重载并存、`AuditLogAccessed` 未实现 `DomainEvent`。
- **V2.5 轮**（C01 闭环）：本体 / 建模 / 规约 / 测试 / 10 个 POM 全量改动，编译与冒烟验证结果见
  `backend/README-V2.5-A17收紧与A15边界交付说明.md` §四与 `10-本体变更单-V2.4至V2.5.md` §五。
- **V2.6 轮**（C02 闭环）：本体 / 建模 / `SystemConfig` / `FileResource` 注释 / 两套冒烟测试 / 10 个 POM 改动，
  编译与九套冒烟验证结果见 `backend/README-V2.6-写幂等与事件产生公理交付说明.md` §四与
  `11-本体变更单-V2.5至V2.6.md` §五；九套冒烟测试合计 **1121** 项断言全过
  （`ConfigDomainSmokeTest` 187 → 206、`FileDomainSmokeTest` 192 → 195）。
- **C03 轮**（终止型事实移出事件总表）：仅改 `02` 建模文档、audit 交付说明、本台账并新建交付说明；
  **本体 01 / 全部 `.java` / 10 个 POM 零改动**。九套冒烟测试合计 1121 项断言全过（回归确认）；
  `javac --release 17 -Xlint:all` main 194 → 313 class、test 9 → 33 class，0 error / 0 warning；
  `mvn -q -DskipTests compile EXIT=0`；事件总表收敛为 **12 组**，`AuditLogAccessed` 行 **0** 处。
  详见 `backend/README-C03-终止型事实移出事件总表交付说明.md` §四。
- **C04 轮**（租户归属不落聚合）：仅改 `02` 建模文档、config 交付说明、本台账并新建交付说明；
  **本体 01 / 全部 `.java` / 10 个 POM 零改动，不升版、不出本体变更单**。九套冒烟测试合计 1121 项断言全过
  （代码零改动，纯回归确认）；`javac --release 17 -Xlint:all` main 194 → 313 class、
  test 9 → 33 class，0 error / 0 warning；`mvn -q -DskipTests compile EXIT=0`；
  `02` §8「租户归属不落聚合」条款 1 处、事件总表仍 **12 组**。详见
  `backend/README-C04-租户归属不落聚合交付说明.md` §四。
- **C05 / V2.7 轮**（数值值域公理）：本体 `01` 升 V2.7 新增 **A23**、新建 `12` 变更单、建模 `02` 升 V2.7；
  `FileSize` / `OperationLog` **两处行为变更**、三份注释口径、两套冒烟测试（195 → 199、208 → 217）、
  10 个 POM 升 `2.7.0-SNAPSHOT`、file / audit 交付说明刷新、新建 `README-V2.7` 与 `README-C05`、重写本台账。
  `javac --release 17 -Xlint:all` main 194 → 313 class、test 9 → 33 class，0 error / 0 warning；
  九套冒烟测试合计 **1134** 项断言全过（1121 → 1134）；`mvn -q -DskipTests compile EXIT=0`；
  本体 `01` / 建模 `02` 均 V2.7 / A1~A23、事件总表仍 **12 组**、零框架 / 跨上下文 import、
  10 个 POM 版本一致且 `2.6.0-SNAPSHOT` 残留 0。详见
  `backend/README-V2.7-数值值域公理交付说明.md` §四与 `12-本体变更单-V2.6至V2.7.md` §五。
- **C06 轮**（ACL 快照时效统一策略 / 方案 A）：建模 `02` 新增 §第一部分2 正式条款、
  实现约定第 7 条、事件总表第 3 / 6 组订阅方、决策记录 C06 行、风险第 12 条；
  org / tenant / file 三份交付说明刷新 ⏳ 行并补 C06 修订注记；新建 `README-C06`、重写本台账。
  **本体 01 / 全部 `.java` / 10 个 POM 零改动，不升版、不出本体变更单**；
  九套冒烟测试合计 **1134** 项断言全过（代码零改动，纯回归确认）；
  `javac --release 17 -Xlint:all` main 194 → 313 class、test 9 → 33 class，0 error / 0 warning；
  `mvn -q -DskipTests compile EXIT=0`；事件总表仍 **12 组**、`02` 仍 V2.7 / A1~A23、
  零框架 / 跨上下文 import。详见 `backend/README-C06-ACL快照时效统一策略交付说明.md` §六。
- **C07 / V2.8 轮**（A16 映射不可用 fail-closed）：本体 `01` 升 V2.8、新建 `13` 变更单、
  建模 `02` 升 V2.8（C06 条款统一范围三处 → 四处、事件总表第 3 组订阅方补 Permission、
  决策记录 C07 行、风险第 13 条）；`Ports.DutyAssignmentPort` 端口契约与三处口径注释刷新、
  permission 冒烟测试新增桩类与 **9 条断言**（64 → 73）、10 个 POM 升 `2.8.0-SNAPSHOT`、
  permission / tenant 交付说明刷新、新建 `README-V2.8` 与 `README-C07`、重写本台账。
  **domain 领域逻辑零改动 / 端口签名零改动 / 事件载荷零改动 / 不新增异常码与公理号**。
  `javac --release 17 -Xlint:all` main 194 → 313 class、test 9 → **34** class（新增桩类），
  0 error / 0 warning；九套冒烟测试合计 **1143** 项断言全过（C06 基线 1134 → 1143）；
  `mvn -q -DskipTests compile EXIT=0`；本体 / 建模均 V2.8 / A1~A23、事件总表仍 **12 组**、
  零框架 / 跨上下文 import、10 个 POM 版本一致且 `2.7.0-SNAPSHOT` 残留 0。详见
  `backend/README-V2.8-A16映射不可用fail-closed交付说明.md` §五与
  `13-本体变更单-V2.7至V2.8.md` §五。
- **C08 轮**（调用上下文协议 / 方案 A + 子决策 1 A）：建模 `02` 新增 §第一部分2 正式条款、
  实现约定第 8 条、决策记录 C08 行、风险第 14 条，§8 C04「事件分区代价」行改为闭环；
  `common-domain` **新建 `CallContext`**；`SystemConfig` / `FileResource` / `AuditReadContext`
  三处入口改造 + 四个规约 / 端口注释刷新；四套冒烟测试适配调用点并新增 **72 条断言**
  （`DomainSmokeTest` 21 → 52、`ConfigDomainSmokeTest` 206 → 222、
  `FileDomainSmokeTest` 199 → 210、`AuditDomainSmokeTest` 217 → 231）；
  audit Q3 / file Q4 / config 交付说明（C04 代价段）/ C04 交付说明各加 C08 修订注记
  （明确 config Q3 与 file Q4 的 A1 兜底仍属 C09）；新建 `README-C08`、重写本台账。
  **本体 01 零改动（仍 V2.8 / A1~A23）、不占 A24 / 不升 V2.9 / 不出变更单、10 个 POM 零改动**。
  `javac --release 17 -Xlint:all` main 195 → **314** class（唯一增量 `CallContext.class`）、
  test 9 → 34 class，0 error / 0 warning；九套冒烟测试合计 **1215** 项断言全过（C07 基线 1143 → 1215）；
  `mvn -q -DskipTests compile EXIT=0`；事件总表仍 **12 组**、`^| 13 |` 0 处、
  事件 `identityId()` / `dutyScope()` 恒空串 6 处不变、`DomainEvent.java` 未修改、
  零框架 / 零跨上下文 import、audit `Ports` 仍 1 个端口、`CallContext` 全仓仅 1 处定义、
  10 个 POM 仍 `2.8.0-SNAPSHOT` 且 `2.7.0-SNAPSHOT` 残留 0。详见
  `backend/README-C08-调用上下文协议交付说明.md` §六。
- **C09 轮**（A1 兜底落地层 / 方案 A）：建模 `02` 新增 §第一部分2 正式条款、实现约定第 9 条、
  决策记录 C09 行、风险第 15 条；config / file 仓储契约加 C09 注记；新建 `README-C09`。
  **本体 01 / 全部 `.java` 行为 / 10 个 POM 零改动（仅两份仓储契约注释），不升版、不出变更单、domain 签名零改动**。
  详见 `backend/README-C09-A1兜底落地层裁决交付说明.md` §六。
- **C10 轮**（异常 → HTTP 统一映射 / 方案 A）：`common-domain` **新建 `DomainErrorMapping`**
  （`HttpError` record + `statusOf`，映射 401/403/409/400 四档，A20 / A21 升 409）；
  auth `ApiErrors` 退为委托门面、`ApiException` 改引用共享类型；建模 `02` 新增 §第一部分2 正式条款、
  实现约定第 10 条、决策记录 C10 行、风险第 15 条；`LayeredSmokeTest` 新增 **20 条断言**
  （37 → 57）；新建 `README-C10`。**本体 01 零改动（仍 V2.8 / A1~A23、不占 A24、不升 V2.9、
  不出变更单）、不新增异常码、10 个 POM 仍 `2.8.0-SNAPSHOT`**。
  `javac --release 17 -Xlint:all` main 314 → **315** class（唯一增量 `DomainErrorMapping.class`）、
  test 9 → 34 class，0 error / 0 warning；九套冒烟测试合计 **1235** 项断言全过（C08 基线 1215 → 1235）；
  `mvn -q -DskipTests compile EXIT=0`；事件总表仍 12 组、零框架 / 零跨上下文 import、
  10 个 POM 版本一致。详见 `backend/README-C10-异常HTTP统一映射交付说明.md` §六。
- 代码基线（Step 3 收官）：`javac --release 17 -Xlint:all` main 194 文件 → 313 class、test 9 文件 → 33 class，
  0 error / 0 warning；九套冒烟测试合计 1094 项断言全过；`mvn compile EXIT=0`（10 POM / 9 模块）；
  零框架 / 跨上下文 / 外部 import；`audit-service` **main** 生产代码中 `implements DomainEvent` 0、
  `registerEvent(` 0（test 内 `StubEvent` 只是不可变守卫夹具，不构成广播路径）。
