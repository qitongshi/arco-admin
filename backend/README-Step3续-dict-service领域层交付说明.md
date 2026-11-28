# Step 3 续 · dict-service 领域层交付说明

> 本体版本：**V2.0（零改动）** ｜ 交付日期：2026-11-28 ｜ 对应建模文档 §5 系统字典上下文 Dictionary
> 只交付 **domain 层**。零框架依赖、零跨上下文依赖（A9 引用检查走开放接口 ACL）。
> 上下文序列：`auth` → `permission` → `tenant` → `org` → **`dict`（本轮）** → file / audit / config

---

## 一、交付清单

| 层 | 文件 | 内容 |
|---|---|---|
| `pom.xml` × 2 | 父 POM 追加 `dict-service` module；模块 POM | 只依赖 `common-domain` |
| `model/shared` | `DictCode` | `sys_member_status` / `sys_identity_status` 两个系统保留码常量 + 格式校验（P1-6 术语同源） |
| | `ItemValue` | 类型内唯一取值（A9） |
| | `DictItemExtra` | `extraJson` 的 CLOB 自解析（达梦兼容，与 `CapabilityQuota` 同款 `k=v;` 可逆文本） |
| | `DictItemStatus` / `DictChangeType` / `DictTypeId` / `DictItemId` | 状态、变更类型、两类 ID |
| `model` | **`DictionaryType`** | 聚合根：`create` / `createSystemStatus` / `addItem` / `disableItem` / `changeItemPresentation` / `markDeleted` |
| | **`DictionaryItem`** | **聚合内实体**（1:N 组合）：构造器与 `disable()` 均为包私有，不继承 `AggregateRoot`、不发事件、无独立仓储 |
| `event` | `DictionaryEvents` | 4 类：`DictionaryTypeCreated` / `DictionaryItemAdded` / `DictionaryItemDisabled` / **`DictionaryChanged`（合并事实）** |
| `service` | `SystemStatusDictCatalog` | **不可变内置值域注册表**（A11 双层状态机） |
| | `SystemStatusDictSeparationSpec` | **P1-6 分型规约**：两个 code 独立 + 值域精确匹配 + 不得串味 |
| | `BuiltInDictProtectSpec` | A7 内置字典禁物理删除 / 禁改 code |
| | `ItemNotReferencedSpec` | A9 被引用项禁停用，**单一 ACL 路径** |
| | `Ports` | `DictItemReferencePort`（A9 OHS）/ `DictCodeUniquePort`（A9 全局唯一） |
| `repository` | `DictRepositories` | `findByCode` / `findAllWithItems` / `existsByCode`；**不提供 item 级仓储** |
| `test` | `DictDomainSmokeTest` | **110 项断言**，纯 `main`，不依赖 JUnit |

---

## 二、三个架构判断（影响 Step 4，按有主张的默认执行）

### ① 组合边界：项必须随聚合操作，编译期强制

建模文档 §5 明确「`DictionaryType` 为根，`DictionaryItem` 为聚合内实体（1:N 组合），**禁止脱离类型直接操作项**」。这与前四个模块（单聚合根 + 值对象）结构不同，是本体约束决定的：

- `DictionaryItem` **不继承** `AggregateRoot`，构造器、`disable()`、`changePresentation()` 全部**包私有**；
- 唯一公开入口是 `DictionaryType.addItem()` / `disableItem()` / `changeItemPresentation()`；
- 仓储只有类型级 `findAllWithItems()` / `save()`，没有 `DictionaryItemRepository`；
- 所有事件以 `aggregateType = "DictionaryType"`、`aggregateId = dictTypeId` 登记。

这样 application 层无法绕过 A9 引用检查直接停用某个项，也不会出现「项改了、类型没改」的中间态。

### ② 字典是平台级全局概念，不带 tenantId

本体 §3 的 `DictionaryType` 属性里没有租户维度，上下文映射是 `Dictionary / Config → 所有 | Open Host Service`，事件分区归「平台级低频固定 key」。因此：

- **不加 tenantId**，事件的 `tenantId()` 返回**空串**（`DomainEvent` 契约中的「平台级事件」）；
- 明确区分两个概念：`PLATFORM` 是 **A15 隔离哨兵域**（平台成员不得读真实租户业务数据），而字典是 **A9 对所有上下文开放的共享枚举**。若把字典标成 `PLATFORM`，Step 4 的 A15 过滤链会误伤租户侧字典下拉。
- `dictTypeCode` 平台级**全局唯一**，由 `DictCodeUniquePort` 前置校验 + DB 唯一索引兜底。

### ③ P1-6 分型落成「值域固化」，不只是「code 不重复」

P1-6 的原始问题是术语残留 `sys_user_status`，V2.0 已改为 `sys_member_status` 并另立 `sys_identity_status`。但**仅检查两个 code 不同防不住真正的混淆**：A11 双层状态机的值域本就不同——

| 字典 | 归属 | A11 值域 |
|---|---|---|
| `sys_member_status` | `User`（租户成员） | `ACTIVE / LOCKED / DISABLED`，允许 `ACTIVE→LOCKED→ACTIVE` 超时自动解锁 |
| `sys_identity_status` | `UserIdentity`（自然人） | `ACTIVE / DISABLED`，**没有 LOCKED** |

若两个 code 不同却都塞 `ACTIVE/LOCKED/DISABLED`，前端下拉会凭空出现「自然人被锁定」这种本体不存在的状态。因此 `SystemStatusDictCatalog` 以静态不可变 `Map` 固化值域，`SystemStatusDictSeparationSpec` 强制：

1. 两个 code 都存在、不同、不共用 `dictTypeId`、命名精确（禁止 `sys_user_status` 残留）；
2. 各自 `enabledItemValues()` **精确等于** A11 值域（少一个、多一个都拒绝）；
3. `identity` 字典出现 `LOCKED` 即拒绝；
4. 系统状态字典必须 `builtIn=true`（A7），且**运行期禁止增删/停用项**（`assertValueDomainImmutable`，归 A11）——这是「不可变内置值对象」口径在聚合根上的体现，同 `DutySeparationMatrix`。

注意：A11 固化的是「有哪些 value」，**不约束展示标签**，`changeItemPresentation()` 仍然允许。

---

## 三、A9 引用检查：单一 ACL 路径（消除 P2-6「或」字歧义）

审计报告 P2-6 指出 V1.1 写「引用检查通过事件快照**或**开放接口 ACL」，两条路径并存会导致判定不一致，且当时被过早标记为「已关闭」。建模文档 V2.0 §5 已裁决为**统一走开放接口 ACL**：

- `ItemNotReferencedSpec` 只依赖 `DictItemReferencePort.isReferenced(code, value)` 一个端口，构造时强制非空；
- `DictionaryType.disableItem()` 在改状态**之前**调用 `assertDisableAllowed()`，被引用即抛 `A9` 且状态不变（测试钉了这条）；
- Step 4 由各业务上下文暴露 `isReferenced` 的 OHS 接口，字典上下文 Feign 聚合查询，**不维护第二套事件快照**。

另外 `addItem` 的 `itemValue` 类型内唯一采用「**已停用项仍占位**」口径：不允许用相同 value 重新添加，避免同一取值在历史数据与当前下拉中产生二义性（A9 语义稳定）。

---

## 四、事件与 Step 4 对接约束

| 对接方 | 契约 | 要求 |
|---|---|---|
| **前端 Arco Admin** | `DictionaryChanged` | 字典下拉**唯一缓存失效订阅点**，按 `dictTypeCode` 增量刷新；A9 禁止前端硬编码枚举。细粒度 3 类事件供 Audit |
| **RocketMQ** | 平台级低频事件 | 固定 partition key 保全局有序；`tenantId` 为空，不得用 tenantId 分区 |
| **业务上下文 OHS** | `DictItemReferencePort` | Step 4 提供 `isReferenced(dictTypeCode, itemValue)` 开放接口；**不得**改为事件快照路径 |
| **达梦 DDL** | `extra_json` CLOB | 应用层 `k=v;` 解析，禁 MySQL JSON 函数；`dict_type_code` 建全局唯一索引；表名 `sys_` 前缀 |

`createSystemStatus` 属于系统初始化装载，一次性注入值域项，**不逐条发 `DictionaryItemAdded`**，仅发 `DictionaryTypeCreated` + `DictionaryChanged`，避免初始化事件风暴。

---

## 五、需要你拍板的一处本体公理疑问（不自行假设）

**事件表没有 `DictionaryTypeDeleted`，也几乎没有「字典项重新启用」的事件。**

- 本轮按与 org-service 一致的口径处理：物理删除事实并入 `DictionaryChanged(TYPE_DELETED)`，不臆造新事件；`disableItem()` 是**单向终态**，没有 `enableItem()`。
- 但业务上「误停用一个字典项后想恢复」是常见诉求，且 A7 明确「内置字典只允许停用」——停用作为唯一退场动作通常意味着需要能恢复。
- **本体未定义**：`DictionaryItem.status` 是否允许 `DISABLED → ENABLED` 回流？若允许，是否应新增 `DictionaryItemEnabled` 事件（还是复用 `DictionaryChanged(ITEM_ENABLED)`）？

我**没有自行加 `enableItem()`**，因为这会引入一个本体里不存在的状态流转与事件。请你定一句：

> **A**：状态单向（`DISABLED` 为终态），需要恢复时新建不同 `itemValue` —— 保持本轮实现，本体零改动。
> **B**：允许 `DISABLED → ENABLED`，先补本体 V2.1（状态机 + `DictionaryItemEnabled` 事件），再同步代码与前端缓存失效逻辑。

默认按 A 继续；若选 B，我下一轮先出本体变更再改代码。

### 其他待补（延续前几轮，未擅自改动）

1. `DictionaryItem.status` 值域本体只写 `enum`，代码取 `ENABLED / DISABLED`；建议 V2.1 明确。
2. 「单父树无环」无公理编号（org-service，暂归 A5）、「Saga 不变量」无编号（tenant-service，暂用 `SAGA-INIT`）、`enable()` / `extendExpire()` 无对应事件——**这些 Step 4 落地 ACL 快照前仍需一并补**，否则下游会留脏快照。
3. `DictChangeType.ITEM_ADDED` 被 `changeItemPresentation()` 复用于「展示属性变更」，语义略宽；若 V2.1 补事件，建议拆出 `ITEM_UPDATED`。

---

## 六、验证结果

```
javac --release 17 -Xlint:all  main → 0 error / 0 warning，252 class
                              test → 0 error / 0 warning
DomainSmokeTest            21 项 ✓（基线未回归）
LayeredSmokeTest           37 项 ✓（基线未回归）
PermissionDomainSmokeTest  63 项 ✓（基线未回归）
TenantDomainSmokeTest      67 项 ✓（基线未回归）
OrgDomainSmokeTest        109 项 ✓（基线未回归）
DictDomainSmokeTest       110 项 ✓
                          ─────────
                          合计 407 项断言全部通过
mvn -q -DskipTests compile → 成功（7 POM / 6 模块 / 158 Java 文件）
源码扫描 → dict-service 无任何框架 import、无 auth / permission / tenant / org import
```

---

## 七、下一项

按「一项一项来」继续 **`file-service` domain**：`FileResource` 聚合、`StorageKey` / `MimeType` / `FileSize` 值对象、**A12 只存元数据 + 逻辑删除 + 异步物理清理**、类型白名单与配额规约，`FileUploaded` / `FileDeleted` 两事件。做完照例带一个 commit hash 回来。
