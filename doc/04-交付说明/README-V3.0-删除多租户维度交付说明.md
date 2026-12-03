# 交付说明：V3.0 删除多租户维度，回归单租户

> **触发**：用户裁决「多租户的设计有些过早，引入太多复杂度了，暂时删除与租户相关的设计与代码，务必彻底删除租户相关设计」。
> **本体依据**：`../02-本体变更单/14-本体变更单-V2.8至V3.0.md`（V2.8 → V3.0）。
> **顺序**：本体 → DDD 建模 → 代码。全部改动一次 commit 交付，不推送。

---

## 一、裁决边界（用户未选择时的助手决断）

| 决策 | 结论 | 理由 |
|---|---|---|
| 身份模型 | 保留 `UserIdentity` + `User` 双层，仅去「租户成员」语义，`User` 改为系统用户 | 契合「暂时删除」，未来恢复多租户成本最低；三员互斥判定主体 `identityId` 不变 |
| 三员管理 | 保留，去掉 `PLATFORM`/`TENANT` 双层，改为**全局一套**（SYS/SEC/AUDIT_ADMIN） | 保留用户此前引入的三权分立与审计独占能力 |
| 其余租户维度 | 一律彻底删除 | 用户明确要求 |

---

## 二、本体层（V2.8 → V3.0）

- 删除 `Class: Tenant` 及全部租户值对象（TenantId / TenantCode / ExpirePolicy / PackageId / CapabilityQuota / PlatformSentinel / TenantInitProgress / TenantInitStep / ConfigScope）。
- **A1 / A15 / A21 三条租户公理退役**，编号位保留作历史引用锚点（避免 13 份历史变更单与 9 份交付说明的编号引用断链）。
- A2/A3/A4/A10/A13/A14/A16/A17/A20/A22/A23 逐条去租户措辞；三员矩阵改全局一套。
- 限界上下文 8 → 7（删独立租户上下文），OWL 删 `Class: Tenant` 与三条租户 Axiom。
- 版本史 V1.1~V2.8 明确标注为历史记录，不再现行。

## 三、DDD 建模层

- 删整个「租户上下文」章节、事件总表第 6 组（7 个 Tenant* 事件），总表 12 → 11 组。
- 各聚合图删 `tenantId` 字段、事件载荷去租户；三员改全局静态互斥；审计 A17 去双层读范围。
- C04「租户归属不落聚合」、C09「跨租户 A1 兜底落地层」两节整体退役。
- 版本史标注历史；决策记录补 V3.0 行。

## 四、代码层

### 4.1 删除的模块 / 文件
- **整个 `backend/tenant-service` 模块**（63 个文件）删除；父 pom 与 runtime pom 移除依赖。
- 15 个纯租户 Java 文件（各服务的 `TenantId` / `DutyScope` / `SwitchTenantUseCase` / `TenantSelector` / `PlatformDomain*Spec` / `ConfigScope*` / `StorageKeyTenantPrefixSpec` / `OrgSameTenantSpec` / 两个 InMemory ACL）。
- 前端 `TenantManage.tsx` 页面删除。

### 4.2 共享内核（common-domain）
- `DomainEvent` 删 `tenantId()` / `dutyScope()`。
- `CallContext` 改四参 `of()` + 无参 `forSystemOperation()`，删 PLATFORM/TENANT 常量与两个 getter。
- `DomainErrorMapping` 删 A1/A15/A21 映射。
- `EntityId` 注释去租户。

### 4.3 各业务服务
- auth / permission / org / dict / config / file / audit 七服务：删所有 `tenantId` 字段与构造参数、事件去租户载荷、三员去 dutyScope、审计读改全局、仓储去租户查询。所有冒烟测试同步适配。

### 4.4 运行时适配（runtime-service）
- 删 `GET /tenants`、`GET /packages`、租户续期/停用两个写端点。
- 所有 DTO 去 `tenantId` / `dutyScope` / `scope`；`SessionView` 去租户字段。
- demo-data.json 单租户化：删 tenants/packages 数组、删 t-002/t-003 数据、平台域用户提升为全局三员、删租户字典/权限/菜单、角色 key 去 PLATFORM_ 前缀。
- health 上报 ontology=V3.0。

### 4.5 前端
- 删租户页与路由；类型/API/store/mock 去租户字段与端点；各管理页去租户列与筛选。
- `X-Active-Duty` 请求头保留（A17 审计独占服务端兜底需要）。

## 五、验证

- [ ] `mvn clean install` 全量通过，`tenant-service` 模块不存在
- [ ] `pnpm typecheck && pnpm build` 通过
- [ ] 后端 Java 源码全仓 `tenant|租户|dutyScope|PLATFORM` 零命中
- [ ] 前端 `src/` 全仓零命中
- [ ] runtime-service 重启后 REST 冒烟：无租户端点、数据无租户字段、三员切换/审计独占回归通过
- [ ] 文档断链检查通过

## 六、风险与历史追溯

- 「暂时删除」的未来恢复：本次 commit 边界清晰、变更单详尽，可据此逆向恢复；保留双层身份与三员降低恢复成本。
- 历史文档（V1.1~V2.8 变更单、C01~C10 裁决、各交付说明）中的租户内容为**历史记录**，已在 `doc/README.md` 顶部统一声明退役；三份纯租户主题交付说明加退役横幅。
- 删除租户隔离后，权限统治由组织树 A6 数据权限 + A16 三员 + A17 审计独占承担。
