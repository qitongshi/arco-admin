# V2.5 交付说明 —— A17 读范围收紧 / A15 优先（C01 闭环）

> **决策链**：第 5 项 `A`（进 Step 4，先清 C 组）→ `../03-审计与台账/09-Step4前置-C组待办台账.md`（19 项）→ **C01 方案 B（A15 优先）**，用户否决助手倾向的 A 与方案 C。
> **变更性质**：公理条文修订，**本体 V2.4 → V2.5**。不新增公理编号、不新增概念 / 事件 / 枚举 / 状态流转方法、不新增本体属性。
> 本轮**一次交付、一次本地 commit**；**不推送**（推送条件仍为「待办清零 + 解决 GitHub 写权限」）。
> 完整条文与取舍论证见 `../02-本体变更单/10-本体变更单-V2.4至V2.5.md`。

---

## 一、闭环了什么

C01 的争点只有一句：**审计日志算不算 A15 所称的「真实租户业务数据」**，V2.4 本体没写。
V2.4 交付 `audit-service` 时按 A17 字面落地（`dutyScope=PLATFORM` 即放行任意 `targetTenantId`），
并在交付说明 §五 Q1 登记「未自行消除张力，若收紧须升本体」。

方案 B 裁决后，本轮把两条既有公理的**优先级与限定词写死**：

| 公理 | V2.4 | V2.5 |
|---|---|---|
| **A15** | 「不得访问任何真实租户的业务数据」，审计日志是否算业务数据未写 | 补限定词：**审计日志属于隔离约束范围**；**A17 不构成 A15 的豁免通道**；平台审计员仅可读 `PLATFORM` 哨兵域自身日志 |
| **A17** | 平台审计员**读全平台** | **仅可读 `PLATFORM` 哨兵域自身产生的审计日志，不得读取任何真实租户日志（A15 优先）**；租户审计员仅读本租户（原样保留） |

**B 不引入新概念**：平台审计员来自 A4-1 / A4-2，PLATFORM 域日志来自 A15 哨兵域与
`OperationLog.tenantId` 可空的既有多租户口径，「租户审计员仅读本租户」是 A17 原句。
因此本版没有新增任何本体元素，只把边界写清楚。

**已接受的代价**：平台侧跨租户合规追溯失去通道。本版**不造补偿机制**（无审批、无导出白名单、
无受控代理读），已入册 `01` / `02` 风险表；将来若要恢复，须另走本体变更定义通道。

---

## 二、交付清单

| 类别 | 文件 | 改动 |
|---|---|---|
| 变更单 | `../02-本体变更单/10-本体变更单-V2.4至V2.5.md` | **新建**：裁决理由、三方案取舍、B 不引入新概念的核查表、精确条文旧→新、OWL 增量、逐层影响矩阵、验证口径、剩余待办 |
| 本体 | `../01-本体与建模/01-通用后台基础领域本体与限界上下文.md` | 标题 / 版本史升 V2.5；A15 补限定词；A17 收紧；OWL 补 `Axiom: AuditIsolation`；决策记录 15→16 项；风险表新增 1 行；Roadmap Step 1 状态 |
| 建模 | `../01-本体与建模/02-DDD建模-聚合图与领域事件清单.md` | 标题 / 版本史升 V2.5；§7 规约表与不变量行收紧；决策记录新增 C01 行；风险说明新增第 7 条 |
| domain | `audit-service/.../AuditReadPermissionSpec.java` | 第②支由 `return true` 改为 `return PLATFORM.equals(ctx.targetTenantId())`；类注释换为 V2.5 条文并删去「张力未消除」表述；`assertPermitted` 错误信息同步 |
| test | `audit-service/src/test/java/AuditDomainSmokeTest.java` | 平台审计员相关断言反转为拒绝；新增 5 条断言（含留痕链路拒读真实租户）；合法查询上下文统一改为 PLATFORM 域目标；夹具注释澄清「不经鉴权」 |
| 构建 | 10 个 `pom.xml` | `2.4.0-SNAPSHOT` → `2.5.0-SNAPSHOT`（父 POM 自身版本 + 9 个子模块 parent 引用） |
| 文档口径 | `README-Step3续-audit-service领域层交付说明.md` | §四判定三分支、§五 Q1 改为「已裁决 B / V2.5 闭环」、§五尾注、§七 C 组行改为 `audit Q2~Q7` |
| 历史留痕 | `../02-本体变更单/04-本体变更单-V1.1至V2.0.md` | 头部加 V2.5 修订注记，**V2.0 原文保留不改** |
| 台账 | `../03-审计与台账/09-Step4前置-C组待办台账.md` | 升 V2.5；C01 → ✅ 闭环；L0 剩 4 项；下一版从 V2.6 起、公理号仍从 A22 顺延；验证留痕 |
| **不动** | `AuditReadContext` / `AuditQueryService` / `AuditLogAccessed` / `OperationLog` / `Ports` / `AuditRepositories` | 判定上下文、终止型事实、脱敏、append-only、读写分离契约与本裁决无关 |
| **不动** | 其余 7 个上下文 | 其 A17 注释只表达「仅 AUDIT_ADMIN 可读」，不涉及平台作用域范围 |

---

## 三、代码落点（唯一一处行为变更）

```java
if (PLATFORM.equals(ctx.dutyScope())) {
    // ② V2.5 / A15 优先：平台域审计员只能读 PLATFORM 哨兵域自身日志
    return PLATFORM.equals(ctx.targetTenantId());
}
```

`dutyScope` 与 `requesterTenantId` 的一致性校验**没有顺手加上**：它属 C08「调用上下文协议」，
本体未定义、也未裁决，规约注释里明确登记为 Step 4 前置，本轮不提前拍板。
异常编号仍为 `A17`（A15 是优先级来源，不是新的违规类型），`DomainRuleViolation → HTTP` 的
403 映射不变。

---

## 四、验证结果

```
javac --release 17 -Xlint:all (main) → EXIT=0，194 个 Java 文件 → 313 个 class，0 error / 0 warning
javac --release 17 -Xlint:all (test) → EXIT=0，9 个 Java 文件 → 33 个 class，0 error / 0 warning
九套冒烟测试 → 全部 RC=0，合计 1099 项断言通过（基线 1094 → 1099）
  DomainSmokeTest 21 / LayeredSmokeTest 37 / PermissionDomainSmokeTest 64
  TenantDomainSmokeTest 79 / OrgDomainSmokeTest 173 / DictDomainSmokeTest 138
  ConfigDomainSmokeTest 187 / FileDomainSmokeTest 192
  AuditDomainSmokeTest 208（203 → 208，新增 5 条 A17/A15 断言）
mvn -q -DskipTests compile → EXIT=0（10 POM / 9 模块）
```

`AuditDomainSmokeTest` 新增 / 反转的关键断言：

- `平台审计员读真实租户日志拒绝（A15 优先）`、`读另一真实租户同样拒绝`
- `平台审计员读 PLATFORM 哨兵域日志放行`、`租户审计员读 PLATFORM 域拒绝`
- `assertPermitted 拒绝平台审计员读真实租户`（`A17` 异常编号不变）
- `留痕：平台审计员读真实租户被拒且不产事实`、`assertCanRead 拒绝平台审计员读真实租户`
- 留痕闭环的合法上下文改为 PLATFORM 域目标，`target 透传` 断言同步

源码扫描：

| 项 | 结果 |
|---|---|
| `.java` 中「读全平台 / 可读全平台」当前态表述 | **0** |
| `.md` 中旧口径残留 | 10 处，**全部**为历史引用 / 「V2.4 原文」引文 / 带 V2.5 修订注记 |
| `framework imports`（Spring / MyBatis-Plus / Redis / Seata / RocketMQ / Alibaba） | **0** |
| `audit-service` **main** 中 `implements DomainEvent` / `registerEvent(` | **0 / 0**（test 内 `StubEvent` 仅是不可变守卫夹具） |
| POM 版本 | 10 个全部 `2.5.0-SNAPSHOT`，`2.4.0-SNAPSHOT` 残留 **0** |
| 术语同源 | `AUDIT_ADMIN` / `PLATFORM` / `TENANT` / `targetTenantId` 与本体逐字一致 |

---

## 五、剩余待办与下一项

| 组 | 内容 | 状态 |
|---|---|---|
| C01 | A17 × A15 张力 | ✅ **本版闭环（B）** |
| C02~C05 | L0 其余 4 项本体 / 业务语义裁决 | ⏳ 按「一项一项来」继续 |
| C06~C10 | L1 跨上下文统一机制 | ⏳ Step 4 前 |
| C11~C19 / C′ | L2 实现清单 + R1 第③项 | ⏳ Step 4 |
| D | `config` / `file` / `audit` 三个服务 domain | ✅ 已全部闭环 |
| — | GitHub 推送（待办清零 + 写权限） | ⏸ 未执行 |

**下一项按台账顺序是 C02（写操作幂等口径）**，按用户「一项一项来」的习惯，
下一轮只提这一项决策、给利弊与倾向，等拍板后再动笔；本轮不提前裁决、不预设结论。

> 本交付说明遵循「本体 → DDD 模型 → 代码」顺序产出；**条文先行、代码后动**，
> 没有在任何一处代码里悄悄收紧本体语义。
