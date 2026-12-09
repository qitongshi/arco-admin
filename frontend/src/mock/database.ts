/**
 * Step 5 前端演示数据（可替换层，**不是后端 API 契约**）
 *
 * 【边界声明】Step 4 的 interfaces / OpenAPI 尚未产出，后端目前是纯 domain 层。
 * 本文件仅按本体 §3 属性形状提供演示数据，供界面可运行；
 * 所有 permKey 具体字符串属「Permission 聚合运行时数据」（本体未定义），
 * 此处为演示用初始化数据，**不构成业务规则、不进本体、不占 A24**。
 * 接入真实后端时整体替换 src/api 下的适配器即可，前端类型层无需改动。
 */
import type {
  User, UserIdentity, Organization, Role, Permission, Menu,
  DictionaryType, DictionaryItem, FileResource, OperationLog, LoginLog,
  SystemConfig, SessionView, AdminDuty,
} from '@/types/ontology';
import {
  DICT_MEMBER_STATUS, DICT_IDENTITY_STATUS, DICT_COMMON_STATUS,
} from '@/types/ontology';

// ---------------------------------------------------------------------------
// 字典上下文（A9：前端下拉唯一来源，禁止把枚举字面量硬编码成下拉项）
// ---------------------------------------------------------------------------

export const dictionaryTypes: DictionaryType[] = [
  { dictTypeId: 'dt-01', dictTypeCode: DICT_MEMBER_STATUS, dictTypeName: '成员状态', builtIn: true },
  { dictTypeId: 'dt-02', dictTypeCode: DICT_IDENTITY_STATUS, dictTypeName: '自然人状态', builtIn: true },
  { dictTypeId: 'dt-03', dictTypeCode: DICT_COMMON_STATUS, dictTypeName: '通用状态', builtIn: true },
  { dictTypeId: 'dt-04', dictTypeCode: 'sys_data_scope', dictTypeName: '数据权限范围', builtIn: true },
  { dictTypeId: 'dt-05', dictTypeCode: 'sys_admin_duty_type', dictTypeName: '三员类型', builtIn: true },
  { dictTypeId: 'dt-06', dictTypeCode: 'sys_perm_type', dictTypeName: '权限类型', builtIn: true },
  { dictTypeId: 'dt-07', dictTypeCode: 'sys_value_type', dictTypeName: '配置值类型', builtIn: true },
  { dictTypeId: 'dt-09', dictTypeCode: 'sys_org_status', dictTypeName: '组织状态', builtIn: true },
  { dictTypeId: 'dt-10', dictTypeCode: 'biz_industry', dictTypeName: '所属行业', builtIn: false },
];

export const dictionaryItems: DictionaryItem[] = [
  // sys_member_status（A18 固化，恒 ENABLED，禁止新增/停用/改值）
  { dictItemId: 'di-01', dictTypeId: 'dt-01', itemLabel: '正常', itemValue: 'ACTIVE', sortOrder: 1, status: 'ENABLED' },
  { dictItemId: 'di-02', dictTypeId: 'dt-01', itemLabel: '锁定', itemValue: 'LOCKED', sortOrder: 2, status: 'ENABLED' },
  { dictItemId: 'di-03', dictTypeId: 'dt-01', itemLabel: '停用', itemValue: 'DISABLED', sortOrder: 3, status: 'ENABLED' },
  // sys_identity_status（A18 固化）
  { dictItemId: 'di-04', dictTypeId: 'dt-02', itemLabel: '正常', itemValue: 'ACTIVE', sortOrder: 1, status: 'ENABLED' },
  { dictItemId: 'di-05', dictTypeId: 'dt-02', itemLabel: '停用', itemValue: 'DISABLED', sortOrder: 2, status: 'ENABLED' },
  // sys_common_status
  { dictItemId: 'di-06', dictTypeId: 'dt-03', itemLabel: '启用', itemValue: 'ENABLED', sortOrder: 1, status: 'ENABLED' },
  { dictItemId: 'di-07', dictTypeId: 'dt-03', itemLabel: '停用', itemValue: 'DISABLED', sortOrder: 2, status: 'ENABLED' },
  // sys_data_scope（A6 语义，仅展示）
  { dictItemId: 'di-08', dictTypeId: 'dt-04', itemLabel: '全部', itemValue: 'ALL', sortOrder: 1, status: 'ENABLED' },
  { dictItemId: 'di-09', dictTypeId: 'dt-04', itemLabel: '本部门', itemValue: 'DEPT', sortOrder: 2, status: 'ENABLED' },
  { dictItemId: 'di-10', dictTypeId: 'dt-04', itemLabel: '本部门及下级', itemValue: 'DEPT_AND_CHILD', sortOrder: 3, status: 'ENABLED' },
  { dictItemId: 'di-11', dictTypeId: 'dt-04', itemLabel: '仅本人', itemValue: 'SELF', sortOrder: 4, status: 'ENABLED' },
  { dictItemId: 'di-12', dictTypeId: 'dt-04', itemLabel: '自定义', itemValue: 'CUSTOM', sortOrder: 5, status: 'ENABLED' },
  // sys_admin_duty_type（A4-1）
  { dictItemId: 'di-13', dictTypeId: 'dt-05', itemLabel: '系统管理员', itemValue: 'SYS_ADMIN', sortOrder: 1, status: 'ENABLED' },
  { dictItemId: 'di-14', dictTypeId: 'dt-05', itemLabel: '安全管理员', itemValue: 'SEC_ADMIN', sortOrder: 2, status: 'ENABLED' },
  { dictItemId: 'di-15', dictTypeId: 'dt-05', itemLabel: '审计管理员', itemValue: 'AUDIT_ADMIN', sortOrder: 3, status: 'ENABLED' },
  // sys_perm_type
  { dictItemId: 'di-16', dictTypeId: 'dt-06', itemLabel: '菜单', itemValue: 'MENU', sortOrder: 1, status: 'ENABLED' },
  { dictItemId: 'di-17', dictTypeId: 'dt-06', itemLabel: '按钮', itemValue: 'BUTTON', sortOrder: 2, status: 'ENABLED' },
  { dictItemId: 'di-18', dictTypeId: 'dt-06', itemLabel: '接口', itemValue: 'API', sortOrder: 3, status: 'ENABLED' },
  // sys_value_type
  { dictItemId: 'di-19', dictTypeId: 'dt-07', itemLabel: '字符串', itemValue: 'STRING', sortOrder: 1, status: 'ENABLED' },
  { dictItemId: 'di-20', dictTypeId: 'dt-07', itemLabel: '数值', itemValue: 'NUMBER', sortOrder: 2, status: 'ENABLED' },
  { dictItemId: 'di-21', dictTypeId: 'dt-07', itemLabel: '布尔', itemValue: 'BOOLEAN', sortOrder: 3, status: 'ENABLED' },
  { dictItemId: 'di-22', dictTypeId: 'dt-07', itemLabel: 'JSON', itemValue: 'JSON', sortOrder: 4, status: 'ENABLED' },
  // sys_org_status
  { dictItemId: 'di-25', dictTypeId: 'dt-09', itemLabel: '启用', itemValue: 'ENABLED', sortOrder: 1, status: 'ENABLED' },
  { dictItemId: 'di-26', dictTypeId: 'dt-09', itemLabel: '停用', itemValue: 'DISABLED', sortOrder: 2, status: 'ENABLED' },
  // biz_industry（普通字典，演示 A19 双向状态回流）
  { dictItemId: 'di-27', dictTypeId: 'dt-10', itemLabel: '制造业', itemValue: 'MANUFACTURING', sortOrder: 1, status: 'ENABLED' },
  { dictItemId: 'di-28', dictTypeId: 'dt-10', itemLabel: '金融业', itemValue: 'FINANCE', sortOrder: 2, status: 'ENABLED' },
  { dictItemId: 'di-29', dictTypeId: 'dt-10', itemLabel: '教育', itemValue: 'EDUCATION', sortOrder: 3, status: 'DISABLED' },
];

// ---------------------------------------------------------------------------
// 权限聚合（A5：permKey 全局唯一，格式 模块:资源:操作）
// ---------------------------------------------------------------------------

export const permissions: Permission[] = [
  { permissionId: 'p-01', permKey: 'system:user:list', permType: 'MENU', permName: '用户管理' },
  { permissionId: 'p-02', permKey: 'system:user:create', permType: 'BUTTON', permName: '新增用户' },
  { permissionId: 'p-03', permKey: 'system:user:update', permType: 'BUTTON', permName: '编辑用户' },
  { permissionId: 'p-04', permKey: 'system:user:disable', permType: 'BUTTON', permName: '停用用户' },
  { permissionId: 'p-05', permKey: 'system:role:list', permType: 'MENU', permName: '角色管理' },
  { permissionId: 'p-06', permKey: 'system:role:create', permType: 'BUTTON', permName: '新增角色' },
  { permissionId: 'p-07', permKey: 'system:role:grant', permType: 'BUTTON', permName: '角色授权' },
  { permissionId: 'p-08', permKey: 'system:menu:list', permType: 'MENU', permName: '菜单管理' },
  { permissionId: 'p-09', permKey: 'system:menu:update', permType: 'BUTTON', permName: '编辑菜单' },
  { permissionId: 'p-12', permKey: 'system:dict:list', permType: 'MENU', permName: '字典管理' },
  { permissionId: 'p-13', permKey: 'system:dict:update', permType: 'BUTTON', permName: '维护字典' },
  { permissionId: 'p-14', permKey: 'system:org:list', permType: 'MENU', permName: '组织管理' },
  { permissionId: 'p-15', permKey: 'system:org:disable', permType: 'BUTTON', permName: '停用组织' },
  { permissionId: 'p-16', permKey: 'system:config:list', permType: 'MENU', permName: '系统配置' },
  { permissionId: 'p-17', permKey: 'system:config:update', permType: 'BUTTON', permName: '修改配置' },
  { permissionId: 'p-18', permKey: 'system:file:list', permType: 'MENU', permName: '文件管理' },
  { permissionId: 'p-19', permKey: 'system:file:upload', permType: 'BUTTON', permName: '上传文件' },
  { permissionId: 'p-20', permKey: 'system:file:delete', permType: 'BUTTON', permName: '删除文件' },
  { permissionId: 'p-21', permKey: 'audit:log:list', permType: 'MENU', permName: '操作日志' },
  { permissionId: 'p-22', permKey: 'audit:log:export', permType: 'BUTTON', permName: '导出日志' },
];

// ---------------------------------------------------------------------------
// 菜单（A5 派生规则：permKey 为空 ∧ visible=true → 全员可见；目录节点按子节点反推）
// ---------------------------------------------------------------------------

export const menus: Menu[] = [
  { menuId: 'm-01', parentId: undefined, menuName: '工作台', routePath: '/dashboard', componentPath: 'pages/dashboard', sortOrder: 1, visible: true, status: 'ENABLED' },
  { menuId: 'm-10', parentId: undefined, menuName: '系统管理', routePath: '/system', componentPath: 'layout', permKey: undefined, sortOrder: 2, visible: true, status: 'ENABLED' },
  { menuId: 'm-11', parentId: 'm-10', menuName: '用户管理', routePath: '/system/user', componentPath: 'pages/system/user', permKey: 'system:user:list', sortOrder: 1, visible: true, status: 'ENABLED' },
  { menuId: 'm-12', parentId: 'm-10', menuName: '角色管理', routePath: '/system/role', componentPath: 'pages/system/role', permKey: 'system:role:list', sortOrder: 2, visible: true, status: 'ENABLED' },
  { menuId: 'm-13', parentId: 'm-10', menuName: '菜单管理', routePath: '/system/menu', componentPath: 'pages/system/menu', permKey: 'system:menu:list', sortOrder: 3, visible: true, status: 'ENABLED' },
  { menuId: 'm-14', parentId: 'm-10', menuName: '组织管理', routePath: '/system/org', componentPath: 'pages/system/org', permKey: 'system:org:list', sortOrder: 4, visible: true, status: 'ENABLED' },
  { menuId: 'm-15', parentId: 'm-10', menuName: '字典管理', routePath: '/system/dict', componentPath: 'pages/system/dict', permKey: 'system:dict:list', sortOrder: 5, visible: true, status: 'ENABLED' },
  { menuId: 'm-16', parentId: 'm-10', menuName: '系统配置', routePath: '/system/config', componentPath: 'pages/system/config', permKey: 'system:config:list', sortOrder: 6, visible: true, status: 'ENABLED' },
  { menuId: 'm-17', parentId: 'm-10', menuName: '文件管理', routePath: '/system/file', componentPath: 'pages/system/file', permKey: 'system:file:list', sortOrder: 7, visible: true, status: 'ENABLED' },
  { menuId: 'm-30', parentId: undefined, menuName: '审计中心', routePath: '/audit', componentPath: 'layout', sortOrder: 3, visible: true, status: 'ENABLED' },
  { menuId: 'm-31', parentId: 'm-30', menuName: '操作日志', routePath: '/audit/log', componentPath: 'pages/audit/log', permKey: 'audit:log:list', sortOrder: 1, visible: true, status: 'ENABLED' },
];

// ---------------------------------------------------------------------------
// 自然人 / 成员 / 组织
// ---------------------------------------------------------------------------

export const identities: UserIdentity[] = [
  { identityId: 'id-001', email: 'admin@example.com', mobile: '13800000001', identityStatus: 'ACTIVE', realNameVerified: true },
  { identityId: 'id-002', email: 'sec@example.com', mobile: '13800000002', identityStatus: 'ACTIVE', realNameVerified: true },
  { identityId: 'id-003', email: 'audit@example.com', mobile: '13800000003', identityStatus: 'ACTIVE', realNameVerified: true },
  { identityId: 'id-004', email: 'zhang.san@acme.com', mobile: '13900000001', identityStatus: 'ACTIVE', realNameVerified: false },
  { identityId: 'id-005', email: 'li.si@acme.com', mobile: '13900000002', identityStatus: 'ACTIVE', realNameVerified: true },
  { identityId: 'id-006', email: 'wang.wu@bright.com', mobile: '13700000001', identityStatus: 'DISABLED', realNameVerified: true },
];

export const organizations: Organization[] = [
  { orgId: 'o-100', parentId: undefined, orgName: '安科科技（根组织）', orgPath: '/o-100/', sortOrder: 1, status: 'ENABLED', effectiveStatus: 'ENABLED' },
  { orgId: 'o-101', parentId: 'o-100', orgName: '研发中心', orgPath: '/o-100/o-101/', sortOrder: 1, status: 'ENABLED', effectiveStatus: 'ENABLED' },
  { orgId: 'o-102', parentId: 'o-100', orgName: '市场部', orgPath: '/o-100/o-102/', sortOrder: 2, status: 'ENABLED', effectiveStatus: 'ENABLED' },
  { orgId: 'o-103', parentId: 'o-101', orgName: '基础架构组', orgPath: '/o-100/o-101/o-103/', sortOrder: 1, status: 'DISABLED', effectiveStatus: 'DISABLED' },
  { orgId: 'o-104', parentId: 'o-103', orgName: '已停用分支下级', orgPath: '/o-100/o-101/o-103/o-104/', sortOrder: 1, status: 'ENABLED', effectiveStatus: 'DISABLED' },
];

export const users: User[] = [
  // 三员（3 个不同自然人，A16 静态互斥）
  { userId: 'u-p01', identityId: 'id-001', orgId: 'o-100', username: 'sys_admin', nickname: '系统管理员', userType: 'NORMAL', status: 'ACTIVE' },
  { userId: 'u-p02', identityId: 'id-002', orgId: 'o-100', username: 'sec_admin', nickname: '安全管理员', userType: 'NORMAL', status: 'ACTIVE' },
  { userId: 'u-p03', identityId: 'id-003', orgId: 'o-100', username: 'audit_admin', nickname: '审计管理员', userType: 'NORMAL', status: 'ACTIVE' },
  // 普通成员
  { userId: 'u-001', identityId: 'id-004', orgId: 'o-101', username: 'zhangsan', nickname: '张三', userType: 'NORMAL', status: 'ACTIVE' },
  { userId: 'u-002', identityId: 'id-005', orgId: 'o-102', username: 'lisi', nickname: '李四', userType: 'NORMAL', status: 'ACTIVE' },
];

// ---------------------------------------------------------------------------
// 角色（三员角色 builtIn=true 不参与常规角色列表）
// ---------------------------------------------------------------------------

export const roles: Role[] = [
  // 三员角色（builtIn=true）
  { roleId: 'r-p01', roleName: '系统管理员', roleKey: 'SYS_ADMIN_ROLE', adminDutyType: 'SYS_ADMIN', dataScope: 'ALL', status: 'ENABLED', builtIn: true },
  { roleId: 'r-p02', roleName: '安全管理员', roleKey: 'SEC_ADMIN_ROLE', adminDutyType: 'SEC_ADMIN', dataScope: 'ALL', status: 'ENABLED', builtIn: true },
  { roleId: 'r-p03', roleName: '审计管理员', roleKey: 'AUDIT_ADMIN_ROLE', adminDutyType: 'AUDIT_ADMIN', dataScope: 'ALL', status: 'ENABLED', builtIn: true },
  // 常规角色
  { roleId: 'r-001', roleName: '研发工程师', roleKey: 'DEV_ENGINEER', dataScope: 'SELF', status: 'ENABLED', builtIn: false },
  { roleId: 'r-002', roleName: '部门主管', roleKey: 'DEPT_MANAGER', dataScope: 'DEPT_AND_CHILD', status: 'ENABLED', builtIn: false },
];

// ---------------------------------------------------------------------------
// 文件（A23 款 1：fileSize > 0）
// ---------------------------------------------------------------------------

export const files: FileResource[] = [
  { fileId: 'f-001', fileName: '需求规格说明书.pdf', storageKey: 'docs/spec.pdf', mimeType: 'application/pdf', fileSize: 2_413_568, bizModule: 'DOC', uploadedBy: 'u-001' },
  { fileId: 'f-002', fileName: '架构图.png', storageKey: 'images/arch.png', mimeType: 'image/png', fileSize: 856_064, bizModule: 'DOC', uploadedBy: 'u-001' },
  { fileId: 'f-003', fileName: '测试用例.xlsx', storageKey: 'docs/cases.xlsx', mimeType: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet', fileSize: 132_096, bizModule: 'QA', uploadedBy: 'u-002' },
];

// ---------------------------------------------------------------------------
// 操作日志（A8 append-only；A23 款 2：costMs = -1 是哨兵，不得参与聚合/排序）
// ---------------------------------------------------------------------------

export const operationLogs: OperationLog[] = [
  { logId: 'l-001', identityId: 'id-004', userId: 'u-001', username: 'zhangsan', module: '系统管理', operation: '查询用户列表', requestUri: '/api/users', httpMethod: 'GET', requestParams: '{"page":1}', resultStatus: 'SUCCESS', errorMsg: '', costMs: 42, occurredAt: '2026-11-30 10:12:33' },
  { logId: 'l-002', identityId: 'id-005', userId: 'u-002', username: 'lisi', module: '文件资源', operation: '上传文件', requestUri: '/api/files', httpMethod: 'POST', requestParams: '{"fileName":"cases.xlsx"}', resultStatus: 'SUCCESS', errorMsg: '', costMs: 318, occurredAt: '2026-11-30 10:08:11' },
  { logId: 'l-003', identityId: 'id-006', userId: 'u-003', username: 'wangwu', module: '认证', operation: '登录', requestUri: '/api/auth/login', httpMethod: 'POST', requestParams: '{"credential":"***"}', resultStatus: 'FAILED', errorMsg: '凭证校验失败（A2）', costMs: 96, occurredAt: '2026-11-30 09:57:02' },
  { logId: 'l-004', identityId: 'id-003', userId: 'u-p03', username: 'audit_admin', module: '审计中心', operation: '读取操作日志明细', requestUri: '/api/audit/logs/l-002', httpMethod: 'GET', requestParams: '{}', resultStatus: 'SUCCESS', errorMsg: '', costMs: -1, occurredAt: '2026-11-30 09:44:19' },
  { logId: 'l-005', identityId: 'id-004', userId: 'u-001', username: 'zhangsan', module: '系统管理', operation: '停用组织节点', requestUri: '/api/orgs/o-103/disable', httpMethod: 'POST', requestParams: '{}', resultStatus: 'FAILED', errorMsg: '存在下级组织，禁止删除（A7）', costMs: 21, occurredAt: '2026-11-30 09:31:47' },
  { logId: 'l-006', identityId: 'id-004', userId: 'u-001', username: 'zhangsan', module: '系统配置', operation: '修改配置值', requestUri: '/api/configs/c-001', httpMethod: 'PUT', requestParams: '{"configValue":"30"}', resultStatus: 'SUCCESS', errorMsg: '', costMs: 0, occurredAt: '2026-11-30 09:15:28' },
];

export const loginLogs: LoginLog[] = [
  { logId: 'll-001', identityId: 'id-004', userId: 'u-001', username: 'zhangsan', activeDuty: 'SYS_ADMIN', loginType: 'PASSWORD', ip: '10.20.*.*', userAgent: 'Chrome/131', location: '内网', resultStatus: 'SUCCESS', occurredAt: '2026-11-30 09:02:14' },
  { logId: 'll-002', identityId: 'id-003', userId: 'u-p03', username: 'audit_admin', activeDuty: 'AUDIT_ADMIN', loginType: 'PASSWORD', ip: '10.20.*.*', userAgent: 'Chrome/131', location: '内网', resultStatus: 'SUCCESS', occurredAt: '2026-11-30 08:50:03' },
];

// ---------------------------------------------------------------------------
// 系统配置（C04：本体 §3 六属性保持不变）
// ---------------------------------------------------------------------------

export const systemConfigs: SystemConfig[] = [
  { configId: 'c-001', configKey: 'login.maxRetry', configValue: '5', valueType: 'NUMBER', description: '登录最大重试次数' },
  { configId: 'c-002', configKey: 'session.timeoutMinutes', configValue: '30', valueType: 'NUMBER', description: '会话超时（分钟）' },
  { configId: 'c-003', configKey: 'file.uploadEnabled', configValue: 'true', valueType: 'BOOLEAN', description: '是否允许上传文件' },
  { configId: 'c-004', configKey: 'ui.theme', configValue: 'light', valueType: 'STRING', description: '默认界面主题' },
  { configId: 'c-005', configKey: 'password.policy', configValue: '{"minLength":12,"requireSpecial":true}', valueType: 'JSON', description: '密码策略' },
];

// ---------------------------------------------------------------------------
// 会话视图（三种履职身份，用于演示 A17 审计独占读）
// ---------------------------------------------------------------------------

export const demoSessions: Record<AdminDuty, SessionView> = {
  SYS_ADMIN: {
    identityId: 'id-001', userId: 'u-p01', username: 'sys_admin', nickname: '系统管理员',
    activeDuty: 'SYS_ADMIN', permVersion: 7, threeAdminsEnabled: false,
    // A17：SYS_ADMIN 对审计日志零读权限 → 不含 audit:log:list
    permKeys: [
      'system:user:list', 'system:user:create', 'system:user:update', 'system:user:disable',
      'system:role:list', 'system:menu:list',
      'system:dict:list', 'system:org:list', 'system:org:disable', 'system:config:list',
      'system:config:update', 'system:file:list', 'system:file:upload', 'system:file:delete',
    ],
  },
  SEC_ADMIN: {
    identityId: 'id-002', userId: 'u-p02', username: 'sec_admin', nickname: '安全管理员',
    activeDuty: 'SEC_ADMIN', permVersion: 4, threeAdminsEnabled: false,
    // §6 职责矩阵：SEC_ADMIN 管角色/权限/数据权限；禁止建账号、读业务数据、改审计日志
    permKeys: [
      'system:role:list', 'system:role:create', 'system:role:grant',
      'system:menu:list', 'system:menu:update', 'system:dict:list',
    ],
  },
  AUDIT_ADMIN: {
    identityId: 'id-003', userId: 'u-p03', username: 'audit_admin', nickname: '审计管理员',
    activeDuty: 'AUDIT_ADMIN', permVersion: 3, threeAdminsEnabled: false,
    // A17：仅 AUDIT_ADMIN 可读审计日志；且禁止建账号、授权、改业务配置
    permKeys: ['audit:log:list', 'audit:log:export'],
  },
};
