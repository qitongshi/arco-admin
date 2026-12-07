/** 用户管理：管理系统成员及其登录身份（V3.1 补全新增/锁定/解锁/编辑资料/重置密码） */
import { useEffect, useMemo, useState } from 'react';
import dayjs from 'dayjs';
import {
  Table, Button, Space, Modal, Form, Input, Message, Popconfirm, Drawer, Tag, Select, DatePicker,
} from '@arco-design/web-react';
import {
  IconPlus, IconStop, IconRefresh, IconLock, IconUnlock, IconSafe, IconEdit,
} from '@arco-design/web-react/icon';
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
  const [detail, setDetail] = useState<User | null>(null);

  // 弹窗状态
  const [createOpen, setCreateOpen] = useState(false);
  const [editTarget, setEditTarget] = useState<User | null>(null);
  const [lockTarget, setLockTarget] = useState<User | null>(null);
  const [pwdTarget, setPwdTarget] = useState<User | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [createForm] = Form.useForm();
  const [editForm] = Form.useForm();
  const [lockForm] = Form.useForm();
  const [pwdForm] = Form.useForm();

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

  // ---- 提交动作 ----
  const submitCreate = () => {
    void createForm.validate().then((values) => {
      setSubmitting(true);
      return mutateApi.createUser({
        username: values.username as string,
        nickname: values.nickname as string,
        orgId: values.orgId as string,
        email: values.email || undefined,
        mobile: values.mobile || undefined,
        password: values.password as string,
      }).then((u) => {
        Message.success(`已创建用户：${u.nickname}`);
        setCreateOpen(false); createForm.resetFields(); reload();
      }).catch(showError).finally(() => setSubmitting(false));
    });
  };

  const submitEdit = () => {
    void editForm.validate().then((values) => {
      if (!editTarget) return;
      setSubmitting(true);
      return mutateApi.editUserProfile(editTarget.userId, {
        nickname: values.nickname as string,
        orgId: values.orgId as string,
        email: values.email || undefined,
        mobile: values.mobile || undefined,
      }).then((u) => {
        Message.success(isNoop(u as unknown as Record<string, unknown>)
          ? '内容未变化，无需保存' : `已保存：${u.nickname}`);
        setEditTarget(null); reload();
      }).catch(showError).finally(() => setSubmitting(false));
    });
  };

  const submitLock = () => {
    void lockForm.validate().then((values) => {
      if (!lockTarget) return;
      const until = values.until;
      if (!until) { Message.warning('请选择锁定到期时间'); return; }
      setSubmitting(true);
      return mutateApi.lockUser(lockTarget.userId, dayjs(until).toISOString())
        .then((u) => {
          Message.success(`已锁定：${u.nickname}，到期 ${dayjs(u.lockedUntil).format('MM-DD HH:mm')}`);
          setLockTarget(null); lockForm.resetFields(); reload();
        }).catch(showError).finally(() => setSubmitting(false));
    });
  };

  const submitPwd = () => {
    void pwdForm.validate().then((values) => {
      if (!pwdTarget) return;
      setSubmitting(true);
      return mutateApi.resetUserPassword(pwdTarget.userId, values.password as string)
        .then(() => {
          Message.success(`已重置 ${pwdTarget.nickname} 的密码`);
          setPwdTarget(null); pwdForm.resetFields();
        }).catch(showError).finally(() => setSubmitting(false));
    });
  };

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
    {
      title: '状态', dataIndex: 'status', width: 110,
      render: (v: string, r: User) => (
        <Space size={4}>
          <StatusTag dictTypeCode={DICT_MEMBER_STATUS} value={v} />
          {v === 'LOCKED' && r.lockedUntil && (
            <span style={{ fontSize: 11, color: 'var(--color-text-3)' }}>
              {dayjs(r.lockedUntil).format('MM-DD HH:mm')}
            </span>
          )}
        </Space>
      ),
    },
    { title: '用户类型', dataIndex: 'userType', width: 110, render: (v: string) => <Tag size="small">{userTypeLabel(v)}</Tag> },
    {
      title: '操作', width: 300, fixed: 'right',
      render: (_: unknown, r: User) => (
        <Space size={2} wrap={false}>
          <Button size="mini" type="text" onClick={() => setDetail(r)}>详情</Button>
          <Permission permKey="system:user:update">
            <Button size="mini" type="text" icon={<IconEdit />} onClick={() => {
              setEditTarget(r);
              const id = identityOf(r.identityId);
              editForm.setFieldsValue({
                nickname: r.nickname, orgId: r.orgId,
                email: id?.email ?? '', mobile: id?.mobile ?? '',
              });
            }}>编辑</Button>
          </Permission>
          <Permission permKey="system:user:update">
            {r.status === 'LOCKED' ? (
              <Popconfirm title="确认解除锁定？" onOk={() => {
                void mutateApi.unlockUser(r.userId).then((u) => {
                  Message.success(`已解锁：${u.nickname}`); reload();
                }).catch(showError);
              }}>
                <Button size="mini" type="text" icon={<IconUnlock />}>解锁</Button>
              </Popconfirm>
            ) : (
              <Button size="mini" type="text" icon={<IconLock />} disabled={r.status === 'DISABLED'}
                onClick={() => { setLockTarget(r); lockForm.resetFields(); }}>锁定</Button>
            )}
          </Permission>
          <Permission permKey="system:user:update">
            <Button size="mini" type="text" icon={<IconSafe />}
              onClick={() => { setPwdTarget(r); pwdForm.resetFields(); }}>重置密码</Button>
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

  const orgOptions = orgs
    .filter((o) => o.status === 'ENABLED')
    .map((o) => ({ label: o.orgName, value: o.orgId }));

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
            <Button type="primary" icon={<IconPlus />} onClick={() => { createForm.resetFields(); setCreateOpen(true); }}>新增用户</Button>
          </Permission>
        </Space>
        <Button icon={<IconRefresh />} onClick={reload}>刷新</Button>
      </div>

      <Table
        rowKey="userId" columns={columns} data={filtered}
        pagination={{ pageSize: 8, sizeCanChange: true, showTotal: true }}
        scroll={{ x: 1500 }} border={{ wrapper: true }}
      />

      {/* 新增用户 */}
      <Modal title="新增用户" visible={createOpen} onCancel={() => setCreateOpen(false)}
        onOk={submitCreate} confirmLoading={submitting} style={{ width: 520 }}>
        <Form form={createForm} layout="vertical" autoComplete="off">
          <Form.Item field="username" label="用户名" rules={[{ required: true, message: '请输入用户名' }]}>
            <Input placeholder="登录账号，全局唯一" />
          </Form.Item>
          <Form.Item field="nickname" label="昵称" rules={[{ required: true, message: '请输入昵称' }]}>
            <Input placeholder="显示名称" />
          </Form.Item>
          <Form.Item field="orgId" label="所属组织" rules={[{ required: true, message: '请选择组织' }]}>
            <Select placeholder="选择组织" showSearch options={orgOptions} />
          </Form.Item>
          <Form.Item field="email" label="邮箱" extra="邮箱 / 手机至少填一项，且全局唯一">
            <Input placeholder="选填" />
          </Form.Item>
          <Form.Item field="mobile" label="手机号">
            <Input placeholder="选填" />
          </Form.Item>
          <Form.Item field="password" label="初始密码" rules={[{ required: true, message: '请输入初始密码' }]}>
            <Input.Password placeholder="至少 6 位" />
          </Form.Item>
        </Form>
      </Modal>

      {/* 编辑资料 */}
      <Modal title={`编辑资料 · ${editTarget?.username ?? ''}`} visible={!!editTarget}
        onCancel={() => setEditTarget(null)} onOk={submitEdit} confirmLoading={submitting} style={{ width: 520 }}>
        <Form form={editForm} layout="vertical" autoComplete="off">
          <Form.Item field="nickname" label="昵称" rules={[{ required: true }]}>
            <Input placeholder="请输入昵称" />
          </Form.Item>
          <Form.Item field="orgId" label="所属组织" rules={[{ required: true }]}>
            <Select placeholder="选择组织" showSearch options={orgOptions} />
          </Form.Item>
          <Form.Item field="email" label="邮箱" extra="邮箱 / 手机至少填一项，且全局唯一">
            <Input placeholder="选填" />
          </Form.Item>
          <Form.Item field="mobile" label="手机号">
            <Input placeholder="选填" />
          </Form.Item>
        </Form>
        <div style={{ color: 'var(--color-text-3)', fontSize: 12 }}>
          仅在内容变化时保存（A22 幂等），所有操作都会记录在操作日志中。
        </div>
      </Modal>

      {/* 锁定 */}
      <Modal title={`锁定用户 · ${lockTarget?.nickname ?? ''}`} visible={!!lockTarget}
        onCancel={() => setLockTarget(null)} onOk={submitLock} confirmLoading={submitting}>
        <Form form={lockForm} layout="vertical">
          <Form.Item field="until" label="锁定到期时间" rules={[{ required: true, message: '请选择到期时间' }]}>
            <DatePicker showTime style={{ width: '100%' }} placeholder="选择到期时间" />
          </Form.Item>
        </Form>
        <div style={{ color: 'var(--color-text-3)', fontSize: 12 }}>
          锁定期间无法登录，到期后自动解锁（A11）。
        </div>
      </Modal>

      {/* 重置密码 */}
      <Modal title={`重置密码 · ${pwdTarget?.nickname ?? ''}`} visible={!!pwdTarget}
        onCancel={() => setPwdTarget(null)} onOk={submitPwd} confirmLoading={submitting}>
        <Form form={pwdForm} layout="vertical" autoComplete="off">
          <Form.Item field="password" label="新密码" rules={[{ required: true, message: '请输入新密码' }]}>
            <Input.Password placeholder="至少 6 位" />
          </Form.Item>
          <Form.Item field="confirm" label="确认新密码" rules={[{ required: true, message: '请再次输入' }, {
            validator: (value, callback) => {
              if (value !== pwdForm.getFieldValue('password')) callback('两次输入不一致');
              else callback();
            },
          }]}>
            <Input.Password placeholder="再次输入新密码" />
          </Form.Item>
        </Form>
        <div style={{ color: 'var(--color-text-3)', fontSize: 12 }}>
          管理员重置无需旧密码；密码哈希不回显、不写入日志。
        </div>
      </Modal>

      {/* 详情 */}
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
                  { label: '邮箱', value: identityOf(detail.identityId)?.email || '—' },
                  { label: '手机号', value: identityOf(detail.identityId)?.mobile || '—' },
                  { label: '身份状态', value: <StatusTag dictTypeCode={DICT_IDENTITY_STATUS} value={identityOf(detail.identityId)?.identityStatus ?? ''} /> },
                  { label: '所属组织', value: `${detail.orgId}（${orgNameOf(detail.orgId)}）` },
                  { label: '锁定到期', value: detail.lockedUntil ? dayjs(detail.lockedUntil).format('YYYY-MM-DD HH:mm') : '—' },
                ],
              },
            ]}
          />
        )}
      </Drawer>
    </PageContainer>
  );
}
