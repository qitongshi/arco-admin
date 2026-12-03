/**
 * 后台布局：深墨侧栏 + 顶栏 + 面包屑 + 内容区。
 * 菜单按当前身份可见权限过滤；顶栏可切换履职身份，切换后权限即时生效。
 */
import { useMemo, useState } from 'react';
import { useLocation, useNavigate, Outlet } from 'react-router-dom';
import { Layout, Menu, Dropdown, Avatar, Button, Space, Tag, Message } from '@arco-design/web-react';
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
const DUTY_CLASS: Record<AdminDuty, string> = {
  SYS_ADMIN: 'duty-sys', SEC_ADMIN: 'duty-sec', AUDIT_ADMIN: 'duty-audit',
};
const DUTY_COLOR: Record<AdminDuty, string> = {
  SYS_ADMIN: '#2B3A67', SEC_ADMIN: '#1F7A6B', AUDIT_ADMIN: '#A24B33',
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

  const currentDuty = session?.activeDuty ?? 'SYS_ADMIN';

  return (
    <Layout style={{ minHeight: '100vh' }}>
      <Sider
        className="admin-sider"
        collapsed={collapsed}
        onCollapse={setCollapsed}
        width={216}
        trigger={null}
      >
        <div className="brand-lockup" title="通用后台管理">
          <span className="brand-mark" aria-hidden="true"><i /><i /><i /><i /></span>
          {!collapsed && (
            <span className="brand-text">
              <strong>通用后台</strong>
              <span>admin console</span>
            </span>
          )}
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
        <Header className="admin-header">
          <Space size={4}>
            <Button
              size="mini" type="text"
              icon={collapsed ? <IconMenuUnfold /> : <IconMenuFold />}
              onClick={() => setCollapsed((v) => !v)}
              aria-label={collapsed ? '展开侧栏' : '收起侧栏'}
            />
            <nav aria-label="面包屑">
              {crumbs.map((c, i) => (
                <span key={c}>
                  {i > 0 && <span className="crumb-sep">/</span>}
                  <span className={i === crumbs.length - 1 ? 'crumb-current' : ''}>{c}</span>
                </span>
              ))}
            </nav>
          </Space>

          <Dropdown
            position="br"
            droplist={
              <Menu onClickMenuItem={(k) => void handleDuty(k as AdminDuty)}>
                {(Object.keys(DUTY_LABEL) as AdminDuty[]).map((d) => (
                  <Menu.Item key={d}>
                    <span className={`duty-dot ${DUTY_CLASS[d]}`} style={{ marginRight: 10 }} />
                    {DUTY_LABEL[d]}
                    {d === currentDuty && <IconSwap style={{ marginLeft: 8, opacity: 0.5 }} />}
                  </Menu.Item>
                ))}
              </Menu>
            }
          >
            <Space size={10} style={{ cursor: 'pointer' }}>
              <Avatar size={30} style={{ backgroundColor: DUTY_COLOR[currentDuty] }}>
                {session?.nickname?.slice(0, 1) ?? 'U'}
              </Avatar>
              <span>{session?.nickname ?? '未登录'}</span>
              <Tag size="small" style={{
                color: DUTY_COLOR[currentDuty],
                background: `${DUTY_COLOR[currentDuty]}14`,
                borderColor: `${DUTY_COLOR[currentDuty]}33`,
              }}>
                {DUTY_LABEL[currentDuty]}
              </Tag>
              <IconDown />
            </Space>
          </Dropdown>
        </Header>

        <Content className="admin-content">
          <Outlet />
        </Content>
      </Layout>
    </Layout>
  );
}
