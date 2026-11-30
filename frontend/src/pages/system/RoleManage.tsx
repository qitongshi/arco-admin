/** 角色管理：按 dutyScope 分组，三员角色 builtIn 不参与常规角色列表（风险第 4 条） */
import { useEffect, useMemo, useState } from 'react';
import { Table, Tabs, Space, Tag, Button, Drawer, Descriptions, Checkbox, Message, Modal } from '@arco-design/web-react';
import { IconPlus } from '@arco-design/web-react/icon';
import type { TableProps } from '@arco-design/web-react';
import { PageContainer } from '@/components/PageContainer';
import { StatusTag } from '@/components/StatusTag';
import { Permission } from '@/components/Permission';
import { queryApi } from '@/api/client';
import { PLATFORM_TENANT_ID } from '@/types/ontology';
import type { Role, Permission as Perm } from '@/types/ontology';

const SYS_DATA_SCOPE_DICT = 'sys_data_scope';
const SYS_ADMIN_DUTY_DICT = 'sys_admin_duty_type';

export default function RoleManage() {
  const [roles, setRoles] = useState<Role[]>([]);
  const [perms, setPerms] = useState<Perm[]>([]);
  const [tab, setTab] = useState('normal');
  const [detail, setDetail] = useState<Role | null>(null);
  const [grantRole, setGrantRole] = useState<Role | null>(null);
  const [checked, setChecked] = useState<string[]>([]);

  useEffect(() => {
    void Promise.all([queryApi.roles(), queryApi.permissions()])
      .then(([r, p]) => { setRoles(r); setPerms(p); });
  }, []);

  const normalRoles = useMemo(() => roles.filter((r) => !r.builtIn), [roles]);
  const platformDuty = useMemo(() => roles.filter((r) => r.builtIn && r.dutyScope === 'PLATFORM'), [roles]);
  const tenantDuty = useMemo(() => roles.filter((r) => r.builtIn && r.dutyScope === 'TENANT'), [roles]);

  const columnsFor = (): TableProps<Role>['columns'] => [
    { title: 'roleId', dataIndex: 'roleId', width: 100 },
    { title: '角色名称', dataIndex: 'roleName', width: 150 },
    { title: 'roleKey', dataIndex: 'roleKey', width: 180 },
    {
      title: 'adminDutyType', dataIndex: 'adminDutyType', width: 140,
      render: (v: string | undefined) => v ? <StatusTag dictTypeCode={SYS_ADMIN_DUTY_DICT} value={v} /> : <Tag size="small">—</Tag>,
    },
    {
      title: 'dutyScope', dataIndex: 'dutyScope', width: 110,
      render: (v: string | undefined) => v ? <Tag color={v === 'PLATFORM' ? 'purple' : 'arcoblue'}>{v}</Tag> : '—',
    },
    { title: 'dataScope', dataIndex: 'dataScope', width: 140, render: (v: string) => <StatusTag dictTypeCode={SYS_DATA_SCOPE_DICT} value={v} /> },
    { title: 'status', dataIndex: 'status', width: 90, render: (v: string) => <StatusTag dictTypeCode="sys_tenant_status" value={v} /> },
    {
      title: 'builtIn', dataIndex: 'builtIn', width: 90,
      render: (v: boolean) => v ? <Tag color="red">是 · 禁删</Tag> : <Tag>否</Tag>,
    },
    {
      title: '操作', width: 170, fixed: 'right',
      render: (_: unknown, r: Role) => (
        <Space>
          <Button size="mini" type="text" onClick={() => setDetail(r)}>详情</Button>
          <Permission permKey="system:role:grant">
            <Button size="mini" type="text" onClick={() => { setGrantRole(r); setChecked([]); }}>授权</Button>
          </Permission>
          {/* A7：builtIn 角色不提供删除，只允许停用；此处连停用也隐藏，体现三员角色固化 */}
          {!r.builtIn && (
            <Button size="mini" type="text" status="danger" onClick={() => Message.info('A7：内置角色禁物理删除，仅可停用')}>停用</Button>
          )}
        </Space>
      ),
    },
  ];

  const tabs = [
    { key: 'normal', title: `常规角色 (${normalRoles.length})` },
    { key: 'platform', title: `平台三员 (${platformDuty.length})` },
    { key: 'tenant', title: `租户三员 (${tenantDuty.length})` },
  ];

  const currentList = tab === 'normal' ? normalRoles : tab === 'platform' ? platformDuty : tenantDuty;

  return (
    <PageContainer
      title="角色管理"
      subtitle="本体概念：Role（含三员角色）/ Permission / DataScopeRule"
      axiomNote="A4-1：平台与租户各一套三员角色，均 builtIn=true；A7：内置角色禁止物理删除、不可改 roleKey；风险第 4 条要求前端按 dutyScope 分组且三员角色不进入常规角色列表；A6：dataScope 默认 SELF，禁止把 SELF 实现为主属组织。"
      extra={
        <Permission permKey="system:role:create">
          <Button type="primary" icon={<IconPlus />} onClick={() => Message.info('新增角色将校验 A13 roleKey 租户内唯一')}>新增角色</Button>
        </Permission>
      }
    >
      <Tabs activeTab={tab} onChange={setTab} type="line">
        {tabs.map((t) => <Tabs.TabPane key={t.key} title={t.title} />)}
      </Tabs>
      <Table
        rowKey="roleId" columns={columnsFor()} data={currentList}
        pagination={false} scroll={{ x: 1250 }} border={{ wrapper: true, cell: true }}
        style={{ marginTop: 12 }}
      />

      <Drawer title="角色详情" visible={!!detail} onCancel={() => setDetail(null)} footer={null} width={460}>
        {detail && (
          <Descriptions column={1} data={[
            { label: 'roleId', value: detail.roleId },
            { label: 'roleName', value: detail.roleName },
            { label: 'roleKey', value: detail.roleKey },
            { label: 'tenantId', value: detail.tenantId === PLATFORM_TENANT_ID ? 'PLATFORM（平台域哨兵）' : detail.tenantId },
            { label: 'adminDutyType', value: detail.adminDutyType ?? '—' },
            { label: 'dutyScope', value: detail.dutyScope ?? '—' },
            { label: 'dataScope', value: <StatusTag dictTypeCode={SYS_DATA_SCOPE_DICT} value={detail.dataScope} /> },
            { label: 'status', value: <StatusTag dictTypeCode="sys_tenant_status" value={detail.status} /> },
            { label: 'builtIn', value: detail.builtIn ? 'true（A7 禁删 / 不改 key）' : 'false' },
          ]} />
        )}
      </Drawer>

      <Modal
        title={`角色授权 · ${grantRole?.roleName ?? ''}`}
        visible={!!grantRole} onCancel={() => setGrantRole(null)}
        onOk={() => { Message.success(`已提交 ${checked.length} 项 permKey（A5：判定以并集为准；A14 撤销零延迟）`); setGrantRole(null); }}
      >
        <p style={{ color: 'var(--color-text-3)', marginTop: 0 }}>
          勾选 Permission.permKey；Menu.permKey 仅做展示绑定，不作为判定依据。
        </p>
        <Checkbox.Group value={checked} onChange={(v) => setChecked(v as string[])} direction="vertical">
          {perms.map((p) => (
            <Checkbox key={p.permissionId} value={p.permKey}>
              <Space size={6}>
                <Tag size="small" color={p.permType === 'MENU' ? 'arcoblue' : p.permType === 'BUTTON' ? 'green' : 'orange'}>{p.permType}</Tag>
                <code>{p.permKey}</code>
                <span>{p.permName}</span>
              </Space>
            </Checkbox>
          ))}
        </Checkbox.Group>
      </Modal>
    </PageContainer>
  );
}
