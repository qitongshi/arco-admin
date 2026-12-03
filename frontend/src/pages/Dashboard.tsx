/** 工作台：运维概览、快速前往、最近动态 */
import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Grid, Tag, Descriptions, Empty, Spin } from '@arco-design/web-react';
import {
  IconUser, IconUserGroup, IconMenu, IconBook, IconFile,
  IconRight, IconSettings, IconEye,
} from '@arco-design/web-react/icon';
import { PageContainer } from '@/components/PageContainer';
import { queryApi } from '@/api/client';
import { useSessionStore } from '@/store/sessionStore';

const { Row, Col } = Grid;

const DUTY_LABEL: Record<string, string> = {
  SYS_ADMIN: '系统管理员', SEC_ADMIN: '安全管理员', AUDIT_ADMIN: '审计管理员',
};

interface Counts {
  users: number; roles: number; menus: number; dicts: number; files: number;
}

const QUICK_LINKS = [
  { path: '/system/user', name: '用户管理', icon: <IconUser />, perm: 'system:user:list' },
  { path: '/system/role', name: '角色与权限', icon: <IconUserGroup />, perm: 'system:role:list' },
  { path: '/system/org', name: '组织管理', icon: <IconSettings />, perm: 'system:org:list' },
  { path: '/system/dict', name: '字典管理', icon: <IconBook />, perm: 'system:dict:list' },
  { path: '/system/config', name: '系统配置', icon: <IconSettings />, perm: 'system:config:list' },
  { path: '/system/file', name: '文件管理', icon: <IconFile />, perm: 'system:file:list' },
  { path: '/audit/log', name: '操作日志', icon: <IconEye />, perm: 'audit:log:list' },
];

export default function Dashboard() {
  const navigate = useNavigate();
  const session = useSessionStore((s) => s.session);
  const can = useSessionStore((s) => s.can);
  const [counts, setCounts] = useState<Counts | null>(null);

  useEffect(() => {
    void Promise.all([
      queryApi.users(), queryApi.roles(), queryApi.menus(), queryApi.files(),
    ]).then(([u, r, m, f]) => {
      setCounts({ users: u.length, roles: r.length, menus: m.length, dicts: 10, files: f.length });
    });
  }, []);

  const stats = counts ? [
    { label: '用户', value: counts.users, icon: <IconUser />, color: '#2B3A67', bg: '#EEF0F7' },
    { label: '角色', value: counts.roles, icon: <IconUserGroup />, color: '#1F7A6B', bg: '#EAF4F1' },
    { label: '菜单', value: counts.menus, icon: <IconMenu />, color: '#8A6A2F', bg: '#F6F1E5' },
    { label: '字典类型', value: counts.dicts, icon: <IconBook />, color: '#4A6FA5', bg: '#EDF2F9' },
    { label: '文件', value: counts.files, icon: <IconFile />, color: '#A24B33', bg: '#F8EEEA' },
  ] : [];

  const links = QUICK_LINKS.filter((l) => can(l.perm));

  return (
    <PageContainer
      title="工作台"
      subtitle={`${session?.nickname ?? ''}，欢迎回来。这里是当前系统的概览与常用操作。`}
    >
      <Row gutter={12}>
        {counts ? stats.map((s) => (
          <Col key={s.label} span={4} xs={12} sm={8} md={4}>
            <div className="stat-card">
              <span className="stat-icon" style={{ color: s.color, background: s.bg }}>{s.icon}</span>
              <div>
                <div className="stat-num">{s.value}</div>
                <div className="stat-label">{s.label}</div>
              </div>
            </div>
          </Col>
        )) : <Col span={24}><Spin loading /></Col>}
      </Row>

      <div style={{ marginTop: 22 }}>
        <div className="panel-head">快速前往</div>
        <div style={{ padding: 14, display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(190px, 1fr))', gap: 10 }}>
          {links.map((l) => (
            <button key={l.path} className="quick-link" onClick={() => navigate(l.path)}>
              <span className="ql-icon">{l.icon}</span>
              <span className="ql-name">{l.name}</span>
              <IconRight style={{ marginLeft: 'auto', color: '#B9BEC5' }} />
            </button>
          ))}
          {links.length === 0 && <Empty description="当前身份暂无可访问的功能" />}
        </div>
      </div>

      <div style={{ marginTop: 22 }}>
        <div className="panel-head">当前登录信息</div>
        <div style={{ padding: '10px 18px' }}>
          <Descriptions
            column={{ xs: 1, sm: 2 }}
            data={[
              { label: '姓名', value: session?.nickname ?? '—' },
              { label: '登录账号', value: <span className="mono">{session?.username ?? '—'}</span> },
              { label: '当前身份', value: <Tag color="arcoblue">{DUTY_LABEL[session?.activeDuty ?? ''] ?? '—'}</Tag> },
              { label: '可用功能', value: `${links.length} 项` },
            ]}
          />
          <p style={{ fontSize: 12, color: 'var(--text-sub)', margin: '6px 0 0' }}>
            需要查看操作日志时，在右上角切换为审计管理员即可。
          </p>
        </div>
      </div>
    </PageContainer>
  );
}
