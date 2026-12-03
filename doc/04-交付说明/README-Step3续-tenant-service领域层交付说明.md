> **⚠️ 历史档案（V3.0 退役）**：本文记录的是 V3.0 之前的多租户设计，**租户 / Tenant / PLATFORM / TENANT / dutyScope 相关内容已于 V3.0 全部删除，不再现行**。现行语义以本体 V3.0 与 `../02-本体变更单/14-本体变更单-V2.8至V3.0.md` 为准。本文仅作历史追溯保留。

# Step 3 续 · `tenant-service` 领域层交付说明

> 对应本体 **V2.2 §8 上下文 2（租户）/ A21**，建模文档 **V2.2 §2 / §第一部分2**。
> V2.2 已补齐 `TenantEnabled` / `TenantExpireExtended` 与 A21，详见 `README-V2.2-租户生命周期事件完备性交付说明.md`。
> 交付范围：**仅 domain 层**。application 的 Seata Saga 编排、infrastructure 的 ACL 与达梦 DDL 按项目五阶段法留到 **Step 4**。
> 全部代码零框架依赖、零跨上下文依赖，只依赖 `common-domain`。

---

## 一、交付清单（22 个 Java 文件）

| 层 | 文件数 | 内容 |
|---|---|---|
| `model/shared` | 12 | `TenantId`(A1/A15)、`TenantCode`(A13/A4-2)、`TenantStatus`、`PackageId`、`OrgId`、`ExpirePolicy`、`PlatformSentinel`(A4-2)、`CapabilityQuota`(达梦 CLOB)、`PackageReference`、`TenantInitStep`、`TenantInitProgress`、`DutyRoleIds` |
| `model` | 1 | `Tenant` 聚合根 |
| `service` | 6 | `Ports`、`TenantCodeUniqueSpec`(A13)、`TenantAvailableSpec`(A2)、`TenantDisableSpec`(A15)、`PlatformDomainFilterSpec`(A15)、`TenantInitializationSpec`(**A21**) |
| `event` | 1 | `TenantEvents`（**7 类事件**，V2.2 补 `TenantEnabled` / `TenantExpireExtended`） |
| `repository` | 1 | `TenantRepository` |
| `src/test` | 1 | `TenantDomainSmokeTest`（**79 项断言**，原 67 + A21 新增 12） |
| POM | 1 | `tenant-service/pom.xml` |

父 `pom.xml` 已追加 `<module>tenant-service</module>`（当前 5 个 POM / 4 个模块）。

---

## 二、三个核心设计判断

### 判断 1：Saga 不变量内聚 domain，编排外放 application

建模文档 §2 要求「**全部成功才发 `TenantCreated`**」，这是业务规则（V2.2 起编号 **A21**），不能外放给 application 层的 Saga 编排绕过。本轮用 `TenantInitProgress`（不可变值对象）+ `Tenant.acknowledgeXxx()` 把 4 步完成判定收在聚合内；`Tenant` 没有 `setStatus()`，应用层**唯一**把租户变成 `ENABLED` 的路径就是 4 步全部 ACK。Step 4 的 Seata Saga 只负责调谁、失败怎么补偿。

```
create()  → status=DISABLED, progress={TENANT}, 零事件（A2 天然拒绝登录）
   ↓ Step 4 Saga（Seata，唯一允许场景）
acknowledgeRootOrg("ORG-ROOT")              → progress +ROOT_ORG
acknowledgeDutyRoles(3 个角色 ID)            → progress +DUTY_ROLES
acknowledgeDutyAssignments(3 个履职身份)      → progress 完整
                                            → status=ENABLED + TenantCreated
任一步失败 → failInit(step, reason)          → status 保持 DISABLED + TenantInitFailed
                                            → 倒序补偿回滚
```

`TenantCreated` payload 严格按建模文档：`tenantId / tenantCode / packageId / rootOrgId / dutyRoleIds[3]`。

### 判断 2：不擅自扩充本体状态枚举

**本体 `Tenant.status` 只有 `ENABLED / DISABLED`**。Saga 需要「初始化中」态，但我不新增 `INITIALIZING` 枚举——初始化中的租户就是 `DISABLED`，天然被 A2 拒绝登录；到期是 `ExpirePolicy` 的时间事实而非状态迁移。本体枚举零改动，同时「初始化中不可用」这条约束反而自动成立。

### 判断 3：建模文档 / 本体的 3 处偏差与缺口（V2.2 闭环状态）

| 来源 | 偏差 | 本轮处理 |
|---|---|---|
| 建模文档 §2 类图列了 `enable()` / `extendExpire(at)` | **事件表无对应事件**（无 `TenantEnabled` / `TenantExpireExtended`） | ✅ **V2.2 闭环**：本体新增 `TenantEnabled` / `TenantExpireExtended` 两个独立事件；两个方法现在发事件，取消「ACL 快照靠主动拉取补偿」的双通道口径（A21 事件完备性） |
| 建模文档 §2 把「全部成功才发 TenantCreated」列为不变量 | A1~A17 **无对应公理编号** | ✅ **V2.2 闭环**：新增 **A21**（租户生命周期与 Saga 完整性公理），`SAGA-INIT` 伪编号全量替换为 `A21` |
| 本体 `Tenant` 只有 `packageId`，`capabilityQuota` 在 `Package` 上 | `Package` 是外部配置引用、非聚合 | 遵守裁决「Package 保持引用」：`CapabilityQuotaPort` 经 ACL 拉取 `PackageReference`；`capabilityQuota` 用 CLOB 文本 + 应用层自解析（达梦兼容策略 §9.4），不引入 JSON 库 |

---

## 三、公理 → 代码映射

| 公理 | 落点 |
|---|---|
| **A1** 租户隔离 | `TenantId.assertAccessible()` |
| **A2** 认证前置 | `Tenant.isAvailable(now)`、`TenantAvailableSpec`、创建时 `expireAt` 校验；初始化中 = DISABLED |
| **A4-2** 平台域哨兵 | `PlatformSentinel`、`Tenant.platformSentinel()`、`TenantCode.assertNotReserved()`、禁止用 PLATFORM 走普通创建 |
| **A13** 全局唯一 | `TenantCodeUniqueSpec` + `TenantCodeUniquenessPort`（DB 唯一索引兜底） |
| **A14** 会话持续有效性 | `TenantDisabled` / **`TenantEnabled`** / `TenantExpired` / **`TenantExpireExtended`** 事件源，供 Auth 高优先级通道按 `eventType` 重建会话有效性快照 |
| **A15** 平台域隔离 | `Tenant.assertRealTenant()`（禁停用/到期/续期/改套餐）、`PlatformDomainFilterSpec`（列表与审计统计过滤哨兵域）、`findAllExcludingPlatform()` |
| **A10/配置** | `changePackage()` → `PackageChanged`（配额由下游重载，Tenant 不存配额） |
| **A21** Saga 完整性 + 生命周期事件完备性（V2.2） | `TenantInitProgress`、`acknowledgeXxx()`、`failInit()`、`TenantInitializationSpec`、`DutyRoleIds`（axiom 统一 `A21`）；`enable()` → `TenantEnabled`、`extendExpire()` → `TenantExpireExtended`（幂等）；**下游 ACL 快照唯一重建通道 = 事件** |

---

## 四、与上下游的对接点（Step 4 实现）

| 对接方 | 协议 | 说明 |
|---|---|---|
| Auth (`TenantStatusPort`) | `TenantCreated` / `TenantDisabled` / **`TenantEnabled`** / `TenantExpired` / **`TenantExpireExtended`** 事件 → Redis 本地快照 | 同一高优先级通道（partition key = `tenantId`）+ 失败重试 + 死信告警；**A21：禁止主动拉取补偿**；网关每次请求复核 A14 |
| Permission | `TenantCreated` 触发 3 个租户级三员角色 | Saga 第 3 步产出 `dutyRoleIds[3]`，回填给 Tenant |
| Org | `TenantCreated` 触发根组织 | Saga 第 2 步产出 `rootOrgId`，回填给 Tenant（P1-4 修复：保证 `orgId` 必填） |
| 外部套餐服务 | `CapabilityQuotaPort` (Feign + ACL) | Package 保持引用，不落库到 Tenant |
| Audit | 全部 **7 类**事件订阅 | append-only，A17 独占读 |

---

## 五、已知缺口与待办

1. ✅ **`TenantEnabled` / `TenantExpireExtended` 事件缺失 → V2.2 已闭环**：本体 V2.2 新增两个独立一等领域事件 + **A21**（租户生命周期与 Saga 完整性公理）；`enable()` / `extendExpire()` 现按 A21 发事件且幂等；上下文映射明确「租户 ACL 快照**唯一重建通道 = 事件**」，取消主动拉取补偿口径。方案 B（复用 `TenantCreated`）已否决——它是 Saga 终态事件，复用会破坏不变量。**Step 4 落地 ACL 时直接订阅这 2 个 eventType 即可**，详见 `README-V2.2-租户生命周期事件完备性交付说明.md`。
2. **`TenantInitFailed` 必须经独立 Outbox 发布**：Saga 失败时事务回滚，挂在同一事务的聚合事件会一起丢失。与 `DutyConflictRejected` 同理，由 application 捕获后独立发布。
3. **Saga 补偿顺序**：倒序（履职身份 → 三员角色 → 根组织 → Tenant），且补偿动作必须幂等；`Tenant` 已提供 `isInitFailed()` 供补偿侧判定终态。
4. **到期定时任务幂等**：`expiredNotified` 保证同一到期只发一次；续期后自动复位，允许下次到期再通知。
5. ✅ **A16 精确判定基于 `identityId` 已由 C07 / V2.8 闭环**：映射落点定为 **C06 方案 A 的事件驱动
   本地快照**（沿用本文件第 1 条的 A21 高优先级通道，映射源为第 3 组 `MemberJoined` / `MemberLeft`
   既有载荷），**禁止主动拉取补偿 / 实时 Feign 复核**；映射不可用时按 V2.8 **A16 补充款
   fail-closed 拒绝授权**（抛既有 `DomainRuleViolation("A16")`、禁止返回空集）。本文件第 5 条
   **不再是待办**；详见 `../02-本体变更单/13-本体变更单-V2.7至V2.8.md`。

> **【C06 修订注记 · 口径复用，非新待办】** 第 1 条的 A21「下游 ACL 快照唯一重建通道 = 事件、
> 禁止主动拉取补偿」在 V2.2 已闭环；**C06 方案 A 采纳该口径为全量统一模板**，外推到
> `OrgReferencePort.hasMembers` 与 `FileQuotaPort` 配额快照（事件源分别为第 3 组
> `MemberJoined` / `MemberLeft` 与第 6 组 `PackageChanged`）。本文件**没有 C06 待办**，
> 第 1 条状态不变、结论不变，仅记录口径被复用；现行统一条款见 `02` §第一部分2。
>
> **【C07 修订注记 · V2.8 升版】** 第 5 条的 A16 映射落点与「映射失败兜底」由 **C07 两拍 A + A**
> 闭环：主方向 A 沿用本文件第 1 条的 A21 通道（统一范围由三处扩为**四处**），第 2 拍 A 定
> **fail-closed**。因该拍**改变了 A16 的领域行为**，按「本体优先」升 **V2.8** 并出 `13` 号变更单
> （A16 增补款、**不占 A24**）；与 C06 那种本体零改动的纯文档级裁决不同。本文件第 1 条结论不变。

---

## 六、验证结果

```
javac --release 17 -Xlint:all (main)  → 0 error / 0 warning，255 个 class（152 个 Java 文件）
javac --release 17 -Xlint:all (test)  → 0 error / 0 warning（6 个 Java 文件）
DomainSmokeTest            →  21 项 ✓（基线未回归）
LayeredSmokeTest           →  37 项 ✓（基线未回归）
PermissionDomainSmokeTest  →  63 项 ✓（基线未回归）
TenantDomainSmokeTest      →  79 项 ✓（67 → 79，V2.2 新增 12 项）
OrgDomainSmokeTest         → 109 项 ✓（基线未回归）
DictDomainSmokeTest        → 138 项 ✓（基线未回归）
合计 447 项断言全部通过
mvn -q -DskipTests compile → EXIT=0（7 POM / 6 模块 / target 255 class，版本 2.2.0-SNAPSHOT）
源码扫描 → tenant-service 无任何框架 import、无 auth / permission import
```

`TenantDomainSmokeTest` 的关键回归断言：

- `创建阶段不发任何事件（Saga 未完成）`
- `ACK 三员角色后仍未完成、仍无事件`
- `4 步全部 ACK 后发 TenantCreated` + payload 含根组织与 3 个三员角色
- `A21 禁止绕过 Saga 直接 enable`（原伪编号 `SAGA-INIT` 已全量替换）
- **A21 新增**：`重新启用发 TenantEnabled`、`重复启用幂等`、`续期发 TenantExpireExtended`、
  `续期到相同 expireAt 幂等`、`原为永不过期时 oldExpireAt 为空串`、
  `平台域不产生任何生命周期事件`、两个事件的载荷与操作人身份约定
- `failInit 后 status 保持 DISABLED 且不可用`、`初始化失败后不得继续 ACK`
- `TenantInitProgress 不可变（ack 返回新实例）`
- `A15 平台域禁止停用 / 改套餐 / 到期 / 续期`、`租户列表过滤哨兵域`
- `CLOB 序列化可逆`（达梦兼容）

---

## 七、下一步（按流程 A：「一项一项来」清待办）

| 序 | 项 | 关键点 |
|---|---|---|
| 1 | ✅ **待办 3：A20 单父树无环已由 V2.3 闭环** | `../02-本体变更单/07-本体变更单-V2.2至V2.3.md`；org / permission axiom 统一改挂 A20，A1/A15/A7/A5 本义保留；编号序列 A1~A21 连续 |
| 2 | ✅ **待办 4 / 5：组织停用级联语义与 A16 主体已由 V2.4 闭环** | `../02-本体变更单/08-本体变更单-V2.3至V2.4.md`：`effectiveStatus` 派生只读属性（B2）、`OrgStatus` 值域明确、A16 判定主体收紧到 `identityId`（入册，Step 4 落地映射）；`hasMembers` 快照时效转 C 组 |
| 3 | 待办 C 组（Step 4 前置） | `TenantInitFailed` / `DutyConflictRejected` 独立 Outbox、Saga 补偿幂等；**A16 基于 `identityId` 的映射落点与故障期行为已由 C07 / V2.8 闭环**（事件快照 + fail-closed，见 §五5） |
| 4 | 待办 D 组 ✅ 已全部闭环 | `config-service` / `file-service` / `audit-service` 均已闭环（分别见 `README-Step3续-config-service领域层交付说明.md`、`README-Step3续-file-service领域层交付说明.md`、`README-Step3续-audit-service领域层交付说明.md`） |
| 5 | **Step 4** | 全量 Spring Cloud Alibaba 化；**租户初始化 Saga（唯一 Seata 场景）**；订阅 A21 的 4 个生命周期事件重建 ACL 快照；Gateway A14 复核；Nacos/Sentinel/Seata 配置；达梦 DDL |
| 6 | **Step 5** | Arco Admin 前端，TS 类型映射本体，三员管理页 / 履职切换器 / 审计页仅审计员可见 |
