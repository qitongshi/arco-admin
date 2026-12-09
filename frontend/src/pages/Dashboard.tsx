/** 工作台：欢迎概览、资源分布、最近登录与快捷入口 */
import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import dayjs from 'dayjs';
import {
  Card, Grid, Statistic, Tag, Space, Table, Progress, Spin,
} from '@arco-design/web-react';
import {
  IconUser, IconUserGroup, IconMenu, IconFile,
  IconBook, IconSettings, IconCalendar,
} from '@arco-design/web-react/icon';
import { queryApi } from '@/api/client';
import { useSessionStore } from '@/store/sessionStore';
import type { Organization, LoginLog } from '@/types/ontology';

const { Row, Col } = Grid;

const DUTY_LABEL: Record<string, string> = {
  SYS_ADMIN: '系统管理员', SEC_ADMIN: '安全管理员', AUDIT_ADMIN: '审计管理员',
};

const QUICK_LINKS = [
  { path: '/system/user', name: '用户管理', perm: 'system:user:list', icon: <IconUser /> },
  { path: '/system/role', name: '角色管理', perm: 'system:role:list', icon: <IconUserGroup /> },
  { path: '/system/menu', name: '菜单管理', perm: 'system:menu:list', icon: <IconMenu /> },
  { path: '/system/org', name: '组织管理', perm: 'system:org:list', icon: <IconSettings /> },
  { path: '/system/dict', name: '字典管理', perm: 'system:dict:list', icon: <IconBook /> },
  { path: '/system/file', name: '文件管理', perm: 'system:file:list', icon: <IconFile /> },
];

function greeting(): string {
  const h = dayjs().hour();
  if (h < 6) return '夜深了';
  if (h < 12) return '早上好';
  if (h < 14) return '中午好';
  if (h < 18) return '下午好';
  return '晚上好';
}

export default function Dashboard() {
  const navigate = useNavigate();
  const session = useSessionStore((s) => s.session);
  const can = useSessionStore((s) => s.can);
  const [loading, setLoading] = useState(true);
  const [counts, setCounts] = useState({ users: 0, roles: 0, menus: 0, files: 0 });
  const [orgs, setOrgs] = useState<Organization[]>([]);
  const [orgUsers, setOrgUsers] = useState<Record<string, number>>({});
  const [logs, setLogs] = useState<LoginLog[]>([]);

  useEffect(() => {
    void Promise.all([
      queryApi.users().catch(() => []),
      queryApi.roles().catch(() => []),
      queryApi.menus().catch(() => []),
      queryApi.files().catch(() => []),
      queryApi.organizations().catch(() => []),
      queryApi.loginLogs().catch(() => []),
    ]).then(([u, r, m, f, o, l]) => {
      setCounts({ users: u.length, roles: r.length, menus: m.length, files: f.length });
      setOrgs(o);
      const byOrg: Record<string, number> = {};
      u.forEach((x) => { byOrg[x.orgId] = (byOrg[x.orgId] ?? 0) + 1; });
      setOrgUsers(byOrg);
      setLogs([...l].sort((a, b) => b.occurredAt.localeCompare(a.occurredAt)).slice(0, 5));
      setLoading(false);
    });
  }, []);

  const links = QUICK_LINKS.filter((l) => can(l.perm));
  const metrics = [
    { label: '用户', value: counts.users, icon: <IconUser />, color: '#165DFF' },
    { label: '角色', value: counts.roles, icon: <IconUserGroup />, color: '#722ED1' },
    { label: '菜单', value: counts.menus, icon: <IconMenu />, color: '#14C9C9' },
    { label: '文件', value: counts.files, icon: <IconFile />, color: '#FF7D00' },
  ];
  const threeAdminsEnabled = session?.threeAdminsEnabled === true;
  const duty = threeAdminsEnabled ? (DUTY_LABEL[session?.activeDuty ?? ''] ?? '—') : '';

  const columns = [
    { title: '#', dataIndex: 'index', width: 44, render: (_: unknown, __: LoginLog, i: number) => <span style={{ color: 'var(--color-text-3)' }}>{i + 1}</span> },
    { title: '账号', dataIndex: 'username' },
    { title: '身份', dataIndex: 'activeDuty', render: (v: string) => DUTY_LABEL[v] ?? v },
    { title: '来源', dataIndex: 'location' },
    {
      title: '结果', dataIndex: 'resultStatus',
      render: (v: string) => <Tag color={v === 'SUCCESS' ? 'green' : 'red'} size="small">{v === 'SUCCESS' ? '成功' : '失败'}</Tag>,
    },
    {
      title: '时间', dataIndex: 'occurredAt', width: 110,
      render: (v: string) => dayjs(v).format('MM-DD HH:mm'),
    },
  ].filter((c) => threeAdminsEnabled || c.title !== '身份');

  return (
    <Spin loading={loading} style={{ width: '100%' }}>
      <Card bordered={false} style={{ borderRadius: 6, marginBottom: 16 }} bodyStyle={{ padding: 24 }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', flexWrap: 'wrap', gap: 8 }}>
          <div>
            <Space align="center" size={12}>
              <span style={{ fontSize: 22, fontWeight: 600 }}>{greeting()}，{session?.nickname ?? ''}</span>
              {threeAdminsEnabled && <Tag color="arcoblue">{duty}</Tag>}
            </Space>
            <div style={{ color: 'var(--color-text-3)', fontSize: 13, marginTop: 6 }}>
              {dayjs().format('YYYY年M月D日')} 星期{'日一二三四五六'[dayjs().day()]} · 以下是系统当前的运行情况
            </div>
          </div>
          <div style={{ color: 'var(--color-text-3)', fontSize: 13 }}>
            <IconCalendar style={{ marginRight: 6 }} />上次登录 {logs[0]?.occurredAt ?? '—'}
          </div>
        </div>
        <Row gutter={16} style={{ marginTop: 20 }}>
          {metrics.map((s) => (
            <Col key={s.label} span={6} xs={12} md={6}>
              <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
                <div style={{ width: 44, height: 44, borderRadius: '50%', background: 'var(--color-fill-1)', display: 'flex', alignItems: 'center', justifyContent: 'center', fontSize: 20, color: s.color }}>
                  {s.icon}
                </div>
                <Statistic title={s.label} value={s.value} style={{ color: 'var(--color-text-1)' }} />
              </div>
            </Col>
          ))}
        </Row>
      </Card>

      <Row gutter={16}>
        <Col span={16} xs={24} md={16}>
          <Card bordered={false} style={{ borderRadius: 6 }} title="组织人员分布" extra={<span style={{ color: 'var(--color-text-3)', fontSize: 12 }}>共 {orgs.length} 个组织</span>}>
            <Space direction="vertical" size={14} style={{ width: '100%' }}>
              {orgs.map((o) => {
                const n = orgUsers[o.orgId] ?? 0;
                const pct = counts.users ? Math.round((n / counts.users) * 100) : 0;
                return (
                  <div key={o.orgId} style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
                    <span style={{ width: 110, flexShrink: 0, fontSize: 13, color: 'var(--color-text-2)', overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{o.orgName}</span>
                    <Progress percent={pct} showText={false} color="#165DFF" style={{ flex: 1 }} />
                    <span style={{ width: 48, textAlign: 'right', fontSize: 13, color: 'var(--color-text-2)' }}>{n} 人</span>
                    {o.effectiveStatus === 'DISABLED' && <Tag size="small" color="gray">已停用</Tag>}
                  </div>
                );
              })}
              {!orgs.length && <div style={{ color: 'var(--color-text-3)', fontSize: 13 }}>暂无组织数据</div>}
            </Space>
          </Card>

          <Card bordered={false} style={{ borderRadius: 6, marginTop: 16 }} title="最近登录" extra={<a onClick={() => navigate('/system/user')} style={{ cursor: 'pointer', fontSize: 13 }}>查看用户 →</a>}>
            <Table columns={columns} data={logs} pagination={false} size="small" rowKey="logId" noDataElement={<div style={{ color: 'var(--color-text-3)', padding: 24, textAlign: 'center' }}>暂无登录记录</div>} />
          </Card>
        </Col>

        <Col span={8} xs={24} md={8}>
          <Card bordered={false} style={{ borderRadius: 6 }} title="快捷入口">
            <Row gutter={[8, 16]}>
              {links.map((l) => (
                <Col span={8} key={l.path}>
                  <div onClick={() => navigate(l.path)} style={{ cursor: 'pointer', textAlign: 'center', padding: '8px 0' }}>
                    <div style={{ width: 40, height: 40, margin: '0 auto 6px', borderRadius: 8, background: 'var(--color-fill-1)', display: 'flex', alignItems: 'center', justifyContent: 'center', fontSize: 18, color: 'var(--color-text-2)' }}>
                      {l.icon}
                    </div>
                    <span style={{ fontSize: 12, color: 'var(--color-text-2)' }}>{l.name}</span>
                  </div>
                </Col>
              ))}
            </Row>
            {!links.length && <div style={{ color: 'var(--color-text-3)', fontSize: 13, padding: 16, textAlign: 'center' }}>当前身份暂无可用入口</div>}
          </Card>

          <Card bordered={false} style={{ borderRadius: 6, marginTop: 16 }} title="账号信息">
            <div style={{ display: 'flex', flexDirection: 'column', gap: 12, fontSize: 13 }}>
              <div style={{ display: 'flex', justifyContent: 'space-between' }}><span style={{ color: 'var(--color-text-3)' }}>姓名</span><span>{session?.nickname ?? '—'}</span></div>
              <div style={{ display: 'flex', justifyContent: 'space-between' }}><span style={{ color: 'var(--color-text-3)' }}>登录账号</span><span>{session?.username ?? '—'}</span></div>
              {threeAdminsEnabled && (
                <div style={{ display: 'flex', justifyContent: 'space-between' }}><span style={{ color: 'var(--color-text-3)' }}>当前身份</span><Tag color="arcoblue" size="small">{duty}</Tag></div>
              )}
              <div style={{ display: 'flex', justifyContent: 'space-between' }}><span style={{ color: 'var(--color-text-3)' }}>可用功能</span><span>{links.length} 项</span></div>
            </div>
          </Card>
        </Col>
      </Row>
    </Spin>
  );
}
