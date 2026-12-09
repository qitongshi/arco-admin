/**
 * 后台布局：侧栏菜单 + 顶栏 + 多标签页 + 内容区。
 * 菜单按当前身份可见权限过滤；顶栏可切换履职身份，切换后权限即时生效。
 * 标签页由路由派生：访问过的页面留一个标签，工作台常驻。
 */
import { useEffect, useMemo, useState } from 'react';
import { useLocation, useNavigate, Outlet } from 'react-router-dom';
import {
  Layout, Menu, Breadcrumb, Dropdown, Avatar, Button, Space, Tag, Tabs, Message,
} from '@arco-design/web-react';
import {
  IconDashboard, IconSettings, IconUser, IconUserGroup, IconMenu,
  IconMindMapping, IconBook, IconStorage, IconFolder,
  IconEye, IconFile, IconDown, IconMenuFold, IconMenuUnfold, IconSwap, IconPoweroff,
} from '@arco-design/web-react/icon';
import ArcoLogo from '@/components/ArcoLogo';
import { routes, filterVisibleRoutes, flattenLeaves, type RouteConfig } from '@/routes/routes';
import { useSessionStore } from '@/store/sessionStore';
import { useTabStore } from '@/store/tabStore';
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

/** 全部叶子路由的 path → 配置映射（标签名与面包屑共用） */
const ROUTE_BY_PATH = new Map(flattenLeaves(routes).map((r) => [r.path, r]));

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
  const threeAdminsEnabled = session?.threeAdminsEnabled === true;
  const availableDuties = useSessionStore((s) => s.availableDuties);
  const can = useSessionStore((s) => s.can);
  const switchDuty = useSessionStore((s) => s.switchDuty);
  const logout = useSessionStore((s) => s.logout);
  const tabs = useTabStore((s) => s.tabs);
  const openTab = useTabStore((s) => s.openTab);
  const closeTab = useTabStore((s) => s.closeTab);
  const removeWhere = useTabStore((s) => s.removeWhere);

  const visible = useMemo(() => filterVisibleRoutes(routes, can), [session, can]);
  const leaves = useMemo(() => flattenLeaves(visible), [visible]);

  // 路由变化时登记标签（覆盖菜单点击、快捷入口、浏览器前进后退、直接输入地址）
  // 无权限页面显示 403，但不留下标签
  useEffect(() => {
    const leaf = ROUTE_BY_PATH.get(location.pathname);
    if (!leaf) return;
    if (leaf.permKey && !can(leaf.permKey)) return;
    openTab({ path: leaf.path, name: leaf.name, closable: leaf.path !== '/dashboard' });
  }, [location.pathname, openTab, can]);

  // 面包屑：按 path 前缀找出所属目录 + 当前页
  const crumbs = useMemo(() => {
    const leaf = leaves.find((l) => l.path === location.pathname);
    if (!leaf) return ['工作台'];
    const parent = visible.find((g) => g.children?.some((c) => c.path === leaf.path));
    return parent ? [parent.name, leaf.name] : [leaf.name];
  }, [location.pathname, leaves, visible]);

  const handleDuty = async (duty: AdminDuty) => {
    if (!threeAdminsEnabled) return;
    if (!availableDuties.includes(duty)) {
      Message.warning('当前账号未持有该履职身份，请使用对应账号登录');
      return;
    }
    await switchDuty(duty);
    Message.success(`已切换为${DUTY_LABEL[duty]}，可见功能已更新`);
    // 切换后清理当前身份无权访问的标签（用最新会话判定，避免闭包取旧值）
    const canNow = useSessionStore.getState().can;
    removeWhere((t) => {
      const leaf = ROUTE_BY_PATH.get(t.path);
      return !!leaf?.permKey && !canNow(leaf.permKey);
    });
    // 若当前页不在新身份可见范围内，跳到该身份的首个可访问页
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

  const handleLogout = async () => {
    await logout();
    window.location.assign('/login');
  };

  const handleDeleteTab = (key: string) => {
    const next = closeTab(key);
    if (key === location.pathname && next) navigate(next);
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
          borderBottom: '1px solid var(--color-border-2)', whiteSpace: 'nowrap',
        }}>
          <ArcoLogo size={30} title={collapsed ? '' : '通用后台管理'} />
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
              <Menu onClickMenuItem={(k) => {
                if (k === 'logout') void handleLogout();
                else if (threeAdminsEnabled) void handleDuty(k as AdminDuty);
              }}>
                {threeAdminsEnabled && (Object.keys(DUTY_LABEL) as AdminDuty[]).map((d) => (
                  <Menu.Item key={d}>
                    {DUTY_LABEL[d]}
                    {d === session?.activeDuty && <IconSwap style={{ marginLeft: 8 }} />}
                  </Menu.Item>
                ))}
                {threeAdminsEnabled && (
                  <div role="separator" style={{ height: 1, margin: '4px 0', background: 'var(--color-border-2)' }} />
                )}
                <Menu.Item key="logout">
                  <IconPoweroff style={{ marginRight: 8 }} />退出登录
                </Menu.Item>
              </Menu>
            }
          >
            <Space style={{ cursor: 'pointer' }}>
              <Avatar size={28} style={{ backgroundColor: '#165DFF' }}>
                {session?.nickname?.slice(0, 1) ?? 'U'}
              </Avatar>
              <span>{session?.nickname}</span>
              {threeAdminsEnabled && session?.activeDuty && (
                <Tag size="small">{DUTY_LABEL[session.activeDuty]}</Tag>
              )}
              <IconDown />
            </Space>
          </Dropdown>
        </Header>

        <div className="tab-bar-wrap">
          <Tabs
            className="tab-bar"
            type="card-gutter"
            size="small"
            editable
            showAddButton={false}
            activeTab={location.pathname}
            onChange={(key) => navigate(key)}
            onDeleteTab={handleDeleteTab}
          >
            {tabs.map((t) => (
              <Tabs.TabPane key={t.path} title={t.name} closable={t.closable}>
                <div />
              </Tabs.TabPane>
            ))}
          </Tabs>
        </div>

        <Content style={{
          padding: '0 20px 20px', background: 'var(--color-fill-1)',
          overflow: 'auto', flex: 1, minHeight: 0,
        }}>
          <Outlet />
        </Content>
      </Layout>
    </Layout>
  );
}
