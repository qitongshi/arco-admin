# Step 4 命令侧写接口交付说明（前后端完善）

> **本体零改动**：仍 V2.8 / A1~A23、A24 空缺、不升版、不出本体变更单；domain 层 `.java` 零改动。
> 本版把 C14 只读投影扩展为「读写贯通」，所有写操作均调用 domain 聚合的真实写方法，业务规则在领域层执行。

## 一、范围与原则

前端此前一批按钮只弹 `Message.info` 占位（"接入后端后启用"）。本版补齐命令侧，把这些操作接成真实 HTTP 写接口：

- **领域规则不外挂**：application 只做「还原聚合 → 调写方法 → 写回投影 → A8 留痕」编排；A11 状态机、A22 幂等、A21 幂等、A10 类型匹配、A15 域隔离、A12/A7 语义全部在 domain 聚合内执行。
- **本体同源**：DTO 字段、枚举值、公理号全部来自本体 V2.8；未新增概念 / 字段 / 事件。
- **C10 统一映射**：`DomainRuleViolation` 原样上抛，Controller 按共享内核映射为 HTTP 状态码与 `{status,axiom,message}` 错误体，与前端 `ApiError` 同源。

## 二、后端新增

| 文件 | 职责 |
|---|---|
| `runtime/command/DemoCommandRepository.java` | demo 可变内存仓储（共享根节点给查询仓储，写后读立即可见；A8 append-only 日志） |
| `runtime/command/CommandApplicationService.java` | 应用层编排：DTO→聚合还原→写方法→投影回写→领域事件→A8 留痕 |
| `runtime/interfaces/CommandController.java` | 命令侧 REST 接口 + C10 异常映射 |

查询仓储 `DemoQueryRepository` 改为共享命令仓储的可变根节点，使写后读一致。

## 三、写接口契约

| 方法 | 路径 | 领域规则 |
|---|---|---|
| PUT | `/users/{id}/nickname?nickname=` | A22 同值幂等；变更按 A8 留痕 |
| POST | `/users/{id}/disable` | A11 状态机；重复停用 A22 幂等 |
| POST | `/users/{id}/enable` | A11 状态机 DISABLED→ACTIVE |
| PUT | `/configs/{id}?value=` | A10 类型匹配 + A15 域隔离 + A22 幂等 |
| POST | `/tenants/{id}/extend?expireAt=` | A21 幂等；新到期须晚于当前且不早于原值 |
| POST | `/tenants/{id}/disable` | A15 平台域豁免 + A21 事件完备 |
| DELETE | `/files/{id}` | A12 逻辑删除 + A22 幂等 + A15 域隔离 |
| POST | `/organizations/{id}/disable` | A7 单向终态 + A20 根组织约束 |

## 四、前端接入

- `api/client.ts` 新增 `mutateApi` 与 `isNoop()`；写后 `reload()` 重新拉取只读投影。
- 用户管理：编辑昵称（Modal）、停用/启用真实调用；A22 同值提示 "A22 幂等无操作"。
- 系统配置：修改值走 `changeConfigValue`，A10/A15 拒绝由后端错误体展示。
- 租户管理：续期（日期输入）、停用真实调用。
- 文件管理：删除走后端逻辑删除，列表即时过滤 `_deleted`。
- 组织管理：停用真实调用，A7 终态幂等。
- 所有写按钮统一 `ApiError` 错误提示（status + axiom + message）。

## 五、验证结果

- 后端 `mvn -pl runtime-service -am install` 通过；前端 `pnpm typecheck` / `pnpm build` 通过（1207 模块）。
- 用户编辑昵称：变更返回 200 且列表同步；同值走 A22 幂等分支。
- 用户停用/启用：A11 状态机生效，重复操作幂等。
- 配置改值：NUMBER 类型改值成功；缩短租户到期返回 `400 A10`（领域层拒绝）。
- 租户续期/停用：A21 幂等与事件完备生效。
- 文件删除：返回 200、列表即时移除 `f-001`；组织停用状态改为 DISABLED。
- A8 留痕：一次写操作后审计员可见操作日志由 1 条增至 2 条。
- 经 `serve.mjs` 代理（模拟公网路径）写接口与深链接 fallback 均 200。

## 六、已接受取舍 / 未覆盖

1. **demo 命令仓储为内存态**：重启恢复初始快照，写操作不持久化；生产按 C19 替换为 MyBatis-Plus + Seata 事务。
2. **请求方租户域简化**：命令接口 `tenantOf()` 当前恒取 PLATFORM 哨兵（对应 SYS_ADMIN 演示身份）；生产需从会话/网关注入真实 CallContext。
3. **未开放的写能力**：角色授权、菜单增删移动、字典项增删改、用户新增（身份注册 Saga）、批量操作等依赖组合实体 / 跨上下文 Saga / ACL，属 C19 生产适配器范围，前端保留明确的领域规则说明，不伪装可用。
4. **领域事件消费**：本版以一次请求一条 OperationLog 留痕（A8），未接 RocketMQ Outbox（C19）；领域事件本身不暴露给前端。
5. 本体仍 V2.8，A24 保持空缺。
