/**
 * 应用入口：登录引导 + 路由表 + 权限守卫 + Arco ConfigProvider。
 * 权限判定以会话 permKeys 为准；未登录由登录页接管，不再展示为空的加载态。
 */
import { useEffect, useState } from 'react';
import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { ConfigProvider, Spin, Result, Button } from '@arco-design/web-react';
import zhCN from '@arco-design/web-react/es/locale/zh-CN';
import PageLayout from '@/layout/PageLayout';
import Login from '@/pages/Login';
import { bootstrapSession, NotAuthenticatedError, useSessionStore } from '@/store/sessionStore';
import { onAuthExpired } from '@/api/client';
import { flattenLeaves, filterVisibleRoutes, routes } from '@/routes/routes';

import Dashboard from '@/pages/Dashboard';
import UserManage from '@/pages/system/UserManage';
import RoleManage from '@/pages/system/RoleManage';
import MenuManage from '@/pages/system/MenuManage';
import OrgManage from '@/pages/system/OrgManage';
import DictManage from '@/pages/system/DictManage';
import ConfigManage from '@/pages/system/ConfigManage';
import FileManage from '@/pages/system/FileManage';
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
        subTitle="当前身份没有访问这个页面的权限。切换到有权限的身份，或返回工作台。"
        extra={<Button type="primary" onClick={() => window.location.href = '/dashboard'}>返回工作台</Button>}
      />
    </div>
  );
}

function AppRoutes() {
  const session = useSessionStore((s) => s.session);
  const can = useSessionStore((s) => s.can);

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
      case '/audit/log': return <Guarded permKey="audit:log:list"><AuditLog /></Guarded>;
      default: return <NoPermission />;
    }
  };

  if (!session) return <Spin loading style={{ width: '100%', height: '100vh' }} />;

  return (
    <Routes>
      <Route element={<PageLayout />}>
        <Route path="/" element={<Navigate to={firstPath} replace />} />
        <Route path="/login" element={<Navigate to={firstPath} replace />} />
        {flattenLeaves(routes).map((r) => (
          <Route key={r.path} path={r.path} element={pageOf(r.path)} />
        ))}
        <Route path="*" element={<Result status="404" title="页面不存在" />} />
      </Route>
    </Routes>
  );
}

function AppBootstrap() {
  const [ready, setReady] = useState(false);
  const [needLogin, setNeedLogin] = useState(false);
  const [sessionExpired, setSessionExpired] = useState(false);
  const [bootError, setBootError] = useState<string | null>(null);

  useEffect(() => onAuthExpired(() => {
    useSessionStore.setState({ session: null, loading: false, availableDuties: [] });
    setSessionExpired(true);
    setNeedLogin(true);
    setBootError(null);
    setReady(false);
  }), []);

  useEffect(() => {
    void bootstrapSession()
      .then(() => setReady(true))
      .catch((e: unknown) => {
        if (e instanceof NotAuthenticatedError) {
          setSessionExpired(e.expired);
          setNeedLogin(true);
          return;
        }
        const err = e as { message?: string; status?: number };
        if (err?.status === 401) {
          setSessionExpired(true);
          setNeedLogin(true);
          return;
        }
        const detail = err?.message ? `：${err.message}` : '';
        setBootError(`服务暂不可用${detail}，请稍后重试。`);
      });
  }, []);

  if (needLogin) {
    return (
      <Login
        expired={sessionExpired}
        onSuccess={() => {
          setSessionExpired(false);
          setNeedLogin(false);
          setReady(true);
        }}
      />
    );
  }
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
  return <AppRoutes />;
}

export default function App() {
  return (
    <ConfigProvider locale={zhCN} size="default">
      <BrowserRouter>
        <AppBootstrap />
      </BrowserRouter>
    </ConfigProvider>
  );
}
