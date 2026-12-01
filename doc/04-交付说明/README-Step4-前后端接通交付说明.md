# Step 4 前后端接通交付说明

> 触发：用户「前后端接上吧」
> 日期：2026-12-01
> 交付：`backend/runtime-service` + `frontend/src/api/client.ts` 真实 HTTP 适配
> **本体零改动**：仍 V2.8 / A1~A23、A24 空缺、不升 V2.9、不出本体变更单；domain 层 `.java` 零改动

---

## 一、接通范围与已裁决口径

| 项 | 本次落地 | 依据 |
|---|---|---|
| 后端 interfaces 层 | Spring Boot 3.2.5 运行时模块 `runtime-service`，暴露 `/api/v1/*` 只读查询 | C18「`@RestController` / `@Configuration` 装配」子集 |
| 查询侧 | 与 domain 分离的只读查询投影 + JSON 演示仓储 | **C14**：读写分离，domain 不含查询契约 |
| 前端适配 | `src/api/client.ts` 由 mock Promise 改为 fetch；页面、TS 类型层零改动 | Step 5 预留的可替换适配层 |
| 错误映射 | 401/403/409/400 四档 + `{status, axiom, message}` 响应体 | C10 `DomainErrorMapping` |

**刻意不做**（属 C11~C19 生产实现清单，未裁决变更不自行假设）：
- 命令侧（停用、授权、改配置、上传删除）仍为前端演示交互，不开放写接口；
- MySQL / 达梦 DDL、MyBatis-Plus 仓储、Redis 会话与 permVersion、BCrypt、Feign ACL、
  RocketMQ Outbox、JWT、Nacos / Sentinel / Seata / Gateway 均**未启用**——当前是
  **demo 适配器**，不是生产运行时，不宣称完成 C19；
- 三段式登录（A2）未实现，沿用 Header 切换履职身份，服务端用 `X-Active-Duty` 头做 A17 兜底。

## 二、后端模块

`backend/runtime-service/`（父 POM 新增 module，10 个 POM 版本仍 `2.8.0-SNAPSHOT`）：

| 文件 | 职责 |
|---|---|
| `AdminRuntimeApplication.java` | 启动类，仅扫描 `com.ontology.admin.runtime`；八个上下文 domain 是零框架纯 Java，不注册为 Bean |
| `query/OntologyDtos.java` | 只读投影 DTO，字段名严格等于本体 V2.8 §3 DataProperty；枚举用 String，中文 label 由字典下发（A9） |
| `query/DemoQueryRepository.java` | C14 查询仓储，加载 `resources/demo-data.json`（由 Step 5 演示数据无损导出，15 个数据集合 / 1178 行） |
| `interfaces/QueryController.java` | 19 个 REST 端点，错误体对齐前端 `ApiError` |
| `resources/application.yml` | 8080 / 0.0.0.0；Jackson `non_null` 与前端 TS optional 字段一致 |
| `pom.xml` | Spring Boot web starter + 八个 domain 模块依赖；`maven-compiler-plugin` 开 `-parameters` |

`demo-data.json` 由 `esbuild` 把前端 `src/mock/database.ts` bundle 后导出，字段名未做任何重命名，
是一份**数据源快照**，不是新增本体概念；生产替换仓储时整体弃用。

## 三、API 契约（`/api/v1`）

| 方法 | 路径 | 返回 | 约束落点 |
|---|---|---|---|
| GET | `/health` | 运行状态 + ontology=V2.8 | — |
| GET | `/dict/types` | DictionaryType[] | A9 字典来源 |
| GET | `/dict/items?code=` | DictionaryItem[]（仅 ENABLED） | **A19** 停用值不可见 |
| GET | `/dict/items/all`、`/dict/items/by-type?typeId=` | DictionaryItem[] | 字典管理页 |
| GET | `/session/current?duty=` | SessionView | **A2** 服务端会话投影 |
| POST | `/session/switch?duty=` | SessionView（permVersion+1） | **A16** 换发会话 |
| GET | `/users` `/identities` `/organizations` `/roles` | 本体投影数组 | A1 / A7 / A4-1 |
| GET | `/permissions` `/menus` `/tenants` `/packages` | 本体投影数组 | **A5** permKey 仅展示绑定 |
| GET | `/files` `/configs` `/login-logs` | 本体投影数组 | **A23** 款 1 / **C04** 无 tenantId |
| GET | `/operation-logs`（头 `X-Active-Duty`） | OperationLog[] | **A17** 非 AUDIT_ADMIN → 403；**A15** 平台审计员仅读 PLATFORM 域；**A23** -1 哨兵原样返回 |

服务端 A17 兜底是本次新增的关键点：前端隐藏菜单只是 UX，直接调 API 也拿不到审计明细。

## 四、前端改动

- `src/api/client.ts`：mock Promise → fetch；保留 `HTTP_BY_AXIOM`、`ApiError`、`explainError`；
  模块级 `currentDuty` 随 `sessionApi.current/switchDuty` 同步并作为 `X-Active-Duty` 头发出。
- `src/types/ontology.ts`：新增 `AdminDuty` 值域，`sessionStore.ts` 改从本体类型层导入；
  `src/mock/database.ts` 不再被运行时引用（保留作数据源留痕）。
- `vite.config.ts`：`/api` → `http://127.0.0.1:8080` proxy；`src/vite-env.d.ts` 声明
  `VITE_API_BASE`，静态部署可指向网关而无需重编译。
- `serve.mjs`：新增 `/api/*` 反向代理到 `API_TARGET`（默认 127.0.0.1:8080），供静态托管接后端。

## 五、验证结果

- 后端：`mvn -q -DskipTests clean install` 通过；fat jar 20 MB；19 个端点逐一验证。
- 接口：health / users(6) / identities(6) / organizations(7) / roles(9) / permissions(22) /
  menus(13) / tenants(4) / packages(4) / files(4) / configs(5) / login-logs(2) 全 200；
  dict/items?code=sys_member_status → 3 项；biz_industry 过滤掉 DISABLED 的 EDUCATION（**A19**）。
- 会话：`duty=SEC_ADMIN` 返回该身份；POST switch → `AUDIT_ADMIN` 且 permVersion 3→4（**A16**）。
- 审计：无头 / `SYS_ADMIN` → **403 `{axiom:"A17"}`**；`AUDIT_ADMIN` → 200 且仅 1 条
  `tenantId=PLATFORM`（**A15** 平台哨兵域隔离）。
- 链路：Vite proxy 与 `serve.mjs` 两条代理路径均实测 200/403 正确。
- 前端：`pnpm typecheck` 零错误；`pnpm build` 通过（1207 模块，mock 数据被 tree-shake）。
- 修复记录：Spring MVC 参数名解析失败（500）→ POM 开 `-parameters` + Controller 显式
  `@RequestParam("name")`；增量编译未生效 → `mvn clean install` 强制重编译。

## 六、公网 demo 状态与已接受取舍

1. 已按用户当轮授权重新发布公网 demo：旧 3000 端口进程已停止，发布脚本加载新版 `serve.mjs`
   （含 `/api/*` 反向代理），覆盖同一分享链接。公网验证通过：页面 200 HTML；`/api/v1/health`
   返回 `{"status":"UP","mode":"C14-readonly-demo","ontology":"V2.8"}`；`/api/v1/users` 返回 6 条
   真实 JSON；`/api/v1/operation-logs` 无头/非审计员返回 403 A17，`AUDIT_ADMIN` 返回 1 条
   `tenantId=PLATFORM` 日志；字典 `biz_industry` 仅返回 ENABLED 项。分享链接带 `sharecode`
   访问凭据，属链接组成部分，不写入仓库文档。
2. demo 数据源是 JSON 快照：重启后端会丢失演示中的任何内存变更；本版本就没有写接口，
   因此无状态丢失风险。
3. 常驻方案：平台只托管 `.cloudstudio` 里的主 app，因此新增 `frontend/start-demo.sh`
   作为单入口，同时拉起 `node serve.mjs` 与 Java `runtime-service`；后端崩溃由脚本内监控循环
   3 秒自动拉起，沙箱恢复时平台重建主 app 会重新执行该脚本。已实测杀掉 Java 进程后自动换新 PID
   并恢复 health 200。生产部署仍需 systemd / 容器编排常驻，并经 Gateway 暴露统一入口（C19）。
4. 本版是**前后端链路贯通验证**，不是生产可用系统：无事务、无 Outbox、无多租户运行时隔离
   （C09 兜底仍待 MyBatis-Plus 仓储落地）、无 Sentinel 流控与 Seata 补偿。
5. 本体仍 V2.8，未新增概念 / 字段 / 枚举 / 公理号，A24 保持空缺。
