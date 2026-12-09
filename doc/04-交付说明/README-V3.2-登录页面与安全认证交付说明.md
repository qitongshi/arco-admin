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
