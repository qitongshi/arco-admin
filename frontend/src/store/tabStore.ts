/**
 * 多标签页导航状态。
 * 标签由当前路由派生：访问过的页面留一个标签，工作台固定常驻。
 * 本 store 只管标签集合，激活态由路由 location.pathname 单一来源驱动，避免双份状态不同步。
 */
import { create } from 'zustand';

export interface TabItem {
  path: string;
  name: string;
  /** 工作台常驻，不可关闭 */
  closable: boolean;
}

interface TabState {
  tabs: TabItem[];
  openTab: (tab: TabItem) => void;
  /** 关闭标签，返回建议跳转路径（关闭的是当前页时由调用方决定要不要跳） */
  closeTab: (path: string) => string | null;
  /** 按条件批量移除（切换履职身份后清理无权限标签） */
  removeWhere: (predicate: (tab: TabItem) => boolean) => void;
}

export const useTabStore = create<TabState>((set, get) => ({
  tabs: [{ path: '/dashboard', name: '工作台', closable: false }],

  openTab: (tab) => {
    if (get().tabs.some((t) => t.path === tab.path)) return;
    set((s) => ({ tabs: [...s.tabs, tab] }));
  },

  closeTab: (path) => {
    const { tabs } = get();
    const idx = tabs.findIndex((t) => t.path === path);
    if (idx < 0 || !tabs[idx].closable) return null;
    const next = tabs.filter((t) => t.path !== path);
    set({ tabs: next });
    // 优先落到右侧相邻标签，没有则落到左侧
    return next[Math.min(idx, next.length - 1)]?.path ?? '/dashboard';
  },

  removeWhere: (predicate) => set((s) => ({ tabs: s.tabs.filter((t) => !predicate(t)) })),
}));
