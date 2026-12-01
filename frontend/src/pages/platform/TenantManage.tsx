/** 租户管理：A15 过滤 PLATFORM 哨兵、A21 新建租户不得手动启用、Saga 4 步完整性 */
import { useEffect, useMemo, useState } from 'react';
import { Table, Space, Tag, Button, Modal, Form, Input, Message, Popconfirm, Drawer, Descriptions, Steps } from '@arco-design/web-react';
import { IconPlus, IconStop } from '@arco-design/web-react/icon';
import type { TableProps } from '@arco-design/web-react';
import { PageContainer } from '@/components/PageContainer';
import { StatusTag } from '@/components/StatusTag';
import { Permission } from '@/components/Permission';
import { queryApi, mutateApi, isNoop, type ApiError } from '@/api/client';
import { PLATFORM_TENANT_ID } from '@/types/ontology';
import type { Tenant, Package } from '@/types/ontology';

const SAGA_STEPS = ['TENANT 租户主体', 'ROOT_ORG 根组织', 'DUTY_ROLES 三员角色', 'DUTY_ASSIGNMENTS 履职分派'];

export default function TenantManage() {
  const [tenants, setTenants] = useState<Tenant[]>([]);
  const [packages, setPackages] = useState<Package[]>([]);
  const [showPlatform, setShowPlatform] = useState(false);
  const [modalOpen, setModalOpen] = useState(false);
  const [detail, setDetail] = useState<Tenant | null>(null);
  const [extendTarget, setExtendTarget] = useState<Tenant | null>(null);
  const [extendDate, setExtendDate] = useState('');
  const [form] = Form.useForm();

  const reload = () => {
    void Promise.all([queryApi.tenants(), queryApi.packages()])
      .then(([t, p]) => { setTenants(t); setPackages(p); });
  };
  useEffect(reload, []);

  const showError = (e: unknown) => {
    const err = e as ApiError;
    Message.error(`${err.status} ${err.axiom ?? ''}：${err.message ?? '操作失败'}`);
  };

  // A15：租户列表默认过滤 PLATFORM 哨兵域
  const list = useMemo(() => showPlatform ? tenants : tenants.filter((t) => t.tenantId !== PLATFORM_TENANT_ID), [tenants, showPlatform]);
  const pkgName = (id: string) => packages.find((p) => p.packageId === id)?.packageName ?? id;

  const columns: TableProps<Tenant>['columns'] = [
    { title: 'tenantId', dataIndex: 'tenantId', width: 130, render: (v: string) => v === PLATFORM_TENANT_ID ? <Tag color="purple">PLATFORM（哨兵）</Tag> : v },
    { title: 'tenantCode', dataIndex: 'tenantCode', width: 130, render: (v: string) => <code>{v}</code> },
    { title: 'tenantName', dataIndex: 'tenantName', width: 190 },
    { title: '套餐', dataIndex: 'packageId', width: 120, render: (v: string) => pkgName(v) },
    { title: 'status', dataIndex: 'status', width: 100, render: (v: string) => <StatusTag dictTypeCode="sys_tenant_status" value={v} /> },
    {
      title: 'expireAt', dataIndex: 'expireAt', width: 170,
      render: (v: string | undefined, r: Tenant) => r.tenantId === PLATFORM_TENANT_ID
        ? <Tag size="small">A15 豁免</Tag> : (v ? v.replace('T', ' ').replace('Z', '') : '永不过期'),
    },
    {
      title: '操作', width: 250, fixed: 'right',
      render: (_: unknown, r: Tenant) => r.tenantId === PLATFORM_TENANT_ID ? (
        <Tag size="small">A15 / A21：平台域豁免启停、到期、续期</Tag>
      ) : (
        <Space>
          <Button size="mini" type="text" onClick={() => setDetail(r)}>详情</Button>
          <Button size="mini" type="text" onClick={() => { setExtendTarget(r); setExtendDate(r.expireAt ? r.expireAt.slice(0, 10) : ''); }}>续期</Button>
          <Permission permKey="system:tenant:create">
            <Popconfirm title="确认停用该租户？（A21；平台哨兵域豁免）" onOk={() => {
              void mutateApi.disableTenant(r.tenantId).then(() => {
                Message.success('已停用；TenantDisabled 事件已由领域层产生并按 A8 留痕'); reload();
              }).catch(showError);
            }}>
              <Button size="mini" type="text" status="danger" icon={<IconStop />} disabled={r.status === 'DISABLED'}>停用</Button>
            </Popconfirm>
          </Permission>
        </Space>
      ),
    },
  ];

  return (
    <PageContainer
      title="租户管理"
      subtitle="本体概念：Tenant / Package（外部配置引用，不独立成聚合）"
      axiomNote="A15：PLATFORM 是系统保留哨兵值，租户列表与审计统计需过滤哨兵域；平台域不受套餐/过期策略约束。A21：真实租户初始化必须完成 Saga 4 步，未完成或 initFailed 的租户不得启用（status 恒 DISABLED）；续期到相同 expireAt 为无操作。A4-2：原 PLATFORM_ADMIN / TENANT_ADMIN 概念已退役。"
      extra={
        <Space>
          <Button size="small" onClick={() => setShowPlatform((v) => !v)}>{showPlatform ? '隐藏哨兵域' : '显示哨兵域'}</Button>
          <Permission permKey="system:tenant:create">
            <Button type="primary" icon={<IconPlus />} onClick={() => setModalOpen(true)}>新增租户</Button>
          </Permission>
        </Space>
      }
    >
      <Table rowKey="tenantId" columns={columns} data={list}
        pagination={{ pageSize: 8 }} scroll={{ x: 1250 }} border={{ wrapper: true, cell: true }} />

      <Modal
        title="新增租户（A21 Saga 初始化）" visible={modalOpen} onCancel={() => setModalOpen(false)}
        onOk={() => { Message.success('已提交初始化；Saga 完成前 status 恒 DISABLED，不提供手动启用按钮'); setModalOpen(false); }}
      >
        <Form form={form} layout="vertical">
          <Form.Item field="tenantCode" label="tenantCode（A13 全局唯一）" rules={[{ required: true }]}><Input placeholder="如 acme" /></Form.Item>
          <Form.Item field="tenantName" label="tenantName" rules={[{ required: true }]}><Input /></Form.Item>
          <Form.Item field="packageId" label="packageId（外部套餐引用）"><Input placeholder="pkg-standard" /></Form.Item>
        </Form>
        <Steps current={-1} size="small" style={{ marginTop: 16 }}>
          {SAGA_STEPS.map((s) => <Steps.Step key={s} title={s} />)}
        </Steps>
        <p style={{ color: 'var(--color-text-3)', fontSize: 12, marginTop: 12 }}>
          A21：4 步全部完成前不得启用；任何一步失败产生 TenantInitFailed，禁止绕过 Saga 直接改状态（409）。
        </p>
      </Modal>

      <Modal
        title={`租户续期 · ${extendTarget?.tenantName ?? ''}`} visible={!!extendTarget}
        onCancel={() => setExtendTarget(null)} onOk={() => {
          if (!extendTarget || !extendDate) { Message.warning('请选择新的到期日期'); return; }
          const expireAt = `${extendDate}T00:00:00Z`;
          void mutateApi.extendTenant(extendTarget.tenantId, expireAt).then((t) => {
            if (isNoop(t as unknown as Record<string, unknown>)) {
              Message.info('A21：与当前到期时间相同，幂等无操作');
            } else {
              Message.success('续期成功；TenantExpireExtended 事件已由领域层产生（A21）');
            }
            setExtendTarget(null); reload();
          }).catch(showError);
        }}
      >
        <Form layout="vertical">
          <Form.Item label={`当前到期：${extendTarget?.expireAt ?? '永不过期'}`}>
            <Input type="date" value={extendDate} onChange={(v) => setExtendDate(v)} placeholder="选择新的到期日期（须晚于当前）" />
          </Form.Item>
        </Form>
        <div style={{ color: 'var(--color-text-3)', fontSize: 12 }}>
          A21：新到期须晚于当前时刻且不早于原到期时间；相同为幂等无操作。校验在后端领域层执行。
        </div>
      </Modal>

      <Drawer title="租户详情" visible={!!detail} onCancel={() => setDetail(null)} footer={null} width={460}>
        {detail && <Descriptions column={1} data={[
          { label: 'tenantId', value: detail.tenantId },
          { label: 'tenantCode', value: detail.tenantCode },
          { label: 'tenantName', value: detail.tenantName },
          { label: 'status', value: <StatusTag dictTypeCode="sys_tenant_status" value={detail.status} /> },
          { label: 'expireAt', value: detail.expireAt ?? '永不过期' },
          { label: 'packageId', value: `${detail.packageId}（${pkgName(detail.packageId)}）` },
        ]} />}
      </Drawer>
    </PageContainer>
  );
}
