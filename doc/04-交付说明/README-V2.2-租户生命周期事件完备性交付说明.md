> **⚠️ 历史档案（V3.0 退役）**：本文记录的是 V3.0 之前的多租户设计，**租户 / Tenant / PLATFORM / TENANT / dutyScope 相关内容已于 V3.0 全部删除，不再现行**。现行语义以本体 V3.0 与 `../02-本体变更单/14-本体变更单-V2.8至V3.0.md` 为准。本文仅作历史追溯保留。

# V2.2 交付说明 —— 租户生命周期事件完备性（本体 → 建模 → 代码）

> **交付顺序**严格遵循项目指令：先本体变更 → 再 DDD 模型 → 最后代码。
> **决策链**：流程 **A**（先清待办、闭环后再推送）→ 待办 1：状态 **B** + 事件 **X**（V2.1）→ 待办 2：方案 **A**（两个独立事件 + A21）
> 本轮**一次交付、一次本地 commit**；**不推送**（推送条件仍为「待办清零 + 解决 GitHub 写权限」）。
> 日期：2026-11-28

---

## 一、本轮做了什么

把三份交付说明里都标为「优先级最高、Step 4 落地 ACL 快照前必须先解决」的租户缺口闭环：

`Tenant.enable()` / `Tenant.extendExpire()` 在 V2.0 就实现了，但**事件表没有对应事件**。当时的临时口径是「不臆造本体事件，Step 4 下游靠主动拉取补偿」——这会让停用后重新启用、或到期后续期的租户，在其他上下文的 ACL 快照里**永久保持不可用**，直接冲击 A2 登录前置与 A14 每次请求复核。

本体升 **V2.2**：新增 `TenantEnabled` / `TenantExpireExtended` 两个一等领域事件 + **A21**（租户生命周期与 Saga 完整性公理）；同时收编无编号的伪公理 `SAGA-INIT`，并取消「主动拉取补偿」这条未定义的第二通道。

一并修掉三处核查发现的问题（第 1 处是 V2.1 遗留错漏）：

| # | 问题 | 处理 |
|---|---|---|
| 1 | V2.1 把公理加到 A19，但本体 §5 标题仍写 `A1 ~ A17` | 统一为 `A1 ~ A21` |
| 2 | 本体 OWL 段**从来没有 `Class: Tenant`** | 补 Tenant 段，形式化 `status` / `initProgress` / 事件完备性 / A15 豁免 |
| 3 | `extendExpire()` 对相同 `expireAt` 会抛参数异常，与「状态流转幂等」口径不一致 | A21 第 3 款明确幂等，改为无操作、不发事件 |

---

## 二、逐层交付清单

| 层 | 文件 | 改动 |
|---|---|---|
| **本体** | `../02-本体变更单/06-本体变更单-V2.1至V2.2.md` | 新建：8 项变更清单、A21 全文、OWL `Class: Tenant`、事件载荷约定、影响矩阵、风险、闭环状态 |
| **本体** | `../01-本体与建模/01-通用后台基础领域本体与限界上下文.md` | V2.1→V2.2；A21；§5 标题 `A1~A21`；OWL 补 Tenant 段；上下文清单 / 映射关系 / 上下文图 / 关键流程 / 决策记录 11→12 / 风险表 +2 行 / Roadmap Step 1 |
| **建模** | `../01-本体与建模/02-DDD建模-聚合图与领域事件清单.md` | V2.1→V2.2；聚合图 Tenant 出边；§2 规约与不变量挂 A21；事件表 +2 行 + 载荷约定；事件总表第 6 组 +2 事件；事务边界与告警口径同步 |
| domain | `TenantEvents.java` | 新增 `TenantEnabled` / `TenantExpireExtended`（5 → **7 类**）；删除「已知缺口」注释，改写为 A21 依据与操作人身份约束 |
| domain | `Tenant.java` | `enable()` 发 `TenantEnabled`；`extendExpire()` 幂等化 + 发 `TenantExpireExtended`；**5 处 `SAGA-INIT` → `A21`**（另 `DutyRoleIds` 2 处、`TenantInitializationSpec` 1 处、测试 5 处） |
| domain | `DutyRoleIds.java` / `TenantInitializationSpec.java` | axiom → `A21`；注释标明本体依据与替换历史 |
| 测试 | `TenantDomainSmokeTest.java` | 5 处 axiom 断言 → `A21`；新增 **12 项**断言（67 → 79） |
| 文档 | `README-Step3续-tenant-service领域层交付说明.md` | 偏差表 / 公理映射 / 对接点 / 待办 1 / 验证结果 / 下一步全量刷新 |
| 文档 | `README-Step3续-dict-service...md`、`README-Step3续-org-service...md`、`README-Step3续-permission-service...md`、`05-本体变更单...md`、`README-V2.1-...md` | 刷新「Saga 无编号 / tenant 事件缺失 / V2.1 补 A18」等过时表述，避免待办扫描误命中 |
| 工程 | `backend/pom.xml` + 6 个子模块 POM | `2.1.0-SNAPSHOT` → **`2.2.0-SNAPSHOT`**；tenant 模块描述事件数 5 → 7 |

---

## 三、关键实现

`enable()` 与 `disable()` 对称，只有真实发生状态迁移才发事件（幂等）：

```java
public void enable(Instant now) {
    assertRealTenant();
    if (!initialized || initFailed) {
        throw new DomainRuleViolation("A21",
                "租户初始化未完成或已失败，不得启用（禁止绕过 Saga）");
    }
    if (status == TenantStatus.ENABLED) {
        return;                                   // A21 幂等
    }
    this.status = TenantStatus.ENABLED;
    registerEvent(new TenantEvents.TenantEnabled(id().value(), now));
}
```

`extendExpire()` 的幂等与空值载荷是本轮唯一需要小心的地方：

```java
public void extendExpire(Instant newExpireAt, Instant now) {
    assertRealTenant();
    Objects.requireNonNull(newExpireAt, "newExpireAt 不能为空");
    Instant old = expirePolicy.expireAt();
    if (newExpireAt.equals(old)) {
        return;                                   // A21 幂等
    }
    this.expirePolicy = expirePolicy.extendTo(newExpireAt, now);
    this.expiredNotified = false;
    registerEvent(new TenantEvents.TenantExpireExtended(
            id().value(),
            old == null ? "" : old.toString(),   // 原为 never → 空串
            expirePolicy.expireAt().toString(), now));
}
```

`DomainEvent.payload()` 用 `Map.of` 构造、不接受 null，所以 `ExpirePolicy.never()` 的 `expireAt = null` 统一以空串表达，与 `TenantInitFailed.reason`、`DictionaryChanged.tenantId` 的既有口径一致；infrastructure 反序列化时还原为 null。这一点已写进本体、建模文档、事件 Javadoc 与测试。

---

## 四、四个需要留痕的判断

**1. A20 编号空缺是刻意留位（历史状态，已由 V2.3 闭合）**
V2.1 变更单已分配「单父树无环 → A20」「Tenant Saga → A21」。上一轮向用户承诺「A20 顺延」，本轮只占用 A21，因此公理序列出现 A19 → A21 的跳跃，并在 `06-本体变更单` §二、本体 A21 下方编号说明及各交付说明里写死，避免被误判为遗漏。**该跳跃状态已由 V2.3（`../02-本体变更单/07-本体变更单-V2.2至V2.3.md`）补齐 A20 后关闭，A1~A21 连续无空缺。**

**2. 续期幂等改变了原有行为**
V2.0 的 `extendExpire()` 对相同 `expireAt` 会由 `ExpirePolicy.extendTo()` 抛 `IllegalArgumentException`（要求严格晚于原值）。A21 第 3 款把「流转幂等」写成公理后，改为「相同值无操作、不发事件」；**早于当前时刻 / 早于原到期时间仍然拒绝**。测试同时钉住这三种情况，不是放松校验。

**3. 为什么否决方案 B（复用 `TenantCreated`）**
`TenantCreated` 是 Saga 4 步全部 ACK 后的**终态事件**，payload 含 `rootOrgId` / `dutyRoleIds[3]`。若用它承载「重新启用后的快照重建」，一是破坏「未完成初始化不得发 TenantCreated」的 Saga 不变量，二是 Audit 无法区分「首次创建」与「恢复可用」。这也与 V2.1 刚裁决的 X 方案（状态流转是一等领域事实，必须有独立事件）保持范式一致。

**4. 不触发事件表重整**
明确不补 `TenantStatusChanged`（与 4 个细粒度事件重叠）、`TenantRenamed`（本体无该方法）、不改 `PackageChanged`；`TenantInitFailed` 的独立 Outbox 属**投递机制**（C 组 Step 4 前置），不是事件定义缺口。

---

## 五、验证结果

```
javac --release 17 -Xlint:all   main → 0 error / 0 warning，255 class（152 个 Java 文件）
                               test → 0 error / 0 warning（6 个 Java 文件）
DomainSmokeTest             21 项 ✓
LayeredSmokeTest            37 项 ✓
PermissionDomainSmokeTest   63 项 ✓
TenantDomainSmokeTest       79 项 ✓（67 → 79，新增 12 项）
OrgDomainSmokeTest         109 项 ✓
DictDomainSmokeTest        138 项 ✓
                           ─────────
                           合计 447 项断言全部通过
mvn -q -DskipTests compile → EXIT=0（7 POM / 6 模块 / target 255 class，版本 2.2.0-SNAPSHOT）
源码扫描 → tenant-service 仍无任何框架 import、零跨服务依赖
```

新增 12 项断言覆盖：`TenantEnabled` 触发 / 载荷 / 租户级 `tenantId` 与空操作人身份 / 幂等 / 与停用事件可区分；`TenantExpireExtended` 触发 / old-new 载荷 / 幂等 / `never → 有限期` 的空串约定；A15 平台域零生命周期事件；以及原有 5 处 axiom 断言从 `SAGA-INIT` 收紧到 `A21`。

---

## 六、剩余待办（本轮未擅自改动）

| 组 | 内容 | 状态 |
|---|---|---|
| A | `dict-service` A/B 拍板（V2.1） | ✅ 已闭环 |
| B | 待办 2：A21 + `TenantEnabled` / `TenantExpireExtended` | ✅ **本轮闭环** |
| B | 待办 3：A20 单父树无环 | ✅ **V2.3 已闭环**（`README-V2.3-A20单父树无环公理交付说明.md`） |
| B | `OrgStatus` 值域、组织停用是否级联子树 | ✅ **V2.4 已闭环**（`README-V2.4-组织有效停用与A16主体收紧交付说明.md`：`effectiveStatus` 派生只读 + R1 仅结构层） |
| C | `OrgReferencePort.hasMembers` 快照时效、A16 `identityIdOf(userId)` ACL 映射 | ⏳ 转 C 组，Step 4 前 |
| C | Step 4 前置：独立 Outbox 事件、ACL 快照时效、A16 基于 `identityId`、三员矩阵细粒度约束、Saga 补偿幂等 | ⏳ Step 4 前 |
| D | `config-service` / `file-service` / `audit-service` ✅ 均已闭环 | ✅ **D 组已全部闭环** |
| E | 历史留痕清理（`README-Step3续-三层交付说明.md` §八、`../03-审计与台账/03-进度审计报告.md`） | ⏳ 非真实待办 |
| — | GitHub 推送（待办清零 + 写权限） | ⏸ 未执行 |

---

## 七、提交

本轮全部改动以**一次本地 commit** 交付，不 push、不改写远程历史。commit hash 见对话回复。
