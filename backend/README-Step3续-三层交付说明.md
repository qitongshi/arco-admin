# Step 3 续交付 —— application / infrastructure / interfaces 三层（本体 V2.0）

> 接续 [`README-Step3-领域层交付说明.md`](./README-Step3-领域层交付说明.md)。
> **本体文档零改动**，本轮只把 V2.0 的公理落到可执行代码，并对 domain 做了 3 处纯增量补充。

---

## 一、本轮范围与路线决策

### 1.1 交付内容

| 层 | 新增文件 | 职责 |
|---|---|---|
| `application` | 14 | 用例编排、命令/结果契约、显式依赖集合、会话装配器 |
| `infrastructure` | 14 | 端口的内存适配器（仓储 / ACL / 会话 / 事务 / Outbox / 口令） |
| `interfaces` | 5 | DTO/VO、OpenAPI 契约、异常映射 |
| `bootstrap` | 1 | 组合根（手工 DI） |
| `src/test` | 1 | 三层贯通冒烟测试（37 项断言） |
| `domain`（修改） | 3 | 见 §1.3，纯增量、不改本体语义 |

### 1.2 为什么三层仍然「零框架依赖」

这是本轮唯一需要说明的路线选择，理由有三条：

1. **与项目五阶段法一致**：`Step 4 = 基础设施与微服务映射`（Nacos / Sentinel / Seata / Gateway / 达梦 DDL）。Spring 注解与中间件 SDK 本就属于 Step 4，提前注入会让 Step 3 和 Step 4 的边界消失。
2. **保住依赖倒置的可验证性**：`application` 层不写 `@Service` / `@Transactional`，才能证明业务编排确实只依赖端口接口。本轮用 `javac + 纯 main` 就能跑通全链路，不需要起 Spring 容器、不需要 Nacos、不需要 Redis。
3. **Step 4 替换成本为零**：组合根 `AdapterWiring` 换成 `@Configuration + @Bean`，把 `InMemory*` 换成 `@Component` 实现即可，`domain` / `application` / `interfaces` 一行不改。这正是六边形架构相对「Service 里直接 new RedisTemplate」的价值。

> 可切换项：若你希望**立刻**全量 Spring Cloud Alibaba 化（`@RestController` / `@Transactional` / MyBatis-Plus / Redis / OpenFeign / RocketMQ），下一轮可整体替换 infrastructure 层，业务代码不受影响。详见 §八。

### 1.3 对 domain 的 3 处纯增量补充（不改本体文档）

| 文件 | 补充 | 原因 |
|---|---|---|
| `Ports.TenantStatusPort` | `TenantId resolveTenantId(String tenantCode)` | 登录三段式第①段需要 tenantCode 反查 |
| `DutySeparationSpec` | `ActiveDuty resolveOnLogin(identityId, tenantId, requestedDuty)` | A16「同一会话只激活一个 ActiveDuty」的判定必须留在领域服务，不能落到应用层 |
| `SessionState` | `recordLogin(loginType)`；`switchTenant(..., ActiveDuty duty, ...)` 重载 | ① 登录成功是会话聚合的领域事实，不能由 application 伪造事件；② 切换租户时一次性确定履职身份，避免 `activeDuty` 先置空产生半成品会话态 |

旧签名 `switchTenant(target, userId, keys, version)` 保留并委托给新重载，**原有 21 项领域冒烟断言全部照常通过**。

---

## 二、工程结构（本轮新增部分）

```
auth-service/src/main/java/com/ontology/admin/auth/
├── domain/                          【Step 3 已交付，本轮仅 3 处增量】
├── application/
│   ├── ApplicationPorts.java         TransactionRunner / TokenIssuer / LoginFailureRecorder
│   ├── Commands.java                 7 个写命令 record（显式携带 now）
│   ├── Results.java                  LoginResult / SessionAssertionResult / SwitchResult ...
│   ├── UseCaseDeps.java              显式依赖集合（零框架下的「构造器注入」载体）
│   ├── UseCases.java                 应用服务集合
│   ├── support/
│   │   └── SessionMaterializer.java  会话装配器：A16 判定 / A3 权限 / A14 版本，只编排不判规则
│   └── usecase/
│       ├── UseCaseSupport.java       统一会话加载
│       ├── LoginUseCase.java         登录三段式
│       ├── InviteMemberUseCase.java  邀请入住（同库本地事务）
│       ├── SwitchTenantUseCase.java  切换租户
│       ├── SwitchDutyUseCase.java    租户层履职切换
│       ├── AssertSessionValidUseCase.java  A14 每次请求复核 + 懒失效重算
│       ├── DisableIdentityUseCase.java    A11 停用 → A14 存量会话失效
│       └── LogoutUseCase.java        退出（无需 token 黑名单）
├── infrastructure/
│   ├── support/InMemoryIdGenerator.java
│   ├── crypto/InMemoryPasswordHasher.java
│   ├── tx/InMemoryTransactionRunner.java
│   ├── outbox/InMemoryOutbox.java
│   ├── session/InMemoryTokenIssuer.java / InMemoryLoginFailureRecorder.java
│   ├── persistence/  InMemoryUserIdentityRepository / InMemoryUserRepository
│   │                 / InMemorySessionStateRepository
│   └── acl/          InMemoryTenantStatusPort / InMemoryOrgTenantPort
│                     / InMemoryPermissionVersionPort
│                     / InMemoryPermissionGrantCollector / InMemoryDutyAssignmentPort
├── interfaces/
│   ├── AuthDtos.java                 DTO/VO（LoginResponse 不含 permKeys / passwordHash）
│   ├── AuthApi.java                  OpenAPI 契约（路径与方法）
│   ├── AuthApiImpl.java              DTO ↔ Command 转换 + 异常映射
│   ├── ApiErrors.java                领域异常 → HTTP 语义映射表
│   └── ApiException.java             接口层异常载体
└── bootstrap/AdapterWiring.java      组合根（等价于 Step 4 的 @Configuration）
```

### 依赖方向

```
interfaces ──→ application ──→ domain
                   ↑               ↑
              infrastructure ─────┘（实现 domain/application 定义的端口）
              bootstrap（最外层，只做装配）
```

`infrastructure` 依赖 `domain` 与 `application` 的接口，`domain` **不依赖任何外层**；`application` 不 import 任何 `infrastructure` 实现类。

---

## 三、本体公理 → 三层落点对照

| 公理 | domain 判定 | application 编排 | infrastructure / interfaces 约束 |
|---|---|---|---|
| A1 租户隔离 | `TenantId.assertAccessible` | `AssertSessionValidUseCase` 每次请求断言 | 组织归属经 `OrgTenantPort` ACL，不直连组织库 |
| A2 认证 | `UserIdentity.authenticate` / `CredentialVerifier` | `LoginUseCase` 三段式解析 | `resolveIdentity` 统一错误信息，避免账号枚举 |
| A3 权限判定 | `PermissionGrantCollector` 端口 | `SessionMaterializer` 只取并集 | Step 4 由 Permission 上下文 `PermissionGrantSpec` 提供 |
| A8 脱敏 | `Credential` / `PasswordChanged` | — | `LoginResponse` 与 token 均不含 `passwordHash`；`IdentityCreated` 载荷已断言 |
| A11 状态机 | `IdentityStatus` / `MemberStatus` | `DisableIdentityUseCase` | 停用后 `invalidateByIdentityId` 批量失效会话 |
| A13 全局唯一 | 三个 `AuthSpecifications` 规约 | `InviteMemberUseCase` 前置调用 | 内存查重端口，Step 4 由唯一索引兜底 |
| A14 会话持续有效 | `SessionState.assertValid` / `SessionValiditySpec` | `AssertSessionValidUseCase`：stale → 重算 → 复核 | `permVersion` 端口；token 只含 4 个薄字段 |
| A15 平台域隔离 | `TenantId.isPlatformDomain` / `ActiveDuty` 构造 | `SwitchTenantUseCase` 硬约束 | `PLATFORM_ORG` 哨兵 |
| A16 三权分立 | `DutySeparationMatrix` / `DutySeparationSpec` | `LoginUseCase` / `SwitchTenantUseCase` / `SwitchDutyUseCase` | `MemberDutySwitched` 强制入 Outbox |
| A17 审计独占 | `SessionState.canReadAuditLog()` | 复核结果回传网关 | 审计页判定只认服务端会话态 |

### 领域异常 → HTTP 映射（`ApiErrors`）

| 公理 | HTTP | 语义 |
|---|---|---|
| A2 / A14 | 401 | 认证失败 / 会话失效 |
| A1 / A15 / A16 / A17 | 403 | 租户隔离 / 平台域 / 三权分立 / 审计独占 |
| A11 / A13 | 409 | 状态机冲突 / 唯一性冲突 |
| 其它 | 400 | 参数错误 |

---

## 四、四条关键链路

### 4.1 登录三段式（A2）

```
tenantCode ──resolveTenantId──► TenantId
account ──── email / mobile / 租户内 username ───► UserIdentity
identityId + tenantId ──TenantSelector.requireMembershipIn──► User
    ↓
UserIdentity.authenticate (A2) → SessionValiditySpec.assertValid (A14 前置)
    ↓
SessionMaterializer.issue：resolveOnLogin (A16) + collect (A3) + current (A14)
    ↓
session.recordLogin → 【本地事务】save session + Outbox → 提交后才签发 token
```

token 契约（`InMemoryTokenIssuer`）：`sid / iid / tid / uid` 四个字段，**不含** `permKeys`、`activeDuty`、角色、口令。Step 4 换 JWT 时同样受此约束，否则权限撤销零延迟立即失效。

### 4.2 邀请入住（裁决 4/5 同步强一致）

`UserIdentity + User + Outbox` 在**同一个 `TransactionRunner`** 内完成，不分两次提交、不用 Saga、不产生孤儿 `IdentityCreated`（V2.0 已降级为纯通知事件）。失败用例不产生事务提交，冒烟测试对此有断言。

### 4.3 A14 每次请求复核（懒失效）

```
Gateway → assertSession
   ├─ assertAccessible(accessedTenantId)        → A1 / A15
   ├─ stale = versionPort.isStale(...)
   │    └─ true → 重新 collect 权限并集 → session.refreshPermissions(fresh, current)
   ├─ SessionValiditySpec.assertValid(snapshot) → identity / 成员 / 租户 / 平台域 / 版本
   └─ session.assertValid(current)              → invalidated 检查
```

角色权限变更时只 `INCR permVersion:{tenantId}`，不清理任何用户缓存，避免缓存清理风暴；下一次请求自然重算，**权限撤销零延迟**。

### 4.4 履职切换（A16）

`switchDuty` 后**不换发 token**——薄 token 本就不含 `activeDuty`，服务端状态更新后下一次 A14 复核立即生效。这是该设计相对「token 内嵌权限」的直接收益。平台层静态互斥不允许运行时切换，直接拒绝。

---

## 五、领域事件与 Outbox

| 事件 | 产生位置 | 通道 |
|---|---|---|
| `IdentityCreated` | `UserIdentity.register` | 事务性 Outbox（纯通知） |
| `MemberJoined` | `User.joinTenant` | 事务性 Outbox |
| `LoginSucceeded` | `SessionState.recordLogin` | 事务性 Outbox |
| `TenantSwitched` | `SessionState.switchTenant` | 事务性 Outbox |
| `MemberDutySwitched` | `SessionState.switchDuty` | 事务性 Outbox → 审计 |
| `IdentityDisabled` | `UserIdentity.disable` | 事务性 Outbox |
| `LoginFailed` | 无聚合可挂 | **独立审计通道**（`LoginFailureRecorder`），不进业务事务 |

`LoginFailed` 刻意不复用 Outbox：失败路径抛异常会回滚事务，事件会被一起吞掉。技术信封（eventId / traceId / 序列化 / topic）仍在 infrastructure 组装，domain 的 `DomainEvent` 只留业务语义。

---

## 六、Step 4 生产替换点清单

| 当前适配器 | Step 4 替换实现 | 不变的接口 |
|---|---|---|
| `InMemoryUserIdentityRepository` / `InMemoryUserRepository` | MyBatis-Plus + `sys_identity` / `sys_member` 唯一索引兜底 | `AuthRepositories.*`、`IdentityUniquenessPort`、`UsernameUniquenessPort` |
| `InMemorySessionStateRepository` | Redis `auth:session:{sessionId}` + identityId 反向索引 | `SessionStateRepository` |
| `InMemoryPermissionVersionPort` | Redis `INCR permVersion:{tenantId}` | `PermissionVersionPort` |
| `InMemoryTenantStatusPort` | Tenant 上下文事件通道维护的本地快照 | `TenantStatusPort`（含 `resolveTenantId`） |
| `InMemoryOrgTenantPort` | Org 上下文 OpenFeign + ACL；`OrgPath LIKE`（达梦兼容） | `OrgTenantPort` |
| `InMemoryPermissionGrantCollector` | Permission 上下文 OpenFeign → `PermissionGrantSpec` | `PermissionGrantCollector` |
| `InMemoryDutyAssignmentPort` | 三员分配表查询 + SEC_ADMIN 审批记录 | `DutyAssignmentPort` |
| `InMemoryPasswordHasher` | **必须替换为 BCrypt**（当前 SHA-256 仅用于确定性验证） | `PasswordHasher` |
| `InMemoryTransactionRunner` | `TransactionTemplate`，且与仓储/Outbox 共用同一 Connection | `TransactionRunner` |
| `InMemoryOutbox` | `outbox_event` 表 + RocketMQ 投递器，eventId 幂等去重 | `OutboxPublisher` |
| `InMemoryTokenIssuer` | JWT（**仍需保持四字段薄契约**） | `TokenIssuer` |
| `InMemoryLoginFailureRecorder` | 直写 Audit 上下文审计通道 | `LoginFailureRecorder` |
| `AdapterWiring` | `@Configuration + @Bean` | 业务代码零改动 |
| `AuthApi` / `AuthApiImpl` | `@RestController` + springdoc + `@RestControllerAdvice` | 方法签名不变 |

---

## 七、禁止项自检与验证结果

**自检**
- ✅ 源码扫描：全仓无任何 `org.springframework` / `com.baomidou` / `rocketmq` / `redis.clients` / `io.seata` / `com.alibaba` import。
- ✅ 非贫血模型：A1~A17 的业务判定仍在聚合 / 规约 / 领域服务；`application` 只做顺序、事务、事件发布。
- ✅ 应用服务不 import 任何 infrastructure 实现类，只依赖 `UseCaseDeps` 中的接口。
- ✅ 登录响应与 token 均不含 `permKeys` / `passwordHash` / 角色列表。
- ✅ 术语同源：`identityId` / `tenantId` / `orgId` / `userId` / `permKey` / `activeDuty` / `adminDutyType` 与本体逐字一致。
- ✅ 本体文档零改动；对 domain 只做 3 处纯增量，旧签名保留。

**验证**

```
javac --release 17 -Xlint:all（main）  → 0 error / 0 warning，产出 130 个 class
javac --release 17 -Xlint:all（test）  → 0 error / 0 warning
DomainSmokeTest                        → 21 项断言全部通过（领域层基线未回归）
LayeredSmokeTest                       → 37 项断言全部通过，Outbox 事件类型 6 类
mvn -q -DskipTests compile             → 成功
```

`LayeredSmokeTest` 覆盖：邀请入住本地事务与失败回滚、登录三段式、薄 token 四项契约、A2 失败留痕、A14 懒失效重算、A1/A15 隔离、A16 兼任与切换、A17 审计独占、切换租户、停用身份与退出后会话失效。

---

## 八、下一步（需要你拍板的一个决策）

本轮把 **Step 3 续** 做完了。往下有两条路线，**建议按 A**，但按你「一个一个问、给利弊」的习惯，这里只提这一个岔路口：

| 方案 | 做法 | 利 | 弊 |
|---|---|---|---|
| **A（推荐）** | 继续 **Step 3 其余服务 domain**：`permission-service`（`PermissionGrantSpec` / `DataScopeResolver`，含 A6 `SELF=仅本人` 修正）、`tenant` / `org` / `dict` / `file` / `audit` / `config` | 先把 8 个上下文的本体语义全部固化成代码，Step 4 的一次性 Spring 化与达梦 DDL 有完整依据；不会被中间件配置问题打断建模节奏 | 暂时仍不能 `curl` 到真实接口 |
| **B** | 立刻进入 **Step 4**：把 `auth-service` 全量 Spring Cloud Alibaba 化（Nacos / Gateway / Redis / MyBatis-Plus / RocketMQ / 达梦 DDL），先跑通一条真实 HTTP 链路 | 最早看到可运行系统，能验证技术栈版本兼容性 | 其余 7 个上下文的领域模型未定，ACL 适配器与表结构后面大概率返工；Maven 依赖量大、构建耗时长 |

上一轮留下的原话：

> 用户：`继续`
>
> 助手：`按上一轮的顺序，继续 **Step 3 续**：application → infrastructure → interfaces 三层。先给 domain 补两个必要的端口/领域服务方法（不改本体）。`

**Step 3 续到此完成。** 你回一个 A 或 B（或别的方向），我按「一项一项来」继续。
