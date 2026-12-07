# DDD 建模输出 V3.0 —— 聚合图 + 领域事件清单（单租户）

> 本文从《领域本体 V3.0（单租户）》派生，**不新增本体之外的概念**。
> 所有聚合边界严格由本体约束（**公理 A1~A23；A1/A15/A21 于 V3.0 退役、编号位保留；A16 含「映射不可用即拒绝授权」补充款**）决定；领域事件是跨上下文解耦的手段，同上下文跨聚合用本地事务（已裁决）。
> 本文是 **Step 3 领域层编码**的直接输入。
>
> **注意**：以下 V1.1 ~ V2.8 同步内容为**历史版本记录**，其中租户 / PLATFORM / TENANT / dutyScope 等描述**在 V3.0 已全部删除、不再现行**；现行语义以 V3.0 正文为准。
> 
> V1.1 → V2.0 同步内容：三员管理（双层职责分离）、薄 token / A14 会话持续有效性、邀请入住同步强一致、
> 菜单派生、SELF 语义修正、A3 并集归领域服务、审计 A17 独占读、达梦兼容、事件缺漏补齐、Step 编号回归。
> 变更依据见 `../02-本体变更单/04-本体变更单-V1.1至V2.0.md`。
>
> V2.0 → V2.1 同步内容（字典项状态回流）：`enableItem()` / `DictionaryItem.enable()`、
> `DictionaryItemEnabled` 事件、A18 值域固化 / A19 状态回流、`DictItemStatus` 值域明确、
> `DictChangeType` 补 `ITEM_ENABLED` / `ITEM_UPDATED` / `TYPE_UPDATED`。
> 变更依据见 `../02-本体变更单/05-本体变更单-V2.0至V2.1.md`。
>
> V2.1 → V2.2 同步内容（租户生命周期事件完备性）：新增 `TenantEnabled` / `TenantExpireExtended`
> 两个独立事件；§2 规约与不变量挂 **A21**（Saga 完整性 + 生命周期事件完备性，取代伪编号 `SAGA-INIT`）；
> 上下文映射「租户 ACL 快照唯一通道 = 事件」，取消主动拉取补偿口径；事件总表第 6 组与聚合图同步。
> 变更依据见 `../02-本体变更单/06-本体变更单-V2.1至V2.2.md`。
>
> V2.2 → V2.3 同步内容（**A20 树形结构单父无环公理**）：§3 Menu 与 §4 Org 的「单父树无环 / 物化路径完整性 /
> 子树 rebase 原子性」统一挂 **A20**；`MenuTreeCycleSpec(A20)` / `OrgTreeCycleSpec(A20)` 显式列入规约；
> **根约束分层写死**——组织树每租户唯一根、菜单树允许多个顶级节点；A5 回归「菜单-权限单一来源」本义，
> A1/A15/A7/A6 边界不变。**不新增聚合、实体、事件、枚举**。
> 变更依据见 `../02-本体变更单/07-本体变更单-V2.2至V2.3.md`。
>
> V2.3 → V2.4 同步内容（**组织停用派生有效态 + A16 判定主体收紧**）：§4 Org 补派生只读属性
> `Organization.effectiveStatus`、值对象 `EffectiveOrgStatus`、领域服务 `OrgEffectiveStatusResolver`
> 与 A20「有效停用节点不得挂新子」判定；`OrgStatus` 值域明确 `{ENABLED, DISABLED}` 单向终态；
> A7 的 **R1 仅结构层**边界（不影响 A2/A6/A14）写入不变量；§3 Permission 的 `DutySeparationSpec(A16)`
> 标注判定主体为 `identityId`；事件总表第 9 组标注**零新增事件**、`OrgTreeChanged` 载荷不变。
> **不新增聚合 / 实体 / 事件 / 枚举 / 状态流转方法**。
> 变更依据见 `../02-本体变更单/08-本体变更单-V2.3至V2.4.md`。
>
> V2.4 → V2.5 同步内容（**A17 读范围收紧 / A15 优先**）：§7 `AuditReadPermissionSpec` 条目改为
> 「仅 AUDIT_ADMIN；**平台审计员仅读 `PLATFORM` 哨兵域日志、不得读真实租户日志（A15 优先）**；
> 租户读本租户；SYS_ADMIN / SEC_ADMIN 零读权限」；不变量补「A17 不构成 A15 豁免通道」。
> **不新增聚合 / 实体 / 事件 / 枚举 / 状态流转方法，不新增公理编号**；`AuditReadContext` /
> `AuditQueryService` / `AuditLogAccessed` 契约不变。
> 变更依据见 `../02-本体变更单/10-本体变更单-V2.4至V2.5.md`。
>
> V2.5 → V2.6 同步内容（**A22 写操作幂等与领域事件产生公理**）：§6 File 与 §8 Config 不变量行补
> 「写命令目标值 / 状态未变化 ⇒ 幂等、不发事件、不改 version，前置校验仍完整执行」；
> 事件总表第 11 / 12 组实现约定补 A22 注记。**不新增聚合 / 实体 / 事件 / 枚举 / 状态流转方法**；
> `SystemConfig.changeValue` / `changeDescription` 加同值幂等早退，`FileResource.markDeleted` 逻辑零改动。
> 变更依据见 `../02-本体变更单/11-本体变更单-V2.5至V2.6.md`。
>
> V2.6 → V2.7 同步内容（**A23 数值值域公理 / C05 三拍裁决 B+B+A**）：§3 头部公理号升
> `A1~A23`；§6 File 类图 `+fileSize: long > 0` 与不变量行补**款 1「0 字节空文件非法」**；
> §7 Audit 类图 `+costMs: long ∈ {-1} ∪ [0,+∞)` 与不变量行补**款 2「`-1` = 未知耗时哨兵、
> 不得参与聚合 / P99 / 排序 / 告警阈值」**；决策记录补 C05 行、风险说明补第 11 条。
> **不新增聚合 / 实体 / 事件 / 枚举 / 状态流转方法 / 异常码**（违规沿用 A12 / A8）；
> 事件总表仍第 1~12 组。代码落点仅 `FileSize` / `OperationLog` 两处值域校验与四份注释。
> 变更依据见 `../02-本体变更单/12-本体变更单-V2.6至V2.7.md`。
>
> V2.7 → V2.8 同步内容（**A16 映射不可用 fail-closed 补充款 / C07 两拍 A+A**）：§第一部分2
> 「ACL 快照时效统一策略」条款的**统一范围由三处显式扩为四处**（新增 `DutyAssignmentPort` 的
> `userId → identityId` 映射快照），实现约定第 7 条同步；第三部分事件总表第 3 组订阅方补
> `Permission(映射快照，C07)`；§3 `DutySeparationSpec(A16)` 不变量补补充款；决策记录补 C07 行、
> 风险说明补第 13 条。**A1~A23 序列不变、不占 A24**；事件总表仍 **1~12 组**，
> **零新增事件 / 零载荷变更 / 零新增异常码 / 零新增概念**。代码落点仅
> `Ports.DutyAssignmentPort` 端口契约、四处口径注释与 permission 冒烟测试，**领域逻辑零改动**。
> 变更依据见 `../02-本体变更单/13-本体变更单-V2.7至V2.8.md`。
> 
> **V2.8 → V3.0 同步内容（删除多租户维度）**：删除独立租户上下文及其 7 个领域事件（第 6 组整组移除）；
> 各聚合根 / 实体 / 值对象 / 领域事件的 `tenantId` 载荷全部移除；`dutyScope` 与 `PLATFORM` 哨兵域移除，三员改全局一套；
> 上下文 8 → 7（编号顺延），事件总表 12 → 11 组；C09「跨真实租户 A1 兜底落地层」与 C04「租户归属不落聚合」两节整体退役。
> 变更依据见 `../02-本体变更单/14-本体变更单-V2.8至V3.0.md`。
>
> **C03 文档口径修订（本体 V2.6 不变）**：用户拍板 **方案 B**，把 `AuditLogAccessed` 从
> 「领域事件总表」**移出**（总表收敛为第 1~12 组），单列「终止型事实（非领域事件）」小节；
> §7 Audit 不变量行 / 领域事件行与上下文交互图同步刷新。
> **本体零改动**：公理 A1~A22、概念 / 属性 / 事件 / 枚举一律不变，故本体版本仍 **V2.6**、
> 本文版本号不升；本轮**不改任何 `.java`**、不新增业务规则、不新增待办。
> 裁决依据见 `../04-交付说明/README-C03-终止型事实移出事件总表交付说明.md`。
>
> **C04 文档口径裁决（本体 V2.6 不变）**：用户拍板 **方案 A** —— `SystemConfig`
> **不持久化租户归属**，维持本体 §3 六属性；租户维度正式定性为「查询 / 事件 / 存储上下文」，
> 不是领域属性，不得反向补为聚合字段。§8 新增「租户归属不落聚合」条款，决策记录与风险说明同步刷新。
> **本体零改动**：公理 A1~A22、概念 / 属性 / 关系一律不变，故本体版本仍 **V2.6**、
> 本文版本号不升；本轮**不改任何 `.java`**、不升版、不出本体变更单、不新增业务规则与待办。
> 裁决依据见 `../04-交付说明/README-C04-租户归属不落聚合交付说明.md`。
>
> **C06 建模口径裁决（本体 V2.7 不变）**：用户拍板 **方案 A（全量统一事件快照）** ——
> `TenantStatusPort` / `OrgReferencePort.hasMembers` / `FileQuotaPort` 三处跨上下文读统一走
> 「A21 高优先级事件通道 → 本地快照 → 失败重试 + 死信告警」，domain 端口只读本地快照，
> **禁止为削减一致性窗口而在前置校验里实时 Feign 复核**；字典 `ItemNotReferencedSpec` 的 OHS 实时查
> 是**唯一已裁决例外**。§第一部分2 新增「ACL 快照时效统一策略」条款、第三部分实现约定补第 7 条、
> 事件总表第 3 / 6 组订阅方按方案 A 的落地推论补 Org / File（**不新增事件、不改载荷、总表仍 1~12 组**）；
> 决策记录补 C06 行、风险说明补第 12 条（A7 脏窗口与配额窗口属已接受取舍）。
> **本体零改动**：A1~A23 条文一字未动，A21 只是被采纳为统一模板；C05 已升 V2.7，故本体版本仍 **V2.7**、
> 本文版本号不升；**不改任何 `.java`**、不升 POM、不出本体变更单、不新增待办。
> 裁决依据见 `../04-交付说明/README-C06-ACL快照时效统一策略交付说明.md`。
>
> **C07 建模 + 本体口径裁决（升 V2.8）**：用户**两拍 A + A** —— 主方向 **A**（沿用 C06 方案 A，
> `userId → identityId` 映射由第 3 组 `MemberJoined` / `MemberLeft` 既有载荷驱动本地快照，
> 否决 B OHS 实时查 / C 调用上下文传入）；第 2 拍 **A**（映射不可用 ⇒ **fail-closed 拒绝授权**，
> 否决 B 按 `userId` 降级 / C 人工核验升级）。**两拍均采纳助手倾向 A**。
> 因第 2 拍**改变了 A16 的领域行为**（本体 V2.7 零定义），按「本体优先」升 **V2.8**、
> 出 `13` 号变更单，**在 A16 增补款、不占 A24**；与 C06 的纯文档级裁决不同。
> **禁止把映射不可用降级为 `dutiesOf` 空集**（空集 = 静默 fail-open，会漏判跨租户兼任）；
> `DutyConflictRejected` 沿用既有独立 Outbox 与载荷，不改签名、不改事件契约、不新增异常码。
> 裁决依据见 `../04-交付说明/README-C07-identityId映射落点裁决交付说明.md`。
>
> **C08 建模 + 代码口径裁决（本体 V2.8 不变）**：用户拍板主方向 **A**（统一上下文值对象 + application
> 单一装配点）、子决策 1 **A**（**带完整身份字段**，**否决助手倾向 B「只带判定最小集」**），
> 并授权「按助手推荐完成整个方案，不再逐拍问，除非遇到重大问题决策」；子决策 2 由助手按倾向定为
> **规约单点判定**（`CallContext` 只做结构性自洽与不可变，A1 / A15 / A17 的一致性判定仍单点在各
> domain 规约，application 只解析不判定）。`common-domain` 新增不可变 `CallContext`
> （**技术载体，非本体概念**，与 `AuditReadContext` / `RawRequest` 同款定性）；
> `SystemConfig` / `FileResource` 写入口统一接收它，`AuditReadContext` 改为组合
> `CallContext + targetTenantId`；`PlatformDomain*Spec` 保持裸字符串签名（第二层 fail-closed 防御）。
> **本体零改动**：A1~A23 一字未动、不占 A24、不升 V2.9、不出本体变更单、POM 仍 `2.8.0-SNAPSHOT`；
> **领域事件恒空串 + trace 补齐口径不变**（V2.1 / V2.2 既有登记）；零新增事件 / 载荷字段 /
> 异常码 / 枚举 / 公理号。§第一部分2 新增条款、实现约定补第 8 条、决策记录与风险说明同步。
> 裁决依据见 `../04-交付说明/README-C08-调用上下文协议交付说明.md`。

---

## 第一部分：全局视图

### 1. 事件风暴全景

```mermaid
flowchart LR
  subgraph Auth[身份认证上下文]
    IE[UserIdentity 聚合] -->|IdentityCreated 纯通知| NOTE[审计/欢迎]
    IE -->|IdentityDisabled / PasswordChanged| SESS[会话失效 A14]
    MEM[User 成员聚合] -->|MemberJoined / MemberLeft| PERM
    MEM -->|MemberDutySwitched| SESS
    MEM -->|LoginSucceeded / LoginFailed / UserLocked / UserUnlocked| AUDIT
  end
  subgraph Org[组织上下文]
    O[Organization 聚合] -->|OrgTreeChanged| PERM
  end
  subgraph Perm[权限与RBAC上下文]
    R[Role 聚合 含三员] -->|RolePermissionAssigned / Granted / Revoked| AUTHQ[permVersion INCR 懒失效]
    R -->|DutyConflictRejected| AUDIT
    R -->|DataScopeChanged| DS[DataScopeResolver 快照失效]
  end
  subgraph Dict[字典上下文]
    D[DictionaryType 聚合] -->|DictionaryChanged| FE[前端字典缓存失效]
  end
  subgraph Config[配置上下文]
    C[SystemConfig 聚合] -->|ConfigChanged| ALL
  end
  subgraph File[文件上下文]
    F[FileResource 聚合] -->|FileUploaded / FileDeleted| AUDIT
  end
  AUDIT[审计日志上下文<br/>append-only + A17 独占读]
  AUDIT -.->|AuditLogAccessed：终止型事实(非领域事件，不广播)| AUDIT

  classDef agg fill:#e8f3ff,stroke:#4a90e2
  classDef infra fill:#f5f5f5,stroke:#999
  class IE,MEM,O,R,D,F,C,AUDIT agg
  class ALL,FE,AUTHQ,DS,NOTE,SESS infra
```

### 2. 事务边界总原则（V2.0 修订）

| 场景 | 一致性策略 | 落地 |
|---|---|---|
| 单个聚合内部状态变更 | **强一致**，一个本地事务 | 聚合根方法内校验规约 + 仓储保存 |
| **同一上下文内跨聚合**（创建 UserIdentity → 首次入住创建 User） | **同步强一致，同库本地事务**（裁决 4/5） | 邀请用例在一个事务内建完双聚合；`IdentityCreated` **降级为纯通知**，不承担创建成员职责 |
| 跨上下文的读（登录取权限、数据权限取组织树） | **ACL + 本地快照 + 缓存** | Feign + Redis；成员/组织变更事件高优先级通道 + 失败重试；网关每次请求复核 A14 |
| 审计 | **事件订阅，异步 append-only** | 订阅各上下文事件 + 接口切面双保险；查询侧单独只读服务并实施 A17 |

> **取舍理由（防止被误读为违反 DDD）**：同库同上下文的两个聚合用本地事务不是反模式；领域事件的解耦价值在**跨上下文**，而非把同一库里的两张表拆成异步。此取舍已写进本体风险说明。

#### ACL 快照时效统一策略（C06 / 方案 A；C07 扩为四处，建模层正式条款）

> 上表「跨上下文的读」一行早已把一致性策略定为 **ACL + 本地快照 + 缓存**；C06 方案 A 把其中
> 未逐项列明的 `hasMembers` 与配额快照**显式纳入同一口径**，不是新增策略；**C07 主方向 A 再把
> `userId → identityId` 映射快照纳入**；V3.0 删除租户后 `TenantStatusPort` 退役，统一范围为三处（属已拍裁决的必然推论，不是新裁决）。
> 现行语义以本条款为准。

| 项 | 口径 |
|---|---|
| 统一范围 | **三处**（V3.0 删除租户后 `TenantStatusPort` 退役）：`OrgReferencePort.hasMembers`（A7 禁删前置）、`FileQuotaPort`（配额上界）、**`DutyAssignmentPort` 的 `userId → identityId` 映射快照（A16）**；**均为跨上下文读** |
| 刷新机制 | 一律**事件驱动本地快照**：复用高优先级通道（partition key = `identityId`）+ 失败重试 + 死信告警 + 消费端 `eventId` SETNX 幂等；**禁止下游主动拉取补偿**，**禁止在 domain 前置校验里实时 Feign 复核**（方案 A 否决 B 的核心） |
| 事件源 | 第 3 组 `MemberJoined` / `MemberLeft`（载荷带 `orgId` 按 org 聚合成员数，**并同时带 `userId, identityId` 供映射快照使用**）。**均为既有事件，零新增事件、零载荷变更** |
| domain 边界 | 四个端口签名不变、domain 只读布尔 / `long` / 职责集合；键名解析、全局上限、组合规则、**`userId → identityId` 映射解析**、快照读取与重建**全部留在 infrastructure ACL 适配器**，不进 domain |
| 唯一例外 | 字典 `ItemNotReferencedSpec.isReferenced` **必须走 OHS 开放接口实时查**（已裁决，属约束非待办），不纳入快照口径；C06 / C07 均不改变该结论 |
| **映射不可用（C07 第 2 拍 A）** | `identityIdOf(userId)` 未命中 / 事件延迟 / 死信 / 历史数据缺映射 ⇒ **fail-closed**：ACL 抛既有 `DomainRuleViolation("A16")` **阻断授权**，**禁止降级返回 `dutiesOf` 空集**（空集只表示「确实无履职身份」，冲突检测会当作无冲突放行 = **静默 fail-open**，恰好漏判职责兼任）；application 经既有**独立 Outbox** 发 `DutyConflictRejected`（`conflictDuties` 空集、**载荷字段不变**）。详见本体 §5 A16 补充款与 `../02-本体变更单/13-本体变更单-V2.7至V2.8.md` |
| 已接受代价 | A7 禁删与配额判定存在一致性窗口，属用户拍板 A 时接受的取舍，**不自行补二次确认 / 实时复核**（第 12 条）；C07 的 fail-closed 另带来**三员授权在快照窗口期被阻断**的可用性代价（第 13 条）。二者方向相反但不矛盾：**本条款管刷新机制，A16 补充款管映射不可用时的行为** |
| 本体关系 | C06 阶段 A21 条文一字未改；**C07 第 2 拍改变了 A16 的领域行为，故升 V2.8 并出 `13` 号变更单**；V3.0 删除租户维度，A1/A15/A21 退役。A1~A23 序列不变、编号位保留 |

#### 调用上下文协议（C08 / 方案 A + 子决策 1 A，建模层正式条款）

> 台账 C08 原文：「`requesterDuty` 等身份字段从会话态还是 application
> 显式传入；Step 4 需定唯一注入通道，否则各服务各写一套」；V3.0 删除租户后 `dutyScope` / `requesterTenantId`
> 字段已移除，本项保留统一注入通道结论；audit `Ports.java` 的「刻意不设的端口」与
> `AuditReadPermissionSpec` 的「一致性校验属 C08、本版不提前裁决」亦在此收口。**现行语义以本条款为准。**

| 项 | 口径 |
|---|---|
| 唯一载体 | `common-domain` 的不可变 `CallContext`，**技术载体 / 规约输入，不是本体 Class / 属性 / 关系 / 公理 / 事件**（与 `AuditReadContext` / `RawRequest` / `SanitizedRequest` 同款定性）；字段 `identityId` / `userId` / `username` / `requesterDuty`，**全部字符串协议**，零跨上下文编译依赖、零框架依赖 |
| 唯一装配点 | **application 层**从服务端会话态（`SessionState` / `ActiveDuty` / 薄 token 的 `identityId`，本体 A14）一次性解析并组装；domain **不读会话、不读 ThreadLocal、不开放新端口**（audit `Ports.java`「刻意不设的端口」结论保持）。**C07 的 `userId → identityId` 映射快照仍只服务 Permission 授权链路，装配点不依赖它**：已认证请求的 `identityId` 本就在会话态内，两条链路不互相回退 |
| 一致性校验归属（子决策 2） | **规约单点判定**：`CallContext` 构造只保证字段齐备、非 `null`、不可变与系统态空串口径（**结构性自洽**）；A17 审计读权限一致性**仍单点在** `AuditReadPermissionSpec`，**application 不重复实现、不省略**。两处不是重复代码：一处是输入载体不变量，一处是领域规则 |
| domain 入口 | `SystemConfig.create / changeValue / changeDescription`、`FileResource.create / markDeleted` 一律收 `CallContext`，A10 类型匹配 / A12 逻辑删规约不放松；`AuditReadContext` 改为**组合 `CallContext`**（A17 上下文专用校验不放松） |
| 系统触发场景 | 批量改 / 事件重放无会话态场景由 application 用 `forSystemOperation()` 显式构造，事件契约（`identityId()` 恒空串）**一字不变** |
| 系统 / 后台 / 重放 | 无会话态场景的身份字段沿用 **V2.1 / V2.2 已登记的空串口径**（「A8 追溯由 infrastructure 从 trace 补齐，Step 4 落地」），`forSystemOperation(...)` 只给它一个显式构造入口；**不新增枚举 / 哨兵 / 异常码 / 公理**，不构成新业务规则，故未触发「重大问题决策」回问 |
| 本体关系 | 新增的是技术载体，不是领域语义变化；V3.0 删除租户后字段精简，**本体 V3.0 / A1~A23（A1/A15/A21 退役）、不占 A24** |
| 已接受代价 | `CallContext` 带完整身份字段，但**第 1~11 组领域事件仍恒空串**，A8 追溯在事件侧仍靠 infrastructure trace 补齐；`AuditReadContext`（A17 专用规约输入）与共享 `CallContext`（通用载体）**仍是两个类型**，统一的是**注入通道与来源**，不是类型数量 |

#### 异常 → HTTP 统一映射表（C10 / 方案 A，建模层正式条款）

> 台账 C10 原文：「`DomainRuleViolation → HTTP` 统一映射表：A20 是否升 409、A18 / A19 是否同步、
> 8 个上下文各建 `@RestControllerAdvice` 还是共享内核」。`07` 变更单 §八曾把 A20 登记为
> Step 4 待办（当时仍 400 `DOMAIN_A20`）。用户拍板 **方案 A（共享内核 + A20 升 409）**，
> 否决 B（共享内核但 A20 保 400）与 C（各上下文自建 advice 只改 A20）。**现行语义以本条款为准。**

| 项 | 口径 |
|---|---|
| 唯一映射表 | `common-domain` 的 `DomainErrorMapping`（`HttpError` record + `statusOf(axiom)`），供 **7 个上下文 interfaces 层共享单点复用**；auth 的 `ApiErrors.of()` 退为委托门面、不再自带 switch。杜绝「同一公理在不同服务返回不同状态码」的口径漂移 |
| 四档映射 | **401**：A2 凭证校验失败 / A14 会话失效；**403**：A16 三权分立 / A17 审计独占（A1 跨租户 / A15 平台域已于 V3.0 退役）；**409**：A11 状态机冲突 / A13 唯一性冲突 / **A20 树结构冲突**；**default → 400**：其余（含 A18 字典值域固化 / A19 字典回流 / A5 / A6 / A7 / A8 / A9 / A10 / A12 / A22 / A23） |
| A20 升档理由 | A20（有效停用节点不得挂新子 / 单父无环）本质是「请求与当前资源状态冲突」，与 A11 / A13 同为 409 语义；此前落 default 400 属 V2.3 刻意留待统一裁决的临时态，本项闭环。**A18 / A19 不升档**（字典值域 / 回流属规则非法，非状态冲突） |
| 错误码载荷 | 错误码前缀 `DOMAIN_` + 公理编号不变，仅 HTTP 状态码变化；未知公理与 `null` 一律 400 兜底，保证未来新增公理在未裁决前有安全默认 |
| Step 4 落实 | 各上下文 `@RestControllerAdvice` 统一调用 `DomainErrorMapping.of(e)`，不再各写 switch；`ApiException` 携带其 `HttpError` 直接序列化 |
| 本体关系 | 映射表属 interfaces 层技术内核，非本体概念、不进事件总表；**不新增异常码**；V3.0 删除租户后 A1/A15/A21 映射移除，A1~A23 编号位不变 |
| 已接受代价 | A20 对外状态码由 400 → 409 是 API 契约变更，调用方需同步；仍属 interfaces 层裁决，不改领域行为 |

### 3. 事件信封统一结构

```json
{
  "eventId": "全局唯一（雪花），消费端幂等去重（Redis SETNX 24h）",
  "eventType": "MemberJoined",
  "occurredAt": "ISO-8601",
  "version": 1,
  "aggregateType": "User",
  "aggregateId": "userId",
  "identityId": "身份相关事件必填",
  "traceId": "链路追踪ID",
  "payload": {}
}
```

**RocketMQ 分区策略（V3.0 单租户）**：topic 按上下文划分；高频事件（如 `IdentityCreated`）partition key = `identityId`，避免固定 key 把全部自然人注册串行化；低频事件（Dictionary / Config）用固定 key 保证全局有序。

### 4. DomainEvent 分层归属（P0-5 修复，明确无歧义）

| 内容 | 所在层 | 说明 |
|---|---|---|
| `DomainEvent` 接口 / 基类、事件类型枚举、payload 语义 | **domain** | 领域层只依赖此接口，聚合根 `registerEvent()` 收集 |
| 技术信封（eventId / traceId / 序列化）、Outbox 表与投递器、幂等表、RocketMQ SDK | **infrastructure** | domain 不依赖任何 MQ SDK |
| 事务提交后统一发布 | **application** | 编排发布时机，不写业务规则 |

---

## 第二部分：各上下文聚合图与建模明细

### 1. 身份认证上下文 Auth（双聚合 + 服务端会话）

#### 聚合图

```mermaid
classDiagram
  class UserIdentity {
    <<AggregateRoot>>
    +identityId: IdentityId
    +email: Email
    +mobile: Mobile
    +credential: Credential
    +identityStatus: IdentityStatus
    +changePassword(old, new)
    +resetPassword(new)  %% V3.1 管理性写操作：管理员重置，不校验旧密码
    +changeContact(email, mobile)
    +disable()
  }
  class User {
    <<AggregateRoot>>
    +userId: UserId
    +identityId: IdentityId
    +username: String
    +nickname: String
    +orgId: OrgId
    +userType: NORMAL
    +status: MemberStatus
    +lockedUntil: DateTime
    +createUser(identityId, orgId)
    +changeOrg(orgId)  %% V3.1 管理性写操作：调整所属组织，同值幂等
    +lock(until)
    +unlock()
    +disable()
  }
  class SessionState {
    <<AggregateRoot 服务端>>
    +identityId
    +userId
    +activeDuty: ActiveDuty
    +permKeys: PermKey[]
    +permVersion: long
    +assertValid(A2, A14)
    +switchDuty(duty)
  }
  class Credential {
    <<ValueObject 不可变>>
    +passwordHash
    +verify(raw)
  }
  class ActiveDuty {
    <<ValueObject 不可变>>
    +adminDutyType: AdminDutyType
  }
  class DutySeparationMatrix {
    <<ValueObject 不可变>>
    +isConflict(holder, duty, scope)
  }
  UserIdentity *-- Credential
  User ..> UserIdentity : identityId 仅ID引用
  SessionState *-- ActiveDuty
  SessionState ..> DutySeparationMatrix : 校验
  SessionState ..> User
```

> **V2.0 变更**：①`User.assignRole()` **移除**（P1-8），授权动作唯一归属 Permission 上下文；②新增服务端 `SessionState` 聚合持有 permKeys / activeDuty / permVersion，**薄 token 不携带任何授权信息**（A2/A14）；③删除 V1.1 悬空的 `DataScopeSnapshot`（数据权限快照归 Permission 上下文的 DataScopeResolver）。

#### 聚合明细

| 聚合 | 根 | 值对象 | 不变量 |
|---|---|---|---|
| UserIdentity | UserIdentity | IdentityId、Email、Mobile、Credential、IdentityStatus | email/mobile 至少其一且全局唯一(A13)；passwordHash 绝不出现在 VO/DTO/日志；identity 停用使全部会话失效(A11/A14) |
| User（系统用户） | User | UserId、OrgId、Username、MemberStatus | 必属一个组织；username 全局唯一(A13)；状态流转 A11 |
| SessionState（服务端） | SessionState | ActiveDuty、PermKey | 每次请求 `assertValid()` 复核 A14；`permVersion` 不一致则重算；`switchDuty()` 须换发会话并入审计(A16)；会话不可被客户端伪造 |

#### 领域服务 / 规约 / 仓储契约

- **领域服务**
  - `CredentialVerifier`：凭证 + identityStatus（A2）；
  - `PermissionGrantCollector`（端口在 domain，实现在 infrastructure ACL）：Feign 取 permKey 并集，写服务端会话态；缓存 `permVersion:{userId}` 用 **Redis INCR 单调懒失效**，不建角色→成员反向索引、不做全量清理；
  - `DutySeparationSpec`【V2.0 新增 / V2.4 收紧判定主体 / V2.8 补故障期行为 / V3.0 去双层】：全局静态互斥（3 个自然人）+ 单会话单 ActiveDuty；**互斥判定主体唯一为 `identityId`**，禁止用 `userId` 判定；**`RoleGranted` 前置校验**，冲突则发 `DutyConflictRejected`；
    - **【V2.8 / C07 · A16 补充款】** `identityIdOf(userId)` 映射不可用时，端口实现**必须抛 `DomainRuleViolation("A16")`** 阻断授权，**禁止返回空集**；`dutiesOf` 空集只允许表示「确实无履职身份」（与 `PermissionGrantSpec.activeRoles` 的空集 = fail-closed **方向相反**，照搬即静默 fail-open）。domain **不吞该异常**、逻辑零改动；拒绝后由 application 经独立 Outbox 发 `DutyConflictRejected`（空集 `conflictDuties`、载荷不变）。
  - `SessionValiditySpec`【V2.0 新增】：A14 每次请求复核（identity / 用户 / activeDuty / permVersion）。
- **规约清单**：`IdentityContactUniqueSpec`(A13)、`CredentialValidSpec`、`IdentityActiveSpec`、`MemberActiveSpec`、`LockExpiredSpec`、`UsernameUniqueSpec`(A13)、`DutySeparationSpec`(A16，判定主体 `identityId`)、`SessionValiditySpec`(A14)。
- **仓储接口（domain 层，只定义不实现）**
  - `UserIdentityRepository`：`findByEmail` / `findByMobile` / `findById` / `save`
  - `UserRepository`：`findByIdentityId` / `findByUsername` / `findById` / `save`
  - `SessionStateRepository`：`findByTokenId` / `save` / `invalidateByIdentityId`（A14 会话失效）

#### 领域事件清单

| 事件 | 触发 | payload | 发布者 | 订阅者 / 动作 |
|---|---|---|---|---|
| `IdentityCreated` | 自然人注册/邀请注册成功 | identityId, email?, mobile? | UserIdentity 聚合 | **纯通知**：Audit、欢迎流程（**不再创建成员**） |
| `IdentityDisabled` | 全局停用 | identityId | UserIdentity 聚合 | Auth `invalidateByIdentityId`(A14)；Audit |
| `PasswordChanged` | 改密成功 | identityId（不含 hash） | UserIdentity 聚合 | Auth 强制其他会话下线(A14)；Audit |
| `MemberJoined` | 创建系统用户成功（本地事务内） | userId, identityId, orgId | User 聚合 | Permission 授默认角色；Audit |
| `MemberLeft` | 用户注销（逻辑删） | userId, identityId | User 聚合 | Permission 回收角色；Auth 会话失效；Audit |
| `UserLocked` | 连续失败达阈值 | userId, lockedUntil | User 聚合 | Auth 会话失效；Audit |
| `UserUnlocked`【V2.0 补】 | 锁定到期定时任务 / 手动解锁 | userId | User 聚合 | Audit |
| `LoginSucceeded` / `LoginFailed` | A2 判定结果 | identityId?, userId?, activeDuty?, reason? | 应用服务（事实由领域规约判定） | Audit；风控 |
| `MemberDutySwitched`【V2.0 新增】 | 切换履职身份 | userId, fromDuty, toDuty | SessionState 聚合 | Audit（A16 强制入审计）；permVersion 重算 |

#### 双聚合交互时序（V2.0 修订）

```mermaid
sequenceDiagram
  participant C as 客户端
  participant G as Gateway
  participant AS as Auth应用服务
  participant ID as UserIdentity聚合
  participant UM as User成员聚合
  participant DS as DutySeparationSpec
  participant RP as Permission ACL
  participant SS as SessionState 服务端
  participant MQ as RocketMQ

  Note over C,MQ: 场景A：登录（三段式标识解析 + 薄 token）
  C->>G: POST /auth/login {credential}
  G->>AS: 转发（Sentinel 限流）
  AS->>AS: ① email/mobile→全局查 UserIdentity；username→全局查 User 再反查 identityId
  AS->>ID: ② CredentialVerifier + IdentityActiveSpec
  ID-->>AS: identityId ✓
  AS->>UM: MemberActiveSpec + LockExpiredSpec
  UM-->>AS: ✓
  AS->>DS: ③  DutySeparationSpec 确定合法履职身份集合
  DS-->>AS: 可激活 duties（兼任者需显式选择）
  AS->>RP: 聚合 permKey 并集（Feign + ACL）
  RP-->>AS: permKey[]
  AS->>SS: ④ 写服务端会话态(permKeys, activeDuty, permVersion)
  AS-->>C: ⑤ 薄 token(identityId, userId) 不含权限
  AS->>MQ: LoginSucceeded / LoginFailed

  Note over G,SS: 场景A'：每次请求 A14 复核
  G->>SS: assertValid()：identity/用户/activeDuty/permVersion
  SS-->>G: 有效→放行 / 失效→401 / 版本不一致→重算后放行

  Note over C,MQ: 场景B：邀请入住（同步强一致，本地事务）
  C->>AS: POST /auth/invite {email, orgId}
  AS->>ID: findByEmail
  alt 已存在
    ID-->>AS: identityId
  else 不存在
    AS->>ID: 创建 UserIdentity
    ID->>MQ: IdentityCreated（纯通知）
  end
  AS->>UM: 同事务 createUser(identityId, orgId)
  UM->>MQ: MemberJoined
  AS-->>C: userId（立即可登录）

  Note over C,MQ: 场景C：切换履职身份（换发会话）
  C->>AS: POST /auth/switch-duty
  AS->>UM: 重走 A2 校验
  AS->>DS: DutySeparationSpec（A16）
  AS->>RP: 重新聚合 permKey（新履职）
  AS->>SS: 旧会话失效，写新会话态
  AS-->>C: 换发新 token（旧立即失效）
  AS->>MQ: MemberDutySwitched
```

---

### 3. 权限与 RBAC 上下文 Permission

```mermaid
classDiagram
  class Role {
    <<AggregateRoot>>
    +roleId: RoleId
    +roleKey: RoleKey
    +roleName: String
    +adminDutyType: AdminDutyType
    +builtIn: boolean
    +status: RoleStatus
    +dataScope: DataScopeType
    +dataScopeRule: DataScopeRule
    +permissionIds: PermKey[]
    +assignPermission(permKey)
    +revokePermission(permKey)
    +setDataScope(type, orgIds)
  }
  class DataScopeRule {
    <<Entity>>
    +ruleId
    +scopeType
    +customOrgIds: OrgId[]
  }
  class DutySeparationMatrix {
    <<ValueObject 不可变>>
    +isConflict(holder, duty, scope)
  }
  class Permission {
    <<AggregateRoot>>
    +permissionId
    +permKey: PermKey
    +permType: PermType
  }
  class Menu {
    <<AggregateRoot 派生可见>>
    +menuId
    +parentId
    +permKey?
    +routePath
    +visible
  }
  class PermissionGrantSpec {
    <<DomainService>>
    +collect(userId) PermKey[]
    +has(userId, permKey) boolean
  }
  class DataScopeResolver {
    <<DomainService>>
    +resolve(userId) visibleOrgIds
  }
  Role *-- DataScopeRule
  Role ..> Permission : permKey 聚合内集合
  Role ..> DutySeparationMatrix : A16 校验
  Menu ..> Permission : permKey 展示绑定 A5
  PermissionGrantSpec ..> Role
  DataScopeResolver ..> Role
```

| 聚合 | 根 | 内部实体 | 值对象 | 不变量 |
|---|---|---|---|---|
| Role | Role | DataScopeRule | RoleKey、PermKey、DataScopeType、**AdminDutyType**、**DutySeparationMatrix** | builtIn（含三员角色）禁删/改 key(A7)；CUSTOM 必须有 rule(A6)；**`permissionIds` 在聚合内维护**（P2-5 修复，避免退回贫血模型 + 关联表 CRUD） |
| Permission | Permission | 无 | PermKey、PermType | permKey 全局唯一、格式校验；与 Menu 分离 |
| Menu | Menu | 无 | RoutePath、ComponentPath | **单父树无环（A20，`parentId=null` 即顶级，允许多个顶级节点）**；**角色可见菜单为 derived（A5）**，不存储 Role↔Menu 关系；`permKey 为空 ∧ visible=true → 全员可见` |

#### 领域服务与规约（V2.0 关键修订）

- **`PermissionGrantSpec`**（P1-9 修复）：A3 的权限并集计算与判定**归领域服务**，应用层只编排调用，不得自己拼并集或写 `contains()`；授予前先过 `DutySeparationSpec`(A16)。
- **`DataScopeResolver`**（P0-1 修复）：输入 `userId` → 输出 `visibleOrgIds`。
  - **`SELF = 仅本人（userId 维度）`**；`DEPT` = 主属组织；`DEPT_AND_CHILD` 经 `OrgTreePort`(infrastructure ACL) 按 OrgPath 前缀展开；`CUSTOM` 取 rule.customOrgIds；
  - **无任何规则时按最小权限（仅本人）处理**，禁止收窄到"主属组织"（那是 DEPT 语义，会越权）；
  - 所有数据权限判定必须调用本服务；将来支持用户级覆盖只改此类内部。
- `DataScopeRuleConsistencySpec`、`BuiltInRoleProtectSpec`、`MenuDerivationSpec`(A5 派生规则)、`DutySeparationSpec`(A16)、**`MenuTreeCycleSpec`(A20 菜单单父树防环)**。
- 仓储：`RoleRepository`（`findByRoleKey` / `findByAdminDutyType`）、`PermissionRepository`、`MenuRepository`（`findTree`）。

**领域事件**

| 事件 | 触发 | payload | 订阅者 |
|---|---|---|---|
| `RolePermissionAssigned` | 角色勾选权限 | roleId, permKeys[] | Auth `permVersion` INCR；Audit |
| `RoleGranted` | 授权给用户（**经 DutySeparationSpec 前置校验**） | userId, roleIds[] | Auth INCR permVersion + 会话态重算；Audit |
| `RoleRevoked` | 取消角色 | userId, roleIds[] | 同上（A14 保证撤销零延迟） |
| `DutyConflictRejected`【V2.0 新增】 | A16 互斥校验拒绝 | userId, conflictDuties[] | Audit（安全事件，高优先级）※ V2.4 本体已收紧判定主体为 `identityId`，事件载荷暂沿用 `userId`（不改本轮契约） |
| `DataScopeChanged` | dataScope 变化 | roleId, dataScope, customOrgIds? | DataScopeResolver 快照失效；Audit |
| `PermissionCreated` / `PermissionDeleted` | 权限项维护 | permissionId, permKey | 菜单派生校验；Audit |
| `MenuTreeChanged` | 菜单结构调整 | menuIds[] | 前端菜单缓存失效；Audit（**结构约束归 A20**；结构调整不改变 A3/A5 鉴权口径） |

---

### 4. 组织上下文 Org（V2.4：派生有效态）

```mermaid
classDiagram
  class Organization {
    <<AggregateRoot>>
    +orgId: OrgId
    +parentId: OrgId?
    +orgName: String
    +orgPath: OrgPath
    +status: OrgStatus
    +effectiveStatus: derived
    +createRoot()
    +createChild(parentEffective)
    +moveTo(newParentId)
    +disable()
  }
  class OrgPath {
    <<ValueObject 不可变>>
    +value: "/1/5/12/"
    +contains(other)
    +rebase(oldParentPath, newParentPath)
  }
  class EffectiveOrgStatus {
    <<ValueObject 派生只读>>
    +status: OrgStatus
    +disabledAncestorIds: List~String~
  }
  class OrgEffectiveStatusResolver {
    <<DomainService>>
    +resolve(target, ancestors)
    +assertCanAttachChild(parentEffective)
  }
  Organization *-- OrgPath
  Organization ..> EffectiveOrgStatus
  OrgEffectiveStatusResolver ..> EffectiveOrgStatus
```

| 项 | 内容 |
|---|---|
| 值对象 | OrgPath（物化路径，唯一索引，`LIKE '/1/5/%'` 子树查询；达梦兼容见本体 §第二部分4）；**`EffectiveOrgStatus`（V2.4 派生只读，不落库 / 不发事件 / 不参与状态流转）** |
| 规约 / 领域服务 | **`OrgTreeCycleSpec`(A20 单父树防环 / 唯一根)**、`OrgDeletableSpec`(A7)、**`OrgEffectiveStatusResolver`(A7/A20：祖先链完整性校验 + AND 派生 + R1 结构层前置判定)** |
| 仓储 | `OrganizationRepository`：`findTree` / `findSubtreeByPath` / `findById` / `save`（**子树查询 `LIKE ? ESCAPE '\'`，A20 路径完整性**）；**V2.4 不新增端口**，祖先链由 `findTree` 结果按 `orgPath` 段筛选后传入 Resolver |
| 不变量 | **A20**：单父、无环、唯一根、禁止 `newParent=null` 成为新根、根组织不得移动、`OrgPath` 段合法且 `rebase()` 前缀一致；移动节点 = 改 parentId + 重算子树 orgPath，单事务完成；**有效停用节点不得挂载新子节点、不得作为子树移动目标父节点（V2.4）** |
| **A7 派生规则（V2.4 / V3.0 去租户）** | `effectiveStatus` = 本节点 `status` ∧ 沿 `orgPath` 段顺序全部祖先 `status`（AND）；`orgPath` 段（除末段自身）必须与传入祖先集合逐一对应，否则按**数据损坏**拒绝（A20）。`status` 值域 `{ENABLED, DISABLED}`、单向终态、无 `enable()`、无 `DELETED` 态 |
| **R1 边界（V2.4）** | `effectiveStatus = DISABLED` 只约束 ① 禁止在该分支挂新子组织 ② 树灰显 ③ 禁止挂载新成员（Step 4 Auth ACL）；**不影响 A2 登录 / A6 `DEPT`·`DEPT_AND_CHILD` 数据范围 / A14 会话复核**。停用只改本节点 `status`，**禁止写入子树 `status`**，不发子树事件 |

**领域事件**：`OrgCreated`（含 rootOrgId）、`OrgMoved`、`OrgDisabled`、`OrgTreeChanged`（合并事实，Permission 消费重建快照 → DataScopeResolver 失效）。
**V2.4 零新增事件**：`disable()` 仍发 `OrgDisabled` + `OrgTreeChanged(DISABLED)`，`affectedOrgIds` 仍只含被停用节点；不引入 `OrganizationEnabled`、不扩子树事件、不改载荷语义。

---

### 5. 系统字典上下文 Dictionary

```mermaid
classDiagram
  class DictionaryType {
    <<AggregateRoot>>
    +dictTypeId
    +dictTypeCode: DictCode
    +dictTypeName
    +builtIn: boolean
    +items: DictionaryItem[]
    +addItem(label, value)
    +disableItem(itemId)
    +enableItem(itemId)
  }
  class DictionaryItem {
    <<Entity>>
    +dictItemId
    +itemLabel
    +itemValue: ItemValue
    +sortOrder
    +status: DictItemStatus
  }
  DictionaryType *-- DictionaryItem
```

| 项 | 内容 |
|---|---|
| 聚合边界 | DictionaryType 为根，DictionaryItem 为聚合内实体（1:N 组合），禁止脱离类型直接操作项 |
| 值对象 | DictCode、ItemValue |
| 规约 | `BuiltInDictProtectSpec`(A7)、`ItemNotReferencedSpec`(A9，引用检查**统一走开放接口 ACL**，消除 V1.1 的"或"字歧义)、**`sys_member_status` 与 `sys_identity_status` 必须为两个不同 dictType**（P1-6 修复）、`assertValueDomainImmutable`(**A18** 值域固化)、`enableItem` 状态回流(**A19**) |
| 状态机 | `DictItemStatus ∈ {ENABLED, DISABLED}`，`ENABLED ↔ DISABLED` 双向且幂等（A19）；系统状态字典按 A18 豁免，恒为 `ENABLED` |
| 仓储 | `DictionaryTypeRepository`：`findByCode` / `findAllWithItems` / `save` |

**领域事件**：`DictionaryTypeCreated`、`DictionaryItemAdded` / `DictionaryItemDisabled` / **`DictionaryItemEnabled`**、`DictionaryChanged` → 前端字典缓存失效、Audit。
启用与停用同构**双发**（细粒度事件 + 合并事实 `DictionaryChanged(ITEM_ENABLED)`）；`changeItemPresentation()` → `ITEM_UPDATED`，`rename()` → `TYPE_UPDATED`（修 V2.0 语义错配）。

---

### 6. 文件资源上下文 File

```mermaid
classDiagram
  class FileResource {
    <<AggregateRoot>>
    +fileId
    +fileName
    +storageKey: StorageKey
    +mimeType: MimeType
    +fileSize: long > 0  [A23 款1]
    +uploadedBy: UserId
    +markDeleted()
  }
  class StorageKey {
    <<ValueObject 不可变>>
    +bucket
    +objectKey
  }
  FileResource *-- StorageKey
```

| 项 | 内容 |
|---|---|
| 规约 | `FileTypeWhitelistSpec`、`FileSizeLimitSpec`（配额来自全局上限配置） |
| 仓储 | `FileResourceRepository`：`findById` / `findByBiz` / `save` |
| 不变量 | A12 只存元数据；逻辑删除 + `FileDeleted` 事件驱动异步物理清理；**A22：重复 `markDeleted` 幂等（不发事件 / 不改 version），前置校验不得跳过**；**A23 款 1（V2.7）：`fileSize > 0`，0 字节空文件为本体非法值，`FileSize` 构造期按 A12 拒绝；`FileSizeLimitSpec` 只管 C15 侧上界，二者正交** |

**领域事件**：`FileUploaded`、`FileDeleted` → 存储清理、Audit。

---

### 7. 审计日志上下文 Audit（append-only + A17 独占读）

```mermaid
classDiagram
  class OperationLog {
    <<AggregateRoot>>
    +logId
    +identityId
    +userId
    +module
    +operation
    +request: SanitizedRequest
    +resultStatus
    +costMs: long ∈ {-1} ∪ [0,+∞)  [A23 款2]
    +occurredAt
  }
  class LoginLog {
    <<AggregateRoot>>
    +logId
    +identityId
    +userId
    +activeDuty
    +loginType
    +resultStatus
    +occurredAt
  }
  class SanitizedRequest {
    <<ValueObject 不可变>>
    +脱敏后 URI/参数/IP/UA
  }
  class AuditQueryService {
    <<只读查询服务 A17>>
    +query(requesterDuty, condition)
  }
  OperationLog *-- SanitizedRequest
  AuditQueryService ..> OperationLog
  AuditQueryService ..> LoginLog
```

| 项 | 内容 |
|---|---|
| 规约 | `SanitizationSpec`(A8)、`AppendOnlySpec`(A8：仓储只暴露 append)、**`AuditReadPermissionSpec`(A17 / V3.0 去双层：仅 AUDIT_ADMIN 可读全局审计日志；SYS_ADMIN 与 SEC_ADMIN 零读权限)** |
| 仓储 | `OperationLogRepository.append()`、`LoginLogRepository.append()`；查询走**独立的只读服务**，与写入仓储分离 |
| 不变量 | **审计员读取日志的行为本身也入日志**（`AuditLogAccessed` **终止型事实**，防监守自盗）；不经 MQ 消费、不带 `eventId`，`logId` 唯一约束由 application / infrastructure 保证；登录日志同时记录 identityId + userId + activeDuty；**A23 款 2（V2.7）：`costMs ∈ {-1} ∪ [0,+∞)`，`-1` = 未知 / 未采集哨兵且不得参与耗时聚合 / P99 / 排序 / 告警阈值，`0` = 真实瞬时，`< -1` 按 A8 拒绝；校验唯一落点是 `OperationLog` 私有构造（`create` / `restore` / `appendFromAccess` 共用），`AuditLogAccessed` 不重复校验** |

**领域事件**：本上下文**无发布型领域事件**——`Audit` 在事件总表第 1~11 组中均为订阅方。
`AuditLogAccessed` 是 **终止型事实（非领域事件）**：不实现 `DomainEvent`、不 `registerEvent`、
不进 Outbox、不广播；由 `AuditQueryService` 在 A17 鉴权通过后产生，application 经
`OperationLog.appendFromAccess(fact)` 一步落库即终止。详见第三部分「终止型事实（非领域事件）」小节（C03 / 方案 B）。

---

### 8. 系统配置上下文 Config

```mermaid
classDiagram
  class SystemConfig {
    <<AggregateRoot>>
    +configId
    +configKey: ConfigKey
    +configValue: TypedValue
    +description
  }
  class TypedValue {
    <<ValueObject 不可变>>
    +valueType: STRING/NUMBER/BOOLEAN/JSON
    +parse()
  }
  SystemConfig *-- TypedValue
```

| 项 | 内容 |
|---|---|
| 规约 | `ConfigTypeMatchSpec`(A10 类型匹配) |
| 仓储 | `SystemConfigRepository`：`findByKey` / `findAll` / `save` |
| 不变量 | `DutySeparationMatrix` **不落在 SystemConfig 里**（避免变成可运行时修改的配置），固化为不可变值对象；**A22：写入相同 `configValue` / `description` 幂等（不发 `ConfigChanged` / 不改 version），A10 前置校验仍完整执行** |

**领域事件**：`ConfigChanged` → 各上下文配置快照刷新、Audit。

## 第三部分：领域事件总清单与一致性矩阵（V2.0）

| # | 事件 | 发布上下文 | 同步/异步 | 关键订阅方 | 幂等 |
|---|---|---|---|---|---|
| 1 | IdentityCreated（纯通知） | Auth | 异步 | Audit、欢迎流程（**不创建成员**） | 是 |
| 2 | IdentityDisabled / PasswordChanged | Auth | 异步 | Auth 会话失效(A14)、Audit | 是 |
| 3 | MemberJoined / MemberLeft | Auth | 异步 | Permission 授予/回收角色 + **`userId→identityId` 映射快照（C07 / A16）**、**Org(`hasMembers` 快照，C06)**、Audit | 是 |
| 4 | UserLocked / **UserUnlocked** | Auth | 异步 | Audit、风控 | 是 |
| 5 | LoginSucceeded / LoginFailed / **MemberDutySwitched** | Auth | 异步 | Audit、风控 | 是 |
| 6 | RolePermissionAssigned / RoleGranted / RoleRevoked / **DutyConflictRejected** / DataScopeChanged | Permission | 异步 | Auth(permVersion INCR)、DataScopeResolver、Audit | 是 |
| 7 | PermissionCreated / PermissionDeleted / MenuTreeChanged | Permission | 异步 | 前端展示、Audit | 是 |
| 8 | OrgCreated / OrgMoved / OrgDisabled / OrgTreeChanged（**V2.4 零新增事件，载荷语义不变**） | Org | 异步 | Permission 组织快照（仅拓扑）、前端树灰显、Audit | 是 |
| 9 | DictionaryTypeCreated / DictionaryItemAdded / DictionaryItemDisabled / **DictionaryItemEnabled** / DictionaryChanged | Dictionary | 异步 | 前端字典缓存、Audit | 是 |
| 10 | FileUploaded / FileDeleted | File | 异步 | 存储清理、Audit | 是 |
| 11 | ConfigChanged | Config | 异步 | 各上下文快照、Audit | 是 |

> **本表只登记实现 `DomainEvent` 的一等领域事件，共 11 组（第 1~11 组）**（V3.0 删除租户事件组）。
> C03（方案 B）已把 `AuditLogAccessed` 从本表移出——它是**终止型事实**，不是领域事件，见下方小节。
> 历史文档 / 源码注释中的「第 13 组」或租户事件组一律指已退役事实，不作为现行事件语义依据。

### 终止型事实（非领域事件）—— 不属于领域事件总表

| 项 | 内容 |
|---|---|
| 名称 | `AuditLogAccessed`（审计员读取审计日志这一行为本身的事实记录） |
| 定性 | **终止型事实**，非 `DomainEvent`；D 组裁决 4=A 已定，C03 方案 B 完成文档口径对齐 |
| 产生点 | `AuditQueryService.query()` 在 `AuditReadPermissionSpec.assertPermitted(ctx)` **通过之后**返回；鉴权失败不产生事实 |
| 落库链路 | application 编排 → `OperationLog.appendFromAccess(fact)` → `OperationLogRepository.append()`，**落库即终止** |
| 明确不做 | 不实现 `DomainEvent`、不 `registerEvent`、不进 Outbox、不向任何上下文广播、不带 `eventId` / `traceId` 广播信封 |
| 防递归 | 由「不产生可订阅事件」结构性消除，不引入 `source` / `isSelfAccess` 等本体无据的判别字段 |
| 幂等口径 | 不经消费端 `eventId` SETNX；`logId` 唯一约束在 application / infrastructure，domain 无 `eventId` |
| 本体依据 | A8（脱敏 / append-only）、A17（读必留痕、防监守自盗）；**未新增任何本体元素** |

**编号映射（兼容历史引用）**：V2.0~V2.6 期间，本事实曾被登记为「事件总表第 13 组」
（列值「异步 / Audit 自身 append / 幂等 是」）。C03 裁决 B 后该组已从总表移出，总表收敛为 1~11 组（V3.0 删租户事件组）。
历史交付说明、变更单、`audit-service` 源码注释与本体 V2.0 上下文表中出现的「第 13 组」
或「`AuditLogAccessed` 事件」以及 V3.0 删除的租户事件组（Tenant*）均属**历史留痕**，现行语义以本小节为准。

**实现约定（Step 3 直接落地）**

1. domain 层定义 `DomainEvent` 接口与事件类型；聚合根 `registerEvent()` 收集；application 层在事务提交后统一发布；**Outbox 表、投递器、幂等表、MQ SDK 全部在 infrastructure**。
2. 消费端 `eventId` Redis SETNX 幂等（TTL 24h），业务处理与幂等标记同一本地事务。
3. 分区策略见 §第一部分3（高频用 identityId、低频用固定 key）。
4. **达梦/MySQL 兼容**（V2.0 补齐）：表名加 `sys_` 前缀避保留字；禁用 MySQL 专有语法；`OrgPath` 前缀匹配统一 `LIKE`；JSON 字段用 CLOB + 应用层解析；分页走 MyBatis-Plus 方言插件；字段注释与本体术语逐字对齐。
5. **写幂等（V2.6 / A22）**：第 10 组 `FileDeleted` 与第 11 组 `ConfigChanged` **只在聚合状态确实变化时产生**；目标值 / 状态未变的写命令不注册事件、不递增 `version`，但域隔离与策略校验不得跳过。重复调用的操作痕迹由 A8 `OperationLog` 独立记录，不靠重复领域事件承载。
6. **终止型事实不进事件通道（C03 / 方案 B）**：`AuditLogAccessed` 不参与 `registerEvent` / Outbox / MQ 投递 / 消费端幂等表；Step 4 生成 Outbox 与订阅配置时**只按上表第 1~11 组展开**，Audit 仅为订阅方。
7. **ACL 快照时效统一（C06 / 方案 A；C07 扩为四处；V3.0 去租户后三处）**：`OrgReferencePort.hasMembers` /
   `FileQuotaPort` / **`DutyAssignmentPort` 的 `userId → identityId` 映射** 三处跨上下文读的**生产适配器**
   一律「事件重建本地快照」，复用高优先级通道（partition key = `identityId`、失败重试、
   死信告警、`eventId` SETNX 幂等）；**禁止主动拉取补偿、禁止在 domain 前置校验里实时 Feign 复核**。
   事件源：第 3 组 `MemberJoined` / `MemberLeft`（`hasMembers` 按 `orgId` 聚合成员数；映射快照用同一载荷自带的 `userId, identityId`）。
   字典 `isReferenced` 的 OHS 实时查为唯一例外（已裁决，不属快照口径）。
   Step 4 生成 ACL 适配器时按 §第一部分2「ACL 快照时效统一策略」条款展开：
   **映射未命中必须抛 A16、禁止返回空集**，不得顺手加实时复核回退到被否决的 B / C。
8. **调用上下文协议（C08 / 方案 A / V3.0 去租户）**：`SystemConfig` / `FileResource` 写入口与 `AuditReadContext`
   一律接收 `common-domain` 的不可变 `CallContext`；application 设**唯一装配点**从服务端会话态解析，
   domain 不读会话 / ThreadLocal / 不开新端口。一致性判定仍单点在各 domain 规约（A17）；
   批量改 / 重放由 `forSystemOperation()` 显式构造。**领域事件 `identityId()` 恒空串 + trace 补齐口径不变**，
   Step 4 不得借「上下文已带身份」顺手改事件契约。
9. **异常 → HTTP 映射（C10 / 方案 A）**：7 个上下文 interfaces 层 `@RestControllerAdvice`
    一律调用共享 `DomainErrorMapping.of(e)`，不再各写 switch；A20 → 409、A18 / A19 保持 400，
    错误码前缀 `DOMAIN_` 与公理编号不变；不新增异常码。

---

## 第四部分：Step 3 编码顺序（标准编号，按依赖）

1. 公共基座：`AggregateRoot<T>`、`DomainEvent` 接口、不可变 `ValueObject`、`ID 生成器`、`Specification<T>`、`Repository<T, ID>` 接口、Outbox 接口。
2. **auth-service domain 层**：UserIdentity 聚合（Credential、A13 唯一规约）→ User 系统用户聚合（A11 状态机）→ **SessionState 服务端会话聚合（A14 assertValid / A16 switchDuty）** → `DutySeparationSpec` / `SessionValiditySpec` 领域服务接口。
3. auth-service application 层：登录（三段式解析 + 薄 token）、创建用户（本地事务）、切换履职身份用例编排。
4. auth-service infrastructure 层：MyBatis-Plus 仓储、Redis 会话态与 permVersion、Permission/Org ACL 适配器、Outbox 投递器。
5. auth-service interfaces 层：DTO/VO 映射本体属性（passwordHash 绝不外泄，登录响应**不返回 permKeys**）、OpenAPI。
6. 其余服务按 domain → application → infrastructure → interfaces 同节奏；`PermissionGrantSpec` 与 `DataScopeResolver` 在 permission-service domain 层实现，`OrgTreePort` 在 infrastructure 实现。

---

## 决策记录与剩余风险

| 轮次 | 决策 | 结论 |
|---|---|---|
| 裁决 1/5 | 角色可见菜单 | 权限集派生（derived） |
| 三员 1~4 | 三员管理 | 全局一套三员 / 静态互斥 / 不引入双员审批 / 审计严格独占（V3.0 去双层） |
| 裁决 3/5 | 会话鉴权真相 | 薄 token + 服务端版本化缓存（A14） |
| 裁决 4/5 | 邀请入住 | 同步强一致（本地事务） |
| 裁决 5/5 | Step 编号 | 回归五阶段法 + 留痕 |
| V2.5 / C01 | A17 × A15 | **B**：A15 优先（历史裁决，V3.0 已随租户删除退役）；否决 A / C，详见 `../02-本体变更单/10-本体变更单-V2.4至V2.5.md` |
| V2.6 / C02 | 写操作幂等口径 | **B**：值未变即幂等、不发事件，新增 **A22** 收敛 A7 / A19 先例；`config` 向 `file` 对齐；否决 A / C，详见 `../02-本体变更单/11-本体变更单-V2.5至V2.6.md` |
| C03 | 终止型事实在事件总表的文档口径 | **B**：`AuditLogAccessed` 移出事件总表（收敛为第 1~12 组），新增「终止型事实（非领域事件）」小节并给出编号映射；§7 与上下文交互图同步刷新。**本体零改动 / 代码零改动**，否决 A（保留行补注）与 C（只加旁注），详见 `../04-交付说明/README-C03-终止型事实移出事件总表交付说明.md` |
| V2.7 / C05 | 数值值域边界（0 字节文件 / `costMs` 未知耗时） | **B + B + A**：主方向 **B**（升 V2.7 写入本体，否决 A 技术约束明文化 / C 全下沉策略端口）；第 1 拍 **B**（`fileSize > 0`，0 字节空文件为非法值，否决 A 允许 0 与助手倾向 C「准入归 C15」）；第 2 拍 **A**（`-1` 哨兵，否决 B 可空 `null` 全链路改造 / C `0` 兼作）。新增 **A23**（数值值域公理，两款），§6 / §7 不变量行与类图同步；异常码沿用 A12 / A8、不新增；与 C15 运维取值划清边界。**L0 五项全清零**，详见 `../02-本体变更单/12-本体变更单-V2.6至V2.7.md` |
| C06 | ACL 快照时效统一策略 | **A**：跨上下文读统一「事件驱动本地快照」，复用高优先级通道、禁止主动拉取补偿与实时 Feign 复核；字典 OHS 实时查为唯一已裁决例外。V3.0 删除租户后 `TenantStatusPort` 退役。详见 `../04-交付说明/README-C06-ACL快照时效统一策略交付说明.md` |
| V2.8 / C07 | A16 `identityIdOf(userId)` 映射落点 | **两拍 A + A**：事件驱动本地映射快照 + 映射不可用 **fail-closed 拒绝授权**。升 V2.8 出 `13` 号变更单，A16 增补款（不占 A24）。详见 `../02-本体变更单/13-本体变更单-V2.7至V2.8.md` |
| C08 | 调用上下文协议 | **A + A（子决策 1）**：统一 `CallContext` 值对象 + application 单一装配点，带完整身份字段，规约单点判定。V3.0 去租户后字段精简为 `identityId/userId/username/requesterDuty`。详见 `../04-交付说明/README-C08-调用上下文协议交付说明.md` |
| C10 | `DomainRuleViolation → HTTP` 统一映射表 | **A**：映射表上提 `common-domain` 的 `DomainErrorMapping` 供 7 服务共享单点复用（auth `ApiErrors` 退为委托门面），**A20 升 409**（与 A11 / A13 同为状态冲突族），A18 / A19 保持 400。V3.0 删除租户后 A1/A15/A21 映射移除。详见 `../04-交付说明/README-C10-异常HTTP统一映射交付说明.md` |
| V3.0 | 删除多租户维度 | **用户裁决**：整体删除 Tenant 概念、A1/A15/A21 三条公理退役（编号位保留）、各实体 tenantId、PLATFORM/TENANT 双层作用域、tenant-service 微服务；保留 UserIdentity+User 双层身份与三员管理（去双层）。见 `../02-本体变更单/14-本体变更单-V2.8至V3.0.md` |

**剩余风险（不阻塞，持续关注）**

1. 未引入双员审批：安全管理员理论上可改职责分离矩阵自我提权 → 矩阵固化为不可变值对象 + 不开放运行时修改接口 + A8/A17 追责。
2. `permVersion` 单调性：必须 Redis INCR 原子更新，禁止时间戳/本地计数器；手动重置会触发全量重算，纳入运维手册。
3. 会话服务端态依赖 Redis：故障时降级策略 = **拒绝写操作、放行只读**并告警。
4. 审计独占使系统管理员排障需走人工导出流程，写入运维手册。
5. 写幂等后重复操作不再产生领域事件（V2.6 / C02=B / A22）：重复点击、轮询保存只有 `OperationLog` 留痕，订阅方收不到「又调用了一次」的通知；这是刻意取舍，Step 4 运维手册需写明排障时查审计日志而非事件流。
6. 历史事件编号「第 13 组」仍散落在历史交付说明、变更单、`audit-service` 源码注释与本体 V2.0 上下文表中（C03 方案 B 按「本体零改动 / 代码零改动」未刷新）；本部分新增小节已给出编号映射，现行语义无歧义，Step 4 排障与生成 Outbox 配置时**以第 1~12 组为准**。
7. 数值值域与带内哨兵（V2.7 / C05=B+B+A / A23）：款 1 由本体一锤定音禁止 0 字节空文件，
    C15 配额策略**不得放宽**该下界（C04 提问中 A 方案设想的「空文件禁令归 C15」后路已封闭）；
    款 2 的 `-1` 把「未知」塞进数值域，Step 4 报表 / APM / P99 / 排序 / 慢查询告警**必须先过滤 `-1`**，
    否则平均值被拉负、未知被排到最前。A23 条文与 OWL 已写死
    `-1 NOT IN {avg, percentile, sortKey, alertThreshold}` 与
    `C15.operationalValues ∩ A23.numericDomains = ∅`；生成 DDL 时以
    `file_size > 0` / `cost_ms >= -1` CHECK 落实，前端 TS 用 `number` + 注释标注 `-1` 语义，
    **不引入新类型、不新增异常码**（违规沿用 A12 / A8）。属已接受取舍，不自行补「可空」改造。
8. ACL 快照一致性窗口（C06 / 方案 A）：三处跨上下文读统一事件驱动本地快照后，
    `hasMembers` 的脏窗口可能让「成员刚入住 → 立刻删组织」被 A7 前置校验误判为无成员而**误放行删除**
    （不可逆）；`PackageChanged` 的窗口可能短期按旧套餐配额上传。二者是用户拍板 A 时**已接受的取舍**
    （B 的实时 Feign 复核被否决），**不自行补二次确认 / 删除前实时复核 / 快照版本号兜底**。
    Step 4 须：① 复用 A21 高优先级通道 + 失败重试 + 死信告警缩短窗口；② 消费延迟纳入告警
    （>1s 口径）；③ 运维手册写明 A7 删除校验依赖快照时效。
    若将来业务要求零窗口，须另走裁决，**不得在 ACL 适配器里偷偷加实时复核回退到 B**。
9. A16 映射不可用的可用性代价与空集语义陷阱（V2.8 / C07=A+A）：fail-closed 使快照冷启动、
    事件延迟、死信期间**三员相关授权全部被阻断**——与第 12 条 C06 已接受的「窗口期可用性优先」
    方向相反，但**不矛盾**（第 12 条管刷新机制，A16 补充款管映射不可用时的行为）。Step 4 须：
    ① 复用 A21 高优先级通道 + 重试 + 死信缩短窗口；② 把「三员授权被阻断」纳入告警
    （沿用第 4 条 >1s 口径）与运维手册；③ **`DutyAssignmentPort` 实现在映射未命中时必须抛 A16**，
    绝不返回空集。`PermissionGrantSpec.activeRoles` 的空集是 fail-closed（收集权限），
    `DutyAssignmentPort.dutiesOf` 的空集却是 **fail-open**（收集已有职责用于查冲突，空集 = 无冲突 = 放行），
    二者方向相反，照搬会造出静默漏判职责兼任。本体 A16 补充款与 OWL 已写死
    `dutiesOf(...) = ∅ ⇔ genuinelyNoDuty`、`identityIdOf(userId) = ⊥ ⇏ dutiesOf(...) = ∅`；
    permission 冒烟测试用桩端口同时钉住「异常不被吞、授权被阻断」与「**正常空集仍放行**」。
    **不得在 ACL 适配器里降级返回空集回退到被否决的 B，也不得造人工审批通道回退到 C**。
10. 调用上下文与事件契约的双轨（C08 / 方案 A）：`CallContext` 带完整身份字段，但第 1~11 组领域事件的
    `identityId()` **仍恒空串**（V2.1 / V2.2 已登记，A8 追溯由 infrastructure 从 trace
    补齐）。这是**刻意保留的边界**：Step 4 不得因「上下文已带身份」就顺手改事件契约 —— 那会波及
    多个上下文数十处事件类、冒烟断言与本体风险表两行，且系统级事件仍需定义新哨兵，
    属**需另行拍板的重大决策**。另：`AuditReadContext`（A17 专用规约输入）与 `CallContext`
    （通用载体）并存两个类型，统一的是**注入通道与来源**，不是类型数量；装配点须保证二者取自
    同一份解析结果，避免鉴权与留痕漂移。
11. 异常映射的工程纪律（C10=A）：C10 的 A20 对外状态码 400→409 是
    **已接受的 API 契约变更**，调用方需同步。属技术机制 / interfaces 层裁决，
    本体 V3.0 / A1~A23（A1/A15/A21 退役）不变、不占 A24。
