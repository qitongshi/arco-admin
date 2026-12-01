/**
 * 应用入口：路由表 + 权限守卫 + Arco ConfigProvider
 * A5：路由级权限判定以 permKey 为准；permKey 为空 → 全员可见。
 */
import { useEffect, useState } from 'react';
import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { ConfigProvider, Spin, Result, Button } from '@arco-design/web-react';
import zhCN from '@arco-design/web-react/es/locale/zh-CN';
import PageLayout from '@/layout/PageLayout';
import { bootstrapSession, useSessionStore } from '@/store/sessionStore';
import { flattenLeaves, filterVisibleRoutes, routes } from '@/routes/routes';

import Dashboard from '@/pages/Dashboard';
import UserManage from '@/pages/system/UserManage';
import RoleManage from '@/pages/system/RoleManage';
import MenuManage from '@/pages/system/MenuManage';
import OrgManage from '@/pages/system/OrgManage';
import DictManage from '@/pages/system/DictManage';
import ConfigManage from '@/pages/system/ConfigManage';
import FileManage from '@/pages/system/FileManage';
import TenantManage from '@/pages/platform/TenantManage';
import AuditLog from '@/pages/audit/AuditLog';

/** 路由守卫：无 permKey 时按 A5 放行；否则校验会话并集 */
function Guarded({ permKey, children }: { permKey?: string; children: React.ReactNode }) {
  const can = useSessionStore((s) => s.can);
  const allowed = permKey ? can(permKey) : true;
  if (!allowed) return <NoPermission />;
  return <>{children}</>;
}

function NoPermission() {
  return (
    <div style={{ padding: 40 }}>
      <Result
        status="403"
        title="403 无权限"
        subTitle="A1 / A15 / A16 / A17：当前履职身份的权限并集不包含该资源所需的 permKey（C10 统一映射）。"
        extra={<Button type="primary" onClick={() => window.location.href = '/dashboard'}>返回工作台</Button>}
      />
    </div>
  );
}

function AppRoutes() {
  const session = useSessionStore((s) => s.session);
  const can = useSessionStore((s) => s.can);

  // 首个可访问页（用于根路径跳转，随履职身份变化）
  const firstPath = flattenLeaves(filterVisibleRoutes(routes, can))[0]?.path ?? '/dashboard';

  const pageOf = (path: string) => {
    switch (path) {
      case '/dashboard': return <Dashboard />;
      case '/system/user': return <Guarded permKey="system:user:list"><UserManage /></Guarded>;
      case '/system/role': return <Guarded permKey="system:role:list"><RoleManage /></Guarded>;
      case '/system/menu': return <Guarded permKey="system:menu:list"><MenuManage /></Guarded>;
      case '/system/org': return <Guarded permKey="system:org:list"><OrgManage /></Guarded>;
      case '/system/dict': return <Guarded permKey="system:dict:list"><DictManage /></Guarded>;
      case '/system/config': return <Guarded permKey="system:config:list"><ConfigManage /></Guarded>;
      case '/system/file': return <Guarded permKey="system:file:list"><FileManage /></Guarded>;
      case '/platform/tenant': return <Guarded permKey="system:tenant:list"><TenantManage /></Guarded>;
      case '/audit/log': return <Guarded permKey="audit:log:list"><AuditLog /></Guarded>;
      default: return <NoPermission />;
    }
  };

  if (!session) return <Spin loading style={{ width: '100%', height: '100vh' }} />;

  return (
    <Routes>
      <Route element={<PageLayout />}>
        <Route path="/" element={<Navigate to={firstPath} replace />} />
        {flattenLeaves(routes).map((r) => (
          <Route key={r.path} path={r.path} element={pageOf(r.path)} />
        ))}
        <Route path="*" element={<Result status="404" title="页面不存在" />} />
      </Route>
    </Routes>
  );
}

export default function App() {
  const [ready, setReady] = useState(false);
  const [bootError, setBootError] = useState<string | null>(null);

  useEffect(() => {
    void bootstrapSession()
      .then(() => setReady(true))
      .catch((e: unknown) => {
        const err = e as { status?: number; axiom?: string; message?: string };
        const detail = err?.message
          ? `（${err.status ?? '?'} ${err.axiom ?? ''} ${err.message}）`
          : '';
        setBootError(`后端不可用或会话初始化失败${detail}，请确认 runtime-service 已启动后重试。`);
      });
  }, []);

  if (bootError) {
    return (
      <div style={{ padding: 40 }}>
        <Result
          status="500"
          title="服务不可用"
          subTitle={bootError}
          extra={<Button type="primary" onClick={() => window.location.reload()}>重试</Button>}
        />
      </div>
    );
  }

  if (!ready) return <Spin loading style={{ width: '100%', height: '100vh' }} />;

  return (
    <ConfigProvider locale={zhCN} size="default">
      <BrowserRouter>
        <AppRoutes />
      </BrowserRouter>
    </ConfigProvider>
  );
}
