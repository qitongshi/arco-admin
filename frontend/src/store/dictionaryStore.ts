/**
 * 字典缓存（Zustand）
 *
 * A9：一切受控枚举下拉必须从字典上下文读取，禁止前端硬编码。
 * A19 / 建模第 10 组事件：DictionaryChanged / DictionaryItemEnabled → 前端字典缓存失效。
 * 这里提供 invalidate(code?) 作为事件订阅的落点；Step 4 接入 MQ/SSE 后调用即可。
 */
import { create } from 'zustand';
import { dictionaryApi } from '@/api/client';
import type { DictionaryItem } from '@/types/ontology';

interface DictionaryState {
  cache: Record<string, DictionaryItem[]>;
  loading: Record<string, boolean>;
  /** 按 dictTypeCode 取（惰性加载）；返回已启用项，按 sortOrder 升序 */
  itemsOf: (dictTypeCode: string) => DictionaryItem[];
  load: (dictTypeCode: string) => Promise<void>;
  /** 缓存失效：不传 code 则全量失效 */
  invalidate: (dictTypeCode?: string) => void;
  /** 仅展示用：itemValue → itemLabel */
  labelOf: (dictTypeCode: string, itemValue: string) => string;
}

export const useDictionaryStore = create<DictionaryState>((set, get) => ({
  cache: {},
  loading: {},

  itemsOf: (code) => get().cache[code] ?? [],

  load: async (code) => {
    if (get().cache[code] || get().loading[code]) return;
    set((s) => ({ loading: { ...s.loading, [code]: true } }));
    const items = await dictionaryApi.listItemsByCode(code);
    set((s) => ({
      cache: { ...s.cache, [code]: items },
      loading: { ...s.loading, [code]: false },
    }));
  },

  invalidate: (code) => set((s) => {
    if (!code) return { cache: {} };
    const next = { ...s.cache };
    delete next[code];
    return { cache: next };
  }),

  labelOf: (code, value) => {
    const hit = (get().cache[code] ?? []).find((i) => i.itemValue === value);
    return hit?.itemLabel ?? value;
  },
}));
