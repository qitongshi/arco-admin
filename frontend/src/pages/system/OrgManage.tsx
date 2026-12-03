/** 组织管理：A7 停用的单向终态 + A20 有效停用灰显（R1）/ 物化路径 */
import { useEffect, useMemo, useState } from 'react';
import { Table, Space, Tag, Button, Message, Popconfirm, Alert } from '@arco-design/web-react';
import { IconStop, IconPlus, IconRefresh } from '@arco-design/web-react/icon';
import type { TableProps } from '@arco-design/web-react';
import { PageContainer } from '@/components/PageContainer';
import { SearchForm } from '@/components/SearchForm';
import { StatusTag } from '@/components/StatusTag';
import { Permission } from '@/components/Permission';
import { queryApi, mutateApi, explainError, type ApiError } from '@/api/client';
import type { Organization } from '@/types/ontology';

export default function OrgManage() {
  const [orgs, setOrgs] = useState<Organization[]>([]);
  const [keyword, setKeyword] = useState('');
  const reload = () => { void queryApi.organizations().then(setOrgs); };
  useEffect(reload, []);

  const sorted = useMemo(() => [...orgs]
    .filter((o) => !keyword || o.orgName.includes(keyword) || o.orgId.includes(keyword))
    .sort((a, b) => a.orgPath.localeCompare(b.orgPath)), [orgs, keyword]);
  const nameOf = (id?: string) => id ? (orgs.find((o) => o.orgId === id)?.orgName ?? id) : '—（根节点）';

  const columns: TableProps<Organization>['columns'] = [
    {
      title: '组织名称', dataIndex: 'orgName', width: 240,
      render: (v: string, r: Organization) => {
        const depth = r.orgPath.split('/').filter(Boolean).length - 1;
        return (
          <span style={{ display: 'inline-block', paddingLeft: depth * 16, opacity: r.effectiveStatus === 'DISABLED' ? 0.5 : 1, whiteSpace: 'nowrap' }}>
            {v}
          </span>
        );
      },
    },
    { title: '组织编号', dataIndex: 'orgId', width: 110 },
    { title: '上级组织', dataIndex: 'parentId', width: 130, render: (v?: string) => nameOf(v) },
    { title: '组织路径', dataIndex: 'orgPath', width: 240, render: (v: string) => <code style={{ fontSize: 12 }}>{v}</code> },
    { title: '状态', dataIndex: 'status', width: 100, render: (v: string) => <StatusTag dictTypeCode="sys_org_status" value={v} /> },
    {
      title: '有效状态', dataIndex: 'effectiveStatus', width: 245,
      render: (v: string, r: Organization) => (
        <Space size={4}>
          <StatusTag dictTypeCode="sys_org_status" value={v} />
          {r.status !== v && <Tag size="small" color="orange">继承自上级</Tag>}
        </Space>
      ),
    },
    {
      title: '操作', width: 220, fixed: 'right',
      render: (_: unknown, r: Organization) => (
        <Space>
          <Button
            size="mini" type="text" icon={<IconPlus />}
            disabled={r.effectiveStatus === 'DISABLED'}
            onClick={() => Message.info('已停用的组织不能新增下级')}
          >新增下级</Button>
          <Permission permKey="system:org:disable">
            <Popconfirm
              title="确认停用该组织？"
              content="组织停用后不可重新启用；存在下级组织或成员时不能删除。"
              onOk={() => {
                void mutateApi.disableOrganization(r.orgId).then(() => {
                  Message.success('已停用');
                  reload();
                }).catch((e: unknown) => {
                  const err = e as ApiError;
                  Message.error(err.message || explainError(err.status));
                });
              }}
            >
              <Button size="mini" type="text" status="danger" icon={<IconStop />}
                disabled={r.status === 'DISABLED'}>停用</Button>
            </Popconfirm>
          </Permission>
        </Space>
      ),
    },
  ];

  return (
    <PageContainer title="组织管理">
      <SearchForm
        fields={[
          { field: 'keyword', label: '组织名称', placeholder: '组织名称 / 组织编号' },
        ]}
        onSearch={(v) => setKeyword(v.keyword ?? '')}
        onReset={() => setKeyword('')}
      />

      <Alert type="warning" content="组织停用后不可重新启用，也不提供删除操作。" style={{ marginBottom: 16 }} />

      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16 }}>
        <Space>
          <Permission permKey="system:org:create">
            <Button type="primary" icon={<IconPlus />} onClick={() => Message.info('新增组织功能暂未开放')}>新增组织</Button>
          </Permission>
        </Space>
        <Button icon={<IconRefresh />} onClick={reload}>刷新</Button>
      </div>

      <Table
        rowKey="orgId" columns={columns} data={sorted}
        pagination={false} scroll={{ x: 1285 }} border={{ wrapper: true }}
      />
    </PageContainer>
  );
}
