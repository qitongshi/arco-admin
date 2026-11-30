# V2.6 交付说明 —— A22 写操作幂等与领域事件产生公理（C02 闭环）

> **决策链**：第 5 项 `A`（进 Step 4，先清 C 组）→ C01 `B`（V2.5）→ **C02 方案 B（值未变即幂等、不发事件）**；用户否决 A（每次写都是一等事实）与 C（保持分裂口径）。
> **变更性质**：**新增业务公理 A22 + 修订聚合写命令语义**，本体 **V2.5 → V2.6**；A22 是首个被占用的 A22 编号（V2.3 起连续预留，V2.4 / V2.5 均未占号）。不新增概念 / 本体属性 / 事件 / 枚举 / 状态流转方法。
> 本轮**一次交付、一次本地 commit**；**不推送**（推送条件仍为「待办清零 + 解决 GitHub 写权限」）。
> 完整条文与取舍论证见 `../02-本体变更单/11-本体变更单-V2.5至V2.6.md`。

---

## 一、闭环了什么

C02 的争点只有一句：**「值没变的一次写」算不算业务事实**。V2.5 里两个上下文给了相反答案，且都明确标注「本体未定义、待拍板」：

| 聚合 | 方法 | V2.5 行为 |
|---|---|---|
| `SystemConfig` | `changeValue` / `changeDescription` | 无条件赋值 + 必发 `ConfigChanged`，相同值也不去重 |
| `FileResource` | `markDeleted` | 单向终态幂等，重复调用不发事件、不改 `version` |

方案 B 裁决后，本轮**新增 A22** 把散落在 A7 / A19 / A21 的幂等语义收敛成跨上下文通则：

> 对聚合的**显式写命令**，若目标值 / 状态与当前值 / 状态**相同**，则该命令**幂等**：
> 不改写聚合状态、不递增 `version`、不产生任何领域事件。写命令的**前置校验仍须完整执行**。

三条既有公理（A7 组织停用、A19 字典状态回流、A21 租户状态流转）的幂等条款**原样保留**，A22 只做收敛，不改变它们的职责分工：隔离仍归 A1 / A15、类型匹配仍归 A10、逻辑删仍归 A12、审计仍归 A8。

**B 不引入新概念**：判定用的 `TypedValue.equals`（`valueType + rawValue`）、`deleted` 标记、`description` 的 `null → ""` 归一化都是既有实现；事件载荷与 `ConfigChangeType` / `FileEvents` 一律未改。

**已接受的代价**：重复写不再产生领域事件，下游不能再把「有人调了方法」当业务信号；重复调用这一**操作事实**改由 A8 `OperationLog` 独立留痕。幂等分支不得跳过 A1 / A15 / A10 校验，否则同值写会变成跨租户探测通道——这一点由新增测试钉住。

---

## 二、交付清单

| 类别 | 文件 | 改动 |
|---|---|---|
| 变更单 | `../02-本体变更单/11-本体变更单-V2.5至V2.6.md` | **新建**：现状表、三方案取舍、为何补显式公理、A7/A19/A21 先例、`changeDescription` 范围说明、A22 精确条文、OWL 增量、逐层影响矩阵、验证口径、剩余待办 |
| 本体 | `../01-本体与建模/01-通用后台基础领域本体与限界上下文.md` | 标题 / 版本史升 V2.6；§5 标题 `A1~A22`；新增 A22 条文；OWL 补 `Axiom: IdempotentWrite`；编号说明改为「A22 已由 V2.6 占用」；决策记录 16→17；风险表补 V2.6 行；Roadmap Step 1 |
| 建模 | `../01-本体与建模/02-DDD建模-聚合图与领域事件清单.md` | 标题 / 版本史升 V2.6；§6 File 与 §8 Config 不变量行补 A22；事件总表「实现约定」新增第 5 条写幂等；决策记录、风险说明第 8 条 |
| domain · config | `config-service/.../SystemConfig.java` | **唯一行为变更**：两个写方法在前置校验后加同值幂等早退；类注释补 A22；两处 Javadoc 去掉「幂等性未裁决」 |
| domain · config | `config-service/.../ConfigEvents.java` | 类注释补「仅在状态确实变化时产生」，事件载荷不变 |
| domain · file | `file-service/.../FileResource.java` | **仅注释**：`markDeleted` 的「Q1 待确认 / 未裁决」改为 A22 已裁决口径；类注释补 A22；**代码逻辑零改动** |
| test · config | `ConfigDomainSmokeTest.java` | 反转「相同值仍发事件」断言；新增 19 条 A22 断言（同值 / 同描述 / `version` / 判等口径 / 前置校验不跳过）；187→206 |
| test · file | `FileDomainSmokeTest.java` | 新增 3 条「已删除后跨租户调用仍抛 A1 / 不发事件 / 不改 `version`」；192→195 |
| 构建 | 10 个 `pom.xml` | `2.5.0-SNAPSHOT` → `2.6.0-SNAPSHOT` |
| 文档口径 | `README-Step3续-config-service领域层交付说明.md` | §五 Q1 改为「✅ 已裁决 B / V2.6 闭环」、补 V2.6 修订注记、尾注刷新 |
| 文档口径 | `README-Step3续-file-service领域层交付说明.md` | §四④ 幂等段、§五 Q1、表下注记、尾注全部刷新为 A22 口径 |
| 台账 | `../03-审计与台账/09-Step4前置-C组待办台账.md` | 升 V2.6；C02 → ✅ 闭环；L0 剩 3 项；下一版从 V2.7 起、公理号从 A23 顺延；验证留痕 |
| **不动** | `TypedValue` / `ConfigChangeType` / `FileEvents` / `AggregateRoot` / 其余 7 个上下文 | `TypedValue.equals` 已具备；不新增枚举值、不改事件载荷、不改基类、不改其它聚合 |

---

## 三、代码落点（唯一一处行为变更）

```java
// SystemConfig.changeValue —— 校验在前，幂等早退在 registerEvent 之前
domainSpec.assertAccessible(requesterTenantId, this);   // A15，幂等分支也不能跳
catalogSpec.assertKnown(configKey);                     // A10 / 目录策略
if (configValue.equals(newValue)) {                     // A22：同值幂等
    return;                                             // 不发事件 ⇒ 不 bumpVersion
}
this.configValue = newValue;
registerEvent(changed(ConfigChangeType.VALUE_CHANGED, requesterTenantId, now));
```

两个刻意的顺序约束：

1. **早退必须在 `registerEvent(...)` 之前**。`AggregateRoot.registerEvent(...)` 会同时 `bumpVersion()`，只有不注册事件才能同时满足 A22 的「不发事件」与「不改 `version`」。
2. **早退必须在全部前置校验之后**。A22 明文要求 `preconditions(write) MUST evaluate on every invocation`；测试用「同值 + 平台域 → 抛 A15」「同值 + 收紧目录 → 抛 A10」「已删除 + 跨租户 → 抛 A1」钉死，防止同值写成为探测通道。

`changeDescription` 同构，只是把 `newDescription == null` 归一化为 `""` 后再与当前 `description` 比较；`FileResource.markDeleted` 原本就是「校验 → `if (deleted) return;` → 置位 + 发事件」，已符合 A22，本轮**只刷新注释**。

---

## 四、验证结果

```
javac --release 17 -Xlint:all (main) → EXIT=0，194 个 Java 文件 → 313 个 class，0 error / 0 warning
javac --release 17 -Xlint:all (test) → EXIT=0，  9 个 Java 文件 →  33 个 class，0 error / 0 warning
九套冒烟测试 → 全部 RC=0，合计 1121 项断言通过（基线 1099 → 1121）
  DomainSmokeTest 21 / LayeredSmokeTest 37 / PermissionDomainSmokeTest 64
  TenantDomainSmokeTest 79 / OrgDomainSmokeTest 173 / DictDomainSmokeTest 138
  ConfigDomainSmokeTest 206（187 → 206，新增 19 条 A22 断言）
  FileDomainSmokeTest  195（192 → 195，新增 3 条 A22 断言）
  AuditDomainSmokeTest 208（未改动）
mvn -q -DskipTests compile → EXIT=0（10 POM / 9 模块）
```

`ConfigDomainSmokeTest` 新增 / 反转的关键断言：

- 同值写入**不发事件、`version` 不变、状态不变**；同值不同实例仍幂等
- `valueType` 变化不算同值（`BOOLEAN:"false"` → `STRING:"false"` 仍发事件）
- 不同值写入仍发 `VALUE_CHANGED` 且 `version` 自增
- 同描述、`null → ""`、`""` 同值三种幂等；与当前描述不同仍发事件
- 幂等分支仍执行 A15 与目录策略校验（共 4 条拒绝断言）
- 幂等前置校验拒绝后状态与 `version` 不变

`FileDomainSmokeTest` 新增：`已删除后跨租户调用仍抛 A1`、不发事件、不改 `version`。

源码扫描：

| 项 | 结果 |
|---|---|
| `.java` 现行口径中「幂等性未裁决 / 不静默去重 / 仍是一等事实」 | **0** |
| `.md` 中同款词 | 仅 `11` 变更单「V2.5 旧口径」引文 / 改动动作描述，与 config / file 交付说明的 V2.6 修订注记引文，非现行语义 |
| `framework imports` / 跨上下文 import | **0 / 0** |
| `audit-service` **main** 中 `implements DomainEvent` / `registerEvent(` | **0 / 0** |
| POM 版本 | 10 个全部 `2.6.0-SNAPSHOT`，`2.5.0-SNAPSHOT` 残留 **0** |
| 术语同源 | `configValue` / `description` / `deleted` / `version` 与本体逐字一致 |

---

## 五、剩余待办与下一项

| 组 | 内容 | 状态 |
|---|---|---|
| C01 | A17 × A15 张力 | ✅ V2.5 闭环（B） |
| C02 | 写操作幂等口径 | ✅ **本版闭环（B / A22）** |
| C03~C05 | L0 其余 3 项本体 / 业务语义裁决 | ⏳ 按「一项一项来」继续 |
| C06~C10 | L1 跨上下文统一机制 | ⏳ Step 4 前 |
| C11~C19 / C′ | L2 实现清单 + R1 第③项 | ⏳ Step 4 |
| D | `config` / `file` / `audit` 三个服务 domain | ✅ 已全部闭环 |
| — | GitHub 推送（待办清零 + 写权限） | ⏸ 未执行 |

**下一项按台账顺序是 C03（「终止型事实」在事件总表的文档口径）**，按用户「一项一项来」的习惯，
下一轮只提这一项决策、给利弊与倾向，等拍板后再动笔；本轮不提前裁决、不预设结论。

> **A22 已被本版占用**；下一版若新增公理从 **A23** 顺延，版本从 **V2.7** 起。
> 本交付说明遵循「本体 → DDD 模型 → 代码」顺序产出；**条文先行、代码后动**，
> 没有在任何一处代码里悄悄收紧本体语义。
