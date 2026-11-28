# Step 3 续 · `tenant-service` 领域层交付说明

> 对应本体 **V2.0 §8 上下文 2（租户）**，建模文档 **V2.0 §2 / §第一部分2**。
> 交付范围：**仅 domain 层**。application 的 Seata Saga 编排、infrastructure 的 ACL 与达梦 DDL 按项目五阶段法留到 **Step 4**。
> 全部代码零框架依赖、零跨上下文依赖，只依赖 `common-domain`。

---

## 一、交付清单（22 个 Java 文件）

| 层 | 文件数 | 内容 |
|---|---|---|
| `model/shared` | 12 | `TenantId`(A1/A15)、`TenantCode`(A13/A4-2)、`TenantStatus`、`PackageId`、`OrgId`、`ExpirePolicy`、`PlatformSentinel`(A4-2)、`CapabilityQuota`(达梦 CLOB)、`PackageReference`、`TenantInitStep`、`TenantInitProgress`、`DutyRoleIds` |
| `model` | 1 | `Tenant` 聚合根 |
| `service` | 6 | `Ports`、`TenantCodeUniqueSpec`(A13)、`TenantAvailableSpec`(A2)、`TenantDisableSpec`(A15)、`PlatformDomainFilterSpec`(A15)、`TenantInitializationSpec`(Saga) |
| `event` | 1 | `TenantEvents`（5 类事件） |
| `repository` | 1 | `TenantRepository` |
| `src/test` | 1 | `TenantDomainSmokeTest`（**67 项断言**） |
| POM | 1 | `tenant-service/pom.xml` |

父 `pom.xml` 已追加 `<module>tenant-service</module>`（当前 5 个 POM / 4 个模块）。

---

## 二、三个核心设计判断

### 判断 1：Saga 不变量内聚 domain，编排外放 application

建模文档 §2 要求「**全部成功才发 `TenantCreated`**」，这是业务规则，不能外放给 application 层的 Saga 编排绕过。本轮用 `TenantInitProgress`（不可变值对象）+ `Tenant.acknowledgeXxx()` 把 4 步完成判定收在聚合内；`Tenant` 没有 `setStatus()`，应用层**唯一**把租户变成 `ENABLED` 的路径就是 4 步全部 ACK。Step 4 的 Seata Saga 只负责调谁、失败怎么补偿。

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

### 判断 3：建模文档 / 本体的 3 处偏差与缺口（**不新增本体概念**）

| 来源 | 偏差 | 本轮处理 |
|---|---|---|
| 建模文档 §2 类图列了 `enable()` / `extendExpire(at)` | **事件表无对应事件**（无 `TenantEnabled` / `TenantExpireExtended`） | 实现方法，但**不臆造新事件**；在代码注释标明缺口，Step 4 下游 ACL 快照需通过主动拉取补偿。建议本体 V2.1 补 2 个事件 |
| 建模文档 §2 把「全部成功才发 TenantCreated」列为不变量 | A1~A17 **无对应公理编号** | 代码中以 `SAGA-INIT` 标识（见 `TenantInitializationSpec`），建议 V2.1 补显式公理后统一替换 axiom 字符串 |
| 本体 `Tenant` 只有 `packageId`，`capabilityQuota` 在 `Package` 上 | `Package` 是外部配置引用、非聚合 | 遵守裁决「Package 保持引用」：`CapabilityQuotaPort` 经 ACL 拉取 `PackageReference`；`capabilityQuota` 用 CLOB 文本 + 应用层自解析（达梦兼容策略 §9.4），不引入 JSON 库 |

---

## 三、公理 → 代码映射

| 公理 | 落点 |
|---|---|
| **A1** 租户隔离 | `TenantId.assertAccessible()` |
| **A2** 认证前置 | `Tenant.isAvailable(now)`、`TenantAvailableSpec`、创建时 `expireAt` 校验；初始化中 = DISABLED |
| **A4-2** 平台域哨兵 | `PlatformSentinel`、`Tenant.platformSentinel()`、`TenantCode.assertNotReserved()`、禁止用 PLATFORM 走普通创建 |
| **A13** 全局唯一 | `TenantCodeUniqueSpec` + `TenantCodeUniquenessPort`（DB 唯一索引兜底） |
| **A14** 会话持续有效性 | `TenantDisabled` / `TenantExpired` 事件源，供 Auth 高优先级通道使存量会话失效 |
| **A15** 平台域隔离 | `Tenant.assertRealTenant()`（禁停用/到期/续期/改套餐）、`PlatformDomainFilterSpec`（列表与审计统计过滤哨兵域）、`findAllExcludingPlatform()` |
| **A10/配置** | `changePackage()` → `PackageChanged`（配额由下游重载，Tenant 不存配额） |
| **§2 Saga 不变量** | `TenantInitProgress`、`acknowledgeXxx()`、`failInit()`、`TenantInitializationSpec` |

---

## 四、与上下游的对接点（Step 4 实现）

| 对接方 | 协议 | 说明 |
|---|---|---|
| Auth (`TenantStatusPort`) | `TenantCreated` / `TenantDisabled` / `TenantExpired` 事件 → Redis 本地快照 | 高优先级通道 + 失败重试 + 死信告警；网关每次请求复核 A14 |
| Permission | `TenantCreated` 触发 3 个租户级三员角色 | Saga 第 3 步产出 `dutyRoleIds[3]`，回填给 Tenant |
| Org | `TenantCreated` 触发根组织 | Saga 第 2 步产出 `rootOrgId`，回填给 Tenant（P1-4 修复：保证 `orgId` 必填） |
| 外部套餐服务 | `CapabilityQuotaPort` (Feign + ACL) | Package 保持引用，不落库到 Tenant |
| Audit | 全部 5 类事件订阅 | append-only，A17 独占读 |

---

## 五、已知缺口与待办

1. **`TenantEnabled` / `TenantExpireExtended` 事件缺失（影响下游一致性，优先级最高）**：`enable()` 让租户从 DISABLED 回到 ENABLED、`extendExpire()` 改了到期时间，其他上下文的 ACL 快照若无事件感知会一直认为租户不可用。本轮按「不臆造本体事件」原则未新增；建议本体 V2.1 补，或明确复用 `TenantCreated` 作为「租户可用快照重建」语义。**Step 4 落地 ACL 时必须先解决这条**，否则停用后重新启用会留下脏快照。
2. **`TenantInitFailed` 必须经独立 Outbox 发布**：Saga 失败时事务回滚，挂在同一事务的聚合事件会一起丢失。与 `DutyConflictRejected` 同理，由 application 捕获后独立发布。
3. **Saga 补偿顺序**：倒序（履职身份 → 三员角色 → 根组织 → Tenant），且补偿动作必须幂等；`Tenant` 已提供 `isInitFailed()` 供补偿侧判定终态。
4. **到期定时任务幂等**：`expiredNotified` 保证同一到期只发一次；续期后自动复位，允许下次到期再通知。
5. **A16 精确判定基于 `identityId`**：沿用 `permission-service` 交付说明 §五第 2 条，Step 4 ACL 补 `identityIdOf(userId)`。

---

## 六、验证结果

```
javac --release 17 -Xlint:all (main)  → 0 error / 0 warning，208 个 class
javac --release 17 -Xlint:all (test)  → 0 error / 0 warning
DomainSmokeTest            →  21 项 ✓（基线未回归）
LayeredSmokeTest           →  37 项 ✓（基线未回归）
PermissionDomainSmokeTest  →  63 项 ✓（基线未回归）
TenantDomainSmokeTest      →  67 项 ✓
合计 188 项断言全部通过
mvn -q -DskipTests compile → 成功（5 POM / 4 模块，127 个 Java 文件）
源码扫描 → tenant-service 无任何框架 import、无 auth / permission import
```

`TenantDomainSmokeTest` 的关键回归断言：

- `创建阶段不发任何事件（Saga 未完成）`
- `ACK 三员角色后仍未完成、仍无事件`
- `4 步全部 ACK 后发 TenantCreated` + payload 含根组织与 3 个三员角色
- `SAGA-INIT 禁止绕过 Saga 直接 enable`
- `failInit 后 status 保持 DISABLED 且不可用`、`初始化失败后不得继续 ACK`
- `TenantInitProgress 不可变（ack 返回新实例）`
- `A15 平台域禁止停用 / 改套餐 / 到期 / 续期`、`租户列表过滤哨兵域`
- `CLOB 序列化可逆`（达梦兼容）

---

## 七、下一步（按「一项一项来」）

| 序 | 上下文 | 关键点 |
|---|---|---|
| 1 | `org-service` | `OrgPath` 物化路径、单父防环、A7 存在下级/成员禁删、`OrgTreeChanged` → `DataScopeResolver` 快照失效、为 Saga 第 2 步提供根组织 |
| 2 | `dict-service` | A9 引用检查统一走开放接口 ACL、`sys_member_status` 与 `sys_identity_status` 分型、A7 内置保护 |
| 3 | `file-service` / `config-service` / `audit-service` | A12 逻辑删+异步清理 / A10 TENANT 覆盖 PLATFORM / A8 append-only + **A17 独占读规约** |
| 4 | **Step 4** | 全量 Spring Cloud Alibaba 化；**租户初始化 Saga（唯一 Seata 场景）**；补 `TenantEnabled` / `TenantExpireExtended` 事件缺口；Gateway A14 复核；Nacos/Sentinel/Seata 配置；达梦 DDL |
| 5 | **Step 5** | Arco Admin 前端，TS 类型映射本体，三员管理页 / 履职切换器 / 审计页仅审计员可见 |
