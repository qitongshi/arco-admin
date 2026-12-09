/** 角色管理：三员角色 builtIn=true 不参与常规角色列表（风险第 4 条） */
import { useEffect, useMemo, useState } from 'react';
import { Table, Tabs, Space, Tag, Button, Drawer, Checkbox, Message, Modal } from '@arco-design/web-react';
import { IconPlus, IconRefresh } from '@arco-design/web-react/icon';
import type { TableProps } from '@arco-design/web-react';
import { PageContainer } from '@/components/PageContainer';
import { DetailForm } from '@/components/DetailForm';
import { RowActions } from '@/components/RowActions';
import { SearchForm } from '@/components/SearchForm';
import { StatusTag } from '@/components/StatusTag';
import { Permission } from '@/components/Permission';
import { queryApi } from '@/api/client';
import { useSessionStore } from '@/store/sessionStore';
import { DICT_COMMON_STATUS } from '@/types/ontology';
import type { Role, Permission as Perm } from '@/types/ontology';

const SYS_DATA_SCOPE_DICT = 'sys_data_scope';
const SYS_ADMIN_DUTY_DICT = 'sys_admin_duty_type';

const permTypeLabel = (t: string) => (t === 'MENU' ? '菜单' : t === 'BUTTON' ? '按钮' : t === 'API' ? '接口' : t);

export default function RoleManage() {
  const [roles, setRoles] = useState<Role[]>([]);
  const [perms, setPerms] = useState<Perm[]>([]);
  const [tab, setTab] = useState('normal');
  const [keyword, setKeyword] = useState('');
  const [detail, setDetail] = useState<Role | null>(null);
  const [grantRole, setGrantRole] = useState<Role | null>(null);
  const [checked, setChecked] = useState<string[]>([]);
  const threeAdminsEnabled = useSessionStore((s) => s.session?.threeAdminsEnabled === true);

  // 三员管理关闭时强制回到常规角色页，避免停留在已隐藏的三员页签
  useEffect(() => { if (!threeAdminsEnabled && tab === 'duty') setTab('normal'); }, [threeAdminsEnabled, tab]);

  const reload = () => {
    void Promise.all([queryApi.roles(), queryApi.permissions()])
      .then(([r, p]) => { setRoles(r); setPerms(p); });
  };
  useEffect(reload, []);

  const normalRoles = useMemo(() => roles.filter((r) => !r.builtIn
    && (!keyword || r.roleName.includes(keyword) || r.roleKey.includes(keyword))), [roles, keyword]);
  const dutyRoles = useMemo(() => roles.filter((r) => r.builtIn
    && (!keyword || r.roleName.includes(keyword) || r.roleKey.includes(keyword))), [roles, keyword]);

  const columnsFor = (): TableProps<Role>['columns'] => [
    { title: '角色编号', dataIndex: 'roleId', width: 100 },
    { title: '角色名称', dataIndex: 'roleName', width: 150 },
    { title: '角色标识', dataIndex: 'roleKey', width: 180 },
    ...(threeAdminsEnabled ? [{
      title: '履职身份', dataIndex: 'adminDutyType' as const, width: 140,
      render: (v: string | undefined) => v ? <StatusTag dictTypeCode={SYS_ADMIN_DUTY_DICT} value={v} /> : <Tag size="small">—</Tag>,
    }] : []),
    { title: '数据范围', dataIndex: 'dataScope', width: 140, render: (v: string) => <StatusTag dictTypeCode={SYS_DATA_SCOPE_DICT} value={v} /> },
    { title: '状态', dataIndex: 'status', width: 90, render: (v: string) => <StatusTag dictTypeCode={DICT_COMMON_STATUS} value={v} /> },
    {
      title: '系统内置', dataIndex: 'builtIn', width: 90,
      render: (v: boolean) => v ? <Tag color="red">是 · 不可删除</Tag> : <Tag>否</Tag>,
    },
    {
      title: '操作', width: 152, fixed: 'right',
      render: (_: unknown, r: Role) => (
        <RowActions actions={[
          { key: 'detail', label: '详情', onClick: () => setDetail(r) },
          {
            key: 'grant', label: '授权', permKey: 'system:role:grant',
            onClick: () => { setGrantRole(r); setChecked([]); },
          },
          // 内置角色不提供删除，只允许停用；此处连停用也隐藏，体现三员角色固化
          ...(!r.builtIn ? [{
            key: 'disable', label: '停用', danger: true,
            onClick: () => Message.info('内置角色不能删除，仅可停用'),
          }] : []),
        ]} />
      ),
    },
  ];

  const tabs = [
    { key: 'normal', title: `常规角色 (${normalRoles.length})` },
    ...(threeAdminsEnabled ? [{ key: 'duty', title: `三员角色 (${dutyRoles.length})` }] : []),
  ];

  const currentList = threeAdminsEnabled && tab === 'duty' ? dutyRoles : normalRoles;

  return (
    <PageContainer>
      <SearchForm
        fields={[
          { field: 'keyword', label: '角色名称', placeholder: '角色名称 / 角色标识' },
        ]}
        onSearch={(v) => setKeyword(v.keyword ?? '')}
        onReset={() => setKeyword('')}
      />

      <Tabs activeTab={tab} onChange={setTab} type="line">
        {tabs.map((t) => <Tabs.TabPane key={t.key} title={t.title} />)}
      </Tabs>

      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16 }}>
        <Space>
          <Permission permKey="system:role:create">
            <Button type="primary" icon={<IconPlus />} onClick={() => Message.info('新增角色功能暂未开放')}>新增角色</Button>
          </Permission>
        </Space>
        <Button icon={<IconRefresh />} onClick={reload}>刷新</Button>
      </div>

      <Table
        rowKey="roleId" columns={columnsFor()} data={currentList}
        pagination={false} scroll={{ x: 1060 }} border={{ wrapper: true }}
      />

      <Drawer title="角色详情" visible={!!detail} onCancel={() => setDetail(null)} footer={null} width={460}>
        {detail && (
          <DetailForm
            header={{
              title: detail.roleName,
              description: `${detail.roleId} · ${detail.roleKey}`,
              extra: <StatusTag dictTypeCode={DICT_COMMON_STATUS} value={detail.status} />,
            }}
            sections={[
              {
                title: '基本信息',
                fields: [
                  { label: '角色编号', value: detail.roleId },
                  { label: '角色名称', value: detail.roleName },
                  { label: '角色标识', value: detail.roleKey },
                  { label: '状态', value: <StatusTag dictTypeCode={DICT_COMMON_STATUS} value={detail.status} /> },
                ],
              },
              {
                title: '权限配置',
                fields: [
                  ...(threeAdminsEnabled ? [{ label: '履职身份', value: detail.adminDutyType ?? '—' }] : []),
                  { label: '数据范围', value: <StatusTag dictTypeCode={SYS_DATA_SCOPE_DICT} value={detail.dataScope} /> },
                  { label: '系统内置', value: detail.builtIn ? '是（系统内置，不可修改和删除）' : '否', full: true },
                ],
              },
            ]}
          />
        )}
      </Drawer>

      <Modal
        title={`角色授权 · ${grantRole?.roleName ?? ''}`}
        visible={!!grantRole} onCancel={() => setGrantRole(null)}
        onOk={() => { Message.success(`已提交 ${checked.length} 项权限标识`); setGrantRole(null); }}
      >
        <p style={{ color: 'var(--color-text-3)', marginTop: 0 }}>
          勾选需要授予的权限；菜单关联的权限仅用于展示，不影响权限判定。
        </p>
        <Checkbox.Group value={checked} onChange={(v) => setChecked(v as string[])} direction="vertical">
          {perms.map((p) => (
            <Checkbox key={p.permissionId} value={p.permKey}>
              <Space size={6}>
                <Tag size="small" color={p.permType === 'MENU' ? 'arcoblue' : p.permType === 'BUTTON' ? 'green' : 'orange'}>{permTypeLabel(p.permType)}</Tag>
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
