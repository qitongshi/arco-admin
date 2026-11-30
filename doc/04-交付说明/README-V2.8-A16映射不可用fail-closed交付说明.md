# V2.8 交付说明 —— A16「映射不可用即拒绝授权」补充款（C07 闭环）

> **决策链**：第 5 项 `A`（进 Step 4，先清 C 组）→ C01 `B`（V2.5）→ C02 `B`（V2.6）→ C03 `B`（文档口径）→ C04 `A`（文档口径）→ C05 `B+B+A`（V2.7）→ C06 `A`（建模文档级技术机制统一）→ **C07 两拍 `A + A`**：主方向 **A**（沿用 C06 方案 A 的事件驱动本地映射快照）、第 2 拍 **A**（映射不可用 ⇒ **fail-closed 拒绝授权并留痕**）。**两拍均采纳助手倾向 A**。
> **变更性质**：**不新增公理号**，在 **A16 增补「映射不可用即拒绝授权」款**，本体 **V2.7 → V2.8**。补的是 V2.4「判定主体收紧」之后**故障期的领域行为**（V2.7 零定义），属业务规则，故按「本体 → DDD 模型 → 代码」走**全链路**——**与 C06 那种本体零改动的纯文档级裁决不同**。**不新增概念 / 属性 / 事件 / 事件字段 / 枚举 / 状态流转方法 / 异常码 / 公理编号**；A1~A23 序列不变，**A24 仍空**。
> 本轮**一次交付、一次本地 commit**；**不推送**（推送条件仍为「待办清零 + 解决 GitHub 写权限」）。
> 完整条文、两拍取舍论证与逐层影响矩阵见 `../02-本体变更单/13-本体变更单-V2.7至V2.8.md`；决策链细节见 `README-C07-identityId映射落点裁决交付说明.md`。

---

## 一、闭环了什么

| 项 | V2.7 现状 | 问题 |
|---|---|---|
| A16 判定主体 | V2.4 已收紧为 `identityId`（自然人），`userId` 不得作为主体 | 已入条文，但 `permission-service` 仍按 `userId` 调 `DutyAssignmentPort`，V2.4 明确「Step 4 由 Auth ACL 提供 `identityIdOf(userId)` 后统一收紧」 |
| 映射由谁提供 | 本体零定义 | C07 主方向 A：沿用 C06 方案 A 的**事件驱动本地映射快照**（第 3 组 `MemberJoined` / `MemberLeft` 载荷**同时带 `userId, identityId`**） |
| 映射拿不到时怎么办 | **本体零定义** | 快照必然存在未命中 / 事件延迟 / 死信 / 历史数据缺映射窗口；该窗口的行为是 **A16 安全判定的业务规则**，不能由 8 个上下文的 ACL 适配器各写一套 |

台账 C07 行原文即为「三员互斥从『租户内成员维度』升到『自然人维度』，**映射失败时的兜底策略须定**」。本版把这条兜底策略写进本体，而不是留在代码里。

### 最易踩反的一处：空集在两个端口方向相反

| 端口 | 收集什么 | 返回空集的含义 | 空集是 |
|---|---|---|---|
| `PermissionGrantSpec.activeRoles` | **权限** | 无权限 ⇒ 鉴权自然为 false（代码注释原文） | **fail-closed** |
| `DutyAssignmentPort.dutiesOf` | **已持有职责，用于查冲突** | `conflictDuties` 只剩 `targetDuty` ⇒ `conflictsAtPlatform` false、`held.size()==1` ⇒ **放行授权** | **fail-open** |

所以「沿用 A3 的空集 fail-closed」在这里**恰好是安全漏洞**。A16 补充款明文写死：`dutiesOf` 空集**只允许**表示「确实无履职身份」，「映射不可用」必须抛异常，二者不得混用。

---

## 二、A16 补充款（精确条文）

> **【V2.8 补充款 · 映射不可用即拒绝授权（C07 两拍 A + A）】**：`identityIdOf(userId)` 映射**不可用**（本地快照未命中 / 事件延迟 / 死信 / 历史数据缺映射）时，A16 前置校验**必须拒绝授权**，按既有 A16 异常码抛 `DomainRuleViolation("A16")`；**禁止把「映射不可用」降级为空集继续判定**——`DutyAssignmentPort.dutiesOf` 返回空集只表示「确实无履职身份」，冲突检测会把它当作无冲突而放行，构成**静默 fail-open**，恰好漏掉 A16 最怕的跨租户兼任。授权被拒后，由 application 经既有**独立 Outbox** 发布 `DutyConflictRejected` 留痕（`conflictDuties` 为空集，**载荷字段不变**）。
> 映射来源沿用 **C06 方案 A** 的事件驱动本地快照（第 3 组 `MemberJoined` / `MemberLeft` 载荷同时带 `userId, identityId`），**禁止主动拉取补偿、禁止实时 Feign 复核**（不得回退到被否决的 B / C）。
> 本款**不占新公理号**：它定义的是 A16 既有权责在故障期的行为，不是独立公理；A1~A23 序列与 A24 空缺状态不变。**不新增概念 / 属性 / 事件 / 事件字段 / 枚举 / 状态流转方法 / 异常码**；**不改端口签名、不改事件契约**（V2.4 落地边界继续有效）。

**OWL 增量**（本体 §7）：

```
Axiom: DutyMappingFailureClosed            (A16 补充款, V2.8 新增; 不占 A24)
  identityIdOf(userId) = ⊥ ⇒ DomainRuleViolation(A16) ∧ ¬grant(role)
  dutiesOf(...) = ∅ ⇔ genuinelyNoDuty
  identityIdOf(userId) = ⊥ ⇏ dutiesOf(...) = ∅      (禁止静默降级为 fail-open)
  ¬grant(role) ⇒ emit(DutyConflictRejected) via independent Outbox
    conflictDuties = ∅ ∧ payloadFields unchanged
  mappingSource = eventDrivenLocalSnapshot(MemberJoined ∪ MemberLeft)
  ¬pullCompensation ∧ ¬realtimeFeignFallback
  ¬newAxiomNumber ∧ ¬newExceptionCode ∧ ¬newEvent ∧ ¬newEventField ∧ ¬newConcept
```

---

## 三、交付清单

| 层 | 文件 | 改动 |
|---|---|---|
| 本体 | `../01-本体与建模/01-通用后台基础领域本体与限界上下文.md` | 升 **V2.8**；版本史补 C07；§5 A16 增补款；A23 编号说明补「V2.8 未占 A24」；§7 OWL 增 `Axiom: DutyMappingFailureClosed`；决策记录 17→18 项；风险表补 2 行；Roadmap Step 1 改 V2.8 |
| 变更单 | `../02-本体变更单/13-本体变更单-V2.7至V2.8.md` | **新建**：两拍裁决、空集方向辨析、与 C06 边界、影响矩阵、不扩张清单 |
| 建模 | `../01-本体与建模/02-DDD建模-聚合图与领域事件清单.md` | 升 **V2.8**；C06 条款「统一范围」**三处 → 四处**；实现约定第 7 条同步；事件总表第 3 组订阅方补 `Permission(映射快照，C07)`；§3 `DutySeparationSpec(A16)` 不变量补补充款；决策记录补 C07 行；风险补第 13 条 |
| 代码契约 | `permission-service/.../service/Ports.java` | `DutyAssignmentPort` Javadoc 钉死「映射不可用必须抛 A16、禁止返回空集」；**接口签名不变** |
| 代码口径 | `DutySeparationSpec.java` / `PermissionEvents.java` / `RoleAssignment.java` | 补 A16 补充款注释；**逻辑零改动、载荷零改动** |
| 测试 | `permission-service/src/test/java/PermissionDomainSmokeTest.java` | 新增桩 `MappingUnavailableDutyAssignment` + **9 条断言**（64 → 73） |
| 构建 | `backend/pom.xml` + 9 个子模块 | `2.7.0-SNAPSHOT` → `2.8.0-SNAPSHOT`（10 个） |
| 交付说明 | permission / tenant 两份 Step 3 续 | ⏳ 行改 ✅ C07 闭环，补 V2.8 修订注记 |
| 交付说明 | 本文件 + `README-C07-...` | **新建** |
| 台账 | `../03-审计与台账/09-Step4前置-C组待办台账.md` | C07 → ✅、L1 剩 3 项、进度 7 闭环 / 12 登记态、下一项 C08 |

---

## 四、代码落点：为什么 domain 逻辑零改动

核查确认 **permission-service 没有 infrastructure 层**（只有 domain + 测试），且 V2.4 落地边界明确「不改端口签名、不改事件契约，映射只在 Auth ACL 侧完成」。因此 fail-closed 的执行点是：

```
ACL 适配器 dutiesOf(userId, ...)
  ├─ 查 userId → identityId 本地快照
  ├─ 命中 → 返回该 identityId 已持有的职责集合（正常路径）
  └─ 未命中 → 抛 DomainRuleViolation("A16")   ← A16 补充款约束的是这里
                    ↓ 异常冒泡，domain 不吞
        DutySeparationSpec.assertGrantAllowed 不返回 → 授权被阻断
                    ↓ application 捕获
        独立 Outbox 发布 DutyConflictRejected（conflictDuties = ∅，载荷不变）
```

所以 **domain 侧不需要改逻辑**，只需要在端口契约上把「禁止返回空集」钉死，并用冒烟测试证明「异常不被吞、授权被阻断、正常空集仍放行」。这不是偷懒——把 fail-closed 塞进 domain 会逼着改端口签名或新增异常类型，正好违反 V2.4 边界与「不新增异常码」的承诺。

**新增 9 条断言覆盖**：平台层 / 租户层授权被阻断（均报 A16）、`conflictDuties` 不返回空集、正常空集仍放行、授权被阻断不产生 `RoleGranted`、空集 `conflictDuties` 合法、载荷仍 3 键且无 `reason`、`DutyAssignmentPort` 仍 2 个方法、`DutyConflictRejected` 仍 5 个组件。

---

## 五、验证结果（实跑）

| 项 | 结果 |
|---|---|
| `javac --release 17 -Xlint:all` | main 194 文件 → **313** class、test 9 文件 → **34** class（新增桩类），**0 error / 0 warning** |
| 九套纯 main 冒烟 | 全部 RC=0，合计 **1143** 项断言（C06 基线 1134 → 1143）<br>`DomainSmokeTest 21` / `LayeredSmokeTest 37` / **`PermissionDomainSmokeTest 73`（64→73）** / `TenantDomainSmokeTest 79` / `OrgDomainSmokeTest 173` / `DictDomainSmokeTest 138` / `ConfigDomainSmokeTest 206` / `FileDomainSmokeTest 199` / `AuditDomainSmokeTest 217` |
| `mvn -q -DskipTests compile` | `EXIT=0` |
| 版本 | `01` / `02` 均 **V2.8**；`A1~A23` 口径不变、`A24` 无占用；10 个 POM 全 `2.8.0-SNAPSHOT`、`2.7` 残留 0 |
| 事件总表 | 仍 **12 组**、第 13 组 0 处；第 3 组订阅方含 Permission(C07)；**零新增事件 / 零载荷变更** |
| 源码禁令 | 框架 import 0 / 跨上下文 import 0；`audit-service` main `implements DomainEvent` 0、`registerEvent(` 0 |
| 不扩张 | `DutyAssignmentPort` 仍 2 方法、`DutyConflictRejected` 仍 5 组件 / payload 3 键；异常码沿用 `A16`、无新码 |
| 文档 | 本体 A16 补充款 1 处、OWL `Axiom: DutyMappingFailureClosed` **定义 1 处**（全文 2 处命中：§7 OWL 定义 1 + 版本史引文 1，与 C05 的 `NumericValueDomain` 同款）；`02` C06 条款「四处」1 处；`09` C07 → ✅ / L1 剩 3 项 / 下一项 C08 |

---

## 六、已接受代价与红线

1. **可用性代价**：fail-closed 使快照冷启动 / 事件延迟 / 死信期间**三员相关授权全部被阻断**。这与 C06 方案 A 已接受的「窗口期可用性优先」方向相反，但**不矛盾**——C06 管刷新机制，A16 补充款管映射不可用时的行为。Step 4 须复用 A21 高优先级通道 + 重试 + 死信缩短窗口，并把「三员授权被阻断」纳入告警与运维手册。
2. **红线**：不得在 ACL 适配器里降级返回空集回退到被否决的 B（静默 fail-open），不得造「人工审批通道」回退到 C（本体无定义），不得加实时 Feign 复核回退到 C07 主方向 B。
3. **不碰 C08 / C10**：不把 `identityId` 塞进调用上下文，不新增 HTTP 映射条目。

---

## 七、剩余待办与下一项

- **L1 剩 3 项**：C08（调用上下文协议）、C09（跨真实租户 A1 兜底落地层）、C10（`DomainRuleViolation → HTTP` 统一映射表）。**下一项为 C08**。
- **L2 9 项**（C11~C19）按已裁决口径在 Step 4 批量执行，不再逐项问。
- **GitHub 推送**：条件仍为「待办清零 + 解决写权限」，本版**不 push**。
