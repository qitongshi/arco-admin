# Step 3 续 · `permission-service` 领域层交付说明

> 对应本体 **V2.0 §8 上下文 3（权限与 RBAC）**，建模文档 **V2.0 §3**。
> 交付范围：**仅 domain 层**。application / infrastructure / interfaces 与 Spring Cloud Alibaba 运行时按项目五阶段法留到 **Step 4**。
> 全部代码零框架依赖，且不依赖 `auth-service`。

---

## 一、交付清单

| 层 | 文件数 | 内容 |
|---|---|---|
| `model/shared` | 16 | `TenantId`(A1/A15)、`OrgId`(A4-2)、`UserId`/`RoleId`/`MenuId`/`PermissionId`、 `RoleKey`/`PermKey`、`DataScopeType`/`PermType`/`RoleStatus`/`AdminDutyType`/`DutyScope`、`AuditPermKeys`(A17)、`DataScopeRule`、`DataScopeDecision` |
| `model` | 4 | 四聚合：`Role`、`RoleAssignment`、`Permission`、`Menu` |
| `service` | 9 | `PermissionGrantSpec`(A3)、`DataScopeResolver`(A6)、`MenuDerivationSpec`(A5)、`DutySeparationSpec`(A16)、`DutySeparationMatrix`(A16)、`BuiltInRoleProtectSpec`(A7)、`DataScopeRuleConsistencySpec`(A6)、`MenuTreeCycleSpec`(A5/A1)、`Ports` |
| `event` | 1 | `PermissionEvents`（8 类事件） |
| `repository` | 1 | `RoleRepository` / `RoleAssignmentRepository` / `PermissionRepository` / `MenuRepository` |
| `src/test` | 1 | `PermissionDomainSmokeTest`（**63 项断言**） |
| POM | 1 | `permission-service/pom.xml`，只依赖 `common-domain` |

父 `pom.xml` 已追加 `<module>permission-service</module>`。

---

## 二、两个架构判断（影响后续 7 个服务）

### 判断 1：`permission-service` 不依赖 `auth-service` 模块

限界上下文必须自治。auth 侧的 `Ports.PermissionGrantCollector` 端口定义在 auth 的 domain，实现在 auth 的 **infrastructure ACL 适配器**（Step 4 走 Feign）：它拿到的是 `Set<String>` permKey，再包装成 auth 自己的 `PermKey`。

因此两个模块**只在 ACL 层用字符串协议对接，零编译期依赖**，各自持有同名但独立的 `TenantId` / `PermKey` / `AdminDutyType` / `DutySeparationMatrix`。若让 permission-service 直接引用 auth 的共享类，会形成上下文环形依赖，Step 4 拆微服务时必然返工。

> 源码扫描结论：`permission-service/**/*.java` 中 **无** `com.ontology.admin.auth` 与任何 Spring / MyBatis / Redis / RocketMQ / Seata / Alibaba import。

### 判断 2：建模文档 3 处在代码层补齐/修正（**不新增本体概念**）

| 建模文档 V2.0 写法 | 代码层处理 | 理由 |
|---|---|---|
| `DataScopeResolver` 输出 `visibleOrgIds` | 输出 `DataScopeDecision`，含 `selfUserId` + `visibleOrgIds` + `allData`，唯一判定入口 `canSee(ownerUserId, ownerOrgId)` | A6 明确 `SELF = 仅本人（userId 维度）`。只输出组织集合会把它隐式降级成 DEPT，正是进度审计 **P0-1** 的根因 |
| §3 只列 3 个聚合，但事件表有 `RoleGranted` / `RoleRevoked` | 补 `RoleAssignment` 聚合（以 `UserId` 为聚合 ID） | 本体 §3 已有「被授予 User ↔ Role N:N」，只是该关系缺持久化落点与事件归属 |
| `DutySeparationMatrix` 在建模文档属 Permission 上下文，代码里 auth 已实现一份 | 两侧各自持有，语义由 A16 对齐 | 同一本体概念在不同上下文各自建模：授权侧做前置判定，会话侧做登录/切换判定 |

---

## 三、公理 → 代码映射

| 公理 | 落点 |
|---|---|
| **A1** 租户隔离 | `TenantId.assertAccessible()`、`RoleAssignment.grant()`、`DataScopeResolver.filterSameTenant()`、`MenuTreeCycleSpec` |
| **A3** 权限判定 | `PermissionGrantSpec.collect/has/activeRoles()`：并集与判定**只在领域服务**；租户停用/过期 fail-closed 返回空集；停用角色不并入 |
| **A4-1** 三员定义 | `Role` 构造校验 `adminDutyType ⟺ dutyScope` 成对；`createBuiltInDuty()` |
| **A4-2** 平台域哨兵 | `TenantId.PLATFORM`、`OrgId.PLATFORM_ORG`、`DutyScope.of(tenantId)`、`Role` 域一致性校验 |
| **A5** 菜单-权限单一来源 | `MenuDerivationSpec`（derived，不存储 Role↔Menu）、`Menu.isPubliclyVisible()`、`Permission.markDeleted()` 引用检查、`MenuTreeCycleSpec` |
| **A6** 数据权限 | `DataScopeResolver` + `DataScopeDecision` + `DataScopeRuleConsistencySpec`；**SELF 只比 userId**；无规则/组织缺失一律降级「仅本人」 |
| **A7** 删除 | `BuiltInRoleProtectSpec`：内置角色禁改 key、禁物理删除，只允许停用 |
| **A15** 平台域隔离 | `Role` 域一致性、`RoleAssignment.grant()`、角色加载时的 `assertAccessible()` |
| **A16** 三权分立 | `DutySeparationSpec` + `DutySeparationMatrix`：平台静态互斥、租户兼任需审批；`PermissionGrantSpec` 三参 `collect` 按 `activeDuty` 收窄 |
| **A17** 审计独占 | `AuditPermKeys` + `Role.assertAssignable()`：审计读/导出/归档权限**只能**被 `AUDIT_ADMIN` 内置角色持有，在权限源头阻断另两员 |

---

## 四、与 auth-service 的 4 个对接点（Step 4 实现）

| auth 侧 | permission 侧 | 协议 |
|---|---|---|
| `Ports.PermissionGrantCollector.collect(userId, tenantId)` | `PermissionGrantSpec.collect(userId, tenantId, activeDuty)` | Feign 返回 `Set<String>`；ACL 包装成 auth 的 `PermKey` |
| `Ports.PermissionVersionPort.increment()` | 订阅 `RolePermissionAssigned` / `RoleGranted` / `RoleRevoked` | RocketMQ 高优先级通道，Redis `permVersion:{tenantId}` INCR |
| `Ports.DutyAssignmentPort` | `DutySeparationSpec` / `DutyAssignmentPort` | 授权侧与会话侧按 A16 语义对齐 |
| `Ports.OrgTenantPort` | `Ports.OrgTreePort` | DEPT/DEPT_AND_CHILD 的 OrgPath 展开，经 Org 上下文 ACL |

> **必须遵守的口径**：auth 侧 ACL 实现必须调用**三参** `collect(userId, tenantId, activeDuty)` 并传入服务端会话态的 `activeDuty`。A16 要求「同一会话只激活一个 ActiveDuty」，若误用两参全量版本，三员角色的权限会被全部并入，构成越权。两参版本仅供管理端查询「该成员全部潜在权限」。

---

## 五、发现的问题与待办（A20 已闭环 / 其余 Step 4 处理）

1. ✅ **「菜单/组织单父树无环」已由本体 V2.3 补 A20 闭环**（`../02-本体变更单/07-本体变更单-V2.2至V2.3.md`）：`MenuTreeCycleSpec` 3 处防环判定改挂 `A20`；**菜单树允许多个顶级节点**（A20 根约束分层），父菜单跨租户仍归 `A1`；`MenuDerivationSpec` 与 `Permission.markDeleted` 的「被菜单绑定禁删」仍是 **A5 本义，不改挂**。
2. ✅ **A16 `identityIdOf(userId)` 映射落点已由 C07 / V2.8 闭环**：主方向 **A**（沿用 C06 方案 A 的
   事件驱动本地映射快照，映射源为第 3 组 `MemberJoined` / `MemberLeft` 既有载荷自带的
   `userId, identityId`）+ 第 2 拍 **A**（映射不可用 ⇒ **fail-closed 拒绝授权**）。本体 V2.8 在
   **A16 增补款**（不占 A24）：映射未命中 / 事件延迟 / 死信 / 历史缺映射 ⇒ 抛既有
   `DomainRuleViolation("A16")` 阻断授权，**禁止降级返回 `dutiesOf` 空集**（空集只表示「确实无履职
   身份」，冲突检测会当作无冲突放行 = **静默 fail-open**，漏判跨租户兼任）；拒绝后经既有独立 Outbox
   发 `DutyConflictRejected`（空集 `conflictDuties`、载荷字段不变）。**`DutyAssignmentPort` 签名不变、
   事件契约不变、领域逻辑零改动**，本轮只刷新端口契约注释与冒烟测试（64 → 73 项断言）。
   V2.4「本轮按文档口径实现 / Step 4 ACL 补映射」只作历史留痕；现行语义以本体 V2.8 / A16 补充款
   与 `02` §第一部分2 为准。详见 `../02-本体变更单/13-本体变更单-V2.7至V2.8.md`、
   `README-C07-identityId映射落点裁决交付说明.md`。
3. **`DutyConflictRejected` 不能挂在被回滚的聚合上**：A16 拒绝时授权事务会回滚，聚合上注册的事件随 Outbox 一起回滚，安全事件将丢失。本轮由 `PermissionEvents` 定义事件契约，**由 application 捕获 A16 异常后经独立 Outbox 发布**（已在事件注释中标明）。
4. **三员职责矩阵的细粒度约束**：§6 中「SYS_ADMIN 禁止授权」「SEC_ADMIN 禁止建账号」等，本轮只落地有明确裁决的 A17 审计独占；其余建议 Step 4 用策略配置实现，避免在本体未定义 permKey 命名时硬编码。
5. **同名词不等于同类型**：后续 6 个服务若都需要 `TenantId`，仍按「各上下文自有模型 + ACL 字符串协议」处理，不要上提到 `common-domain`（它是纯技术基座，塞业务值对象会污染共享内核）。

---

## 六、验证结果

```
javac --release 17 -Xlint:all (main) → 0 error / 0 warning，179 个 class
javac --release 17 -Xlint:all (test) → 0 error / 0 warning
DomainSmokeTest          → 21 项断言全部通过（基线未回归）
LayeredSmokeTest         → 37 项断言全部通过（基线未回归）
PermissionDomainSmokeTest→ 63 项断言全部通过
mvn -q -DskipTests compile → 成功（4 个 POM，3 个模块）
源码扫描 → permission-service 无任何框架 import、无任何 auth-service import
```

`PermissionDomainSmokeTest` 的关键回归断言：

- `A6 无任何规则 → 最小权限「仅本人」`
- `A6 SELF 不能看同组织他人（P0-1 回归：不得退化为 DEPT）`
- `A6 DEPT_AND_CHILD 按 OrgPath 展开子树` / `CUSTOM 跨租户 orgId 被 A1 过滤`
- `A16 三参并集只含当前激活履职角色的权限`
- `A17 SYS_ADMIN / SEC_ADMIN / 普通角色均不得被授予审计权限`
- `A5 派生：目录节点按子节点反推可见`、`权限项被菜单绑定时禁止删除`

---

## 七、下一步（按「一项一项来」）

| 序 | 上下文 | 关键点 |
|---|---|---|
| 1 | `tenant-service` | A15 平台域过滤、租户有效期/启停、**租户初始化 Saga**（唯一允许 Seata 的场景，创建 Tenant → 根组织 → 3 个租户级三员角色 → 履职身份）、`TenantInitFailed` 补偿 |
| 2 | `org-service` | `OrgPath` 物化路径、单父防环、A7 存在下级/成员禁删、`OrgTreeChanged` → `DataScopeResolver` 快照失效 |
| 3 | `dict-service` | A9 引用检查统一走开放接口 ACL、`sys_member_status` 与 `sys_identity_status` 分型、A7 内置保护 |
| 4 | `file-service` / `config-service` / `audit-service` | A12 逻辑删+异步清理 / A10 TENANT 覆盖 PLATFORM / A8 append-only + **A17 独占读规约**（审计员读日志本身也入日志） |
| 5 | **Step 4** | 全量 Spring Cloud Alibaba 化、MyBatis-Plus 仓储、Redis 会话态与 permVersion、Feign ACL、RocketMQ Outbox、Gateway 每次请求 A14 复核、Nacos/Sentinel/Seata 配置、OpenAPI、达梦 DDL 兼容验证 |
| 6 | **Step 5** | Arco Admin 前端，TS 类型映射本体，三员管理页 / 履职切换器 / 审计页仅审计员可见 |
