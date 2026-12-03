/** 组织管理：A7 停用的单向终态 + A20 有效停用灰显（R1）/ 物化路径 */
import { useEffect, useMemo, useState } from 'react';
import { Table, Space, Tag, Button, Message, Popconfirm, Alert } from '@arco-design/web-react';
import { IconStop, IconPlus } from '@arco-design/web-react/icon';
import type { TableProps } from '@arco-design/web-react';
import { PageContainer } from '@/components/PageContainer';
import { StatusTag } from '@/components/StatusTag';
import { Permission } from '@/components/Permission';
import { queryApi, mutateApi, type ApiError } from '@/api/client';
import type { Organization } from '@/types/ontology';

export default function OrgManage() {
  const [orgs, setOrgs] = useState<Organization[]>([]);
  const reload = () => { void queryApi.organizations().then(setOrgs); };
  useEffect(reload, []);

  const sorted = useMemo(() => [...orgs].sort((a, b) => a.orgPath.localeCompare(b.orgPath)), [orgs]);
  const nameOf = (id?: string) => id ? (orgs.find((o) => o.orgId === id)?.orgName ?? id) : '—（根节点）';

  const columns: TableProps<Organization>['columns'] = [
    {
      title: '组织名称', dataIndex: 'orgName', width: 200,
      render: (v: string, r: Organization) => {
        const depth = r.orgPath.split('/').filter(Boolean).length - 1;
        return (
          <Space size={4} style={{ paddingLeft: depth * 16, opacity: r.effectiveStatus === 'DISABLED' ? 0.5 : 1 }}>
            <span>{v}</span>
            {r.effectiveStatus === 'DISABLED' && r.status === 'ENABLED' && <Tag size="small" color="gray">上级已停用</Tag>}
          </Space>
        );
      },
    },
    { title: 'orgId', dataIndex: 'orgId', width: 110 },
    { title: 'parentId', dataIndex: 'parentId', width: 130, render: (v?: string) => nameOf(v) },
    { title: '组织路径', dataIndex: 'orgPath', width: 240, render: (v: string) => <code style={{ fontSize: 12 }}>{v}</code> },
    { title: 'status', dataIndex: 'status', width: 100, render: (v: string) => <StatusTag dictTypeCode="sys_org_status" value={v} /> },
    {
      title: '有效状态', dataIndex: 'effectiveStatus', width: 180,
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
                  Message.error(`${err.status} ${err.axiom ?? ''}：${err.message ?? '停用失败'}`);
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
    <PageContainer
      title="组织管理"
      subtitle="管理组织架构及其层级关系"
      extra={<Alert type="warning" content="组织停用后不可重新启用，也不提供删除操作。" />}
    >
      <Table
        rowKey="orgId" columns={columns} data={sorted}
        pagination={false} scroll={{ x: 1500 }} border={{ wrapper: true, cell: true }}
      />
    </PageContainer>
  );
}
