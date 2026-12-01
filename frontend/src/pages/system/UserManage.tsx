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
import { queryApi, mutateApi, isNoop, type ApiError } from '@/api/client';
import { DICT_MEMBER_STATUS, PLATFORM_TENANT_ID } from '@/types/ontology';
import type { User, UserIdentity, Organization } from '@/types/ontology';

export default function UserManage() {
  const [data, setData] = useState<User[]>([]);
  const [identities, setIdentities] = useState<UserIdentity[]>([]);
  const [orgs, setOrgs] = useState<Organization[]>([]);
  const [keyword, setKeyword] = useState('');
  const [statusFilter, setStatusFilter] = useState<string | undefined>();
  const [modalOpen, setModalOpen] = useState(false);
  const [editTarget, setEditTarget] = useState<User | null>(null);
  const [detail, setDetail] = useState<User | null>(null);
  const [form] = Form.useForm();

  const reload = () => {
    void Promise.all([queryApi.users(), queryApi.identities(), queryApi.organizations()])
      .then(([u, i, o]) => { setData(u); setIdentities(i); setOrgs(o); });
  };
  useEffect(reload, []);

  const showError = (e: unknown) => {
    const err = e as ApiError;
    Message.error(`${err.status} ${err.axiom ?? ''}：${err.message ?? '操作失败'}`);
  };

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
            <Button size="mini" type="text" onClick={() => { setEditTarget(r); form.setFieldsValue({ nickname: r.nickname }); setModalOpen(true); }}>编辑</Button>
          </Permission>
          <Permission permKey="system:user:disable">
            {r.status === 'DISABLED' ? (
              <Popconfirm title="确认启用该成员？（A11：DISABLED→ACTIVE）" onOk={() => {
                void mutateApi.enableUser(r.userId).then((u) => {
                  Message.success(`已启用：${u.nickname}（A11 领域状态机）`); reload();
                }).catch(showError);
              }}>
                <Button size="mini" type="text" icon={<IconRefresh />}>启用</Button>
              </Popconfirm>
            ) : (
              <Popconfirm title="确认停用该成员？（A11，重复停用按 A22 幂等）" onOk={() => {
                void mutateApi.disableUser(r.userId).then((u) => {
                  Message.success(`已停用：${u.nickname}（A11 领域状态机）`); reload();
                }).catch(showError);
              }}>
                <Button size="mini" type="text" status="danger" icon={<IconStop />}>停用</Button>
              </Popconfirm>
            )}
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
          <Button type="primary" icon={<IconPlus />} onClick={() => Message.info('新增成员涉及身份注册 Saga，属 C19 生产适配器范围，本版未开放命令接口')}>新增用户</Button>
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
        title={`编辑成员昵称 · ${editTarget?.username ?? ''}`} visible={modalOpen}
        onCancel={() => setModalOpen(false)} onOk={() => {
          void form.validate().then((values) => {
            if (!editTarget) return;
            return mutateApi.editUserNickname(editTarget.userId, values.nickname as string)
              .then((u) => {
                Message.success(isNoop(u as unknown as Record<string, unknown>)
                  ? 'A22：同值无操作，未产生领域事件' : `已保存：${u.nickname}`);
                setModalOpen(false); reload();
              }).catch(showError);
          });
        }}
      >
        <Form form={form} layout="vertical">
          <Form.Item field="nickname" label="nickname（本体 User.nickname）" rules={[{ required: true }]}>
            <Input placeholder="昵称；同值提交按 A22 幂等无操作" />
          </Form.Item>
        </Form>
        <div style={{ color: 'var(--color-text-3)', fontSize: 12 }}>
          A11 状态机与 A22 幂等由后端 domain 聚合执行；提交在服务端校验并按 A8 留痕。
        </div>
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
