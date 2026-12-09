/**
 * 本体前端视图子集 —— 唯一语义来源：doc/01-本体与建模/01-通用后台基础领域本体与限界上下文.md（V3.0 §3）
 *
 * 【硬性约束】
 * 1. 本属性名 = 后端实体字段 = 前端 TS 字段 = 接口字段 = 数据库列名。语义同源，禁止各自造名。
 *    术语登记名统一为 `User`；字典概念是 `DictionaryType` / `DictionaryItem`。
 * 2. 枚举字面量在此仅作为 TS 值域 / 联合类型与校验使用。
 *    **A9：一切受控枚举下拉必须从字典上下文读取，禁止前端硬编码下拉项。**
 *    下拉显示文案来自 DictionaryItem.itemLabel，取值来自 itemValue，本文件不定义任何中文 label 映射。
 * 3. 本体未定义的取值集合（Role.status / Menu.status / Menu.visible / loginType / resultStatus /
 *    httpMethod / scopeType / activeDuty / DictChangeType 完整清单）一律不臆造，用 string 或标注 undefined。
 * 4. 本文件不定义任何具体 permKey 字符串（本体未定义，属 Permission 聚合运行时数据）。
 */

// ============================================================================
// 一、枚举值域（仅字面量联合类型，不含中文文案）
// ============================================================================

/** 三员履职身份（A4-1 / A16）：会话投影 activeDuty 的值域 */
export type AdminDuty = 'SYS_ADMIN' | 'SEC_ADMIN' | 'AUDIT_ADMIN';

/** 系统状态字典 code（A18：两个不同 dictType，不得混淆，恒 builtIn=true） */
export const DICT_MEMBER_STATUS = 'sys_member_status' as const;
export const DICT_IDENTITY_STATUS = 'sys_identity_status' as const;
/** 通用启用/停用状态字典 code（Role.status 等只读状态展示） */
export const DICT_COMMON_STATUS = 'sys_common_status' as const;

/** UserIdentity.identityStatus / IdentityStatus（A11 / A18） */
export type IdentityStatus = 'ACTIVE' | 'DISABLED';

/** User.status / MemberStatus（A11 / A18） */
export type MemberStatus = 'ACTIVE' | 'LOCKED' | 'DISABLED';

/** User.userType（V2.0 收敛：管理员身份统一由 Role 表达） */
export type UserType = 'NORMAL';

/** Organization.status / OrgStatus（V2.4：单向终态，不新增 DELETED） */
export type OrgStatus = 'ENABLED' | 'DISABLED';

/** Organization.effectiveStatus（派生只读，不持久化、不发事件、不参与状态流转） */
export type EffectiveOrgStatus = 'ENABLED' | 'DISABLED';

/** Role.adminDutyType / AdminDutyType（A4-1） */
export type AdminDutyType = 'SYS_ADMIN' | 'SEC_ADMIN' | 'AUDIT_ADMIN';

/** Role.dataScope / DataScopeType（A6，默认 SELF） */
export type DataScopeType = 'ALL' | 'DEPT' | 'DEPT_AND_CHILD' | 'SELF' | 'CUSTOM';

/** Permission.permType / PermType */
export type PermType = 'MENU' | 'BUTTON' | 'API';

/** DictionaryItem.status / DictItemStatus（A19 双向且幂等） */
export type DictItemStatus = 'ENABLED' | 'DISABLED';

/** SystemConfig.valueType / TypedValue.valueType（A10 configValue 必须与之匹配） */
export type ValueType = 'STRING' | 'NUMBER' | 'BOOLEAN' | 'JSON';

/** Role.status：本体未定义取值集合，保留 string 而不臆造枚举 */
export type RoleStatusValue = string;
/** Menu.status：本体未定义取值集合 */
export type MenuStatusValue = string;
/** Menu.visible：本体未定义类型与取值集合（A5 仅以 visible=true 使用） */
export type MenuVisibleValue = boolean;
/** DataScopeRule.scopeType：本体未显式定义取值集合 */
export type ScopeTypeValue = string;

// ============================================================================
// 二、领域概念（Class）→ TS interface
// ============================================================================

/** 自然人身份 UserIdentity：跨成员共享的身份层，不得携带任何成员业务数据 */
export interface UserIdentity {
  identityId: string;
  /** 可空；email/mobile 至少其一必填，且全局唯一（A13） */
  email?: string;
  /** 可空；email/mobile 至少其一必填，且全局唯一（A13） */
  mobile?: string;
  /** 私密，永不出现在 VO / DTO / 日志 —— 前端不持有该字段 */
  identityStatus: IdentityStatus;
  realNameVerified: boolean;
}

/** 系统成员 User（登记名统一 User，不得另造类型） */
export interface User {
  userId: string;
  identityId: string;
  orgId: string;
  /** 全局唯一（A13） */
  username: string;
  nickname: string;
  userType: UserType;
  status: MemberStatus;
  /** 可空，超时自动解锁发 UserUnlocked */
  lockedUntil?: string;
}

/** 组织 Organization：单父树形 + 物化路径（A20） */
export interface Organization {
  orgId: string;
  /** 可空 = 根节点；系统有且仅有一个根，根不得移动（A20） */
  parentId?: string;
  orgName: string;
  /** 物化路径，如 /1/5/12/，唯一索引 */
  orgPath: string;
  sortOrder: number;
  /** 可空 */
  leaderUserId?: string;
  /** 单向终态 ENABLED → DISABLED（幂等），无 enable()、无状态回流 */
  status: OrgStatus;
  /** 派生只读：本节点 status ∧ 全体祖先 status；不持久化、不发事件 */
  effectiveStatus: EffectiveOrgStatus;
}

/** 角色 Role：三员角色 builtIn=true 不可删除（A7） */
export interface Role {
  roleId: string;
  roleName: string;
  /** 全局唯一 */
  roleKey: string;
  /** 可空；三员角色的履职类型 */
  adminDutyType?: AdminDutyType;
  /** 默认 SELF（A6） */
  dataScope: DataScopeType;
  /** 本体未定义取值集合 */
  status: RoleStatusValue;
  /** 三员角色 builtIn=true，不可删除、不改 key */
  builtIn: boolean;
}

/** 权限 Permission：最小操作单元，与 Menu 分离 */
export interface Permission {
  permissionId: string;
  /** 全局唯一，格式 模块:资源:操作，pattern [a-z]+(:[a-z]+)+ */
  permKey: string;
  permType: PermType;
  permName: string;
}

/** 菜单 Menu：运行时导航数据；角色可见菜单由权限集派生（A5） */
export interface Menu {
  menuId: string;
  /** 可空 = 顶级节点；菜单树允许多个顶级节点（A20） */
  parentId?: string;
  menuName: string;
  routePath: string;
  componentPath: string;
  /** 可空；仅展示绑定，非判定依据（A5） */
  permKey?: string;
  sortOrder: number;
  visible: MenuVisibleValue;
  /** 本体未定义取值集合 */
  status: MenuStatusValue;
}

/** 字典类型 DictionaryType：DictionaryItem 是其聚合内实体，禁止脱离类型直接操作项 */
export interface DictionaryType {
  dictTypeId: string;
  /** 如 sys_member_status / sys_identity_status */
  dictTypeCode: string;
  dictTypeName: string;
  /** 系统状态字典必须 builtIn=true（A18 / A7） */
  builtIn: boolean;
}

/** 字典项 DictionaryItem */
export interface DictionaryItem {
  dictItemId: string;
  /** 属于且仅属于 1 个 DictionaryType */
  dictTypeId: string;
  /** 前端下拉中文显示标签的数据来源（运行时数据，非本体常量） */
  itemLabel: string;
  /** 类型内唯一、不可变（A9）；流转不得改变 itemValue（A19） */
  itemValue: string;
  sortOrder: number;
  status: DictItemStatus;
  extraJson?: Record<string, unknown>;
}

/** 数据权限规则 DataScopeRule：只挂 Role（1:0..1） */
export interface DataScopeRule {
  ruleId: string;
  roleId: string;
  /** 本体未显式定义取值集合 */
  scopeType: ScopeTypeValue;
  /** CUSTOM 取该列表（A6） */
  customOrgIds: string[];
}

/** 文件 FileResource：A23 款 1 —— fileSize > 0，0 字节为非法值 */
export interface FileResource {
  fileId: string;
  fileName: string;
  storageKey: string;
  /** 类型白名单 */
  mimeType: string;
  /** long > 0，0 字节空文件为非法值 */
  fileSize: number;
  /** 运维级取值（C15） */
  bizModule: string;
  uploadedBy: string;
}

/** 操作日志 OperationLog：A8 append-only，禁止更新与删除；A17 读权限独占 */
export interface OperationLog {
  logId: string;
  identityId: string;
  userId: string;
  username: string;
  module: string;
  operation: string;
  requestUri: string;
  httpMethod: string;
  /** 脱敏 */
  requestParams: string;
  resultStatus: string;
  /** 截断 2000 */
  errorMsg: string;
  /**
   * A23 款 2：值域 {-1} ∪ [0,+∞)。
   * -1 = 未知 / 未采集哨兵，**不得参与任何耗时聚合 / P99 / 排序 / 告警阈值计算**。
   * 本体明确要求：前端 TS 用 number + 注释标注 -1 语义，不引入新类型。
   */
  costMs: number;
  occurredAt: string;
}

/** 登录日志 LoginLog：同时记录 identityId + userId + activeDuty */
export interface LoginLog {
  logId: string;
  identityId: string;
  userId: string;
  username: string;
  /** 取值集合本体未定义 */
  activeDuty: string;
  /** 取值集合本体未定义 */
  loginType: string;
  ip: string;
  userAgent: string;
  location: string;
  /** 取值集合本体未定义 */
  resultStatus: string;
  occurredAt: string;
}

/**
 * 系统配置 SystemConfig
 * 【C04 方案 A】本体 §3 六属性保持不变，配置维度仅作为查询参数 / 事件分区字段 / 存储层物理列。
 */
export interface SystemConfig {
  configId: string;
  /** configKey 唯一性由 infrastructure 保证 */
  configKey: string;
  /** 必须与 valueType 匹配（A10） */
  configValue: string;
  valueType: ValueType;
  description: string;
}

// ============================================================================
// 三、会话态（服务端 SessionState 的前端只读投影）
// ============================================================================

/**
 * A2/A14 + 建模 §第四部分5：
 * 令牌不得携带 permKeys / activeDuty / 任何授权信息；登录响应不返回 permKeys。
 * 下面这个对象是「服务端会话态」的前端只读视图，用于按钮判定与菜单派生，
 * 绝不代表从 token 或登录响应中解析出来的数据。
 */
export interface SessionView {
  identityId: string;
  userId: string;
  username: string;
  nickname: string;
  /** 当前会话激活的履职身份（兼任者必须显式选择，A16） */
  activeDuty?: AdminDutyType;
  /** A5：按钮/路由判定的唯一依据 = 启用角色权限并集包含的 permKey */
  permKeys: string[];
  /** A14：权限撤销零延迟生效，每次请求复核 */
  permVersion: number;
  /** CFG-01：三员管理是否在运行时启用；关闭时不展示履职身份与切换入口 */
  threeAdminsEnabled: boolean;
}
