/** 组织管理：A7 停用的单向终态 + A20 有效停用灰显（R1）/ 物化路径 */
import { useEffect, useMemo, useState } from 'react';
import { Table, Space, Tag, Button, Message, Popconfirm, Alert } from '@arco-design/web-react';
import { IconStop, IconPlus } from '@arco-design/web-react/icon';
import type { TableProps } from '@arco-design/web-react';
import { PageContainer } from '@/components/PageContainer';
import { StatusTag } from '@/components/StatusTag';
import { Permission } from '@/components/Permission';
import { queryApi, mutateApi, type ApiError } from '@/api/client';
import { PLATFORM_ORG_ID } from '@/types/ontology';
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
            {r.effectiveStatus === 'DISABLED' && r.status === 'ENABLED' && <Tag size="small" color="gray">祖先停用（灰显）</Tag>}
          </Space>
        );
      },
    },
    { title: 'orgId', dataIndex: 'orgId', width: 110 },
    { title: 'parentId', dataIndex: 'parentId', width: 130, render: (v?: string) => nameOf(v) },
    { title: 'orgPath（物化路径）', dataIndex: 'orgPath', width: 240, render: (v: string) => <code style={{ fontSize: 12 }}>{v}</code> },
    { title: 'tenantId', dataIndex: 'tenantId', width: 120, render: (v: string) => v === 'PLATFORM' ? <Tag color="purple">平台域</Tag> : <Tag>{v}</Tag> },
    { title: 'status', dataIndex: 'status', width: 100, render: (v: string) => <StatusTag dictTypeCode="sys_org_status" value={v} /> },
    {
      title: 'effectiveStatus（派生只读）', dataIndex: 'effectiveStatus', width: 180,
      render: (v: string, r: Organization) => (
        <Space size={4}>
          <StatusTag dictTypeCode="sys_org_status" value={v} />
          {r.status !== v && <Tag size="small" color="orange">由祖先链派生</Tag>}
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
            onClick={() => Message.info('A20：有效停用节点不得挂载新子节点')}
          >新增下级</Button>
          <Permission permKey="system:org:disable">
            <Popconfirm
              title="确认停用该组织？"
              content="A7：停用为单向终态，不提供启用与状态回流；存在下级或成员时禁止物理删除。"
              onOk={() => {
                void mutateApi.disableOrganization(r.orgId).then(() => {
                  Message.success('已停用（A7 单向终态）；OrgTreeChanged 事件已由领域层产生并按 A8 留痕');
                  reload();
                }).catch((e: unknown) => {
                  const err = e as ApiError;
                  Message.error(`${err.status} ${err.axiom ?? ''}：${err.message ?? '停用失败'}`);
                });
              }}
            >
              <Button size="mini" type="text" status="danger" icon={<IconStop />}
                disabled={r.status === 'DISABLED' || r.orgId === PLATFORM_ORG_ID}>停用</Button>
            </Popconfirm>
          </Permission>
        </Space>
      ),
    },
  ];

  return (
    <PageContainer
      title="组织管理"
      subtitle="本体概念：Organization（单父树 + OrgPath 物化路径）"
      axiomNote="A7/V2.4：停用为单向终态（ENABLED→DISABLED，幂等），不提供 enable()、不做状态回流、不新增 DELETED 态；R1：effectiveStatus 由祖先链 AND 派生且不持久化，树展示灰显，禁止在有效停用分支挂新子组织或新成员。A20：根组织不得移动。"
      extra={<Alert type="warning" content="页面不提供「删除」与「启用」按钮，均为本体禁令" />}
    >
      <Table
        rowKey="orgId" columns={columns} data={sorted}
        pagination={false} scroll={{ x: 1500 }} border={{ wrapper: true, cell: true }}
      />
    </PageContainer>
  );
}
