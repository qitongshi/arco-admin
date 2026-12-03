/** 工作台：运维概览、快速前往、登录信息 */
import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Card, Grid, Statistic, Tag, Space, Descriptions, Divider, List } from '@arco-design/web-react';
import { IconUser, IconUserGroup, IconMenu, IconBook, IconFile, IconRight } from '@arco-design/web-react/icon';
import { PageContainer } from '@/components/PageContainer';
import { queryApi } from '@/api/client';
import { useSessionStore } from '@/store/sessionStore';

const { Row, Col } = Grid;

const DUTY_LABEL: Record<string, string> = {
  SYS_ADMIN: '系统管理员', SEC_ADMIN: '安全管理员', AUDIT_ADMIN: '审计管理员',
};

const QUICK_LINKS = [
  { path: '/system/user', name: '用户管理', perm: 'system:user:list' },
  { path: '/system/role', name: '角色管理', perm: 'system:role:list' },
  { path: '/system/menu', name: '菜单管理', perm: 'system:menu:list' },
  { path: '/system/org', name: '组织管理', perm: 'system:org:list' },
  { path: '/system/dict', name: '字典管理', perm: 'system:dict:list' },
  { path: '/system/config', name: '系统配置', perm: 'system:config:list' },
  { path: '/system/file', name: '文件管理', perm: 'system:file:list' },
  { path: '/audit/log', name: '操作日志', perm: 'audit:log:list' },
];

interface Counts {
  users: number; roles: number; menus: number; dicts: number; files: number;
}

export default function Dashboard() {
  const navigate = useNavigate();
  const session = useSessionStore((s) => s.session);
  const can = useSessionStore((s) => s.can);
  const [counts, setCounts] = useState<Counts>({ users: 0, roles: 0, menus: 0, dicts: 0, files: 0 });

  useEffect(() => {
    void Promise.all([
      queryApi.users(), queryApi.roles(), queryApi.menus(), queryApi.files(),
    ]).then(([u, r, m, f]) => {
      setCounts({ users: u.length, roles: r.length, menus: m.length, dicts: 10, files: f.length });
    });
  }, []);

  const stats = [
    { label: '用户', value: counts.users, icon: <IconUser />, color: '#00B42A' },
    { label: '角色', value: counts.roles, icon: <IconUserGroup />, color: '#722ED1' },
    { label: '菜单', value: counts.menus, icon: <IconMenu />, color: '#FF7D00' },
    { label: '字典类型', value: counts.dicts, icon: <IconBook />, color: '#14C9C9' },
    { label: '文件', value: counts.files, icon: <IconFile />, color: '#F53F3F' },
  ];

  const links = QUICK_LINKS.filter((l) => can(l.perm));

  return (
    <PageContainer
      title="工作台"
      subtitle={`${session?.nickname ?? ''}，欢迎回来。这里是当前系统的概览与常用操作。`}
    >
      <Row gutter={16}>
        {stats.map((s) => (
          <Col key={s.label} span={4} xs={12} sm={8} md={4}>
            <Card bordered={false} style={{ background: 'var(--color-fill-1)' }}>
              <Space size={12} align="center">
                <div style={{ fontSize: 22, color: s.color }}>{s.icon}</div>
                <Statistic title={s.label} value={s.value} />
              </Space>
            </Card>
          </Col>
        ))}
      </Row>

      <Divider />

      <Row gutter={16}>
        <Col span={12}>
          <Card title="快速前往" bordered={false}>
            <List
              grid={{ sm: 12, md: 8, lg: 12 }}
              dataSource={links}
              render={(l: typeof links[number]) => (
                <List.Item key={l.path}>
                  <a onClick={() => navigate(l.path)} style={{ cursor: 'pointer', display: 'flex', alignItems: 'center', gap: 6 }}>
                    {l.name} <IconRight />
                  </a>
                </List.Item>
              )}
            />
          </Card>
        </Col>
        <Col span={12}>
          <Card title="当前登录信息" bordered={false}>
            <Descriptions
              column={1}
              data={[
                { label: '姓名', value: session?.nickname ?? '—' },
                { label: '登录账号', value: session?.username ?? '—' },
                { label: '当前身份', value: <Tag color="arcoblue">{DUTY_LABEL[session?.activeDuty ?? ''] ?? '—'}</Tag> },
                { label: '可用功能', value: `${links.length} 项` },
              ]}
            />
            <p style={{ color: 'var(--color-text-3)', fontSize: 12, marginTop: 8 }}>
              需要查看操作日志时，在右上角切换为审计管理员即可。
            </p>
          </Card>
        </Col>
      </Row>
    </PageContainer>
  );
}
