/**
 * 路由配置（Arco Admin Pro 风格：配置数组驱动，字段与本体 Menu 属性同源）
 *
 * A5：路由可见性由会话 permKeys 并集派生；permKey 为空 ∧ visible=true → 全员可见；
 *     目录节点按子节点反推可见性。Menu.permKey 仅展示绑定，不作为判定依据。
 * 注意：routePath / componentPath 的具体取值本体未定义（Menu 属运行时数据），
 *      此处为 Step 5 演示用的静态配置，接入 Step 4 菜单接口后改为运行时下发。
 */
import type { ReactNode } from 'react';
import { Navigate } from 'react-router-dom';

export interface RouteConfig {
  /** = Menu.routePath */
  path: string;
  /** = Menu.menuName */
  name: string;
  /** A5 判定依据；undefined = 全员可见 */
  permKey?: string;
  icon?: string;
  /** 是否在侧边栏隐藏（详情页等） */
  hideInMenu?: boolean;
  element?: ReactNode;
  children?: RouteConfig[];
}

// 图标用 Arco 内置 Icon 名（字符串在布局里映射）
export const routes: RouteConfig[] = [
  {
    path: '/dashboard', name: '工作台', icon: 'IconDashboard',
    element: <Navigate to="/dashboard" replace />,
  },
  {
    path: '/system', name: '系统管理', icon: 'IconSettings', children: [
      { path: '/system/user', name: '用户管理', icon: 'IconUser', permKey: 'system:user:list' },
      { path: '/system/role', name: '角色管理', icon: 'IconUserGroup', permKey: 'system:role:list' },
      { path: '/system/menu', name: '菜单管理', icon: 'IconMenu', permKey: 'system:menu:list' },
      { path: '/system/org', name: '组织管理', icon: 'IconMindMapping', permKey: 'system:org:list' },
      { path: '/system/dict', name: '字典管理', icon: 'IconBook', permKey: 'system:dict:list' },
      { path: '/system/config', name: '系统配置', icon: 'IconStorage', permKey: 'system:config:list' },
      { path: '/system/file', name: '文件管理', icon: 'IconFolder', permKey: 'system:file:list' },
    ],
  },
  {
    path: '/platform', name: '平台管理', icon: 'IconApps', children: [
      { path: '/platform/tenant', name: '租户管理', icon: 'IconHome', permKey: 'system:tenant:list' },
    ],
  },
  {
    path: '/audit', name: '审计中心', icon: 'IconEye', children: [
      { path: '/audit/log', name: '操作日志', icon: 'IconFile', permKey: 'audit:log:list' },
    ],
  },
];

/** A5：按会话权限过滤出可见路由树（目录节点按子节点反推可见性） */
export function filterVisibleRoutes(config: RouteConfig[], can: (k: string) => boolean): RouteConfig[] {
  const out: RouteConfig[] = [];
  for (const r of config) {
    if (r.children) {
      const kids = filterVisibleRoutes(r.children, can);
      if (kids.length > 0) out.push({ ...r, children: kids });
      continue;
    }
    if (r.permKey ? can(r.permKey) : true) out.push(r);
  }
  return out;
}

/** 扁平化出所有叶子路径（用于面包屑与首个可访问页） */
export function flattenLeaves(config: RouteConfig[]): RouteConfig[] {
  return config.flatMap((r) => (r.children ? flattenLeaves(r.children) : [r]));
}
