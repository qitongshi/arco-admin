/**
 * 会话与权限状态（Zustand）
 *
 * A5：按钮 / 路由显示判定唯一依据 = 会话 permKeys 并集包含目标 permKey；
 *     Menu.permKey 仅展示绑定，不得作为判定依据；禁止用 menuId / routePath 判定。
 * A14：permVersion 参与复核，权限撤销零延迟生效（切换履职身份即刷新会话）。
 * A2：token 不携带 permKeys / activeDuty，这里持有的是服务端会话态的只读投影。
 */
import { create } from 'zustand';
import { sessionApi } from '@/api/client';
import type { SessionView } from '@/types/ontology';
import type { AdminDuty } from '@/types/ontology';

interface SessionState {
  session: SessionView | null;
  loading: boolean;
  /** 切换履职身份（A16：换发会话） */
  switchDuty: (duty: AdminDuty) => Promise<void>;
  /** A5 单点判定 */
  can: (permKey: string) => boolean;
  /** A17：仅审计管理员可读审计日志 */
  canReadAudit: () => boolean;
  /** A15：平台域会话不得访问真实租户业务数据 */
  isPlatformDomain: () => boolean;
}

export const useSessionStore = create<SessionState>((set, get) => ({
  session: null,
  loading: true,

  switchDuty: async (duty) => {
    set({ loading: true });
    const s = await sessionApi.switchDuty(duty);
    set({ session: s, loading: false });
  },

  can: (permKey) => {
    const s = get().session;
    if (!s) return false;
    return s.permKeys.includes(permKey);
  },

  canReadAudit: () => get().session?.activeDuty === 'AUDIT_ADMIN',

  isPlatformDomain: () => get().session?.activeTenantId === 'PLATFORM',
}));

/** 应用启动时装载一次会话（演示默认以系统管理员进入） */
export async function bootstrapSession(): Promise<void> {
  const s = await sessionApi.current('SYS_ADMIN');
  useSessionStore.setState({ session: s, loading: false });
}
