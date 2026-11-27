# Step 3 交付 —— 领域层代码（本体 V2.0）

> 本轮只交付 **domain 层**。application / infrastructure / interfaces 层按项目规则在后续步骤输出。
> 全部代码零框架依赖（不引 Spring / MyBatis / Redis / MQ），保证领域层纯净。
>
> **后续三层已交付**，见 [`README-Step3续-三层交付说明.md`](./README-Step3续-三层交付说明.md)；
> 本文件记录的是 Step 3 领域层当时的交付基线，其中「后续步骤」第 1 项现已完成。

## 一、工程结构

```
backend/
├── pom.xml                          父 POM：Spring Boot 3.2.5 + Spring Cloud 2023.0.1
│                                   + Spring Cloud Alibaba 2023.0.1.0 + MyBatis-Plus 3.5.6
│                                   Java 17；version 2.0.0-SNAPSHOT 对应本体 V2.0
├── common-domain/                  【Shared Kernel 公共领域基座，零依赖】
│   └── com/ontology/admin/common/domain/
│       ├── ValueObject.java                 值对象标记（不可变约定）
│       ├── EntityId.java                   实体 ID 基类（final value + 判等）
│       ├── AggregateRoot.java              聚合根基类（事件收集 pullDomainEvents / 版本）
│       ├── DomainEvent.java                领域事件语义接口（技术信封不在此层）
│       ├── Specification.java              规约接口（and/or/not + 公理编号校验）
│       ├── Repository.java                 仓储契约（按聚合存取，非表映射 DAO）
│       ├── IdGenerator.java                ID 生成端口
│       ├── OutboxPublisher.java            事务性发件箱端口
│       └── DomainRuleViolation.java        领域异常（携带公理编号 A1~A17）
└── auth-service/                   【身份认证上下文 domain 层】
    └── com/ontology/admin/auth/domain/
        ├── model/
        │   ├── shared/      IdentityId / UserId / TenantId(PLATFORM 哨兵+A15 断言)
        │   │                OrgId(PLATFORM_ORG) / PermKey(格式校验)
        │   │                AdminDutyType / DutyScope / ActiveDuty
        │   ├── identity/    Email / Mobile(脱敏) / Credential(hash 不外泄)
        │   │                IdentityStatus / **UserIdentity（聚合根）**
        │   ├── member/      MemberStatus / **User（聚合根）**
        │   └── session/     SessionId / DutySeparationMatrix(不可变)
        │                    / **SessionState（聚合根·服务端会话态）**
        ├── event/           IdentityEvents / MemberEvents / SessionEvents（record 实现）
        ├── specification/   AuthSpecifications（A1/A2/A11/A13 规约集合）
        ├── service/         Ports（7 个 ACL 端口） / CredentialVerifier
        │                    / DutySeparationSpec(A16) / SessionValiditySpec(A14)
        │                    / TenantSelector
        └── repository/      AuthRepositories（3 个仓储契约）
```

## 二、本体公理 → 代码落点对照

| 公理 | 落点 | 体现方式 |
|---|---|---|
| A1 租户隔离 | `TenantId.assertAccessible` / `MemberOrgTenantMatchSpec` | 跨租户访问直接抛 `[A1]`；组织归属经 ACL 校验 |
| A2 认证 | `UserIdentity.authenticate` / `CredentialVerifier` | 凭证 + 全局状态判定在领域层，应用服务只编排 |
| A3 权限判定 | `Ports.PermissionGrantCollector` | 并集由 Permission 上下文 `PermissionGrantSpec` 提供，Auth 不自行拼装 |
| A4-1/2 三员 | `AdminDutyType` / `DutyScope` / `ActiveDuty` | `userType` 未出现在代码中（V2.0 已收敛为 NORMAL，管理员身份只认 Role） |
| A8 脱敏 | `Credential.toString()=[PROTECTED]` / `Mobile.masked()` / `PasswordChanged` payload | 事件与日志刻意不含 passwordHash |
| A11 状态机 | `IdentityStatus` / `MemberStatus.canTransitionTo` / `User.disable/lock/unlock` | 非法流转在聚合内拒绝，附公理编号 |
| A13 全局唯一 | `IdentityContactUniqueSpec` / `UsernameUniqueInTenantSpec` | 注册与入住前置校验 |
| A14 会话持续有效 | `SessionState.assertValid` / `SessionValiditySpec` / `PermissionVersionPort` | **薄 token**：权限与 activeDuty 全在服务端；permVersion 不一致即拒绝，撤销零延迟 |
| A15 平台域隔离 | `TenantId.isPlatformDomain` / `OrgId.platformRoot` / `ActiveDuty` 构造校验 | 平台域不得访问真实租户数据 |
| A16 三权分立 | `DutySeparationMatrix`（不可变、无 setter）/ `DutySeparationSpec` | 平台层静态互斥、租户层兼任须审批；切换履职入审计 |
| A17 审计独占 | `SessionState.canReadAuditLog()` / `AdminDutyType.canReadAuditLog` | 仅 AUDIT_ADMIN；判定收敛在会话聚合 |

## 三、禁止项自检

- ✅ 未以数据库表反向推导模型：无 PO / 无 Mapper / 无表 DDL，只有聚合与仓储接口。
- ✅ 非贫血模型：状态流转、唯一性、互斥、会话有效性全在聚合/规约/领域服务内，application 层目前**一行未写**。
- ✅ 值对象不可变：`Email` / `Mobile` / `Credential` / `PermKey` / `ActiveDuty` / `DutySeparationMatrix` 全部 final + 无 setter；事件用 `record`。
- ✅ 术语同源：`identityId` / `tenantId` / `orgId` / `userId` / `permKey` / `activeDuty` / `dutyScope` / `adminDutyType` 与本体逐字一致。
- ✅ 未替换技术栈：父 POM 锁定 Spring Cloud Alibaba 生态；后续层在此基线上追加。
- ✅ 领域事件解耦：同上下文跨聚合用本地事务（裁决 4/5），跨上下文才走事件/ACL。

## 四、验证结果

```
javac --release 17 -Xlint:all  →  0 error / 0 warning，产出 70 个 class
DomainSmokeTest                →  21 项断言全部通过
```

覆盖：A13 注册约束、A11 状态机、A8 口令不外泄、A1 组织同租户、A16 平台静态互斥与租户兼任审批、
A14 权限撤销零延迟与会话失效、A17 审计独占、A15 平台域隔离、A1 跨租户拒绝。

## 五、后续步骤（标准编号）

1. **Step 3 续**：auth-service application 层（登录三段式解析 / 邀请入住本地事务 / 切换租户与履职身份）、
   infrastructure 层（MyBatis-Plus 仓储、Redis 会话态与 permVersion、三个 ACL 适配器、Outbox 投递器）、
   interfaces 层（DTO/VO、OpenAPI）。
2. **Step 3 其余服务**：permission-service domain（`PermissionGrantSpec` / `DataScopeResolver`）、
   tenant / org / dict / file / audit / config。
3. **Step 4**：Nacos 配置、Sentinel 规则、Seata Saga（租户初始化）、Gateway 过滤链、达梦 DDL 兼容验证。
4. **Step 5**：Arco Admin 前端（TS 类型映射本体、路由/权限配置、三员管理页与履职切换器、审计页仅审计员可见）。
