# V2.3 交付说明 —— A20 单父树无环公理（编号空洞闭合）

> 待办 3，方案 **A**（补显式公理），否决方案 B（写成 A5 补充条款）。
> 严格按「**本体变更 → DDD 模型 → 代码**」顺序落地；本轮一次交付、一次本地 commit，**不 push**。
>
> 权威依据：`../02-本体变更单/07-本体变更单-V2.2至V2.3.md`

---

## 一、本轮结论

| 项 | 结果 |
|---|---|
| 本体 | V2.2 → **V2.3**，新增 **A20（树形结构单父无环公理）** |
| 编号 | A1~A21 由「A19 → A21 跳跃」变为**连续无空缺**；下一条新公理从 A22 顺延 |
| A5 | 语义收窄为「菜单-权限单一来源」，不再承载树结构约束 |
| 代码 axiom 迁移 | **31 处** `"A5"` → `"A20"`（org 26 / permission 5） |
| 保留 `"A5"` | **2 处**，均为 A5 本义（`Permission.markDeleted` 被菜单绑定禁删 + 对应测试断言） |
| 业务行为 | **零变更**（无新增/删除聚合、实体、值对象、事件、枚举、方法、字段） |
| 工程版本 | 7 个 POM `2.2.0-SNAPSHOT` → **`2.3.0-SNAPSHOT`** |

---

## 二、逐层改动清单

| 层 | 文件 | 改动 |
|---|---|---|
| 本体 | `../01-本体与建模/01-通用后台基础领域本体与限界上下文.md` | 升 V2.3；§5 插入 A20 条文（6 款 + 边界 + 编号说明）、A5 补收窄说明、A6 补路径合法性引用、删除 A21 下的「编号留位」；§7 OWL 补 `Class: Organization` / `Class: Menu` / `Axiom: TreeStructure`；上下文映射表 3/4 行挂 A20；§3 属性与关系表挂 A20；决策记录 12→13；风险表 +2 行；Roadmap Step 1 状态 |
| 本体 | `../02-本体变更单/07-本体变更单-V2.2至V2.3.md` | **新建**，记录变更性质、编号分配、A20 精确条文、迁移矩阵、边界判断、影响矩阵、验证口径、剩余待办 |
| 建模 | `../01-本体与建模/02-DDD建模-聚合图与领域事件清单.md` | 升 V2.3；§3 Menu 不变量与规约挂 A20、§4 Org 规约与不变量挂 A20（含 `LIKE ? ESCAPE`）；`MenuTreeChanged` 备注消歧；头部补同步说明 |
| domain · org | `OrgPath.java` | 3 处 → A20；类注释标明 A20 物化路径完整性与四条边界 |
| domain · org | `OrgId.java` | 1 处 → A20；注释改「A20 物化路径完整性」 |
| domain · org | `Organization.java` | 3 处 → A20；类注释改 A20 并留 V2.3 迁移说明 |
| domain · org | `OrgTreeService.java` | 3 处 → A20；类注释补「根约束分层」、`newParent=null` 注释改 A20 |
| domain · org | `OrgTreeCycleSpec.java` | 4 处 → A20；删除「暂归 A5、待 V2.1 补号」历史注释，改写为 V2.3 公理归位 |
| domain · org | `OrgSameTenantSpec.java` / `OrgRepositories.java` | 仅注释补 A20 边界 / 路径完整性依据，**代码 axiom 保持 A1 / A15** |
| domain · org | `OrgDomainSmokeTest.java` | 12 处期望 axiom → A20；5 处用例描述 `(A5)` → `(A20)`；类注释改 A20 |
| domain · permission | `MenuTreeCycleSpec.java` | 3 处 → A20；注释补「根约束分层」与 A1 边界；删除待补号注释 |
| domain · permission | `Menu.java` | `moveTo()` 注释 `A5 / A1` → `A20 / A1`；`bindPermKey()` 的 A5 注释显式标注「本义，V2.3 保留」 |
| domain · permission | `PermissionDomainSmokeTest.java` | 2 处期望 axiom → A20；**新增 1 项断言**钉住「菜单树允许多个顶级节点」；类注释加 A20 |
| 工程 | 7 个 POM | 版本升 `2.3.0-SNAPSHOT`；org / permission 模块描述补 A20 |
| 文档 | 4 份 `README-Step3续-*交付说明.md` + `README-V2.1` / `README-V2.2` + `05` / `06` 变更单 | 「A20 待补 / 暂归 A5 / 编号跳跃」全部刷新为「V2.3 已闭环」；后续待办由「V2.3」顺延为 **V2.4** |
| 文档 | `README-V2.3-A20单父树无环公理交付说明.md` | **新建**（本文） |

---

## 三、A20 条文要点（完整版见本体 §5 / 变更单 §三）

1. **单父 / 无环**：每节点至多一个 `parentId`；链不得回到自身，禁止移到自身子树；历史环视为数据损坏。
2. **根约束分层（本轮核查新发现，两类树不同）**：
   - **组织树**：每租户有且仅有一个根，禁止 `newParent=null`、禁止根移动；
   - **菜单树**：允许多个顶级节点（`parentId=null` 即顶级），不要求唯一根。
3. **物化路径完整性**（仅 Organization）：`/O1/O5/O12/` 格式、段合法、`rebase()` 前缀一致、子树查询输出侧转义 `_` / `%` 并生成 `LIKE ? ESCAPE '\'`。
4. **结构变更原子性**：移动 = 改 `parentId` + 整棵子树重算，单事务；后代不发细粒度事件。
5. **节点合法性**：标识不得与父相同、停用节点不得挂新子、名称非空。

**明确不覆盖**：跨租户 / 平台域（A1 / A15）、`permKey` 绑定与菜单派生（A5）、禁删（A7）、数据权限按路径展开（A6）。

---

## 四、四个需要留痕的判断

**1. 上一轮措辞更正：A1 不改挂 A20**
待办 3 选项 A 写的是「把暂归 `A5` / `A1` 的 axiom 统一改挂 A20」。核查代码后修正为——**只迁移 `A5` 中的树结构判定**。组织父子同租户、父菜单不存在/跨租户属于 A1 租户隔离本义，平台哨兵属于 A15，若改成 A20 会丢失隔离语义，排障时无法按公理定位边界。故 `OrgSameTenantSpec`、`MenuTreeCycleSpec` 的父菜单查找、`Organization.assertNotPlatformSentinel` 等**全部保留原 axiom**。

**2. 组织树与菜单树不能复用同一根约束实现**
`OrgTreeService` 对 `newParent=null` 抛 A20，`MenuTreeCycleSpec` 对空 `newParentId` 直接放行。若按「统一改挂 A20」顺手把两者统一成「唯一根」，会把「菜单移到顶级」这一合法操作判成违规。A20 条文、OWL `Axiom: TreeStructure`、建模文档与新增测试断言四处分层写死。

**3. A5 本义 2 处刻意不改**
`Permission.markDeleted()` 的「权限项仍被菜单展示绑定，禁止删除」与 `Menu.bindPermKey()` 的展示绑定，都是「菜单-权限单一来源」，与树结构无关。全仓扫描后仅剩这 2 个 `"A5"` 字面量，是**期望结果**而非漏改。

**4. 不扩展 `auth-service/ApiErrors`**
该 switch 属于 Auth 上下文接口层，A20 由 Org / Permission 抛出；若只为 A20 追加 `409` 而 A18/A19/A21 仍走 `default -> 400`，会造成同一张表口径不一致。统一留到 **Step 4 各上下文 `@RestControllerAdvice`** 落地，已登记为 C 组待办。本阶段 A20 仍映射 `400 DOMAIN_A20`。

---

## 五、验证结果

```
javac --release 17 -Xlint:all  main → 0 error / 0 warning，255 class（152 个 Java 文件）
                              test → 0 error / 0 warning（6 个测试文件）
六套冒烟测试：
  DomainSmokeTest            21 项 ✓（基线未回归）
  LayeredSmokeTest           37 项 ✓（基线未回归）
  PermissionDomainSmokeTest  64 项 ✓（63 → 64，新增 A20 多顶级节点断言）
  TenantDomainSmokeTest      79 项 ✓（基线未回归）
  OrgDomainSmokeTest        109 项 ✓（12 处期望 axiom 全部改为 A20 后仍通过）
  DictDomainSmokeTest       138 项 ✓（基线未回归）
                            ─────────
                            合计 448 项断言全部通过
mvn -q -DskipTests compile → EXIT=0
```

> **断言数几乎不变是预期结果**：本轮是纯 axiom 归属迁移，业务行为零变更。若有任何一处漏改，`expectViolation(name, axiom, action)` 会因 axiom 不匹配立即失败——这是迁移完整性的最强证据。

**残留扫描**
- org / permission 树结构判定中 `"A5"` 字面量：**0**（仅剩 2 处 A5 本义）；
- `SAGA-INIT` 代码字面量：**0**；
- `2.2.0-SNAPSHOT` POM 残留：**0**；
- 全仓 Markdown 中「A20 待补 / 暂归 A5 / 编号跳跃」的**当前态**表述：**0**（历史变更单保留留痕但均标注「已闭环」）。

---

## 六、剩余待办（本轮未处理）

| 组 | 内容 | 状态 |
|---|---|---|
| B | `OrgStatus` 值域明确、组织停用是否级联子树 | ✅ **V2.4 已闭环**（`README-V2.4-组织有效停用与A16主体收紧交付说明.md`：B2 派生有效态 + R1 仅结构层） |
| C | `OrgReferencePort.hasMembers` 快照时效、A16 `identityIdOf(userId)` ACL 映射（V2.4 已入册） | ⏳ 转 C 组，Step 4 前 |
| C | Step 4 前置：`TenantInitFailed` / `DutyConflictRejected` 独立 Outbox、Saga 补偿顺序与幂等、**各上下文 `DomainRuleViolation → HTTP` 映射（含 A20）** | ⏳ Step 4 前 |
| D | `config-service` / `file-service` / `audit-service` ✅ 均已闭环 | ✅ **D 组已全部闭环** |
| E | 历史留痕清理（`README-Step3续-三层交付说明.md` §八、`../03-审计与台账/03-进度审计报告.md`） | ⏳ 非真实待办 |
| — | GitHub 推送（待办清零 + 写权限） | ⏸ 未执行 |

---

## 七、提交

本轮全部改动以**一次本地 commit** 交付，不 push、不改写远程历史。commit hash 见对话回复。
