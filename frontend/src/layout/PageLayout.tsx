/**
 * Arco Admin Pro 布局：Sider 菜单 + Header + 面包屑 + Content
 * 菜单可见性由 A5 权限派生；Header 支持切换履职身份（A16 换发会话）。
 */
import { useMemo, useState } from 'react';
import { useLocation, useNavigate, Outlet } from 'react-router-dom';
import {
  Layout, Menu, Breadcrumb, Dropdown, Avatar, Button, Space, Tag, Message,
} from '@arco-design/web-react';
import {
  IconDashboard, IconSettings, IconUser, IconUserGroup, IconMenu,
  IconMindMapping, IconBook, IconStorage, IconFolder, IconApps, IconHome,
  IconEye, IconFile, IconDown, IconMenuFold, IconMenuUnfold, IconSwap,
} from '@arco-design/web-react/icon';
import { routes, filterVisibleRoutes, flattenLeaves, type RouteConfig } from '@/routes/routes';
import { useSessionStore } from '@/store/sessionStore';
import type { AdminDuty } from '@/mock/database';

const Sider = Layout.Sider;
const Header = Layout.Header;
const Content = Layout.Content;

const ICONS: Record<string, React.ReactNode> = {
  IconDashboard: <IconDashboard />, IconSettings: <IconSettings />,
  IconUser: <IconUser />, IconUserGroup: <IconUserGroup />, IconMenu: <IconMenu />,
  IconMindMapping: <IconMindMapping />, IconBook: <IconBook />, IconStorage: <IconStorage />,
  IconFolder: <IconFolder />, IconApps: <IconApps />, IconHome: <IconHome />,
  IconEye: <IconEye />, IconFile: <IconFile />,
};

const DUTY_LABEL: Record<AdminDuty, string> = {
  SYS_ADMIN: '系统管理员', SEC_ADMIN: '安全管理员', AUDIT_ADMIN: '审计管理员',
};

function renderMenu(config: RouteConfig[]) {
  return config.map((r) => {
    if (r.children) {
      return (
        <Menu.SubMenu key={r.path} title={<span>{r.icon && ICONS[r.icon]}{r.name}</span>}>
          {renderMenu(r.children)}
        </Menu.SubMenu>
      );
    }
    return (
      <Menu.Item key={r.path}>
        {r.icon && ICONS[r.icon]}{r.name}
      </Menu.Item>
    );
  });
}

export default function PageLayout() {
  const location = useLocation();
  const navigate = useNavigate();
  const [collapsed, setCollapsed] = useState(false);

  const session = useSessionStore((s) => s.session);
  const can = useSessionStore((s) => s.can);
  const switchDuty = useSessionStore((s) => s.switchDuty);

  const visible = useMemo(() => filterVisibleRoutes(routes, can), [session, can]);
  const leaves = useMemo(() => flattenLeaves(visible), [visible]);

  // 面包屑：按 path 前缀找出所属目录 + 当前页
  const crumbs = useMemo(() => {
    const leaf = leaves.find((l) => l.path === location.pathname);
    if (!leaf) return ['工作台'];
    const parent = visible.find((g) => g.children?.some((c) => c.path === leaf.path));
    return parent ? [parent.name, leaf.name] : [leaf.name];
  }, [location.pathname, leaves, visible]);

  const handleDuty = async (duty: AdminDuty) => {
    await switchDuty(duty);
    Message.success(`已切换履职身份：${DUTY_LABEL[duty]}（会话已换发，权限即时生效）`);
    // A14：权限撤销零延迟。若当前页在新会话下不可见，跳到第一个可访问页
    const nextPerms = duty === 'AUDIT_ADMIN'
      ? ['audit:log:list']
      : duty === 'SEC_ADMIN'
        ? ['system:role:list', 'system:menu:list', 'system:dict:list']
        : leaves.map((l) => l.path);
    if (duty === 'AUDIT_ADMIN' || duty === 'SEC_ADMIN') {
      const first = flattenLeaves(routes).find((r) => r.permKey && nextPerms.includes(r.permKey!));
      navigate(first?.path ?? '/dashboard');
    }
  };

  return (
    <Layout style={{ minHeight: '100vh' }}>
      <Sider
        collapsed={collapsed}
        onCollapse={setCollapsed}
        width={220}
        style={{ background: '#fff', borderRight: '1px solid var(--color-border-2)' }}
        trigger={null}
      >
        <div style={{
          height: 60, display: 'flex', alignItems: 'center', justifyContent: 'center',
          fontWeight: 700, fontSize: collapsed ? 14 : 16, color: 'var(--color-text-1)',
          borderBottom: '1px solid var(--color-border-2)', whiteSpace: 'nowrap',
        }}>
          {collapsed ? 'OA' : '通用后台管理'}
        </div>
        <div style={{ padding: '8px 12px', fontSize: 12, color: 'var(--color-text-3)' }}>
          Ontology-Driven DDD
        </div>
        <Menu
          selectedKeys={[location.pathname]}
          defaultOpenKeys={visible.filter((r) => r.children).map((r) => r.path)}
          onClickMenuItem={(key) => navigate(key)}
          style={{ borderRight: 'none' }}
        >
          {renderMenu(visible)}
        </Menu>
      </Sider>

      <Layout>
        <Header style={{
          display: 'flex', alignItems: 'center', justifyContent: 'space-between',
          padding: '0 20px', height: 60, background: '#fff',
          borderBottom: '1px solid var(--color-border-2)',
        }}>
          <Space>
            <Button
              size="mini" type="text"
              icon={collapsed ? <IconMenuUnfold /> : <IconMenuFold />}
              onClick={() => setCollapsed((v) => !v)}
            />
            <Breadcrumb>
              {crumbs.map((c) => <Breadcrumb.Item key={c}>{c}</Breadcrumb.Item>)}
            </Breadcrumb>
          </Space>

          <Space size={16}>
            <Tag color="arcoblue">本体 V2.8</Tag>
            {session?.dutyScope === 'PLATFORM' && <Tag color="purple">平台域</Tag>}
            <Dropdown
              position="br"
              droplist={
                <Menu onClickMenuItem={(k) => void handleDuty(k as AdminDuty)}>
                  <Menu.Item key="SYS_ADMIN">系统管理员 <IconSwap style={{ marginLeft: 8 }} /></Menu.Item>
                  <Menu.Item key="SEC_ADMIN">安全管理员 <IconSwap style={{ marginLeft: 8 }} /></Menu.Item>
                  <Menu.Item key="AUDIT_ADMIN">审计管理员 <IconSwap style={{ marginLeft: 8 }} /></Menu.Item>
                </Menu>
              }
            >
              <Space style={{ cursor: 'pointer' }}>
                <Avatar size={28} style={{ backgroundColor: '#165DFF' }}>
                  {session?.nickname?.slice(0, 1) ?? 'U'}
                </Avatar>
                <span>{session?.nickname}</span>
                <Tag size="small">{DUTY_LABEL[session?.activeDuty ?? 'SYS_ADMIN']}</Tag>
                <IconDown />
              </Space>
            </Dropdown>
          </Space>
        </Header>

        <Content style={{ padding: 20, background: 'var(--color-fill-1)', overflow: 'auto' }}>
          <Outlet />
        </Content>
      </Layout>
    </Layout>
  );
}
