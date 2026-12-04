/** 用户管理：管理系统成员及其登录身份 */
import { useEffect, useMemo, useState } from 'react';
import {
  Table, Button, Space, Modal, Form, Input, Message, Popconfirm, Drawer, Tag,
} from '@arco-design/web-react';
import { IconPlus, IconStop, IconRefresh } from '@arco-design/web-react/icon';
import type { TableProps } from '@arco-design/web-react';
import { PageContainer } from '@/components/PageContainer';
import { DetailForm } from '@/components/DetailForm';
import { SearchForm } from '@/components/SearchForm';
import { DictSelect } from '@/components/DictSelect';
import { StatusTag } from '@/components/StatusTag';
import { Permission } from '@/components/Permission';
import { queryApi, mutateApi, isNoop, explainError, type ApiError } from '@/api/client';
import { DICT_MEMBER_STATUS, DICT_IDENTITY_STATUS } from '@/types/ontology';
import type { User, UserIdentity, Organization } from '@/types/ontology';

const userTypeLabel = (t: string) => (t === 'NORMAL' ? '普通用户' : t);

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
    Message.error(err.message || explainError(err.status));
  };

  const filtered = useMemo(() => data.filter((u) =>
    (!keyword || u.username.includes(keyword) || u.nickname.includes(keyword) || u.userId.includes(keyword))
    && (!statusFilter || u.status === statusFilter),
  ), [data, keyword, statusFilter]);

  const identityOf = (id: string) => identities.find((x) => x.identityId === id);
  const orgNameOf = (id: string) => orgs.find((o) => o.orgId === id)?.orgName ?? id;

  const columns: TableProps<User>['columns'] = [
    { title: '用户编号', dataIndex: 'userId', width: 120 },
    { title: '用户名', dataIndex: 'username', width: 140 },
    { title: '昵称', dataIndex: 'nickname', width: 120 },
    {
      title: '登录凭证', dataIndex: 'identityId', width: 205,
      render: (_: unknown, r: User) => {
        const id = identityOf(r.identityId);
        return (
          <Space size={4} wrap={false}>
            <Tag size="small">{r.identityId}</Tag>
            <span style={{ whiteSpace: 'nowrap', fontSize: 12 }}>{id?.email ?? id?.mobile ?? '—'}</span>
          </Space>
        );
      },
    },
    { title: '所属组织', dataIndex: 'orgId', width: 150, render: (v: string) => orgNameOf(v) },
    { title: '状态', dataIndex: 'status', width: 110, render: (v: string) => <StatusTag dictTypeCode={DICT_MEMBER_STATUS} value={v} /> },
    { title: '用户类型', dataIndex: 'userType', width: 110, render: (v: string) => <Tag size="small">{userTypeLabel(v)}</Tag> },
    {
      title: '操作', width: 190, fixed: 'right',
      render: (_: unknown, r: User) => (
        <Space size={4}>
          <Button size="mini" type="text" onClick={() => setDetail(r)}>详情</Button>
          <Permission permKey="system:user:update">
            <Button size="mini" type="text" onClick={() => { setEditTarget(r); form.setFieldsValue({ nickname: r.nickname }); setModalOpen(true); }}>编辑</Button>
          </Permission>
          <Permission permKey="system:user:disable">
            {r.status === 'DISABLED' ? (
              <Popconfirm title="确认启用该成员？" onOk={() => {
                void mutateApi.enableUser(r.userId).then((u) => {
                  Message.success(`已启用：${u.nickname}`); reload();
                }).catch(showError);
              }}>
                <Button size="mini" type="text" icon={<IconRefresh />}>启用</Button>
              </Popconfirm>
            ) : (
              <Popconfirm title="确认停用该成员？" onOk={() => {
                void mutateApi.disableUser(r.userId).then((u) => {
                  Message.success(`已停用：${u.nickname}`); reload();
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
    <PageContainer>
      <SearchForm
        fields={[
          { field: 'keyword', label: '关键字', placeholder: '用户名 / 昵称 / 用户编号' },
          { field: 'status', label: '状态', control: <DictSelect dictTypeCode={DICT_MEMBER_STATUS} onChange={setStatusFilter} value={statusFilter} /> },
        ]}
        onSearch={(v) => { setKeyword(v.keyword ?? ''); setStatusFilter(v.status || undefined); }}
        onReset={() => { setKeyword(''); setStatusFilter(undefined); }}
      />

      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16 }}>
        <Space>
          <Permission permKey="system:user:create">
            <Button type="primary" icon={<IconPlus />} onClick={() => Message.info('新增用户功能暂未开放')}>新增用户</Button>
          </Permission>
        </Space>
        <Button icon={<IconRefresh />} onClick={reload}>刷新</Button>
      </div>

      <Table
        rowKey="userId" columns={columns} data={filtered}
        pagination={{ pageSize: 8, sizeCanChange: true, showTotal: true }}
        scroll={{ x: 1145 }} border={{ wrapper: true }}
      />

      <Modal
        title={`编辑成员昵称 · ${editTarget?.username ?? ''}`} visible={modalOpen}
        onCancel={() => setModalOpen(false)} onOk={() => {
          void form.validate().then((values) => {
            if (!editTarget) return;
            return mutateApi.editUserNickname(editTarget.userId, values.nickname as string)
              .then((u) => {
                Message.success(isNoop(u as unknown as Record<string, unknown>)
                  ? '内容未变化，无需保存' : `已保存：${u.nickname}`);
                setModalOpen(false); reload();
              }).catch(showError);
          });
        }}
      >
        <Form form={form} layout="vertical">
          <Form.Item field="nickname" label="昵称" rules={[{ required: true }]}>
            <Input placeholder="请输入昵称" />
          </Form.Item>
        </Form>
        <div style={{ color: 'var(--color-text-3)', fontSize: 12 }}>
          昵称仅在内容变化时保存，所有操作都会记录在操作日志中。
        </div>
      </Modal>

      <Drawer title="成员详情" visible={!!detail} onCancel={() => setDetail(null)} footer={null} width={480}>
        {detail && (
          <DetailForm
            header={{
              title: detail.nickname,
              description: `${detail.userId} · ${detail.username}`,
              extra: <StatusTag dictTypeCode={DICT_MEMBER_STATUS} value={detail.status} />,
            }}
            sections={[
              {
                title: '基本信息',
                fields: [
                  { label: '用户编号', value: detail.userId },
                  { label: '用户名', value: detail.username },
                  { label: '昵称', value: detail.nickname },
                  { label: '用户类型', value: userTypeLabel(detail.userType) },
                  { label: '状态', value: <StatusTag dictTypeCode={DICT_MEMBER_STATUS} value={detail.status} /> },
                ],
              },
              {
                title: '身份与归属',
                fields: [
                  { label: '登录凭证', value: detail.identityId },
                  { label: '身份状态', value: <StatusTag dictTypeCode={DICT_IDENTITY_STATUS} value={identityOf(detail.identityId)?.identityStatus ?? ''} /> },
                  { label: '所属组织', value: `${detail.orgId}（${orgNameOf(detail.orgId)}）` },
                  { label: '锁定时间', value: detail.lockedUntil ?? '—' },
                ],
              },
            ]}
          />
        )}
      </Drawer>
    </PageContainer>
  );
}
