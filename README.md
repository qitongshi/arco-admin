# 通用后台管理系统（Ontology-Driven DDD）

本仓库以 **Ontology-Driven DDD** 方法论构建通用后台管理系统，始终坚持「**本体 → DDD 建模 → 代码**」的顺序：先用本体钉死领域语义，再做限界上下文与建模，最后落代码。

## 目录结构

| 路径 | 说明 |
|---|---|
| [`backend/`](backend/) | 后端代码：9 个 Maven 模块（公共基座 + 8 个限界上下文服务） |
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
- **Step 4 主体实现 / Step 5 前端**：待推进
- 领域层为零框架、零跨上下文 import 的纯 Java 实现，九套冒烟测试共 1235 项断言全通过

## 关键文档入口

- [过程文档归档索引](doc/README.md)
- [领域本体与限界上下文（V2.8）](doc/01-本体与建模/01-通用后台基础领域本体与限界上下文.md)
- [DDD 建模：聚合图与领域事件清单](doc/01-本体与建模/02-DDD建模-聚合图与领域事件清单.md)
- [Step 4 前置 C 组待办台账](doc/03-审计与台账/09-Step4前置-C组待办台账.md)

## 构建

```bash
cd backend
mvn -q -DskipTests compile
```
