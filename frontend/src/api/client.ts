/**
 * 前端数据访问层 —— 真实 HTTP 适配器（Step 4 接通版）
 *
 * 【契约来源】backend/runtime-service 的 C14 只读查询投影，接口路径 /api/v1/*。
 * 【字段来源】本体 V2.8 §3：src/types/ontology.ts 与后端 OntologyDtos 同源，页面零改动。
 * 【错误口径】复用 common-domain/DomainErrorMapping（C10）：
 *   401 = A2/A14；403 = A16/A17；409 = A11/A13/A20；其余 400。
 *
 * 本地开发由 Vite proxy 把 /api 转到 127.0.0.1:8080；
 * 静态部署可用 VITE_API_BASE 指向网关地址，无需重新编译页面。
 */
import type {
  DictionaryType, DictionaryItem, Permission, Menu,
  UserIdentity, Organization, User, Role, FileResource, OperationLog,
  LoginLog, SystemConfig, SessionView, AdminDuty,
} from '@/types/ontology';

const API_BASE: string = (import.meta.env.VITE_API_BASE as string | undefined) ?? '/api/v1';

const TOKEN_KEY = 'admin_auth_token';
const AUTH_EXPIRED_EVENT = 'admin-auth-expired';

/** 会话过期由应用层接管：清理令牌后直接回登录页，不按服务故障报错 */
export function onAuthExpired(handler: () => void): () => void {
  window.addEventListener(AUTH_EXPIRED_EVENT, handler);
  return () => window.removeEventListener(AUTH_EXPIRED_EVENT, handler);
}

export function getAuthToken(): string {
  try { return localStorage.getItem(TOKEN_KEY) ?? ''; } catch { return ''; }
}

function rememberToken(token: string): void {
  authToken = token;
  try {
    if (token) {
      localStorage.setItem(TOKEN_KEY, token);
      // 托管网关可能剥离 Authorization 及自定义头；Cookie 作为等价承载通道。
      // demo 下由前端写入，生产应改为服务端下发 HttpOnly + Secure Cookie。
      document.cookie = `${TOKEN_KEY}=${encodeURIComponent(token)}; Path=/; SameSite=Lax; Max-Age=604800`;
    } else {
      localStorage.removeItem(TOKEN_KEY);
      document.cookie = `${TOKEN_KEY}=; Path=/; SameSite=Lax; Max-Age=0`;
    }
  } catch { /* 浏览器禁用存储时仅保留内存态 */ }
}

export function setAuthToken(token: string): void { rememberToken(token); }
export function clearAuthToken(): void { rememberToken(''); }

let authToken = getAuthToken();

/** 当前履职身份：随服务端会话投影同步，供服务端鉴权头使用 */
let currentDuty: AdminDuty = 'SYS_ADMIN';
export function setApiDuty(duty: AdminDuty): void { currentDuty = duty; }

export interface ApiError {
  status: number;
  axiom: string;
  message: string;
}

/** 统一错误解释（供 Message/Notification 展示） */
export function explainError(status: number): string {
  switch (status) {
    case 401: return '登录状态已失效，请重新登录';
    case 403: return '当前身份无权执行该操作';
    case 409: return '操作与当前状态冲突，请刷新后重试';
    default: return '提交内容未通过校验，请检查后重试';
  }
}

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const res = await fetch(`${API_BASE}${path}`, {
    ...init,
    headers: {
      Accept: 'application/json',
      'X-Active-Duty': currentDuty,
      ...(authToken ? {
        Authorization: `Bearer ${authToken}`,
        // 公网托管网关可能不透传 Authorization，同时携带等价自定义头
        'X-Auth-Token': `Bearer ${authToken}`,
      } : {}),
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
    if (res.status === 401 && path !== '/auth/login') {
      clearAuthToken();
      window.dispatchEvent(new Event(AUTH_EXPIRED_EVENT));
    }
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

/** 登录结果：令牌只用于请求头，权限与履职身份不从此对象解析 */
export interface LoginResponse {
  token: string;
  sessionId: string;
  activeDuty: string;
  availableDuties: string[];
  username: string;
  nickname: string;
}

export const authApi = {
  login(account: string, rawPassword: string): Promise<LoginResponse> {
    return request<LoginResponse>('/auth/login', {
      method: 'POST',
      body: JSON.stringify({ account, rawPassword }),
    });
  },
  logout(): Promise<{ ok: boolean }> {
    return request<{ ok: boolean }>('/auth/logout', { method: 'POST' });
  },
};

export const sessionApi = {
  /** 服务端会话态投影；权限来自 SessionState，不来自令牌 */
  current(): Promise<SessionView> {
    return request<SessionView>('/session/current');
  },
  /** 切换履职身份由服务端更新会话态，令牌保持不变 */
  async switchDuty(duty: AdminDuty): Promise<SessionView> {
    const s = await request<SessionView>(`/session/switch?duty=${encodeURIComponent(duty)}`,
      { method: 'POST' });
    setApiDuty(duty);
    return s;
  },
};

// ---------------------------------------------------------------------------
// 各上下文只读投影查询（C14）
// ---------------------------------------------------------------------------

export const queryApi = {
  /** 用户查询：可选 keyword（用户名/昵称/编号）与 status 精确过滤 */
  users(keyword?: string, status?: string): Promise<User[]> {
    const q = new URLSearchParams();
    if (keyword) q.set('keyword', keyword);
    if (status) q.set('status', status);
    const qs = q.toString();
    return request<User[]>(`/users${qs ? `?${qs}` : ''}`);
  },
  identities(): Promise<UserIdentity[]> { return request<UserIdentity[]>('/identities'); },
  organizations(): Promise<Organization[]> { return request<Organization[]>('/organizations'); },
  roles(): Promise<Role[]> { return request<Role[]>('/roles'); },
  permissions(): Promise<Permission[]> { return request<Permission[]>('/permissions'); },
  menus(): Promise<Menu[]> { return request<Menu[]>('/menus'); },
  files(): Promise<FileResource[]> { return request<FileResource[]>('/files'); },
  /** A17：服务端按 X-Active-Duty 校验，非 AUDIT_ADMIN 返回 403 */
  operationLogs(): Promise<OperationLog[]> { return request<OperationLog[]>('/operation-logs'); },
  loginLogs(): Promise<LoginLog[]> { return request<LoginLog[]>('/login-logs'); },
  systemConfigs(): Promise<SystemConfig[]> { return request<SystemConfig[]>('/configs'); },
};

// ---------------------------------------------------------------------------
// 命令侧（写操作）：A11 状态机 / A22 幂等均由后端 domain 层执行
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
  /** V3.1 新增用户（A13 全局唯一校验在后端聚合内执行） */
  createUser(payload: {
    username: string; nickname: string; orgId: string;
    email?: string; mobile?: string; password: string;
  }): Promise<User> {
    return request<User>('/users', { method: 'POST', body: JSON.stringify(payload) });
  },
  /** V3.1 编辑资料：昵称 + 组织 + 邮箱 + 手机（A22 同值幂等） */
  editUserProfile(userId: string, payload: {
    nickname: string; orgId: string; email?: string; mobile?: string;
  }): Promise<User> {
    return request<User>(`/users/${encodeURIComponent(userId)}/profile`,
      { method: 'PUT', body: JSON.stringify(payload) });
  },
  /** V3.1 锁定用户（A11 ACTIVE→LOCKED，until 为 ISO 到期时间） */
  lockUser(userId: string, until: string): Promise<User> {
    return request<User>(`/users/${encodeURIComponent(userId)}/lock`,
      { method: 'POST', body: JSON.stringify({ until }) });
  },
  /** V3.1 解锁用户（A11 LOCKED→ACTIVE） */
  unlockUser(userId: string): Promise<User> {
    return request<User>(`/users/${encodeURIComponent(userId)}/unlock`, { method: 'POST' });
  },
  /** V3.1 管理员重置密码（不校验旧密码；hash 不回显） */
  resetUserPassword(userId: string, newPassword: string): Promise<User> {
    return request<User>(`/users/${encodeURIComponent(userId)}/password`,
      { method: 'PUT', body: JSON.stringify({ newPassword }) });
  },
  changeConfigValue(configId: string, value: string): Promise<SystemConfig> {
    return request<SystemConfig>(`/configs/${encodeURIComponent(configId)}?value=${encodeURIComponent(value)}`,
      { method: 'PUT' });
  },
  deleteFile(fileId: string): Promise<FileResource> {
    return request<FileResource>(`/files/${encodeURIComponent(fileId)}`, { method: 'DELETE' });
  },
  disableOrganization(orgId: string): Promise<Organization> {
    return request<Organization>(`/organizations/${encodeURIComponent(orgId)}/disable`, { method: 'POST' });
  },
};
