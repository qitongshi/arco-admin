# 通用后台管理系统（Ontology-Driven DDD）

## 项目介绍

本仓库是一套**通用后台管理系统**的领域模型与后端基座，目标是为各类后台业务提供可直接复用的一套身份、权限、组织、配置、文件与审计能力。它不是某个具体业务系统，而是可被多个业务上下文复用的**平台级底座**。

项目最大的特点是坚持 **Ontology-Driven DDD**：先用一份形式化的**领域本体**钉死领域语义（公理、术语、不变量），再做限界上下文划分与聚合/事件建模，最后才落代码。这条「**本体 → DDD 建模 → 代码**」的顺序不可颠倒——所有代码、表结构、接口契约都必须可追溯到本体条文，从源头避免「各写各的、语义漂移」。

已实现的核心业务能力：

- **单租户（V3.0）**：本体在 V3.0 删除多租户维度，回归单租户；原租户隔离公理 A1/A15/A21 退役，保留编号位作历史锚点。
- **三员管理与三权分立**：全局一套系统管理员、安全管理员、审计管理员角色，静态互斥，互斥判定唯一以自然人 `identityId` 为准（A4-1 / A16）；审计日志读权限由审计管理员独占（A17）。由系统配置 `security.threeAdminsEnabled` 控制运行时启用，**默认关闭**，关闭时不签发履职身份、不显示切换入口、审计日志按常规权限键读取（CFG-01）。
- **RBAC 与数据权限**：角色为权限命名集合，支持菜单派生、数据范围（按 `OrgPath` 展开）与三员内置角色（A5 / A6）。
- **审计不可篡改**：操作日志与登录日志 append-only、写入前脱敏，且「读日志」行为本身也入日志（A8）；三员开关开启时读权限由审计管理员独占（A17），关闭时按 `audit:log:list` 权限键判定。
- **登录与会话**：Spring Security 仅作基础设施适配，认证与会话复核仍由领域用例执行；令牌保持薄契约，权限始终由服务端会话态下发。
- **组织树与字典**：物化路径（`OrgPath`）支持子树 rebase，单父无环（A20）；字典项状态双向回流且幂等（A18 / A19）。

领域层采用**零框架、零跨上下文 import 的纯 Java 实现**，把业务规则固化在聚合、值对象与规约中，与 Spring Cloud 等基础设施解耦，便于独立验证与长期演进。

## 目录结构

| 路径 | 说明 |
|---|---|
| [`backend/`](backend/) | 后端代码：9 个 Maven 模块（公共基座 + 7 个限界上下文服务 + 运行时适配） |
| [`frontend/`](frontend/) | 前端界面：Vite + React 18 + TS + Arco Design，已接真实后端 |
| [`doc/`](doc/README.md) | 全部过程文档归档索引（本体、建模、变更单、审计台账、交付说明） |

## 后端模块

`backend/pom.xml` 为聚合父工程，版本 `3.0.0-SNAPSHOT`，包含：

- `common-domain` — 公共领域基座（值对象、领域事件、规约、调用上下文 `CallContext`、异常映射 `DomainErrorMapping`）
- `auth-service` — 认证与身份
- `permission-service` — 权限与 RBAC
- `org-service` — 组织上下文
- `dict-service` — 系统字典
- `config-service` — 系统配置
- `file-service` — 文件资源
- `audit-service` — 审计上下文
- `runtime-service` — Spring Boot 3 运行时适配：C14 只读查询投影 + 命令侧写接口 + `/api/v1/*` REST（demo 数据源，读写贯通）

## 当前状态

- **本体**：V3.3（单租户），公理 A1~A23 编号位保留（A1/A15/A21 于 V3.0 退役）、A24 空缺；V3.1 补齐用户写能力，V3.2 登记登录页与 Spring Security 适配，V3.3 新增三员管理开关配置约束 CFG-01（默认关闭）
- **Step 1 本体 / Step 2 限界上下文 / Step 3 领域层**：完成
- **Step 4 前置 C 组**：19 项裁决全闭环（C01~C10 决策 + C11~C19 实现清单）
- **Step 5 前端界面**：完成，且已接真实后端（fetch → `runtime-service`，页面与本体映射类型层零改动）；已补 Arco Pro 风格登录页，支持账号密码登录、退出登录与未登录守卫
- **Step 4 主体实现**：`runtime-service` demo 适配器就绪（C14 只读查询 + 命令侧写接口 + C18 interfaces 装配子集）；用户/配置/文件/组织的写操作已接 domain 聚合真实规则（A11/A22/A10/A12/A7）并 A8 留痕；**C11~C19 生产适配器待推进**（MyBatis-Plus / Redis / Feign / RocketMQ Outbox / Nacos / Sentinel / Gateway）
- 领域层为零框架、零跨上下文 import 的纯 Java 实现，各服务冒烟测试全通过

> V3.0 为删除多租户的主版本升级（详见 `doc/02-本体变更单/14-本体变更单-V2.8至V3.0.md`）。前端数据访问统一收敛到 `frontend/src/api/client.ts`；
> 接通后该层改为 fetch 调用 `/api/v1/*`，后端由 `runtime-service` 提供，页面与类型层无需改动。
> 当前后端为 **demo 适配器**（内存可变数据源、读写贯通），不是生产运行时；写操作重启后回到初始快照。

## 关键文档入口

- [过程文档归档索引](doc/README.md)
- [领域本体与限界上下文（V3.0）](doc/01-本体与建模/01-通用后台基础领域本体与限界上下文.md)
- [DDD 建模：聚合图与领域事件清单](doc/01-本体与建模/02-DDD建模-聚合图与领域事件清单.md)
- [Step 4 前置 C 组待办台账](doc/03-审计与台账/09-Step4前置-C组待办台账.md)
- [Step 5 前端界面首版交付说明](doc/04-交付说明/README-Step5-前端界面首版交付说明.md)
- [Step 4 前后端接通交付说明](doc/04-交付说明/README-Step4-前后端接通交付说明.md)
- [Step 4 命令侧写接口交付说明](doc/04-交付说明/README-Step4-命令侧写接口交付说明.md)

## 构建与运行

```bash
# 后端：编译全部模块并生成 runtime-service fat jar
cd backend
mvn -q -DskipTests install
java -jar runtime-service/target/runtime-service-3.0.0-SNAPSHOT.jar   # http://localhost:8080

# 前端：开发模式（Vite proxy /api -> 8080）
cd frontend
pnpm install
pnpm dev            # http://localhost:3000
pnpm build          # tsc --noEmit + vite build
pnpm serve          # 静态部署 dist/，/api 代理到 API_TARGET（默认 8080）
```

静态部署时 `serve.mjs` 把 `/api/*` 反向代理到 `API_TARGET`（默认 `http://127.0.0.1:8080`），
也可用 `VITE_API_BASE` 指向独立网关。线上 demo 已重新发布为前后端接通版（真实 REST 数据）；
`frontend/start-demo.sh` 作为平台托管单入口，同时拉起前端与 Java 后端并在后端崩溃时自动重启。
分享链接含 `sharecode` 访问凭据，不写入仓库文档。
