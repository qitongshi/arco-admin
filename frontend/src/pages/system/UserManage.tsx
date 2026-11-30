/** 用户管理：本体 User / UserIdentity 双聚合视图 */
import { useEffect, useMemo, useState } from 'react';
import { Table, Button, Space, Modal, Form, Input, Message, Popconfirm, Drawer, Descriptions, Tag } from '@arco-design/web-react';
import { IconPlus, IconEdit, IconStop, IconRefresh } from '@arco-design/web-react/icon';
import type { TableProps } from '@arco-design/web-react';
import { PageContainer } from '@/components/PageContainer';
import { SearchForm } from '@/components/SearchForm';
import { DictSelect } from '@/components/DictSelect';
import { StatusTag } from '@/components/StatusTag';
import { Permission } from '@/components/Permission';
import { queryApi } from '@/api/client';
import { DICT_MEMBER_STATUS, PLATFORM_TENANT_ID } from '@/types/ontology';
import type { User, UserIdentity, Organization } from '@/types/ontology';

export default function UserManage() {
  const [data, setData] = useState<User[]>([]);
  const [identities, setIdentities] = useState<UserIdentity[]>([]);
  const [orgs, setOrgs] = useState<Organization[]>([]);
  const [keyword, setKeyword] = useState('');
  const [statusFilter, setStatusFilter] = useState<string | undefined>();
  const [modalOpen, setModalOpen] = useState(false);
  const [detail, setDetail] = useState<User | null>(null);
  const [form] = Form.useForm();

  useEffect(() => {
    void Promise.all([queryApi.users(), queryApi.identities(), queryApi.organizations()])
      .then(([u, i, o]) => { setData(u); setIdentities(i); setOrgs(o); });
  }, []);

  const filtered = useMemo(() => data.filter((u) =>
    (!keyword || u.username.includes(keyword) || u.nickname.includes(keyword) || u.userId.includes(keyword))
    && (!statusFilter || u.status === statusFilter),
  ), [data, keyword, statusFilter]);

  const identityOf = (id: string) => identities.find((x) => x.identityId === id);
  const orgNameOf = (id: string) => orgs.find((o) => o.orgId === id)?.orgName ?? id;

  const columns: TableProps<User>['columns'] = [
    { title: 'userId', dataIndex: 'userId', width: 110 },
    { title: '用户名', dataIndex: 'username', width: 130 },
    { title: '昵称', dataIndex: 'nickname', width: 110 },
    {
      title: '身份凭证（A13 全局唯一）', dataIndex: 'identityId', width: 200,
      render: (_: unknown, r: User) => {
        const id = identityOf(r.identityId);
        return <Space size={4}><Tag size="small">{r.identityId}</Tag><span>{id?.email ?? id?.mobile ?? '—'}</span></Space>;
      },
    },
    { title: '所属组织', dataIndex: 'orgId', width: 140, render: (v: string) => orgNameOf(v) },
    {
      title: '租户', dataIndex: 'tenantId', width: 120,
      render: (v: string) => v === PLATFORM_TENANT_ID ? <Tag color="purple">平台域（哨兵）</Tag> : <Tag>{v}</Tag>,
    },
    { title: '状态', dataIndex: 'status', width: 100, render: (v: string) => <StatusTag dictTypeCode={DICT_MEMBER_STATUS} value={v} /> },
    { title: 'userType', dataIndex: 'userType', width: 100, render: (v: string) => <Tag size="small">{v}</Tag> },
    {
      title: '操作', width: 190, fixed: 'right',
      render: (_: unknown, r: User) => (
        <Space>
          <Button size="mini" type="text" icon={<IconEdit />} onClick={() => setDetail(r)}>详情</Button>
          <Permission permKey="system:user:update">
            <Button size="mini" type="text" onClick={() => Message.info('编辑能力由 A11 状态机与 A22 幂等约束，接入后端后启用')}>编辑</Button>
          </Permission>
          <Permission permKey="system:user:disable">
            <Popconfirm title="确认停用该成员？" onOk={() => { Message.info('A11：ACTIVE ↔ DISABLED；重复停用按 A22 幂等，不产生领域事件'); }}>
              <Button size="mini" type="text" status="danger" icon={<IconStop />} disabled={r.status === 'DISABLED'}>停用</Button>
            </Popconfirm>
          </Permission>
        </Space>
      ),
    },
  ];

  return (
    <PageContainer
      title="用户管理"
      subtitle="本体概念：User（租户成员） / UserIdentity（自然人身份）"
      axiomNote="A1：隔离边界是 User 而非 identityId；A13：username 租户内唯一、email/mobile 全局唯一；A11：ACTIVE↔DISABLED、ACTIVE→LOCKED→ACTIVE；passwordHash 永不出现在前端。"
      extra={
        <Permission permKey="system:user:create">
          <Button type="primary" icon={<IconPlus />} onClick={() => setModalOpen(true)}>新增用户</Button>
        </Permission>
      }
    >
      <SearchForm
        fields={[
          { field: 'keyword', label: '关键字', placeholder: '用户名 / 昵称 / userId' },
          { field: 'status', label: '状态', control: <DictSelect dictTypeCode={DICT_MEMBER_STATUS} onChange={setStatusFilter} value={statusFilter} /> },
        ]}
        onSearch={(v) => { setKeyword(v.keyword ?? ''); setStatusFilter(v.status || undefined); }}
        onReset={() => { setKeyword(''); setStatusFilter(undefined); }}
      />
      <Table
        rowKey="userId" columns={columns} data={filtered}
        pagination={{ pageSize: 8, sizeCanChange: true, showTotal: true }}
        scroll={{ x: 1200 }} border={{ wrapper: true, cell: true }}
      />

      <Modal
        title="新增成员（本体 User）" visible={modalOpen} onCancel={() => setModalOpen(false)}
        onOk={() => { Message.info('演示版：提交将调用 Step 4 的 auth 接口'); setModalOpen(false); }}
      >
        <Form form={form} layout="vertical">
          <Form.Item field="tenantId" label="tenantId" rules={[{ required: true }]}>
            <Input placeholder="真实租户ID，或 PLATFORM 哨兵（A1）" />
          </Form.Item>
          <Form.Item field="orgId" label="orgId" rules={[{ required: true }]}>
            <Input placeholder="组织 ID" />
          </Form.Item>
          <Form.Item field="username" label="username（租户内唯一）" rules={[{ required: true }]}>
            <Input placeholder="登录用户名" />
          </Form.Item>
          <Form.Item field="nickname" label="nickname">
            <Input placeholder="昵称" />
          </Form.Item>
          <Form.Item field="identityId" label="identityId（自然人）" rules={[{ required: true }]}>
            <Input placeholder="关联 UserIdentity.identityId" />
          </Form.Item>
        </Form>
        <Space style={{ marginTop: 8 }}>
          <Button size="mini" icon={<IconRefresh />} onClick={() => Message.info('A13：注册前需全局查重（DB 唯一索引兜底）')}>唯一性校验</Button>
        </Space>
      </Modal>

      <Drawer title="成员详情" visible={!!detail} onCancel={() => setDetail(null)} footer={null} width={480}>
        {detail && (
          <Descriptions column={1} data={[
            { label: 'userId', value: detail.userId },
            { label: 'username', value: detail.username },
            { label: 'nickname', value: detail.nickname },
            { label: 'identityId', value: detail.identityId },
            { label: '身份状态', value: identityOf(detail.identityId)?.identityStatus ?? '—' },
            { label: 'tenantId', value: detail.tenantId },
            { label: 'orgId', value: `${detail.orgId}（${orgNameOf(detail.orgId)}）` },
            { label: 'userType', value: detail.userType },
            { label: 'status', value: <StatusTag dictTypeCode={DICT_MEMBER_STATUS} value={detail.status} /> },
            { label: 'lockedUntil', value: detail.lockedUntil ?? '—' },
          ]} />
        )}
      </Drawer>
    </PageContainer>
  );
}
