/**
 * 会话与权限状态（Zustand）
 *
 * 权限判定只依据服务端会话投影；令牌仅用于请求头，不解析其中内容。
 * 未登录是正常状态，不是服务故障，由应用入口引导到登录页。
 */
import { create } from 'zustand';
import {
  authApi, clearAuthToken, getAuthToken, sessionApi, setApiDuty, setAuthToken,
} from '@/api/client';
import type { SessionView, AdminDuty } from '@/types/ontology';

export class NotAuthenticatedError extends Error {
  constructor(public readonly expired = false) {
    super(expired ? '会话已结束' : '尚未登录');
    this.name = 'NotAuthenticatedError';
  }
}

interface SessionState {
  session: SessionView | null;
  /** 当前账号持有的履职身份，决定顶栏切换器哪些项真正可用 */
  availableDuties: string[];
  loading: boolean;
  /** 账号密码登录：成功后立即装载服务端会话投影 */
  login: (account: string, rawPassword: string) => Promise<void>;
  /** 退出登录：先让服务端会话失效，再清除本地令牌 */
  logout: () => Promise<void>;
  switchDuty: (duty: AdminDuty) => Promise<void>;
  can: (permKey: string) => boolean;
  canReadAudit: () => boolean;
}

function adoptSession(session: SessionView, duties?: string[]): void {
  setApiDuty((session.activeDuty as AdminDuty) ?? 'SYS_ADMIN');
  useSessionStore.setState({
    session,
    loading: false,
    availableDuties: duties ?? (session.activeDuty ? [session.activeDuty] : []),
  });
}

export const useSessionStore = create<SessionState>((set, get) => ({
  session: null,
  availableDuties: [],
  loading: true,

  login: async (account, rawPassword) => {
    set({ loading: true });
    try {
      const result = await authApi.login(account, rawPassword);
      setAuthToken(result.token);
      adoptSession(await sessionApi.current(), result.availableDuties);
    } catch (error) {
      set({ loading: false });
      throw error;
    }
  },

  logout: async () => {
    try {
      await authApi.logout();
    } catch {
      // 服务端会话可能已过期，本地仍需清理
    }
    clearAuthToken();
    set({ session: null, loading: false, availableDuties: [] });
  },

  switchDuty: async (duty) => {
    set({ loading: true });
    const held = get().availableDuties;
    try {
      adoptSession(await sessionApi.switchDuty(duty), held);
    } catch (error) {
      set({ loading: false });
      throw error;
    }
  },

  can: (permKey) => {
    const s = get().session;
    return !!s && s.permKeys.includes(permKey);
  },

  canReadAudit: () => {
    const s = get().session;
    if (!s) return false;
    // CFG-01：三员关闭时审计日志退化为常规权限键判定，不再依赖履职身份
    return s.threeAdminsEnabled
      ? s.activeDuty === 'AUDIT_ADMIN'
      : s.permKeys.includes('audit:log:list');
  },
}));

/** 应用启动时装载会话；没有令牌时抛出 NotAuthenticatedError */
export async function bootstrapSession(): Promise<void> {
  if (!getAuthToken()) {
    useSessionStore.setState({ session: null, loading: false, availableDuties: [] });
    throw new NotAuthenticatedError(false);
  }
  try {
    adoptSession(await sessionApi.current());
  } catch (error) {
    useSessionStore.setState({ session: null, loading: false, availableDuties: [] });
    const err = error as { status?: number; axiom?: string };
    if (err?.status === 401 || err?.axiom === 'A2' || err?.axiom === 'A14') {
      throw new NotAuthenticatedError(true);
    }
    throw error;
  }
}
