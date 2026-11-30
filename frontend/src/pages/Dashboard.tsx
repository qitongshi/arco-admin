/** 工作台：展示本体驱动设计的项目概览与当前会话权限 */
import { useEffect, useState } from 'react';
import { Card, Grid, Statistic, Typography, Tag, Space, Descriptions, Divider, List } from '@arco-design/web-react';
import { IconUser, IconUserGroup, IconMenu, IconHome, IconBook, IconFile, IconSettings } from '@arco-design/web-react/icon';
import { PageContainer } from '@/components/PageContainer';
import { queryApi } from '@/api/client';
import { useSessionStore } from '@/store/sessionStore';

const { Row, Col } = Grid;
const { Title, Paragraph, Text } = Typography;

interface Counts {
  users: number; roles: number; menus: number; tenants: number; dicts: number; files: number;
}

export default function Dashboard() {
  const session = useSessionStore((s) => s.session);
  const can = useSessionStore((s) => s.can);
  const [counts, setCounts] = useState<Counts>({ users: 0, roles: 0, menus: 0, tenants: 0, dicts: 0, files: 0 });

  useEffect(() => {
    void Promise.all([
      queryApi.users(), queryApi.roles(), queryApi.menus(),
      queryApi.tenants(), queryApi.systemConfigs(), queryApi.files(),
    ]).then(([u, r, m, t, , f]) => {
      setCounts({ users: u.length, roles: r.length, menus: m.length, tenants: t.length, dicts: 10, files: f.length });
    });
  }, []);

  const stats = [
    { label: '租户', value: counts.tenants, icon: <IconHome />, color: '#165DFF' },
    { label: '用户', value: counts.users, icon: <IconUser />, color: '#00B42A' },
    { label: '角色', value: counts.roles, icon: <IconUserGroup />, color: '#722ED1' },
    { label: '菜单', value: counts.menus, icon: <IconMenu />, color: '#FF7D00' },
    { label: '字典类型', value: counts.dicts, icon: <IconBook />, color: '#14C9C9' },
    { label: '文件', value: counts.files, icon: <IconFile />, color: '#F53F3F' },
  ];

  return (
    <PageContainer
      title="工作台"
      subtitle="Ontology-Driven DDD · 通用后台管理系统"
      axiomNote="本系统以领域本体为唯一语义标准，前端类型、页面字段与权限标识均派生自本体 V2.8（A1~A23）。当前为 Step 5 首版界面，数据来自可替换的演示适配层。"
    >
      <Row gutter={16}>
        {stats.map((s) => (
          <Col key={s.label} span={4}>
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
          <Card title="当前会话" bordered={false}>
            <Descriptions
              column={1}
              data={[
                { label: '用户', value: `${session?.nickname}（${session?.username}）` },
                { label: '履职身份', value: <Tag color="arcoblue">{session?.activeDuty}</Tag> },
                { label: '履职域', value: <Tag color="purple">{session?.dutyScope}</Tag> },
                { label: '活动租户', value: session?.activeTenantId },
                { label: '权限版本', value: `v${session?.permVersion}（A14 每次请求复核）` },
                { label: '权限标识数', value: `${session?.permKeys.length} 项（来自服务端会话态，非 token）` },
              ]}
            />
          </Card>
        </Col>
        <Col span={12}>
          <Card title="设计主线" bordered={false}>
            <Title heading={6}>本体 → DDD 建模 → 代码</Title>
            <Paragraph>
              <Text>Step 1</Text> 领域本体 V2.8（A1~A23） ·
              <Text>Step 2</Text> 8 限界上下文 ·
              <Text>Step 3</Text> 领域层纯 Java 实现 ·
              <Text>Step 4</Text> 基础设施（待实现） ·
              <Text>Step 5</Text> 前端界面（本版）
            </Paragraph>
            <Divider />
            <Title heading={6}>三权分立（A4-1 / A16）</Title>
            <Space wrap>
              <Tag color="green">SYS_ADMIN 系统管理员</Tag>
              <Tag color="orange">SEC_ADMIN 安全管理员</Tag>
              <Tag color="magenta">AUDIT_ADMIN 审计管理员</Tag>
            </Space>
            <Paragraph style={{ marginTop: 8 }} type="secondary">
              可在右上角切换履职身份，体验 A5 权限派生与 A17 审计独占读。
            </Paragraph>
          </Card>
        </Col>
      </Row>

      <Divider />
      <Card title="当前会话可见的功能权限（A5：按 permKey 并集派生）" bordered={false}>
        <List
          grid={{ sm: 12, md: 8, lg: 6 }}
          dataSource={session?.permKeys ?? []}
          render={(k: string) => (
            <List.Item key={k}>
              <Tag color={can(k) ? 'arcoblue' : 'gray'}>{k}</Tag>
            </List.Item>
          )}
        />
        {!session?.permKeys.includes('audit:log:list') && (
          <Paragraph type="secondary" style={{ marginTop: 12 }}>
            <IconSettings /> 当前履职身份不含审计日志读权限（A17），审计中心菜单已按权限派生规则自动隐藏。
          </Paragraph>
        )}
      </Card>
    </PageContainer>
  );
}
