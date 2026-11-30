# V2.4 交付说明 —— 组织有效停用（B2 派生）与 A16 判定主体收紧

> 待办 4 与待办 5 一次性终决：`4=B`（级联语义）、`4b=B2`（派生有效态）、
> `4c=R1`（作用范围仅结构层）、`5=A`（A16 随本版入本体条文）。
> 严格按「**本体变更 → DDD 模型 → 代码**」顺序落地；本轮一次交付、一次本地 commit，**不 push**。
>
> 权威依据：`../02-本体变更单/08-本体变更单-V2.3至V2.4.md`

---

## 一、本轮结论

| 项 | 结果 |
|---|---|
| 本体 | V2.3 → **V2.4**，性质为「语义澄清 + 派生属性定义 + 公理判定主体收紧」，不是新增业务能力 |
| 新增派生属性 | `Organization.effectiveStatus`（只读，`= status ∧ 沿 orgPath 全部祖先 status` 的 AND） |
| 值域明确 | `Organization.status` = `{ENABLED, DISABLED}`，单向终态 `ENABLED → DISABLED` 且幂等；无 `enable()`、无 `DELETED` 态 |
| 条文修订 | **A7** 补 4 款（单向终态 / 派生承载 / R1 边界 / 零事件）、**A20** 第 5 款（有效停用节点不得挂新子、不得作为移动目标父）、**A16**（互斥判定主体唯一为 `identityId`） |
| 新增公理编号 | **无**，A1~A21 保持连续；下一条新公理仍从 **A22** 顺延 |
| 新增事件 / 枚举 / 状态流转方法 / 聚合 | **全部为 0**；`disable()` **零变更**（仍只写本节点、不写子树、发 `OrgDisabled` + 一条 `OrgTreeChanged(DISABLED)`） |
| 作用范围 | **R1 仅结构层**：禁挂新子 / 禁作为移动目标父 / 树灰显；**明确不影响 A2 登录、A6 数据范围、A14 会话复核**（否决 R2） |
| A16 落地边界 | 只把口径写入本体、建模与代码注释；`permission-service` 签名与事件契约**不改**，Step 4 由 Auth ACL 提供 `identityIdOf(userId)` 后统一收紧 |
| 工程版本 | 7 个 POM `2.3.0-SNAPSHOT` → **`2.4.0-SNAPSHOT`** |

### 为什么是 B2 而不是 B1（真改整棵子树 `status`）

| | B1：存储态级联 | **B2（本版）**：只读派生 `effectiveStatus` |
|---|---|---|
| 语义 | 停用父节点 = 整支 `DISABLED` | 停用父节点 = 整支**有效停用**，子树自身 `status` 不变 |
| 可逆性 | 当前无 `enable()` ⇒ 整棵子树永久不可用；要恢复必须补状态回流公理 + `OrganizationEnabled` 事件 + 前端缓存失效，等于把 V2.1 字典那轮重做一遍 | **零恢复成本**：派生值随祖先状态实时计算，无需任何补偿动作 |
| 事件 / 存储 | 每个后代都要发事件或扩 `affectedOrgIds`；子树 N 行 UPDATE | **零新事件、零写入**，`OrgTreeChanged` 载荷语义不变 |
| 代价 | — | 查询侧需按 `OrgPath` 段筛出祖先链（段已在物化路径中，O(树高)）；下游灰显依赖快照时效 |

B2 给出与 B1 完全一致的业务观感，却不需要打开本体里根本不存在的「组织启用」状态流转。

---

## 二、逐层改动清单

| 层 | 文件 | 改动 |
|---|---|---|
| 本体 | `../01-本体与建模/01-通用后台基础领域本体与限界上下文.md` | 升 V2.4；版本历史 +V2.4；§3 Organization 补 `status` 值域与 `effectiveStatus` 派生属性；§5 A7 补 4 款 / A20 第 5 款 / A16 收紧主体；§7 OWL 增量；上下文清单 1/3/4 行与 Org→Permission 映射同步；决策记录 13 → 15；风险表 +3 行；Roadmap Step 1 状态 |
| 本体 | `../02-本体变更单/08-本体变更单-V2.3至V2.4.md` | **新建**：变更性质、B2/R1 选型论证、派生属性三条硬约束、条文精确文本、OWL 增量、逐层影响矩阵、验证口径、剩余待办 |
| 建模 | `../01-本体与建模/02-DDD建模-聚合图与领域事件清单.md` | 升 V2.4；头部同步说明；§4 Org 类图补 `EffectiveOrgStatus` / `OrgEffectiveStatusResolver` / `createChild(parentEffective)`，不变量表补派生规则与 R1 边界；§3 Permission 补 A16 `identityId` 口径；事件总表第 9 组标注**零新增事件** |
| domain · org | `EffectiveOrgStatus.java` | **新建**：不可变 record 值对象（派生结果 + 停用祖先 ID 列表），`ofSelf` / `derive` / `reason` 三分支 |
| domain · org | `OrgEffectiveStatusResolver.java` | **新建**：祖先链完整性校验（A20 / A1）+ AND 派生（A7）+ 平台哨兵豁免（A15）+ R1 两个前置判定 |
| domain · org | `Organization.java` | 类注释补 V2.4 / A7；**新增 6 参 `createChild(..., EffectiveOrgStatus, Instant)` 重载**；原 5 参签名委托 `ofSelf(status)` 保持兼容；**`disable()` 一字未改** |
| domain · org | `OrgTreeService.java` | **新增 5 参 `moveSubtree(..., EffectiveOrgStatus, Instant)` 重载**；抽出私有 `doMove`；原 4 参签名行为完全不变 |
| domain · org | `OrgStatus.java` / `OrgRepositories.java` / `Ports.java` | 仅注释：值域与单向终态、派生链取数口径（明确**不新增端口**）、R1 第③项归属 Step 4 Auth ACL |
| domain · permission | `DutySeparationSpec.java` / `Ports.java` / `RoleAssignment.java` / `PermissionEvents.java` | **仅注释**补 A16 V2.4 口径与 Step 4 映射边界；签名与事件契约一字未改 |
| test | `OrgDomainSmokeTest.java` | **新增 5 组 64 项断言**：值对象 / Resolver 派生与豁免 / 祖先链完整性 / R1 边界与兼容签名 / 零状态写入与无 `enable()` |
| 工程 | 7 个 POM | 版本升 `2.4.0-SNAPSHOT`；父 POM 注释与 org-service 模块描述同步 V2.4 |
| 文档 | `README-V2.4-组织有效停用与A16主体收紧交付说明.md` | **新建**（本文） |
| 文档 | 6 份历史 README + 3 份历史变更单 | 历史文档中的 V2.4 待办行全部刷新为「✅ V2.4 已闭环」；`hasMembers` 快照时效与 A16 映射顺延 C 组 |

---

## 三、四个需要留痕的判断

**1. 4 参 `moveSubtree` 签名刻意「不启用」R1 判定**
A20 第 5 款修订后要求「有效停用节点不得作为子树移动的目标父节点」，但这一判定需要祖先链上下文。若让 4 参签名悄悄多出一条拒绝规则，就会改变 V2.3 的既有行为（当时 `moveSubtree` 不检查 `newParent.status()`），与「组织停用业务行为零变更」的承诺冲突。因此本版**只在显式传入 `EffectiveOrgStatus` 的 5 参重载上做 R1 判定**；4 参委托 `doMove(..., null)` 完全保持原逻辑。Step 4 查询侧须收敛到 5 参重载，已登记为 C 组待办。

**2. 祖先链一律按「数据损坏」拒绝，绝不宽容放行**
`effectiveStatus` 是安全边界：漏传 / 乱序 / 缺段 / 路径前缀不符 / 跨租户时，若宽容地按 `ENABLED` 放行，已停用分支就能重新挂上新节点。`OrgEffectiveStatusResolver` 强制 `orgPath` 段与祖先集合逐一对应、深度递增、同租户（A20 / A1），任何不满足即抛领域异常。含 `null` 的祖先链也统一按 A20 拒绝——为此刻意不用 `List.copyOf`（它会先抛 NPE 绕过口径）。

**3. A16 只入册、不改实现，避免跨上下文半改状态**
本体已收紧为「互斥判定主体唯一是 `identityId`（自然人）」，但 `permission-service` 的 `DutyAssignmentPort` / `DutyConflictRejected` / `RoleAssignment` 都沿用建模 V2.0 的 `userId`。本轮若只改一半，会造成本体与实现两套口径、且跨上下文事件契约不一致。故明确登记为 **Step 4 前置**：由 Auth ACL 提供 `identityIdOf(userId)` 完成映射后统一收紧；`auth-service` 的 `DutySeparationSpec` 已按 `identityId` 实现，可作为落点参照。

**4. `effectiveStatus` 不是聚合字段，也不进任何事件**
测试用反射钉住：`Organization` 无 `effectiveStatus` 字段、无 `enable()` 方法；`OrgStatus` 仅 2 个枚举值；`disable()` 的 2 条事件 payload 不含 `effectiveStatus` / `disabledAncestorIds`，`affectedOrgIds` 仍只含被停用节点，且不出现任何 `*Enabled` 事件类型。这是「只读派生、不落库、不入事件、不参与状态流转」四条硬约束的可执行证据。

---

## 四、验证结果

```
javac --release 17 -Xlint:all   main → 0 error / 0 warning，154 个 Java 文件 → 257 class
                               test → 0 error / 0 warning（6 个测试文件）
六套冒烟测试：
  DomainSmokeTest            21 项 ✓（基线未回归）
  LayeredSmokeTest           37 项 ✓（基线未回归）
  PermissionDomainSmokeTest  64 项 ✓（基线未回归）
  TenantDomainSmokeTest      79 项 ✓（基线未回归）
  OrgDomainSmokeTest        173 项 ✓（109 → 173，新增 64 项 V2.4 断言）
  DictDomainSmokeTest       138 项 ✓（基线未回归）
                            ─────────
                            合计 512 项断言全部通过
mvn -q -DskipTests compile → EXIT=0（7 POM / 6 模块 / target 257 class，版本 2.4.0-SNAPSHOT）
```

> **五套基线不变是预期结果**：本轮是语义澄清 + 只读派生，业务行为零变更。`OrgDomainSmokeTest` 新增的 64 项全部针对新能力；若 `disable()` 或 4 参 `moveSubtree` 行为有偏移，既有 109 项断言会立即失败。

**残留扫描**
- `2.3.0-SNAPSHOT` POM 残留：**0**；`2.4.0-SNAPSHOT` POM：**7**；
- 全仓 `"A22"` 字面量：**0**（本版不占新公理号）；
- `Organization` 中 `enable(` 方法声明：**0**（唯一命中是注释「无 `enable()`」）；
- `OrganizationEnabled` 事件类：**0**（2 处命中均为「不引入该事件」的注释与测试断言字符串）；
- `effectiveStatus` 出现在 `payload()` / `registerEvent` / `status` 赋值右侧：**0**（唯一命中是测试反向断言）；
- `effectiveStatus` 作为聚合字段声明：**0**（唯一命中是变量名 `effectiveStatusResolver`）；
- Markdown 中 V2.4 当前态待办行：**0**（历史留痕均标注「已闭环」）。

---

## 五、剩余待办（本版未处理，顺延）

| 组 | 内容 | 状态 |
|---|---|---|
| B | `OrgStatus` 值域 ✅、组织停用级联语义 ✅ | **V2.4 已闭环** |
| C | Step 4 前置：`TenantInitFailed` / `DutyConflictRejected` 独立 Outbox、**A16 `identityIdOf(userId)` ACL 映射（本版入册）**、`OrgReferencePort.hasMembers` 快照时效、Saga 补偿顺序与幂等、各上下文 `DomainRuleViolation → HTTP` 映射（含 A20）、ACL 快照时效、三员矩阵细粒度约束、**查询侧收敛到 5 参 `moveSubtree` 重载** | ⏳ Step 4 前 |
| C′ | R1 第③项「禁止向有效停用分支挂载新成员」由 Step 4 Auth ACL 落地（domain 层无成员聚合，本版只定义边界） | ⏳ Step 4 |
| D | `config-service` / `file-service` / `audit-service` ✅ 均已闭环 | ✅ **D 组已全部闭环** |
| E | 历史留痕清理（`README-Step3续-三层交付说明.md` §八、`../03-审计与台账/03-进度审计报告.md`） | ⏳ 非真实待办 |
| — | GitHub 推送（待办清零 + 写权限） | ⏸ 未执行 |

> 本版**不占用 A22**；下一版若新增公理仍从 A22 起顺延。

---

## 六、提交

本轮全部改动以**一次本地 commit** 交付，不 push、不改写远程历史。commit hash 见对话回复。
