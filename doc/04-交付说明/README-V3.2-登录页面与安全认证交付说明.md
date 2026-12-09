# V3.2 交付说明：登录页面与安全认证

## 一、变更摘要

| 项目 | 内容 |
|---|---|
| 本体 | V3.1 → V3.2，登记登录页 / Spring Security 为接口与基础设施映射；领域概念、属性、关系、公理、事件、枚举零改动 |
| 后端 | `runtime-service` 接入 Spring Security 6；登录、登出、会话复核全部转调既有领域用例 |
| 前端 | 新增 Arco Pro 风格登录页；统一 Arco Pro 风格系统图标；支持令牌保持、未登录守卫、错误提示与退出登录 |
| 验证 | 后端编译通过、前端类型检查与生产构建通过、接口冒烟通过、浏览器端到端流程通过 |

## 二、接口清单

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/v1/auth/login` | 账号密码登录；请求体 `{account, rawPassword}`，`account` 支持用户名 / 邮箱 / 手机号 |
| POST | `/api/v1/auth/logout` | 使服务端会话失效；前端随后清除本地令牌 |
| GET | `/api/v1/session/current` | 取服务端会话投影；权限只来自 `SessionState`，不从令牌解析 |
| POST | `/api/v1/session/switch?duty=SEC_ADMIN` | 切换履职身份；仅允许当前账号实际持有的身份 |
| GET | `/api/v1/health` | 健康检查（放行） |

演示账号：`sys_admin` / `sec_admin` / `audit_admin`，口令统一 `Admin@123456`。登录页提供「填入演示账号」快捷入口。

## 三、安全边界

- **薄 token**：令牌只含 `sessionId / identityId / userId`，不携带 `permKeys / activeDuty / passwordHash / 角色列表`。
- **领域判定**：账号密码校验仍由 `LoginUseCase` → `CredentialVerifier` → `UserIdentity.authenticate` 完成；Spring Security 只承担调用与承载认证结果。
- **每次请求复核**：`BearerTokenAuthenticationFilter` 从令牌解析 `sessionId` 后调用 `AssertSessionValidUseCase`，身份状态、成员状态与权限版本即时生效。
- **失败口径统一**：账号不存在、密码错误、身份停用均返回 401 与同一文案「凭证无效或账号不存在」，不提供账号枚举通道。
- **审计独占**：操作日志读权限从服务端会话态取履职身份判定，不信任前端请求头。
- **三员互斥**：切换未持有的履职身份返回 403；前端按实际持有身份给出提示，不制造伪权限。

## 四、前端设计

- 登录页采用 Arco Pro 常见的左右分栏：左侧品牌区使用 Arco 蓝渐变与克制几何线条，右侧表单保持安静。
- 表单使用 Arco `Form / Input / Input.Password / Button / Checkbox`，垂直标签、单行只做一件事；错误提示使用 `Message`，不出现领域编号或内部术语。
- 系统图标使用统一 SVG 组件 `ArcoLogo`，登录页与侧边栏同源；渐变 ID 按实例生成，避免移动端隐藏节点导致图形丢失。
- 响应式：窄屏隐藏品牌区，表单卡片按视口宽度自适应；已用浏览器截图核对桌面与窄屏布局。
- 文案：按钮「登录」对应提示「登录成功」；错误提示对应下一步动作，不道歉、不模糊。

## 五、验证记录

1. `mvn -DskipTests package`：通过。
2. `pnpm typecheck` / `pnpm build`：通过。
3. 接口冒烟：错误密码 401；正确登录 200；无令牌访问 401；带令牌会话 200；越权切换 403；登出 200；旧令牌 401。
4. 浏览器端到端：登录页可见 → 错误密码提示 → 正确登录跳转工作台 → 顶栏退出回到登录页，令牌同步清除。
5. 截图自查：桌面双栏布局对齐；窄屏卡片完整、logo 正常显示。

## 六、生产替换点

当前为 demo 适配器：`InMemoryPasswordHasher` 用 SHA-256，`SessionStateRepository` 在内存。生产按既有裁决替换为 BCrypt、Redis 会话、Gateway 全局复核与 MyBatis-Plus 仓储；领域层、接口契约与页面无需改动。

## 七、会话过期体验勘误（V3.2.1）

- **现象**：demo 后端重启后内存会话清空，浏览器残留令牌访问 `/session/current` 返回 401（A2/A14，后端语义正确）；旧前端把这次正常的会话过期当成服务故障提示，且硬跳转与错误页渲染存在竞态。
- **处理**：401 统一清理本地令牌并派发 `admin-auth-expired`；应用层监听后静默清空会话、回到登录页；会话初始化阶段的 401 归类为「已过期」而非「服务不可用」；登录页副标题提示「会话已结束，请重新登录」。移除 `window.location.assign`，不再产生跳转竞态。
- **本体影响**：无。A2 / A14 的领域语义与错误口径不变，仅修正前端对既有 401 的呈现方式。
- **验证**：浏览器注入过期令牌后打开 `/dashboard`，直接看到「会话已结束，请重新登录」且无「服务暂不可用」；「填入演示账号 → 登录 → 工作台 → 退出」全流程通过，退出后令牌清空。

## 八、公网登录修复（V3.2.3）

- **现象**：托管网关会剥离 `Authorization`、自定义头、Cookie 与额外查询参数。登录接口本身成功，但随后 `/session/current` 因收不到令牌返回 401，前端误报「登录状态已失效，请重新登录」。
- **处理**：`frontend/serve.mjs` 在代理侧从登录响应中提取薄令牌，并在后续转发给后端时补回 `Authorization`；前端不再把令牌写进 URL；后端过滤器保留 `Authorization` / `X-Auth-Token` / Cookie 三种读取能力，查询参数令牌兜底已移除。
- **会话边界**：demo 为单会话模型，代理按请求携带的平台 Cookie 归档令牌；生产环境必须改为网关层统一鉴权或服务端 HttpOnly Cookie，不能依赖代理内存态。
- **本体影响**：无。A2 / A14 语义与接口契约不变，仅修正托管环境下的令牌承载通道。
- **验证**：公网页面「填入演示账号 → 登录 → 工作台 → 用户管理表格 → 退出」全流程通过，过程中无 4xx 响应；本地同类流程同步回归通过。

## 九、新建用户登录修复（V3.2.4）

- **现象**：用户管理新增用户后，用新账号与口令登录返回 A2「凭证无效或账号不存在」。
- **根因**：V3.1 的写能力只更新 `DemoCommandRepository` 可变投影与查询共享根节点；认证上下文的 `AdapterWiring` 内存仓储只在启动时由 `DemoAuthSeeder` 播种，新增身份 / 用户、重置口令、联系方式变更与状态变更没有同步过去，`LoginUseCase` 自然查不到。
- **处理**：`CommandApplicationService` 注入 `AdapterWiring`；新增用户、编辑资料、重置口令、停用 / 启用、锁定 / 解锁之后，同步 `identityRepo` / `userRepo` 中的领域聚合。业务规则仍由聚合与规约判定，应用服务只做仓储同步。
- **本体影响**：无。A2 / A13 / A14 语义与接口契约不变。
- **验证**：新增用户 → 登录 200；重置口令 → 新口令 200 / 旧口令 401；锁定 → 登录 401。全部通过。
- **demo 约束**：新增用户与口令变更保存在内存态，后端重启后回到 `demo-data.json` 的预置状态；生产由 MyBatis-Plus 仓储替换，不涉及领域层改动。

## 十、三员管理功能开关（V3.3）

- **需求**：三员管理由系统配置决定开关，默认关闭，关闭时不启用相关功能。本体变更单见 `doc/02-本体变更单/17-本体变更单-V3.2至V3.3.md`，配置约束记为 **CFG-01**，不占用公理编号。
- **配置键**：`security.threeAdminsEnabled`（BOOLEAN，默认 `false`，配置编号 `c-006`）。通过 `PUT /api/v1/configs/c-006?value=true|false` 修改，命令侧即时同步到认证开关，无需重启；重启后回到 `demo-data.json` 的预置默认值。
- **关闭态运行时行为**：
  1. 登录不签发履职身份：`activeDuty` 为空、`availableDuties` 为空；
  2. `GET /session/current` 返回 `threeAdminsEnabled: false`，前端据此隐藏履职身份与切换入口；
  3. `POST /session/switch` 返回 `409 / A16`「三员管理未启用，无法切换履职身份」，不产生领域事件；
  4. `GET /operation-logs` 退化为常规权限键判定，持有 `audit:log:list` 即可读（演示账号 `sys_admin` 已授予该权限键）；
  5. 前端隐藏顶栏身份标签与切换菜单、工作台当前身份与登录日志身份列、角色管理三员角色页签与履职身份列、审计页「切换审计管理员」提示（改为无权限提示）。
- **开启态运行时行为**：恢复 A4-1 / A16 / A17 全部语义——登录签发 `ActiveDuty`、切换接口恢复、审计日志由 `AUDIT_ADMIN` 独占（非审计身份返回 `403 / A17`），三员互斥校验照常生效。
- **本体影响**：三员 Class / ObjectProperty / 角色 / 矩阵 / 公理条文全部保留，仅增加配置约束 CFG-01 与 `SessionView` 只读投影字段 `threeAdminsEnabled`；不新增异常码，A24 继续空缺。
- **验证记录**：
  - `mvn -DskipTests package`、`pnpm typecheck`、`pnpm build`：全部通过；
  - 关闭态：登录无履职身份、会话投影 `false`、切换 `409/A16`、审计日志 `200`；
  - 开启态：重新登录签发 `SYS_ADMIN`、会话投影 `true`、持有身份切换 `200`、越权切换 `403/A16`、`audit_admin` 读日志 `200`、`sys_admin` 读日志 `403/A17`；
  - 直连 8080 与前端代理 3000 双链路均通过；重启后自动回到默认关闭态，`/api/v1/health` 显示 `ontology: V3.3`。
- **生产替换点**：`ThreeAdminFeaturePort` 当前由内存开关实现，生产应改为读取配置中心（Nacos）或配置仓储并支持热更新；前端仍按 `SessionView.threeAdminsEnabled` 投影渲染，无需改动。
