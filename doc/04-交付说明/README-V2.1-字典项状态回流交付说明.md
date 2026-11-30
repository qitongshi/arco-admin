# V2.1 交付说明 —— 字典项状态回流（本体 → 建模 → 代码）

> **交付顺序**严格遵循项目指令：先本体变更 → 再 DDD 模型 → 最后代码。
> **决策链**：流程 **A**（先清待办、闭环后再推送）→ 状态 **B**（允许 `DISABLED → ENABLED`）→ 事件 **X**（新增独立 `DictionaryItemEnabled`）。
> 本轮**一次交付、一次本地 commit**；**不推送**（推送条件仍为「待办清零 + 解决 GitHub 写权限」）。
> 日期：2026-11-28

---

## 一、本轮做了什么

把 `dict-service` 交付说明 §五 挂着的那处本体公理疑问彻底闭环：V2.0 里 `DictionaryItem.status` 只写 `enum`、代码把 `disableItem()` 做成单向终态，并用「恢复时新建不同 `itemValue`」把语义缺口绕进注释。用户裁决允许回流，这属于**新增业务能力**，因此先升本体到 V2.1，再逐层同步。

顺带修掉三处核查中发现的依据/语义问题（详见 §四）：

| # | 问题 | 处理 |
|---|---|---|
| 1 | `assertValueDomainImmutable()` 挂 `A11`，但 A11 只定义状态机取值集、不含「集合不可变」 | 新增 **A18**，axiom 改挂 A18 |
| 2 | `changeItemPresentation()` 复用 `ITEM_ADDED` | 新增 `ITEM_UPDATED` |
| 3 | `rename()` 发 `TYPE_CREATED`（本轮核查新发现，原交付说明未记） | 新增 `TYPE_UPDATED` |

---

## 二、逐层交付清单

| 层 | 文件 | 改动 |
|---|---|---|
| **本体** | `../02-本体变更单/05-本体变更单-V2.0至V2.1.md` | 新建：7 项变更清单、A18/A19 全文、OWL、影响矩阵、风险、闭环状态 |
| **本体** | `../01-本体与建模/01-通用后台基础领域本体与限界上下文.md` | V2.0→V2.1；A18/A19；上下文映射表 Dictionary 行；OWL 加 `DictionaryItem` 段；决策记录 9→11；风险表 +2 行；Roadmap Step 1 |
| **建模** | `../01-本体与建模/02-DDD建模-聚合图与领域事件清单.md` | V2.0→V2.1；§5 类图加 `enableItem()` / `status: DictItemStatus`；规约表加 A18/A19 + 状态机行；领域事件行；事件总表第 10 组 |
| domain | `DictChangeType.java` | 补 `ITEM_ENABLED` / `ITEM_UPDATED` / `TYPE_UPDATED` |
| domain | `DictItemStatus.java` | 注释标明 A19 值域、A18 豁免 |
| domain | `DictionaryItem.java` | 新增 `enable()`（包私有、幂等）；组合边界注释 |
| domain | `DictionaryEvents.java` | 新增 `DictionaryItemEnabled` record；统一两处自相矛盾的订阅口径注释；补「平台级事件无操作人身份」已知约束 |
| domain | `DictionaryType.java` | 新增 `enableItem()`；两处事件错配修正；`assertValueDomainImmutable()` → A18；`addItem()` 注释去掉「恢复靠新建 value」 |
| domain | `SystemStatusDictCatalog.java` / `SystemStatusDictSeparationSpec.java` | 注释明确 A11（值集）/ A18（集合不可变）分工，**不改变其 A11 引用** |
| 测试 | `DictDomainSmokeTest.java` | 新增 `testEnableItem()`（28 项断言）；A11→A18 断言；`ITEM_UPDATED` / `TYPE_UPDATED` 断言 |
| 文档 | `README-Step3续-dict-service领域层交付说明.md` | §五 改为「已裁决闭环」；§六 验证结果刷新；§七 改为按流程 A 继续清待办 |
| 工程 | `backend/pom.xml` + 6 个子模块 POM | 版本 `2.0.0-SNAPSHOT` → **`2.1.0-SNAPSHOT`**（父 POM 注释原写「版本与本体主文档保持一致」）；dict 模块描述事件数 4→5 |

---

## 三、关键实现

`enableItem()` 与 `disableItem()` 同构双发，但**签名刻意不同**（启用不需要 A9 引用检查）：

```java
public void enableItem(DictItemId itemId, Instant now) {
    assertNotDeleted();
    DictionaryItem item = requireItem(itemId);
    if (item.isEnabled()) {
        return;                                   // A19 幂等
    }
    item.enable();
    registerEvent(new DictionaryEvents.DictionaryItemEnabled(
            id().value(), code.value(), itemId.value(), item.value().value(), now));
    registerEvent(new DictionaryEvents.DictionaryChanged(
            DictChangeType.ITEM_ENABLED.name(), code.value(),
            Set.of(item.value().value()), "字典项启用（A19 状态回流）", now));
}
```

`DictionaryItem.enable()` 保持包私有、幂等、不改 `itemValue`，组合边界仍由 `DictionaryType` 唯一持有。

---

## 四、三个需要留痕的判断

**1. 对上一轮口头结论的更正（技术准确性优先）**
上一轮说「`assertValueDomainImmutable()` 错挂 A11」。核查 `SystemStatusDictCatalog` / `SystemStatusDictSeparationSpec` 后确认：**值域内容确实来自 A11 双层状态机，这两个类引用 A11 是正确的**；问题只是「集合运行期不可变」缺一条显式公理（A7 只禁物理删除、仍允许停用）。因此结论修正为「依据不完整，补 A18」，而不是把 A11 判成错误引用。A11 / A18 / A7 三者分工已写进本体公理段与代码注释。

**2. 启用为什么不走 A9 / A18 断言**
A9 约束「被业务引用禁止停用」，启用是放大可用性、不产生悬挂引用，故 `enableItem()` 签名里没有 `ItemNotReferencedSpec`；A18 约束「启用项取值集合不可变」，启用既不新增也不裁剪 value，且系统状态字典恒为 `ENABLED`、根本不存在可启用项，因此对其为**无操作**（不抛异常、不发事件）。测试已用 4 条断言钉住这一豁免。

**3. X 方案不触发事件表重整**
本轮只补与「状态回流」直接相关的事件；`DictionaryTypeDeleted` / 改名维持合并事实 `DictionaryChanged` 口径，理由写进变更单 §五（低频运维动作 + 已有合并事实承载 + A8 由 `changeType`/`reason` 满足）。事件族的不对称是**刻意决策并留痕**，不是遗漏。

---

## 五、验证结果

```
javac --release 17 -Xlint:all   main → 0 error / 0 warning，253 class（152 个 Java 文件）
                               test → 0 error / 0 warning（6 个 Java 文件）
DomainSmokeTest             21 项 ✓
LayeredSmokeTest            37 项 ✓
PermissionDomainSmokeTest   63 项 ✓
TenantDomainSmokeTest       67 项 ✓
OrgDomainSmokeTest         109 项 ✓
DictDomainSmokeTest        138 项 ✓（110 → 138，新增 28 项）
                           ─────────
                           合计 435 项断言全部通过
mvn -q -DskipTests compile → EXIT=0（7 POM / 6 模块 / target 253 class，版本 2.1.0-SNAPSHOT）
源码扫描 → dict-service 仍无任何框架 import、零跨服务依赖
```

新增 28 项断言覆盖：回流后状态/值集合恢复、`itemValue` 不变、双发事件类型与载荷、平台级 `tenantId` 空串、幂等、启用无需 A9 端口、跨类型 `itemId` 拒绝、已删除拒绝、A18 系统状态字典豁免、两处事件错配修正。

---

## 六、剩余待办（本轮未擅自改动）

| 组 | 内容 | 状态 |
|---|---|---|
| A | `dict-service` A/B 拍板 | ✅ **本轮闭环（B + X）** |
| B | **A21（V2.2）、A20（V2.3）、组织停用派生有效态 / `OrgStatus` 值域 / A16 主体（V2.4）均已闭环** | ✅ 见 `../02-本体变更单/08-本体变更单-V2.3至V2.4.md` |
| C | Step 4 前置依赖：独立 Outbox 事件、ACL 快照时效、A16 基于 `identityId`、三员矩阵细粒度约束、Saga 补偿幂等 | ⏳ Step 4 前 |
| D | `config-service` / `file-service` / `audit-service` ✅ 均已闭环 | ✅ **D 组已全部闭环** |
| E | 历史留痕清理（`README-Step3续-三层交付说明.md` §八、`../03-审计与台账/03-进度审计报告.md`） | ⏳ 非真实待办 |
| — | GitHub 推送（待办清零 + 写权限） | ⏸ 未执行 |

> 编号分配：A18 / A19 由本轮占用；「单父树无环」顺延 **A20**，`Tenant` Saga 不变量顺延 **A21**。
> **V2.2 更新（当时状态，已由 V2.3 关闭）**：A21 已由 `../02-本体变更单/06-本体变更单-V2.1至V2.2.md` 占用（含两个 tenant 事件）；彼时 A20 仍为预留号、由待办 3 补齐，编号跳跃是刻意留位。
> **V2.3 更新**：A20 已由 `../02-本体变更单/07-本体变更单-V2.2至V2.3.md` 占用，**编号跳跃状态关闭**，A1~A21 连续；下一条新公理从 A22 顺延。

---

## 七、提交

本轮全部改动以**一次本地 commit** 交付，不 push、不改写远程历史。commit hash 见对话回复。
