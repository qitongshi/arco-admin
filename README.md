# 通用后台管理系统（Ontology-Driven DDD）

## 项目介绍

本仓库是一套**通用后台管理系统**的领域模型与后端基座，目标是为各类后台业务提供可直接复用的一套身份、租户、权限、组织、配置、文件与审计能力。它不是某个具体业务系统，而是可被多个业务上下文复用的**平台级底座**。

项目最大的特点是坚持 **Ontology-Driven DDD**：先用一份形式化的**领域本体**钉死领域语义（公理、术语、不变量），再做限界上下文划分与聚合/事件建模，最后才落代码。这条「**本体 → DDD 建模 → 代码**」的顺序不可颠倒——所有代码、表结构、接口契约都必须可追溯到本体条文，从源头避免「各写各的、语义漂移」。

已实现的核心业务能力：

- **多租户隔离**：以 `User`（而非自然人 `identityId`）为隔离边界，配合 `PLATFORM` 平台哨兵域，硬隔离真实租户间的业务数据（A1 / A15）。
- **三员管理与三权分立**：平台与租户各设系统管理员、安全管理员、审计管理员三套角色，平台层静态互斥、租户层动态互斥（兼任需审批），互斥判定唯一以自然人 `identityId` 为准（A4-1 / A16）。
- **RBAC 与数据权限**：角色为权限命名集合，支持菜单派生、数据范围（按 `OrgPath` 展开）与三员内置角色（A5 / A6）。
- **审计不可篡改**：操作日志与登录日志 append-only、写入前脱敏、读权限由审计管理员独占，且「读日志」行为本身也入日志（A8 / A17）。
- **组织树与字典**：物化路径（`OrgPath`）支持子树 rebase，单父无环（A20）；字典项状态双向回流且幂等（A18 / A19）。

领域层采用**零框架、零跨上下文 import 的纯 Java 实现**，把业务规则固化在聚合、值对象与规约中，与 Spring Cloud 等基础设施解耦，便于独立验证与长期演进。

## 目录结构

| 路径 | 说明 |
|---|---|
| [`backend/`](backend/) | 后端代码：9 个 Maven 模块（公共基座 + 8 个限界上下文服务） |
| [`frontend/`](frontend/) | 前端界面首版：Vite + React 18 + TS + Arco Design（Step 5，数据层为可替换 mock 适配层） |
| [`doc/`](doc/README.md) | 全部过程文档归档索引（本体、建模、变更单、审计台账、交付说明） |

## 后端模块

`backend/pom.xml` 为聚合父工程，版本 `2.8.0-SNAPSHOT`，包含：

- `common-domain` — 公共领域基座（值对象、领域事件、规约、调用上下文 `CallContext`、异常映射 `DomainErrorMapping`）
- `auth-service` — 认证与身份
- `tenant-service` — 租户上下文
- `permission-service` — 权限与 RBAC
- `org-service` — 组织上下文
- `dict-service` — 系统字典
- `config-service` — 系统配置
- `file-service` — 文件资源
- `audit-service` — 审计上下文

## 当前状态

- **本体**：V2.8，公理 A1~A23 连续、A24 空缺
- **Step 1 本体 / Step 2 限界上下文 / Step 3 领域层**：完成
- **Step 4 前置 C 组**：19 项裁决全闭环（C01~C10 决策 + C11~C19 实现清单）
- **Step 5 前端界面**：首版完成（`frontend/`，Arco Design；数据层为可替换 mock 适配层，待接 Step 4 真实接口）
- **Step 4 主体实现**：待推进（interfaces / OpenAPI / DTO 尚未产出）
- 领域层为零框架、零跨上下文 import 的纯 Java 实现，九套冒烟测试共 1235 项断言全通过

> Step 5 首版严格保持**本体零改动**：不升 V2.9、不新增公理与字段；后端尚无 HTTP 接口，
> 故前端数据访问统一收敛到 `frontend/src/api/client.ts`，接入真实后端时只替换该层。

## 关键文档入口

- [过程文档归档索引](doc/README.md)
- [领域本体与限界上下文（V2.8）](doc/01-本体与建模/01-通用后台基础领域本体与限界上下文.md)
- [DDD 建模：聚合图与领域事件清单](doc/01-本体与建模/02-DDD建模-聚合图与领域事件清单.md)
- [Step 4 前置 C 组待办台账](doc/03-审计与台账/09-Step4前置-C组待办台账.md)
- [Step 5 前端界面首版交付说明](doc/04-交付说明/README-Step5-前端界面首版交付说明.md)

## 构建

```bash
# 后端：领域层编译
cd backend
mvn -q -DskipTests compile

# 前端：Step 5 首版
cd frontend
pnpm install
pnpm dev            # http://localhost:3000
pnpm build          # tsc --noEmit + vite build
pnpm serve          # 静态部署 dist/，监听 $PORT（默认 3000），自带 SPA 深链接回退
```

前端为**纯静态 demo**（数据来自 `src/api/client.ts` 的 mock 适配层，不依赖后端、不依赖数据库），
因此可直接发布到任意静态托管；`serve.mjs` 用于把 `BrowserRouter` 的深链接请求回退到 `index.html`。
当前线上 demo 通过平台发布通道生成分享链接，链接含 `sharecode` 访问凭据，**不写入仓库文档**。
