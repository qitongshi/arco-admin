# Step 3 续 · org-service 领域层交付说明

> 本体版本：**V2.0（零改动）** ｜ 交付日期：2026-11-28 ｜ 对应建模文档 §4 组织上下文 Org
> 只交付 **domain 层**。零框架依赖、零跨上下文依赖（ACL 用字符串协议对接）。
> 上下文序列：`auth` → `permission` → `tenant` → **`org`（本轮）** → dict / file / audit / config

---

## 一、交付清单

| 层 | 文件 | 内容 |
|---|---|---|
| `pom.xml` × 2 | 父 POM 追加 `org-service` module；模块 POM | 只依赖 `common-domain` |
| `model/shared` | `OrgPath` | **物化路径值对象**（本轮核心）：格式校验、`child` / `parentPath` / `segments` / `depth` / `rootOrgId` / `contains` / `rebase` / `subtreeLikePrefix` |
| | `OrgId` | `PLATFORM_ORG` 哨兵（A4-2），禁 `/` 与首尾空白 |
| | `TenantId` | `PLATFORM` 哨兵 + `assertAccessible`（A1 / A15） |
| | `OrgStatus` | `ENABLED / DISABLED`（A7 只允许停用） |
| | `OrgChangeType` | `ROOT_CREATED / CHILD_CREATED / MOVED / DISABLED / DELETED`，`OrgTreeChanged` 载荷 |
| `model` | `Organization` | 聚合根：`createRoot`（Saga 第 2 步）/ `platformSentinel` / `createChild` / `applyRebase` / `registerMoved` / `disable` / `markDeleted` |
| `event` | `OrgEvents` | 4 类事件：`OrgCreated`（含 `rootOrgId`）/ `OrgMoved` / `OrgDisabled` / **`OrgTreeChanged`（合并事实）** |
| `service` | `OrgTreeService` | **子树移动领域服务**：一次算好整棵子树新路径，返回 `MoveResult(toSave)` |
| | `OrgTreeCycleSpec` | 防环（物化路径前缀 O(1)） |
| | `OrgSameTenantSpec` | A1 / A15 父子同租户 |
| | `OrgDeletableSpec` | A7 存在下级/成员禁物理删除，实现 `Specification<Organization>` |
| | `Ports` | `OrgReferencePort`（A7 引用检查 ACL）/ `PlatformOrgPort` |
| `repository` | `OrgRepositories` | `findTreeByTenant` / `findSubtreeByPath` / `findRootByTenant` / `existsById` |
| `test` | `OrgDomainSmokeTest` | **109 项断言**，纯 `main`，不依赖 JUnit |

---

## 二、三个架构判断（影响 Step 4，按有主张的默认执行）

### ① 子树路径重算放领域服务，不放 application

建模文档 §4 要求「移动节点 = 改 `parentId` + 重算子树 `orgPath`，**单事务完成**」。这是**跨聚合不变量**：单个聚合根无权改写兄弟聚合，若把路径拼装交给应用层，就会出现「聚合改了 A 的路径、漏改 B」的中间态，而 `DEPT_AND_CHILD` 数据权限恰恰依赖整棵子树前缀一致——漏一个节点就是越权或漏数。

落法：

```java
// domain：算好所有新路径 + 落状态 + 返回待保存聚合
MoveResult r = orgTreeService.moveSubtree(moving, newParent, subtree, now);
// application：只负责事务边界，不得自行拼路径
tx.run(() -> r.toSave().forEach(repo::save));
```

`rebase` 的关键性质：**被移动节点与其所有后代共用同一对 `(oldParentPath, newParentPath)` 前缀**即可整体平移。例：

```
oldParentPath = /O1/        newParentPath = /O1/O9/
O5   /O1/O5/        → /O1/O9/O5/
O12  /O1/O5/O12/    → /O1/O9/O5/O12/
O13  /O1/O5/O13/    → /O1/O9/O5/O13/
```

后代 `parentId` 不变，只有 `orgPath` 变。测试钉了「3 个节点全部 rebase、未参与节点路径不动、后代 parentId 不变」。

### ② 防环改用物化路径前缀，O(1) 而非 O(树高)

`MenuTreeCycleSpec`（permission-service）靠 `parentId` 逐层回溯；组织树持有 `OrgPath`，直接用：

```java
if (moving.orgPath().contains(newParent.orgPath())) → 成环
```

`contains` 用带尾斜杠的 `startsWith`，避免 `/O1/O5/` 误匹配 `/O1/O50/`（测试专门钉了这条）。同时新增两条结构约束：**根组织禁止移动**（组织树有且仅有一个根，否则 Saga 回填的 `rootOrgId` 会失效）、**`newParent=null` 归 A5**（禁止把节点移出树成为新根）。

### ③ 物理删除复用 `OrgTreeChanged`，不臆造 `OrgDeleted`

事件表第 9 组只有 4 个 Org 事件，但租户初始化 Saga 失败补偿确实需要删根组织。落法：`Organization.markDeleted(OrgDeletableSpec, now)` 前置 A7 校验（有下级 / 有成员 → 拒绝并提示改用停用），通过后只发一条 `OrgTreeChanged(DELETED)`。

**事件风暴抑制**：子树移动时只有被移动节点发 `OrgMoved` + `OrgTreeChanged`，后代仅改路径不发事件；`affectedOrgIds` 已把整棵子树纳入合并事实，Permission 单一订阅点即可整体重建快照，无需订阅 4 类细粒度事件分别失效。

---

## 三、本轮修掉的两个真实问题

| # | 问题 | 处理 |
|---|---|---|
| 1 | **`PLATFORM_ORG` 哨兵含 `_`，与 LIKE 通配符冲突** | 初版 `OrgPath` 把 `_` / `%` 当非法段禁止，直接导致 `platformSentinel()` 构造失败。但 `_` 在 `LIKE` 中是单字符通配，`/PLATFORM_ORG/%` 会误匹配 `/PLATFORMXORG/...` → **跨组织越权**。正确解法是**输出侧转义**而非限制业务 ID 字符集（本体 A4-2 已把哨兵写死）：`subtreeLikePrefix()` 对 `\` / `%` / `_` 逐个转义，`OrgPath.LIKE_ESCAPE_CHAR = '\\'`。测试钉了「哨兵路径合法」「`/PLATFORM\_ORG/%`」「不再误匹配 `/PLATFORMXORG/`」。 |
| 2 | **`newParent=null` 被 `requireNonNull` 拦成 NPE** | 掩盖了「禁止移出树成为新根」的 A5 领域规则。改为显式 `DomainRuleViolation("A5", ...)`，与 `OrgTreeCycleSpec` 口径一致。 |

---

## 四、与上下游的对接（Step 4 落地约束）

| 对接方 | 契约 | 要求 |
|---|---|---|
| **tenant-service / Saga 第 2 步** | `OrgCreated.rootOrgId` → `Tenant.acknowledgeRootOrg(String)` | 根组织 `rootOrgId` 恒等于自身 `orgId`；一个租户只能有一个根（`findRootByTenant` 幂等检查）。Saga 失败补偿调 `markDeleted` 删根组织 |
| **permission-service / `OrgTreePort`** | `orgPathOf(orgId, tenantId)` → 返回 `OrgPath.value()`；`subtreeOrgIds(orgPath, tenantId)` → 用 `subtreeLikePrefix()` | **必须生成 `LIKE ? ESCAPE '\'`**，省略 ESCAPE 则第 3 节的转义不生效；`OrgTreeChanged` 是快照失效的唯一订阅点 |
| **auth-service / 成员隶属** | `OrgReferencePort.hasMembers(orgId, tenantId)` | 跨上下文 ACL；**C06 方案 A 已裁决**：Step 4 用**事件驱动的本地快照**实现（复用 A21 高优先级通道，消费第 3 组 `MemberJoined` / `MemberLeft` 按 `orgId` 聚合成员数），禁止实时 Feign 复核 / 主动拉取补偿；不直连 Auth 库。**【C06 口径澄清】** D 组原文「与字典 `ItemNotReferencedSpec` 同口径」不成立 —— 字典走 OHS **实时查**，是快照口径的唯一已裁决例外，二者不同口径；现行语义以 `02` §第一部分2 条款为准 |
| **达梦 DDL** | 唯一索引 `(tenant_id, org_path)` | 禁 MySQL 专有路径函数；`org_path` 用 VARCHAR 而非 CLOB（要建索引）；子树查询只走 `LIKE ... ESCAPE` |

---

## 五、待办与本体建议（A20 已闭环）

1. ✅ **「单父树无环」已由本体 V2.3 补 A20 闭环**（`../02-本体变更单/07-本体变更单-V2.2至V2.3.md`）：单父 / 无环 / 唯一根 / 物化路径完整性 / rebase 原子性统一归 A20；本模块 13 处 `DomainRuleViolation("A5")` 与测试期望 axiom 全部改为 `A20`。**A1 同租户、A7 禁删、A15 平台域保持不变**；A5 回归「菜单-权限单一来源」本义。
2. ✅ **`OrgStatus` 值域已由本体 V2.4 明确**（`../02-本体变更单/08-本体变更单-V2.3至V2.4.md`）：`{ENABLED, DISABLED}` 单向终态、幂等，不新增 `DELETED` 态（删除用 `deleted` 布尔标记）；不提供 `enable()`、不做状态回流。
3. ✅ **`OrgReferencePort.hasMembers` 的快照时效已由 C06 方案 A 闭环**：三处跨上下文读统一「事件驱动本地快照」，复用 `TenantStatusPort` 的 A21 高优先级通道（partition key = `tenantId` + 失败重试 + 死信告警），**否决「删除前实时 Feign 复核」**；事件源为既有第 3 组 `MemberJoined` / `MemberLeft`，零新增事件。成员变动到 A7 删除校验之间的一致性窗口属**已接受取舍**，不自行补二次确认或实时复核。**本轮不改任何 `.java`、不升本体**，详见 `02` §第一部分2 与 `README-C06-ACL快照时效统一策略交付说明.md`。
4. ✅ **停用是否级联子树已由本体 V2.4 闭环**：采纳方案 B + **B2 派生有效态**，`effectiveStatus` = 本节点 `status` ∧ 沿 `orgPath` 全部祖先 `status`（AND）；由 `OrgEffectiveStatusResolver` 只读派生，**不写子树 status、不发子树事件**，`disable()` 零变更。作用范围收敛到 **R1 仅结构层**（禁挂新子 / 禁移入 / 树灰显），不影响 A2 / A6 / A14。
5. ✅ 上一轮遗留的 tenant 事件缺口（`enable()` / `extendExpire()` 无对应事件）与 Saga 不变量无编号，**已由本体 V2.2 闭环**（A21 + `TenantEnabled` / `TenantExpireExtended`），见 `README-V2.2-租户生命周期事件完备性交付说明.md`。

---

## 六、验证结果

```
javac --release 17 -Xlint:all  main → 0 error / 0 warning，229 class
                              test → 0 error / 0 warning
DomainSmokeTest            21 项 ✓（基线未回归）
LayeredSmokeTest           37 项 ✓（基线未回归）
PermissionDomainSmokeTest  63 项 ✓（基线未回归）
TenantDomainSmokeTest      67 项 ✓（基线未回归）
OrgDomainSmokeTest        109 项 ✓
                          ─────────
                          合计 297 项断言全部通过
mvn -q -DskipTests compile → 成功（6 POM / 5 模块 / 141 Java 文件）
源码扫描 → org-service 无任何框架 import、无 auth / permission / tenant import
```

---

## 七、下一项

按「一项一项来」继续 **`dict-service` domain**：`DictionaryType` / `DictionaryItem` 两聚合、`BuiltInDictProtectSpec`(A7)、`ItemNotReferencedSpec`(A9，引用检查统一走开放接口 ACL)、**`sys_member_status` 与 `sys_identity_status` 必须分型**（P1-6 修复），以及 `DictionaryChanged` 触发前端字典缓存失效。做完照例带一个 commit hash 回来。
