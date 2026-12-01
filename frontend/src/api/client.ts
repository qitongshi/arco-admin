/**
 * 前端数据访问层 —— 真实 HTTP 适配器（Step 4 接通版）
 *
 * 【契约来源】backend/runtime-service 的 C14 只读查询投影，接口路径 /api/v1/*。
 * 【字段来源】本体 V2.8 §3：src/types/ontology.ts 与后端 OntologyDtos 同源，页面零改动。
 * 【错误口径】复用 common-domain/DomainErrorMapping（C10）：
 *   401 = A2/A14；403 = A1/A15/A16/A17；409 = A11/A13/A20/A21；其余 400。
 *
 * 本地开发由 Vite proxy 把 /api 转到 127.0.0.1:8080；
 * 静态部署可用 VITE_API_BASE 指向网关地址，无需重新编译页面。
 */
import type {
  DictionaryType, DictionaryItem, Permission, Menu, Tenant, Package,
  UserIdentity, Organization, User, Role, FileResource, OperationLog,
  LoginLog, SystemConfig, SessionView, AdminDuty,
} from '@/types/ontology';

const API_BASE: string = (import.meta.env.VITE_API_BASE as string | undefined) ?? '/api/v1';

/** 当前履职身份：随服务端会话投影同步，供 A17 服务端鉴权头使用 */
let currentDuty: AdminDuty = 'SYS_ADMIN';
export function setApiDuty(duty: AdminDuty): void { currentDuty = duty; }

/** C10 映射：领域公理 → HTTP 状态码 */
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

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const res = await fetch(`${API_BASE}${path}`, {
    ...init,
    headers: {
      Accept: 'application/json',
      'X-Active-Duty': currentDuty,
      ...(init?.body ? { 'Content-Type': 'application/json' } : {}),
      ...init?.headers,
    },
  });

  if (!res.ok) {
    let axiom = '';
    let message = '';
    try {
      const body = await res.json() as Partial<ApiError>;
      axiom = body.axiom ?? '';
      message = body.message ?? '';
    } catch {
      // 网关非 JSON 错误体时退到状态码解释
    }
    const err: ApiError = {
      status: res.status,
      axiom,
      message: message || explainError(res.status),
    };
    throw err;
  }
  return res.json() as Promise<T>;
}

// ---------------------------------------------------------------------------
// 字典上下文（A9：一切受控枚举下拉从这里拉取，禁止前端硬编码）
// ---------------------------------------------------------------------------

export const dictionaryApi = {
  listTypes(): Promise<DictionaryType[]> {
    return request<DictionaryType[]>('/dict/types');
  },
  /** 仅返回 ENABLED 项：A19 停用值不对外可见 */
  listItemsByCode(dictTypeCode: string): Promise<DictionaryItem[]> {
    return request<DictionaryItem[]>(`/dict/items?code=${encodeURIComponent(dictTypeCode)}`);
  },
  listAllItems(): Promise<DictionaryItem[]> {
    return request<DictionaryItem[]>('/dict/items/all');
  },
  listItemsByTypeId(dictTypeId: string): Promise<DictionaryItem[]> {
    return request<DictionaryItem[]>(`/dict/items/by-type?typeId=${encodeURIComponent(dictTypeId)}`);
  },
};

// ---------------------------------------------------------------------------
// 会话 / 权限（A2/A14：permKeys 来自服务端会话态，不从 token 解析）
// ---------------------------------------------------------------------------

export const sessionApi = {
  current(duty: AdminDuty): Promise<SessionView> {
    setApiDuty(duty);
    return request<SessionView>(`/session/current?duty=${encodeURIComponent(duty)}`);
  },
  /** A16：切换履职身份须换发会话，permVersion 由服务端递增 */
  async switchDuty(duty: AdminDuty): Promise<SessionView> {
    const s = await request<SessionView>(`/session/switch?duty=${encodeURIComponent(duty)}`,
      { method: 'POST' });
    setApiDuty(duty);
    return s;
  },
};

// ---------------------------------------------------------------------------
// 各上下文只读投影查询（C14；C09 兜底在后端查询/仓储层）
// ---------------------------------------------------------------------------

export const queryApi = {
  users(): Promise<User[]> { return request<User[]>('/users'); },
  identities(): Promise<UserIdentity[]> { return request<UserIdentity[]>('/identities'); },
  organizations(): Promise<Organization[]> { return request<Organization[]>('/organizations'); },
  roles(): Promise<Role[]> { return request<Role[]>('/roles'); },
  permissions(): Promise<Permission[]> { return request<Permission[]>('/permissions'); },
  menus(): Promise<Menu[]> { return request<Menu[]>('/menus'); },
  tenants(): Promise<Tenant[]> { return request<Tenant[]>('/tenants'); },
  packages(): Promise<Package[]> { return request<Package[]>('/packages'); },
  files(): Promise<FileResource[]> { return request<FileResource[]>('/files'); },
  /** A17：服务端按 X-Active-Duty 校验，非 AUDIT_ADMIN 返回 403 */
  operationLogs(): Promise<OperationLog[]> { return request<OperationLog[]>('/operation-logs'); },
  loginLogs(): Promise<LoginLog[]> { return request<LoginLog[]>('/login-logs'); },
  systemConfigs(): Promise<SystemConfig[]> { return request<SystemConfig[]>('/configs'); },
};

// ---------------------------------------------------------------------------
// 命令侧（写操作）：A11 状态机 / A22 幂等 / A21 幂等均由后端 domain 层执行
// ---------------------------------------------------------------------------

/** 判断是否为 A22 幂等无操作（后端对同值写入返回 200 + resultStatus=NOOP 留痕） */
export function isNoop(result: Record<string, unknown>): boolean {
  return result?.resultStatus === 'NOOP';
}

export const mutateApi = {
  editUserNickname(userId: string, nickname: string): Promise<User> {
    return request<User>(`/users/${encodeURIComponent(userId)}/nickname?nickname=${encodeURIComponent(nickname)}`,
      { method: 'PUT' });
  },
  disableUser(userId: string): Promise<User> {
    return request<User>(`/users/${encodeURIComponent(userId)}/disable`, { method: 'POST' });
  },
  enableUser(userId: string): Promise<User> {
    return request<User>(`/users/${encodeURIComponent(userId)}/enable`, { method: 'POST' });
  },
  changeConfigValue(configId: string, value: string): Promise<SystemConfig> {
    return request<SystemConfig>(`/configs/${encodeURIComponent(configId)}?value=${encodeURIComponent(value)}`,
      { method: 'PUT' });
  },
  extendTenant(tenantId: string, expireAt: string): Promise<Tenant> {
    return request<Tenant>(`/tenants/${encodeURIComponent(tenantId)}/extend?expireAt=${encodeURIComponent(expireAt)}`,
      { method: 'POST' });
  },
  disableTenant(tenantId: string): Promise<Tenant> {
    return request<Tenant>(`/tenants/${encodeURIComponent(tenantId)}/disable`, { method: 'POST' });
  },
  deleteFile(fileId: string): Promise<FileResource> {
    return request<FileResource>(`/files/${encodeURIComponent(fileId)}`, { method: 'DELETE' });
  },
  disableOrganization(orgId: string): Promise<Organization> {
    return request<Organization>(`/organizations/${encodeURIComponent(orgId)}/disable`, { method: 'POST' });
  },
};
