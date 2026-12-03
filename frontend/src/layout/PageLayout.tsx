/**
 * 后台布局：侧栏菜单 + 顶栏 + 面包屑 + 内容区。
 * 菜单按当前身份可见权限过滤；顶栏可切换履职身份，切换后权限即时生效。
 */
import { useMemo, useState } from 'react';
import { useLocation, useNavigate, Outlet } from 'react-router-dom';
import {
  Layout, Menu, Breadcrumb, Dropdown, Avatar, Button, Space, Tag, Message,
} from '@arco-design/web-react';
import {
  IconDashboard, IconSettings, IconUser, IconUserGroup, IconMenu,
  IconMindMapping, IconBook, IconStorage, IconFolder,
  IconEye, IconFile, IconDown, IconMenuFold, IconMenuUnfold, IconSwap,
} from '@arco-design/web-react/icon';
import { routes, filterVisibleRoutes, flattenLeaves, type RouteConfig } from '@/routes/routes';
import { useSessionStore } from '@/store/sessionStore';
import type { AdminDuty } from '@/types/ontology';

const Sider = Layout.Sider;
const Header = Layout.Header;
const Content = Layout.Content;

const ICONS: Record<string, React.ReactNode> = {
  IconDashboard: <IconDashboard />, IconSettings: <IconSettings />,
  IconUser: <IconUser />, IconUserGroup: <IconUserGroup />, IconMenu: <IconMenu />,
  IconMindMapping: <IconMindMapping />, IconBook: <IconBook />, IconStorage: <IconStorage />,
  IconFolder: <IconFolder />,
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
    Message.success(`已切换为${DUTY_LABEL[duty]}，可见功能已更新`);
    // 切换后若当前页不在新身份可见范围内，跳到该身份的首个可访问页
    const nextPerms = duty === 'AUDIT_ADMIN'
      ? ['audit:log:list']
      : duty === 'SEC_ADMIN'
        ? ['system:role:list', 'system:menu:list', 'system:dict:list']
        : null;
    if (nextPerms) {
      const first = flattenLeaves(routes).find((r) => r.permKey && nextPerms.includes(r.permKey!));
      navigate(first?.path ?? '/dashboard');
    } else {
      navigate('/dashboard');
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
              aria-label={collapsed ? '展开侧栏' : '收起侧栏'}
            />
            <Breadcrumb>
              {crumbs.map((c) => <Breadcrumb.Item key={c}>{c}</Breadcrumb.Item>)}
            </Breadcrumb>
          </Space>

          <Dropdown
            position="br"
            droplist={
              <Menu onClickMenuItem={(k) => void handleDuty(k as AdminDuty)}>
                {(Object.keys(DUTY_LABEL) as AdminDuty[]).map((d) => (
                  <Menu.Item key={d}>
                    {DUTY_LABEL[d]}
                    {d === (session?.activeDuty ?? 'SYS_ADMIN') && <IconSwap style={{ marginLeft: 8 }} />}
                  </Menu.Item>
                ))}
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
        </Header>

        <Content style={{ padding: 20, background: 'var(--color-fill-1)', overflow: 'auto' }}>
          <Outlet />
        </Content>
      </Layout>
    </Layout>
  );
}
