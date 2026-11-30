# V2.7 交付说明 —— A23 数值值域公理（C05 闭环）

> **决策链**：第 5 项 `A`（进 Step 4，先清 C 组）→ C01 `B`（V2.5）→ C02 `B`（V2.6）→ C03 `B`（文档口径）→ C04 `A`（文档口径）→ **C05 三拍 `B + B + A`**：主方向 **B**（升 V2.7 写入本体）、第 1 拍 **B**（`fileSize > 0`，0 字节空文件非法）、第 2 拍 **A**（`costMs ∈ {-1} ∪ [0,+∞)`，`-1` = 未知耗时哨兵）。
> **变更性质**：**新增业务公理 A23（数值值域公理，两款）**，本体 **V2.6 → V2.7**；首次为数值型 DataProperty 显式定义值域。**不新增概念 / 属性 / 事件 / 枚举 / 状态流转方法 / 异常码**；A1~A22 条文一字未改（仅刷新两处编号顺延说明）。
> 本轮**一次交付、一次本地 commit**；**不推送**（推送条件仍为「待办清零 + 解决 GitHub 写权限」）。
> 完整条文、三拍取舍论证与逐层影响矩阵见 `../02-本体变更单/12-本体变更单-V2.6至V2.7.md`；决策链细节见 `README-C05-数值值域裁决交付说明.md`。

---

## 一、闭环了什么

C05 的争点是两条一直只活在代码注释里的数值边界：

| 属性 | V2.6 现状 | 问题 |
|---|---|---|
| `FileResource.fileSize` | 本体 §3 只列属性名、无值域；`FileSize` 拒绝负值但**放行 0**，类注释写「待确认 Q2，保守不静默拒绝」 | 「业务上是否允许空文件」从未被回答，DDL / TS / 接口注释缺唯一语义标准 |
| `OperationLog.costMs` | 本体 §3 只列属性名、无值域；按 A8 拒绝负值、`0` 同时表示「瞬时」与「未采集」；Q7 原文预告「若允许 -1 哨兵需另行升版」 | 排障无法区分「0ms 真快」与「压根没采集」 |

**A23（数值值域公理，V2.7 新增）** 两款：

> **款 1 · 禁止空文件**：`FileResource.fileSize` 值域 `long > 0`，**0 字节空文件为非法值**，`FileSize` 构造期按 A12 拒绝；空文件不构成合法 `FileResource`，不存在「某租户 / 某模块允许空文件」的策略开关。
>
> **款 2 · 未知耗时哨兵**：`OperationLog.costMs` 值域 `{-1} ∪ [0,+∞)`；`-1` 唯一表示「未知 / 未采集」、`0` 表示真实瞬时，二者语义可区分；`< -1` 按 A8 拒绝。`-1` **不得参与任何耗时聚合 / P99 / 排序 / 告警阈值计算**，Step 4 报表、APM 与告警侧必须先过滤。

**三个刻意的「不扩张」**：

1. **不新增异常码**：违规沿用 A12 / A8。C10「`DomainRuleViolation → HTTP` 统一映射表」仍挂 L1 待拍板，此时引入 `A23` 异常码会凭空制造一个需要映射却未裁决的新编号。
2. **不新增常量 / 字段**：`FileSize` 无静态字段是冒烟测试的反射禁令，A23 款 1 直接改校验条件实现；`OperationLog` 只把 `requireNonNegative` 改名为 `requireValidCostMs` 并改条件。
3. **不动事件总表**：仍第 1~12 组，`AuditLogAccessed` 仍是终止型事实；`AuditLogAccessed` 的 compact constructor 不重复校验 `costMs`，值域校验单点落在 `OperationLog` 私有构造（`create` / `restore` / `appendFromAccess` 三条入口共用）。

**已接受的代价（如实登记，不自行补机制）**：

- 空文件业务禁令不再有策略空间（C04 提问中 A 方案设想的「空文件禁令归 C15」后路被封闭）；若某业务确需占位空文件，只能另走本体变更。
- `-1` 带内哨兵污染数值域，平均值 / P99 / 排序 / 慢查询告警若不过滤会拉负或把未知排到最前；A23 条文与 OWL 已写死 `-1 NOT IN {avg, percentile, sortKey, alertThreshold}`，Step 4 报表侧须先过滤并写入运维手册。

---

## 二、交付清单

| 类别 | 文件 | 改动 |
|---|---|---|
| 本体 | `../01-本体与建模/01-通用后台基础领域本体与限界上下文.md` | 标题 / 版本史升 V2.7；§3 `fileSize` / `costMs` 属性行补值域；§5 标题 `A1~A23`、**新增 A23 条文（两款）**、A20 / A22 编号说明改顺延 A24；§7 OWL 补 `Axiom: NumericValueDomain`；决策记录 17→18；风险表补 3 行；Roadmap Step 1 |
| 变更单 | `../02-本体变更单/12-本体变更单-V2.6至V2.7.md` | **新建**：三拍取舍、为何合并一条 A23、两个刻意不改、与 C15 边界、精确条文、OWL 增量、逐层影响矩阵、验证口径、剩余待办 |
| 建模 | `../01-本体与建模/02-DDD建模-聚合图与领域事件清单.md` | 标题 / 头部升 V2.7（A1~A23）；新增 V2.6→V2.7 同步段；§6 / §7 类图标值域、不变量行补 A23 两款；决策记录补 C05 行；风险说明补第 11 条。**事件总表仍 1~12 组** |
| domain · file | `file-service/.../FileSize.java` | **行为变更之一**：`bytes < 0` → `bytes <= 0`，异常消息刷新；类注释去掉「待确认 Q2」。**无新增字段 / 常量** |
| domain · file | `file-service/.../FileResource.java` | 类注释「承载公理」补 A23 款 1；逻辑零改动 |
| domain · file | `file-service/.../FileSizeLimitSpec.java` | 类注释补「下界归 A23、本规约只管 C15 上界」；逻辑零改动 |
| domain · audit | `audit-service/.../OperationLog.java` | **行为变更之二**：`requireNonNegative` → `requireValidCostMs`，放行 `-1`、拒 `< -1`，异常仍报 A8；类注释补 A23 款 2 |
| domain · audit | `audit-service/.../AuditLogAccessed.java` | 类注释补 `costMs` 值域与「校验落点在 OperationLog 构造」；逻辑零改动 |
| domain · audit | `audit-service/.../AuditQueryService.java` | `@param costMs` Javadoc 补值域；逻辑零改动 |
| test · file | `FileDomainSmokeTest.java` | 反转「0 字节不拒绝」→「0 字节拒绝(A12)」；新增 1 字节最小合法值、更小负值、`create` 传 0 构造期拒绝、C15 上界正交；两处 `new FileSize(0L)` 改 1 字节；**195 → 199** |
| test · audit | `AuditDomainSmokeTest.java` | 反转「`costMs` 负数拒绝」→「`< -1` 拒绝(A8)」；新增 `-1` 放行、`0` 放行、正值不变、更小负值、`restore` 拒绝、终止型事实 `-1` 透传、`appendFromAccess` 落库保持、`query` 链路透传；**208 → 217** |
| 文档口径 | `README-Step3续-file-service领域层交付说明.md` | §四② 补 A23 边界注记；§五 Q2 改 ✅ 闭环、表下注记补 V2.7 修订注记；§七 C 组行与尾注刷新 |
| 文档口径 | `README-Step3续-audit-service领域层交付说明.md` | §五 Q7 改 ✅ 闭环、表下注记「Q3~Q7」→「Q3~Q6」并补 V2.7 修订注记；§七 C 组行刷新 |
| 交付说明 | 本文件 | **新建**：A23 条文、OWL、两处行为变更、验证结果、公理顺延 |
| 交付说明 | `README-C05-数值值域裁决交付说明.md` | **新建**：三拍决策链、各拍取舍与倾向被否决留痕、L0 清零、下一项 C06 |
| 台账 | `../03-审计与台账/09-Step4前置-C组待办台账.md` | C05 → ✅ V2.7 闭环；**L0 五项全清零**；进度 19 项中 5 项闭环、其余 14 项登记态；下一版从 V2.8 起、公理号从 A24 顺延 |
| 构建 | 10 个 `pom.xml` | `2.6.0-SNAPSHOT` → `2.7.0-SNAPSHOT` |
| **不动** | `LoginLog` / `AuditReadPermissionSpec` / `AppendOnlySpec` / `AggregateRoot` / 其余 7 个上下文 / 事件总表 | `LoginLog` 本体无 `costMs`；不改事件契约、不改基类、不改终止型事实定性 |

---

## 三、代码落点（两处行为变更）

```java
// FileSize —— A23 款 1：0 字节空文件非法（违规仍报 A12，无新增常量/字段）
public FileSize(long bytes) {
    if (bytes <= 0) {
        throw new DomainRuleViolation("A12", "fileSize 必须为正（A23 款1：禁止 0 字节空文件）: " + bytes);
    }
    this.bytes = bytes;
}

// OperationLog —— A23 款 2：-1 未知哨兵放行，< -1 拒绝（违规仍报 A8）
private static long requireValidCostMs(long v) {
    if (v < -1L) {
        throw new DomainRuleViolation("A8",
                "costMs 非法（A23 款2：允许 -1 未知哨兵或 >= 0）: " + v);
    }
    return v;
}
```

三条顺序 / 边界约束：

1. **校验仍在值对象 / 聚合构造期**，没有外移到 application 或策略端口——满足项目「业务校验放领域对象内部」硬约束。
2. **`FileSizeLimitSpec` 完全没动**：它的 `size.bytes() <= max` 是 C15 侧配额上界，与 A23 的 `> 0` 下界正交；负配额 fail-closed 也保持原样（只把测试里的 `0` 换成 `1`，因为 `0` 已无法构造）。
3. **`AuditLogAccessed` 不重复校验**：终止型事实的唯一落库链路是 `appendFromAccess(fact)`，`-1` 可穿透 `query` → 事实 → 落库，值域在私有构造单点生效。测试用三条断言钉住这条链路。

---

## 四、验证结果

```
javac --release 17 -Xlint:all (main) → EXIT=0，194 个 Java 文件 → 313 个 class，0 error / 0 warning
javac --release 17 -Xlint:all (test) → EXIT=0，  9 个 Java 文件 →  33 个 class，0 error / 0 warning
九套冒烟测试 → 全部 RC=0，合计 1134 项断言通过（基线 1121 → 1134）
  DomainSmokeTest 21 / LayeredSmokeTest 37 / PermissionDomainSmokeTest 64
  TenantDomainSmokeTest 79 / OrgDomainSmokeTest 173 / DictDomainSmokeTest 138
  ConfigDomainSmokeTest 206（未改动）
  FileDomainSmokeTest  199（195 → 199，反转 1 条 + 新增 4 条 A23 款1 断言）
  AuditDomainSmokeTest 217（208 → 217，反转 1 条 + 新增 9 条 A23 款2 断言）
mvn -q -DskipTests compile → EXIT=0（10 POM / 9 模块）
```

`FileDomainSmokeTest` 关键断言：0 字节 / `-1` / `-99` 均抛 A12；1 字节与 `Long.MAX_VALUE` 可建；`create` 传 0 在值对象构造期即拒；`quota(0L)` 仍能拒 1 字节（C15 上界与 A23 下界正交）；`FileSize` 仍无静态字段。

`AuditDomainSmokeTest` 关键断言：`costMs=-1` / `0` / `8L` 均放行；`-2` / `-999` 抛 A8；`restore` 传 `-2` 同样抛 A8；终止型事实携带 `-1`、`appendFromAccess` 落库后保持、`query(-1)` 全链路透传。既有 A8 / A17 / 终止型事实 / append-only 断言零回归。

文档与源码扫描：

| 项 | 结果 |
|---|---|
| 本体 `01` / 建模 `02` 版本与公理号 | **V2.7 / A1~A23**（两处一致） |
| OWL 段 `Axiom: NumericValueDomain` | **1** 处定义（全文共 2 处命中，另一处是版本史中的引文，非 OWL 定义） |
| 事件总表组数 / 第 13 组 | **12**（第 1~12 组）/ **0** |
| 框架 / 跨上下文 / 外部 import | **0 / 0 / 0** |
| `audit-service` **main** 中 `implements DomainEvent` / `registerEvent(` | **0 / 0** |
| POM 版本 | 10 个全部 `2.7.0-SNAPSHOT`，`2.6.0-SNAPSHOT` 残留 **0** |
| `.java` 现行注释「待确认 Q2 / 保守不静默拒绝 / costMs 不得为负数」 | **0**（历史引文均在 `.md`，带 V2.7 修订注记） |
| `FileSize` 静态字段 / `OperationLog` 新增字段 | **0 / 0** |
| 术语同源 | `fileSize` / `costMs` / `bytes` / `A23` 与本体逐字一致 |

---

## 五、剩余待办与下一项

| 组 | 内容 | 状态 |
|---|---|---|
| C01~C04 | A17×A15 / 写幂等 / 终止型事实文档口径 / 租户归属 | ✅ 全部闭环 |
| C05 | 值域边界 | ✅ **本版闭环（B+B+A / A23）**，**L0 五项全清零** |
| C06~C10 | L1 跨上下文统一机制 5 项 | ⏳ 按「一项一项来」继续；下一项为 **C06**（ACL 快照时效统一策略） |
| C11~C19 / C′ | L2 实现清单 + R1 第③项 | ⏳ Step 4 |
| C15（部分相关） | 运维级取值注入 | ⏳ Step 4；**与 A23 数值值域的边界已在本版划清**，不得覆盖值域 |
| D | `config` / `file` / `audit` 三个服务 domain | ✅ 已全部闭环 |
| — | GitHub 推送（待办清零 + 写权限） | ⏸ 未执行 |

> **A23 已被本版占用**；下一版若新增公理从 **A24** 顺延，版本从 **V2.8** 起。
> 本交付说明遵循「本体 → DDD 模型 → 代码」顺序产出；**条文先行、代码后动**，
> 没有在任何一处代码里悄悄收紧本体语义，也没有提前裁决 L1 / L2 的任何一项。
