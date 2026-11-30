/**
 * 前端数据访问层（可替换适配器）
 *
 * 【Step 5 边界】后端 interfaces / OpenAPI 尚未产出（Step 4 交付物），
 * 因此这里以 Promise 包装本地演示数据，**不定义任何 HTTP 路径、不伪造 API 契约**。
 * 接入真实后端时：把下列函数体替换为 fetch/axios 调用即可，
 * 上层页面与 src/types/ontology.ts 均无需改动（字段名已与本体同源）。
 *
 * C10 统一异常映射（backend/common-domain/DomainErrorMapping）：
 *   401 = A2 凭证 / A14 会话失效；403 = A1/A15/A16/A17 越权；
 *   409 = A11/A13/A20/A21 冲突；400 = 其余（含 A18/A19/A22/A23）。
 */
import {
  dictionaryTypes, dictionaryItems, permissions, menus, tenants, packages,
  identities, organizations, users, roles, files, operationLogs, loginLogs,
  systemConfigs, demoSessions,
} from '@/mock/database';
import type { AdminDuty } from '@/mock/database';
import type {
  DictionaryType, DictionaryItem, Permission, Menu, Tenant, Package,
  UserIdentity, Organization, User, Role, FileResource, OperationLog,
  LoginLog, SystemConfig, SessionView,
} from '@/types/ontology';

const delay = (ms = 120) => new Promise<void>((r) => setTimeout(r, ms));

/** C10 映射：领域公理 → HTTP 状态码，前端统一错误处理入口 */
export const HTTP_BY_AXIOM = {
  401: ['A2', 'A14'],
  403: ['A1', 'A15', 'A16', 'A17'],
  409: ['A11', 'A13', 'A20', 'A21'],
  400: ['A18', 'A19', 'A5', 'A6', 'A7', 'A8', 'A9', 'A10', 'A12', 'A22', 'A23'],
} as const;

export interface ApiError {
  status: number;
  axiom: string;
  message: string;
}

/** 统一错误解释（供 Message/Notification 展示） */
export function explainError(status: number): string {
  switch (status) {
    case 401: return '登录状态已失效，请重新登录（A2/A14）';
    case 403: return '无权限执行该操作（A1/A15/A16/A17）';
    case 409: return '资源状态冲突或唯一性冲突（A11/A13/A20/A21）';
    default: return '请求参数不合法或操作被领域规则拒绝（400）';
  }
}

// ---------------------------------------------------------------------------
// 字典上下文（A9：一切受控枚举下拉从这里拉取，禁止前端硬编码）
// ---------------------------------------------------------------------------

export const dictionaryApi = {
  async listTypes(): Promise<DictionaryType[]> {
    await delay(); return [...dictionaryTypes];
  },
  /** 按 dictTypeCode 拉取字典项；仅返回 ENABLED 项（A19：停用值不对外可见） */
  async listItemsByCode(dictTypeCode: string): Promise<DictionaryItem[]> {
    await delay();
    const t = dictionaryTypes.find((x) => x.dictTypeCode === dictTypeCode);
    if (!t) return [];
    return dictionaryItems.filter(
      (i) => i.dictTypeId === t.dictTypeId && i.status === 'ENABLED',
    ).sort((a, b) => a.sortOrder - b.sortOrder);
  },
  async listAllItems(): Promise<DictionaryItem[]> {
    await delay(); return [...dictionaryItems];
  },
  async listItemsByTypeId(dictTypeId: string): Promise<DictionaryItem[]> {
    await delay();
    return dictionaryItems.filter((i) => i.dictTypeId === dictTypeId)
      .sort((a, b) => a.sortOrder - b.sortOrder);
  },
};

// ---------------------------------------------------------------------------
// 会话 / 权限（A2/A14：permKeys 来自服务端会话态，不从 token 解析）
// ---------------------------------------------------------------------------

export const sessionApi = {
  async current(duty: AdminDuty): Promise<SessionView> {
    await delay(); return { ...demoSessions[duty] };
  },
  async switchDuty(duty: AdminDuty): Promise<SessionView> {
    // A16：切换履职身份须换发会话，旧 token 立即失效
    await delay(260); return { ...demoSessions[duty], permVersion: demoSessions[duty].permVersion + 1 };
  },
};

// ---------------------------------------------------------------------------
// 各上下文列表查询（查询均带 tenantId 上下文；C09：兜底在 infrastructure）
// ---------------------------------------------------------------------------

export const queryApi = {
  async users(): Promise<User[]> { await delay(); return [...users]; },
  async identities(): Promise<UserIdentity[]> { await delay(); return [...identities]; },
  async organizations(): Promise<Organization[]> { await delay(); return [...organizations]; },
  async roles(): Promise<Role[]> { await delay(); return [...roles]; },
  async permissions(): Promise<Permission[]> { await delay(); return [...permissions]; },
  async menus(): Promise<Menu[]> { await delay(); return [...menus]; },
  async tenants(): Promise<Tenant[]> { await delay(); return [...tenants]; },
  async packages(): Promise<Package[]> { await delay(); return [...packages]; },
  async files(): Promise<FileResource[]> { await delay(); return [...files]; },
  async operationLogs(): Promise<OperationLog[]> { await delay(); return [...operationLogs]; },
  async loginLogs(): Promise<LoginLog[]> { await delay(); return [...loginLogs]; },
  async systemConfigs(): Promise<SystemConfig[]> { await delay(); return [...systemConfigs]; },
};
