# Step 5 前端界面首版交付说明

> 触发：用户「根据现有设计，开发一版前端界面 @skill:arco-design」
> 日期：2026-11-30
> 交付：`frontend/`（Vite + React 18 + TS + Arco Design + React Router + Zustand）
> **本体零改动**：仍 V2.8 / A1~A23、A24 空缺、不升 V2.9、不出本体变更单

---

## 一、必须前置说明的边界（不做本体变更，也不伪造接口）

1. **后端还没有 HTTP 接口**。Step 3 已完成八上下文 domain 层（纯 Java、零框架），
   Step 4 的 interfaces / OpenAPI / DTO 尚未产出（属 C11~C19 已裁决待实施清单）。
   因此本版前端**不能真实调用后端**。
2. 处理方式：把数据访问收敛到 `src/api/client.ts` 一个**可替换适配层**，
   以 Promise 包装演示数据。**不定义任何 HTTP 路径、不伪造 API 契约、不写死响应体字段名**。
   接入 Step 4 后只替换该层函数体，页面与 `src/types/ontology.ts` 无需改动。
3. 因此本版**不构成业务规则的新增或假设**，也未引入任何本体概念、字段、枚举或公理号。
   本体仍 V2.8，A24 保持空缺。

> 本体未定义、本版**刻意不自行补全**的内容：具体 `permKey` 清单、枚举值→中文下拉 label
> 映射、8 上下文→前端菜单静态映射、`Role.status` / `Menu.status` / `loginType` /
> `resultStatus` / `httpMethod` / `scopeType` 等取值集合、具体 `routePath` / `componentPath`。
> 演示数据中的 permKey 字符串属「Permission 聚合运行时初始化数据」，仅用于让界面可运行，
> 不进本体、不作为业务规则。

---

## 二、本体 → 前端的映射关系（唯一语义来源：本体 V2.8 §3）

### 2.1 类型层：`src/types/ontology.ts`

字段名严格等于本体 DataProperty 名，五处同源（本体 / 后端 / 前端 TS / 接口 / DB）。

| 本体概念 | TS interface | 关键约束落实 |
|---|---|---|
| `UserIdentity` | `UserIdentity` | 不含 `passwordHash`；A1 不携带租户业务数据 |
| `User`（登记名统一，不写 `TenantMembership`） | `User` | `status: MemberStatus`、`userType: 'NORMAL'` |
| `Tenant` | `Tenant` | `status: 'ENABLED' \| 'DISABLED'`，不新增 `INITIALIZING`（A21） |
| `Organization` | `Organization` | 含派生只读 `effectiveStatus`（V2.4） |
| `Role` | `Role` | 字段是 `adminDutyType` / `dutyScope`（**不是** `dutyType` / `tenantStatus`） |
| `Permission` / `Menu` | 同名 | `Menu.permKey` 标注「仅展示绑定，非判定依据」（A5） |
| `DictionaryType` / `DictionaryItem` | 同名 | **不定义 `Dictionary`**；`itemLabel` / `itemValue` 为下拉来源 |
| `DataScopeRule` | 同名 | `scopeType` 用 `string`（本体未定义值域） |
| `FileResource` | 同名 | `fileSize: number` 注释 `> 0`（A23 款 1） |
| `OperationLog` / `LoginLog` | 同名 | `costMs: number` 注释 `-1` 哨兵（A23 款 2，本体明确要求不引入新类型） |
| `SystemConfig` | 同名 | **不含 `tenantId`**（C04 方案 A：六属性保持不变） |

枚举一律只做 TS 联合类型值域，**不写中文文案映射**；`DutyScope` 与 `ConfigScope`
虽同为 `{PLATFORM, TENANT}` 但语义不同，定义为两个独立类型，不复用。

### 2.2 目录规范（Arco Admin Pro）

```
frontend/src/
├── types/ontology.ts        本体前端视图子集（核心）
├── api/client.ts            可替换数据访问适配层 + C10 错误映射
├── mock/database.ts         演示数据（非 API 契约）
├── store/
│   ├── sessionStore.ts      会话/权限（A5 单点判定 can()）
│   └── dictionaryStore.ts   字典缓存 + invalidate()（A19 事件落点）
├── components/
│   ├── Permission.tsx       按钮/路由级权限（只认 permKey）
│   ├── DictSelect.tsx       A9 字典下拉（唯一合法下拉来源）
│   ├── StatusTag.tsx        文案取字典缓存
│   ├── SearchForm.tsx       Form.Item(field) + Grid
│   └── PageContainer.tsx    标题/公理提示/内容卡片
├── routes/routes.tsx        配置数组 + filterVisibleRoutes()（A5 菜单派生）
├── layout/PageLayout.tsx    Sider/Header/面包屑/履职身份切换
└── pages/                   Dashboard + 9 个业务页面
```

状态方案 Zustand（项目约束优先 Zustand / React Query）；路由基于配置数组；
表格、表单、弹窗、抽屉、树、上传全部复用 Arco 内置组件，未自建通用组件体系。

---

## 三、公理约束在界面上的落点（逐条可验证）

| 公理 | 前端落点 |
|---|---|
| **A1** | 用户列表标注「隔离边界 = User 而非 identityId」；`storageKey` 展示租户前缀 |
| **A2 / A14** | `SessionView` 是服务端会话态只读投影，注释明确「不从 token 解析」；`permVersion` 体现每次请求复核；切换履职身份即刷新会话 |
| **A3 / A5** | `useSessionStore.can(permKey)` 是唯一判定；`<Permission permKey>` 包裹所有按钮；`filterVisibleRoutes` 派生菜单；目录节点按子节点反推；`permKey` 为空 → 全员可见；角色授权弹窗只勾 `Permission.permKey` |
| **A4-1 / A16** | 角色页按 `dutyScope` 分三组（常规 / 平台三员 / 租户三员）；`builtIn` 角色不进常规列表、无删除；Header 切换履职身份 = 换发会话 + `permVersion+1` |
| **A6** | 角色页 `dataScope` 用字典展示，注明「SELF 禁止实现为主属组织」 |
| **A7** | 组织页**不提供删除与启用按钮**；停用按钮对已停用/根组织禁用；`effectiveStatus` 灰显且禁止挂新下级；字典页内置类型禁用新增 |
| **A8 / A17** | 操作日志页纯只读（无编辑/删除）；非 `AUDIT_ADMIN` 直接返回 403 结果页；平台审计员只读 `PLATFORM` 哨兵域日志；明细标注脱敏与 `errorMsg` 截断 |
| **A9** | 所有下拉走 `DictSelect` → 字典上下文 `itemLabel/itemValue`；页面内零硬编码 `Select.Option` 枚举；`dictionaryStore.invalidate()` 对应 `DictionaryChanged` 缓存失效 |
| **A10** | 配置页按 `valueType` 分别渲染 Input / InputNumber / Switch / TextArea |
| **A11 / A22** | 用户页停用走 A11 状态机、重复操作按 A22 幂等；配置页同值保存提示「不发 ConfigChanged」 |
| **A12** | 文件删除为逻辑删除，提示异步物理清理、不做「已彻底清除」反馈 |
| **A13** | 新增用户/租户表单标注全局/租户内唯一性校验 |
| **A15** | 租户列表默认过滤 `PLATFORM` 哨兵（可切换显示）；平台域行不显示启停/到期/续期；配置页标注 `scope=PLATFORM` 仅平台域可读写 |
| **A18 / A19** | 两个系统状态字典标记「A18 固化」并隐藏新增/停用/启用/改值；普通字典项双向状态回流，变更后调用 `invalidate()` |
| **A20** | 组织/菜单页体现单父无环、组织唯一根、菜单允许多顶级；有效停用节点禁挂新子 |
| **A21** | 新增租户弹窗展示 Saga 4 步，明确「完成前 status 恒 DISABLED、不得手动启用」 |
| **A23** | 上传入口 `file.size <= 0` 直接拒绝（款 1）；日志页 `costMs = -1` 展示为哨兵、排除出平均值与排序（款 2） |
| **C09** | 说明 A1 硬隔离兜底在 infrastructure 查询/仓储层，前端不作兜底层 |
| **C10** | `api/client.ts` 内置 401(A2/A14) / 403(A1/A15/A16/A17) / 409(A11/A13/A20/A21) / 400 映射与统一文案 |

---

## 四、页面清单

| 页面 | 路由 | 权限标识 | 复用 Arco 组件 |
|---|---|---|---|
| 工作台 | `/dashboard` | 全员可见 | Card / Statistic / Descriptions / List / Tag |
| 用户管理 | `/system/user` | `system:user:list` | Table / Form / Modal / Drawer / Popconfirm |
| 角色管理 | `/system/role` | `system:role:list` | Tabs / Table / Checkbox.Group / Modal |
| 菜单管理 | `/system/menu` | `system:menu:list` | Tree / Descriptions / Card |
| 组织管理 | `/system/org` | `system:org:list` | Table / Alert / Popconfirm |
| 字典管理 | `/system/dict` | `system:dict:list` | 双 Table 联动 / Modal / Form |
| 系统配置 | `/system/config` | `system:config:list` | Table / Switch / InputNumber / Select |
| 文件管理 | `/system/file` | `system:file:list` | Table / Upload / Alert |
| 租户管理 | `/platform/tenant` | `system:tenant:list` | Steps / Table / Modal / Drawer |
| 操作日志 | `/audit/log` | `audit:log:list` | Table(sorter) / Drawer / Result(403) |

> 项目约束要求的 7 个通用模板（用户/角色/菜单/租户/字典/操作日志/文件）已全部覆盖，
> 另补组织、配置、工作台三页以完整体现本体公理。

---

## 五、运行与验证

```bash
cd frontend
pnpm install
pnpm dev            # http://localhost:3000
pnpm build          # tsc --noEmit + vite build
```

验证结果（2026-11-30）：

- `pnpm exec tsc --noEmit`：**零错误**（`strict` + `noUnusedLocals` + `noUnusedParameters`）。
- `pnpm build`：`tsc --noEmit && vite build` 全通过，1208 个模块转换成功，产物落 `frontend/dist/`。
- 构建产物按 `@arco-design` / 其它 `node_modules` / 业务代码拆为三个 chunk（`vite.config.ts` 的
  `manualChunks`），便于浏览器缓存；Arco 全量 CSS 约 571 KB 属 skill 要求的全量样式引入，
  首版未做按需加载，产物体积偏大作为已接受取舍记录于下节第 7 条。

> 已修复的类型问题（均为 Arco / TS 具体 API 契约，不涉及业务规则）：`Popconfirm.onOk`
> 回调不能返回 `MessageType`（改块体）、`List` 用 `dataSource` 而非 `data`、
> `IconSwitch` 不存在改 `IconSwap`、`FROZEN_CODES` 字面量联合需显式 `readonly string[]`、
> `Menu` 无 `children` 属性改由 `parentId` 反查、去除未使用导入与参数。

---

## 六、已接受的取舍与后续（Step 4 落地义务）

1. **演示数据层不是 API 契约**。Step 4 产出 OpenAPI/DTO 后，`src/api/client.ts` 替换为真实
   HTTP 调用；DTO 字段须继续映射本体属性（禁止数据库表反向推导）。
2. **字典缓存失效目前由本地 `invalidate()` 触发**，Step 4 需接 `DictionaryChanged` /
   `DictionaryItemEnabled`（第 10 组事件）与 `MenuTreeChanged`（第 8 组）做真实推送失效。
3. **菜单/路由为静态配置**（本体中 `Menu` 是运行时数据）。Step 4 菜单接口就绪后改为运行时下发，
   `filterVisibleRoutes` 的 A5 派生逻辑保持不变。
4. **未实现登录页与三段式登录流程**（A2 的 `credential + tenantCode`、选租户、选 `ActiveDuty`）。
   本版用 Header 切换履职身份代替，属演示简化；正式登录流程须在 Step 4 认证接口就绪后补齐。
5. **具体 `permKey` 清单为演示初始化数据**，本体未定义；Step 4 权限项初始化数据就绪后替换，
   不得把演示字符串当作业务规则写进本体。
6. 前端未引入新概念、新字段、新枚举值域、新公理号，**本体仍 V2.8**。
7. **打包体积**：按 skill 约定全量引入 Arco CSS（`dist/css/arco.css`），未配置按需加载插件，
   产物 CSS 约 571 KB、JS 总体积约 1 MB。已用 `manualChunks` 拆出 `arco` / `vendor` 两个稳定
   chunk 提升缓存命中；按需加载与路由级懒加载留待后续性能优化，不涉及任何本体语义。

---

## 七、Demo 公网部署

用户「是否可以部署到哪个免费云平台，让我可以直接访问 demo 页面」触发。**本体零改动**，
本节的部署通道与业务语义无关。

### 7.1 可行性与选型

| 通道 | 免费 | 当前会话可用 | 结论 |
|---|---|---|---|
| **平台内置发布**（静态单端口） | ✅ | ✅ | **已采用**：无需账号与授权，立即产出可访问链接 |
| GitHub Pages | ✅ | ⚠️ 需仓库 Settings 权限 + `base` 配置 | 备选：仓库已在 GitHub，适合永久托管 |
| Cloudflare Pages / Vercel / Netlify | ✅ | ❌ 当前无任何外部连接器，需 OAuth 授权 | 需用户先授权，本轮不可达 |
| CloudBase / Supabase 等带后端托管 | 有免费额度 | ❌ 本 demo 无后端，用不上 | 不适用 |

结论：本会话**唯一能立刻落地**的是平台发布通道；其余均需用户提供账号授权或仓库设置权限。

### 7.2 部署形态

- 部署物 = `frontend/dist/`（`pnpm build` 产物），纯静态、无服务端依赖、无真实数据（全部 mock）。
- 新增 `frontend/serve.mjs`：Node 原生 HTTP 静态服务器，监听 `PORT` 并绑定 `0.0.0.0`，
  对 `BrowserRouter` 深链接统一回退 `index.html`；带 MIME 映射、hash 产物长缓存、
  `index.html` 禁用缓存、路径穿越防护（403）。`package.json` 增 `pnpm serve` 便于复现。
- 验证：根路径、深链接 `/system/user`、`/audit/log`、JS/CSS 资源均返回 200；
  路径穿越（含 URL 编码绕过）返回 403；公网分享链接同样全通过。

> 后续更新：Step 4 已接通真实后端并重新发布同一链接；线上 demo 现由新版 `serve.mjs` 把
> `/api/*` 反代到 runtime-service，数据不再来自 mock。详见 Step 4 交付说明。

### 7.3 链接性质与已接受取舍

1. 分享链接由平台发布通道生成，**不属于用户自己的云平台账号**；链接带 `sharecode` 访问凭据，
   属链接组成部分，回传时必须完整保留，**不写入仓库文档**（避免凭据进公开仓库）。
2. 链接是**平台级临时分享域**，非永久自有域名；重复发布会覆盖同一链接背后的内容。
   若需永久托管到自有账号，走 GitHub Pages（需改 Vite `base` 为仓库名并加 `404.html` 回退）
   或授权 Cloudflare Pages / Vercel 后由其托管。
3. Step 5 首版前端仍是**纯前端演示**（Step 4 后已接通真实接口，见 7.2 注记）：页面数据来自 mock 适配层，切换履职身份、停用、授权等操作只做
   本地交互与公理提示，不落库、不发领域事件。接 Step 4 真实接口前不构成可对外演示的业务闭环。
4. 本次发布只新增部署基础设施（静态服务器 + 构建脚本 + 文档），未改任何页面、类型或本体映射。
