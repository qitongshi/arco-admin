/**
 * 按钮级权限组件（A5）
 * 判定唯一依据 = 会话 permKeys 并集包含目标 permKey；不使用 menuId / routePath / Menu.permKey。
 * 无权限时默认不渲染（也可指定 fallback）。
 */
import type { ReactNode } from 'react';
import { useSessionStore } from '@/store/sessionStore';
import { Tooltip } from '@arco-design/web-react';

interface PermissionProps {
  permKey: string;
  children: ReactNode;
  /** 无权限时是否渲染禁用态（带提示），默认 false = 直接隐藏 */
  disabledFallback?: boolean;
  reason?: string;
}

export function Permission({ permKey, children, disabledFallback = false, reason }: PermissionProps) {
  const can = useSessionStore((s) => s.can(permKey));
  if (can) return <>{children}</>;
  if (!disabledFallback) return null;
  return (
    <Tooltip content={reason ?? `缺少权限标识 ${permKey}`}>
      <span style={{ display: 'inline-block', opacity: 0.45, pointerEvents: 'none', cursor: 'not-allowed' }}>
        {children}
      </span>
    </Tooltip>
  );
}

/** 路由级判定（供 route guard 使用） */
export function useRoutePerm(): (permKey?: string) => boolean {
  const can = useSessionStore((s) => s.can);
  // A5 派生规则：permKey 为空 ∧ visible=true → 全员可见
  return (permKey?: string) => (permKey ? can(permKey) : true);
}
