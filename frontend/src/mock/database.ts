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
  User, UserIdentity, Tenant, Organization, Role, Permission, Menu,
  DictionaryType, DictionaryItem, FileResource, OperationLog, LoginLog,
  SystemConfig, SessionView, Package,
} from '@/types/ontology';
import {
  PLATFORM_TENANT_ID, PLATFORM_ORG_ID, DICT_MEMBER_STATUS, DICT_IDENTITY_STATUS,
} from '@/types/ontology';

// ---------------------------------------------------------------------------
// 字典上下文（A9：前端下拉唯一来源，禁止把枚举字面量硬编码成下拉项）
// ---------------------------------------------------------------------------

export const dictionaryTypes: DictionaryType[] = [
  { dictTypeId: 'dt-01', dictTypeCode: DICT_MEMBER_STATUS, dictTypeName: '成员状态', builtIn: true },
  { dictTypeId: 'dt-02', dictTypeCode: DICT_IDENTITY_STATUS, dictTypeName: '自然人状态', builtIn: true },
  { dictTypeId: 'dt-03', dictTypeCode: 'sys_tenant_status', dictTypeName: '租户状态', builtIn: true },
  { dictTypeId: 'dt-04', dictTypeCode: 'sys_data_scope', dictTypeName: '数据权限范围', builtIn: true },
  { dictTypeId: 'dt-05', dictTypeCode: 'sys_admin_duty_type', dictTypeName: '三员类型', builtIn: true },
  { dictTypeId: 'dt-06', dictTypeCode: 'sys_perm_type', dictTypeName: '权限类型', builtIn: true },
  { dictTypeId: 'dt-07', dictTypeCode: 'sys_value_type', dictTypeName: '配置值类型', builtIn: true },
  { dictTypeId: 'dt-08', dictTypeCode: 'sys_config_scope', dictTypeName: '配置作用域', builtIn: true },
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
  // sys_tenant_status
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
  // sys_config_scope（A10）
  { dictItemId: 'di-23', dictTypeId: 'dt-08', itemLabel: '平台级', itemValue: 'PLATFORM', sortOrder: 1, status: 'ENABLED' },
  { dictItemId: 'di-24', dictTypeId: 'dt-08', itemLabel: '租户级', itemValue: 'TENANT', sortOrder: 2, status: 'ENABLED' },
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
  { permissionId: 'p-10', permKey: 'system:tenant:list', permType: 'MENU', permName: '租户管理' },
  { permissionId: 'p-11', permKey: 'system:tenant:create', permType: 'BUTTON', permName: '新增租户' },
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
  { menuId: 'm-20', parentId: undefined, menuName: '平台管理', routePath: '/platform', componentPath: 'layout', sortOrder: 3, visible: true, status: 'ENABLED' },
  { menuId: 'm-21', parentId: 'm-20', menuName: '租户管理', routePath: '/platform/tenant', componentPath: 'pages/platform/tenant', permKey: 'system:tenant:list', sortOrder: 1, visible: true, status: 'ENABLED' },
  { menuId: 'm-30', parentId: undefined, menuName: '审计中心', routePath: '/audit', componentPath: 'layout', sortOrder: 4, visible: true, status: 'ENABLED' },
  { menuId: 'm-31', parentId: 'm-30', menuName: '操作日志', routePath: '/audit/log', componentPath: 'pages/audit/log', permKey: 'audit:log:list', sortOrder: 1, visible: true, status: 'ENABLED' },
];

// ---------------------------------------------------------------------------
// 租户（A15：PLATFORM 哨兵域需从租户列表与审计统计中过滤）
// ---------------------------------------------------------------------------

export const tenants: Tenant[] = [
  { tenantId: PLATFORM_TENANT_ID, tenantCode: 'PLATFORM', tenantName: '平台域（哨兵）', status: 'ENABLED', packageId: 'pkg-platform' },
  { tenantId: 't-001', tenantCode: 'acme', tenantName: '安科科技有限公司', status: 'ENABLED', expireAt: '2027-12-31T00:00:00Z', packageId: 'pkg-enterprise' },
  { tenantId: 't-002', tenantCode: 'bright', tenantName: '博睿教育集团', status: 'ENABLED', expireAt: '2026-06-30T00:00:00Z', packageId: 'pkg-standard' },
  { tenantId: 't-003', tenantCode: 'novacore', tenantName: '诺瓦芯半导体', status: 'DISABLED', packageId: 'pkg-trial' },
];

export const packages: Package[] = [
  { packageId: 'pkg-platform', packageName: '平台内置', capabilityQuota: {} },
  { packageId: 'pkg-enterprise', packageName: '企业版', capabilityQuota: { maxUsers: 500, storageGB: 200 } },
  { packageId: 'pkg-standard', packageName: '标准版', capabilityQuota: { maxUsers: 100, storageGB: 50 } },
  { packageId: 'pkg-trial', packageName: '试用版', capabilityQuota: { maxUsers: 10, storageGB: 5 } },
];

// ---------------------------------------------------------------------------
// 自然人 / 成员 / 组织
// ---------------------------------------------------------------------------

export const identities: UserIdentity[] = [
  { identityId: 'id-001', email: 'admin@ontology.dev', mobile: '13800000001', identityStatus: 'ACTIVE', realNameVerified: true },
  { identityId: 'id-002', email: 'sec@ontology.dev', mobile: '13800000002', identityStatus: 'ACTIVE', realNameVerified: true },
  { identityId: 'id-003', email: 'audit@ontology.dev', mobile: '13800000003', identityStatus: 'ACTIVE', realNameVerified: true },
  { identityId: 'id-004', email: 'zhang.san@acme.com', mobile: '13900000001', identityStatus: 'ACTIVE', realNameVerified: false },
  { identityId: 'id-005', email: 'li.si@acme.com', mobile: '13900000002', identityStatus: 'ACTIVE', realNameVerified: true },
  { identityId: 'id-006', email: 'wang.wu@bright.com', mobile: '13700000001', identityStatus: 'DISABLED', realNameVerified: true },
];

export const organizations: Organization[] = [
  { orgId: PLATFORM_ORG_ID, tenantId: PLATFORM_TENANT_ID, parentId: undefined, orgName: '平台根组织', orgPath: '/PLATFORM_ORG/', sortOrder: 1, status: 'ENABLED', effectiveStatus: 'ENABLED' },
  { orgId: 'o-100', tenantId: 't-001', parentId: undefined, orgName: '安科科技', orgPath: '/o-100/', sortOrder: 1, status: 'ENABLED', effectiveStatus: 'ENABLED' },
  { orgId: 'o-101', tenantId: 't-001', parentId: 'o-100', orgName: '研发中心', orgPath: '/o-100/o-101/', sortOrder: 1, status: 'ENABLED', effectiveStatus: 'ENABLED' },
  { orgId: 'o-102', tenantId: 't-001', parentId: 'o-100', orgName: '市场部', orgPath: '/o-100/o-102/', sortOrder: 2, status: 'ENABLED', effectiveStatus: 'ENABLED' },
  { orgId: 'o-103', tenantId: 't-001', parentId: 'o-101', orgName: '平台架构组', orgPath: '/o-100/o-101/o-103/', sortOrder: 1, status: 'DISABLED', effectiveStatus: 'DISABLED' },
  { orgId: 'o-104', tenantId: 't-001', parentId: 'o-103', orgName: '已停用分支下级', orgPath: '/o-100/o-101/o-103/o-104/', sortOrder: 1, status: 'ENABLED', effectiveStatus: 'DISABLED' },
  { orgId: 'o-200', tenantId: 't-002', parentId: undefined, orgName: '博睿教育', orgPath: '/o-200/', sortOrder: 1, status: 'ENABLED', effectiveStatus: 'ENABLED' },
];

export const users: User[] = [
  // 平台三员（3 个不同自然人，A16 静态互斥）
  { userId: 'u-p01', identityId: 'id-001', tenantId: PLATFORM_TENANT_ID, orgId: PLATFORM_ORG_ID, username: 'sys_admin', nickname: '系统管理员', userType: 'NORMAL', status: 'ACTIVE' },
  { userId: 'u-p02', identityId: 'id-002', tenantId: PLATFORM_TENANT_ID, orgId: PLATFORM_ORG_ID, username: 'sec_admin', nickname: '安全管理员', userType: 'NORMAL', status: 'ACTIVE' },
  { userId: 'u-p03', identityId: 'id-003', tenantId: PLATFORM_TENANT_ID, orgId: PLATFORM_ORG_ID, username: 'audit_admin', nickname: '审计管理员', userType: 'NORMAL', status: 'ACTIVE' },
  // 真实租户成员
  { userId: 'u-001', identityId: 'id-004', tenantId: 't-001', orgId: 'o-101', username: 'zhangsan', nickname: '张三', userType: 'NORMAL', status: 'ACTIVE' },
  { userId: 'u-002', identityId: 'id-005', tenantId: 't-001', orgId: 'o-102', username: 'lisi', nickname: '李四', userType: 'NORMAL', status: 'ACTIVE' },
  { userId: 'u-003', identityId: 'id-006', tenantId: 't-002', orgId: 'o-200', username: 'wangwu', nickname: '王五', userType: 'NORMAL', status: 'DISABLED' },
];

// ---------------------------------------------------------------------------
// 角色（风险第 4 条：前端按 dutyScope 分组；三员角色 builtIn 不参与常规角色列表）
// ---------------------------------------------------------------------------

export const roles: Role[] = [
  // 平台三员（builtIn=true）
  { roleId: 'r-p01', tenantId: PLATFORM_TENANT_ID, roleName: '平台系统管理员', roleKey: 'PLATFORM_SYS_ADMIN', adminDutyType: 'SYS_ADMIN', dutyScope: 'PLATFORM', dataScope: 'ALL', status: 'ENABLED', builtIn: true },
  { roleId: 'r-p02', tenantId: PLATFORM_TENANT_ID, roleName: '平台安全管理员', roleKey: 'PLATFORM_SEC_ADMIN', adminDutyType: 'SEC_ADMIN', dutyScope: 'PLATFORM', dataScope: 'ALL', status: 'ENABLED', builtIn: true },
  { roleId: 'r-p03', tenantId: PLATFORM_TENANT_ID, roleName: '平台审计管理员', roleKey: 'PLATFORM_AUDIT_ADMIN', adminDutyType: 'AUDIT_ADMIN', dutyScope: 'PLATFORM', dataScope: 'ALL', status: 'ENABLED', builtIn: true },
  // 租户三员（builtIn=true）
  { roleId: 'r-t01', tenantId: 't-001', roleName: '租户系统管理员', roleKey: 'TENANT_SYS_ADMIN', adminDutyType: 'SYS_ADMIN', dutyScope: 'TENANT', dataScope: 'DEPT_AND_CHILD', status: 'ENABLED', builtIn: true },
  { roleId: 'r-t02', tenantId: 't-001', roleName: '租户安全管理员', roleKey: 'TENANT_SEC_ADMIN', adminDutyType: 'SEC_ADMIN', dutyScope: 'TENANT', dataScope: 'SELF', status: 'ENABLED', builtIn: true },
  { roleId: 'r-t03', tenantId: 't-001', roleName: '租户审计管理员', roleKey: 'TENANT_AUDIT_ADMIN', adminDutyType: 'AUDIT_ADMIN', dutyScope: 'TENANT', dataScope: 'SELF', status: 'ENABLED', builtIn: true },
  // 常规角色
  { roleId: 'r-001', tenantId: 't-001', roleName: '研发工程师', roleKey: 'DEV_ENGINEER', dataScope: 'SELF', status: 'ENABLED', builtIn: false },
  { roleId: 'r-002', tenantId: 't-001', roleName: '部门主管', roleKey: 'DEPT_MANAGER', dataScope: 'DEPT_AND_CHILD', status: 'ENABLED', builtIn: false },
  { roleId: 'r-003', tenantId: 't-002', roleName: '教务管理员', roleKey: 'ACADEMIC_ADMIN', dataScope: 'DEPT', status: 'ENABLED', builtIn: false },
];

// ---------------------------------------------------------------------------
// 文件（A23 款 1：fileSize > 0）
// ---------------------------------------------------------------------------

export const files: FileResource[] = [
  { fileId: 'f-001', tenantId: 't-001', fileName: '需求规格说明书.pdf', storageKey: 't-001/docs/spec.pdf', mimeType: 'application/pdf', fileSize: 2_413_568, bizModule: 'DOC', uploadedBy: 'u-001' },
  { fileId: 'f-002', tenantId: 't-001', fileName: '架构图.png', storageKey: 't-001/images/arch.png', mimeType: 'image/png', fileSize: 856_064, bizModule: 'DOC', uploadedBy: 'u-001' },
  { fileId: 'f-003', tenantId: 't-001', fileName: '测试用例.xlsx', storageKey: 't-001/docs/cases.xlsx', mimeType: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet', fileSize: 132_096, bizModule: 'QA', uploadedBy: 'u-002' },
  { fileId: 'f-004', tenantId: 't-002', fileName: '排课表.csv', storageKey: 't-002/docs/schedule.csv', mimeType: 'text/csv', fileSize: 8_192, bizModule: 'EDU', uploadedBy: 'u-003' },
];

// ---------------------------------------------------------------------------
// 操作日志（A8 append-only；A23 款 2：costMs = -1 是哨兵，不得参与聚合/排序）
// ---------------------------------------------------------------------------

export const operationLogs: OperationLog[] = [
  { logId: 'l-001', tenantId: 't-001', identityId: 'id-004', userId: 'u-001', username: 'zhangsan', module: '系统管理', operation: '查询用户列表', requestUri: '/api/users', httpMethod: 'GET', requestParams: '{"page":1}', resultStatus: 'SUCCESS', errorMsg: '', costMs: 42, occurredAt: '2026-11-30 10:12:33' },
  { logId: 'l-002', tenantId: 't-001', identityId: 'id-005', userId: 'u-002', username: 'lisi', module: '文件资源', operation: '上传文件', requestUri: '/api/files', httpMethod: 'POST', requestParams: '{"fileName":"cases.xlsx"}', resultStatus: 'SUCCESS', errorMsg: '', costMs: 318, occurredAt: '2026-11-30 10:08:11' },
  { logId: 'l-003', tenantId: 't-002', identityId: 'id-006', userId: 'u-003', username: 'wangwu', module: '认证', operation: '登录', requestUri: '/api/auth/login', httpMethod: 'POST', requestParams: '{"credential":"***"}', resultStatus: 'FAILED', errorMsg: '凭证校验失败（A2）', costMs: 96, occurredAt: '2026-11-30 09:57:02' },
  { logId: 'l-004', tenantId: PLATFORM_TENANT_ID, identityId: 'id-003', userId: 'u-p03', username: 'audit_admin', module: '审计中心', operation: '读取操作日志明细', requestUri: '/api/audit/logs/l-002', httpMethod: 'GET', requestParams: '{}', resultStatus: 'SUCCESS', errorMsg: '', costMs: -1, occurredAt: '2026-11-30 09:44:19' },
  { logId: 'l-005', tenantId: 't-001', identityId: 'id-004', userId: 'u-001', username: 'zhangsan', module: '系统管理', operation: '停用组织节点', requestUri: '/api/orgs/o-103/disable', httpMethod: 'POST', requestParams: '{}', resultStatus: 'FAILED', errorMsg: '存在下级组织，禁止删除（A7）', costMs: 21, occurredAt: '2026-11-30 09:31:47' },
  { logId: 'l-006', tenantId: 't-001', identityId: 'id-004', userId: 'u-001', username: 'zhangsan', module: '系统配置', operation: '修改配置值', requestUri: '/api/configs/c-001', httpMethod: 'PUT', requestParams: '{"configValue":"30"}', resultStatus: 'SUCCESS', errorMsg: '', costMs: 0, occurredAt: '2026-11-30 09:15:28' },
];

export const loginLogs: LoginLog[] = [
  { logId: 'll-001', identityId: 'id-004', userId: 'u-001', username: 'zhangsan', tenantId: 't-001', activeDuty: 'SYS_ADMIN', loginType: 'PASSWORD', ip: '10.20.*.*', userAgent: 'Chrome/131', location: '内网', resultStatus: 'SUCCESS', occurredAt: '2026-11-30 09:02:14' },
  { logId: 'll-002', identityId: 'id-003', userId: 'u-p03', username: 'audit_admin', tenantId: PLATFORM_TENANT_ID, activeDuty: 'AUDIT_ADMIN', loginType: 'PASSWORD', ip: '10.20.*.*', userAgent: 'Chrome/131', location: '内网', resultStatus: 'SUCCESS', occurredAt: '2026-11-30 08:50:03' },
];

// ---------------------------------------------------------------------------
// 系统配置（C04：不持久化 tenantId）
// ---------------------------------------------------------------------------

export const systemConfigs: SystemConfig[] = [
  { configId: 'c-001', configKey: 'login.maxRetry', configValue: '5', valueType: 'NUMBER', scope: 'PLATFORM', description: '登录最大重试次数' },
  { configId: 'c-002', configKey: 'session.timeoutMinutes', configValue: '30', valueType: 'NUMBER', scope: 'PLATFORM', description: '会话超时（分钟）' },
  { configId: 'c-003', configKey: 'file.uploadEnabled', configValue: 'true', valueType: 'BOOLEAN', scope: 'TENANT', description: '是否允许上传文件' },
  { configId: 'c-004', configKey: 'ui.theme', configValue: 'light', valueType: 'STRING', scope: 'PLATFORM', description: '默认界面主题' },
  { configId: 'c-005', configKey: 'password.policy', configValue: '{"minLength":12,"requireSpecial":true}', valueType: 'JSON', scope: 'PLATFORM', description: '密码策略' },
];

// ---------------------------------------------------------------------------
// 会话视图（三种履职身份，用于演示 A17 审计独占读 / A15 平台域隔离）
// ---------------------------------------------------------------------------

export const demoSessions: Record<AdminDuty, SessionView> = {
  SYS_ADMIN: {
    identityId: 'id-001', userId: 'u-p01', username: 'sys_admin', nickname: '系统管理员',
    activeTenantId: PLATFORM_TENANT_ID, tenantCode: 'PLATFORM',
    activeDuty: 'SYS_ADMIN', dutyScope: 'PLATFORM', permVersion: 7,
    // A17：SYS_ADMIN 对审计日志零读权限 → 不含 audit:log:list
    permKeys: [
      'system:user:list', 'system:user:create', 'system:user:update', 'system:user:disable',
      'system:role:list', 'system:menu:list', 'system:tenant:list', 'system:tenant:create',
      'system:dict:list', 'system:org:list', 'system:org:disable', 'system:config:list',
      'system:config:update', 'system:file:list', 'system:file:upload', 'system:file:delete',
    ],
  },
  SEC_ADMIN: {
    identityId: 'id-002', userId: 'u-p02', username: 'sec_admin', nickname: '安全管理员',
    activeTenantId: PLATFORM_TENANT_ID, tenantCode: 'PLATFORM',
    activeDuty: 'SEC_ADMIN', dutyScope: 'PLATFORM', permVersion: 4,
    // §6 职责矩阵：SEC_ADMIN 管角色/权限/数据权限；禁止建账号、读业务数据、改审计日志
    permKeys: [
      'system:role:list', 'system:role:create', 'system:role:grant',
      'system:menu:list', 'system:menu:update', 'system:dict:list',
    ],
  },
  AUDIT_ADMIN: {
    identityId: 'id-003', userId: 'u-p03', username: 'audit_admin', nickname: '审计管理员',
    activeTenantId: PLATFORM_TENANT_ID, tenantCode: 'PLATFORM',
    activeDuty: 'AUDIT_ADMIN', dutyScope: 'PLATFORM', permVersion: 3,
    // A17：仅 AUDIT_ADMIN 可读审计日志；且禁止建账号、授权、改业务配置
    permKeys: ['audit:log:list', 'audit:log:export'],
  },
};

export type AdminDuty = 'SYS_ADMIN' | 'SEC_ADMIN' | 'AUDIT_ADMIN';
