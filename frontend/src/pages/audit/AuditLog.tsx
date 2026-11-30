/** 操作日志：A8 append-only 只读、A17 审计独占读、A23 costMs=-1 哨兵过滤 */
import { useEffect, useMemo, useState } from 'react';
import { Table, Tag, Button, Message, Drawer, Descriptions, Input, Alert, Grid } from '@arco-design/web-react';
import { IconDownload, IconEye } from '@arco-design/web-react/icon';
import type { TableProps } from '@arco-design/web-react';
import { PageContainer } from '@/components/PageContainer';
import { Permission } from '@/components/Permission';
import { queryApi } from '@/api/client';
import { useSessionStore } from '@/store/sessionStore';
import { PLATFORM_TENANT_ID } from '@/types/ontology';
import type { OperationLog } from '@/types/ontology';

const { Row, Col } = Grid;

/** A23 款 2：-1 不得参与任何耗时聚合 / P99 / 排序 / 告警阈值计算 */
function isKnownCost(v: number): boolean { return v >= 0; }

export default function AuditLog() {
  const [logs, setLogs] = useState<OperationLog[]>([]);
  const [keyword, setKeyword] = useState('');
  const [detail, setDetail] = useState<OperationLog | null>(null);
  const canReadAudit = useSessionStore((s) => s.canReadAudit);
  const session = useSessionStore((s) => s.session);

  useEffect(() => { void queryApi.operationLogs().then(setLogs); }, []);

  // A17：平台审计员仅可读 PLATFORM 哨兵域自身日志，不得读任何真实租户日志（A15 优先）
  const scoped = useMemo(() => {
    if (session?.dutyScope === 'PLATFORM' && session.activeDuty === 'AUDIT_ADMIN') {
      return logs.filter((l) => l.tenantId === PLATFORM_TENANT_ID);
    }
    return logs;
  }, [logs, session]);

  const filtered = useMemo(() => scoped.filter((l) =>
    !keyword || l.username.includes(keyword) || l.operation.includes(keyword) || l.requestUri.includes(keyword),
  ), [scoped, keyword]);

  const knownCosts = useMemo(() => filtered.map((l) => l.costMs).filter(isKnownCost), [filtered]);
  const avg = knownCosts.length ? Math.round(knownCosts.reduce((a, b) => a + b, 0) / knownCosts.length) : 0;
  const unknownCount = filtered.length - knownCosts.length;

  if (!canReadAudit()) {
    return (
      <PageContainer title="操作日志" subtitle="本体概念：OperationLog（append-only 审计记录）">
        <Alert type="error" content="A17 审计独占公理：完整明细读权限仅 AUDIT_ADMIN。SYS_ADMIN / SEC_ADMIN 零读权限（C10 映射为 HTTP 403）。请在右上角切换履职身份为「审计管理员」。" />
      </PageContainer>
    );
  }

  const columns: TableProps<OperationLog>['columns'] = [
    { title: 'logId', dataIndex: 'logId', width: 90 },
    { title: 'occurredAt', dataIndex: 'occurredAt', width: 165 },
    { title: '操作人', dataIndex: 'username', width: 110 },
    { title: '模块', dataIndex: 'module', width: 110 },
    { title: '操作', dataIndex: 'operation', width: 150 },
    { title: 'requestUri', dataIndex: 'requestUri', width: 200, render: (v: string) => <code style={{ fontSize: 12 }}>{v}</code> },
    { title: 'httpMethod', dataIndex: 'httpMethod', width: 110, render: (v: string) => <Tag size="small">{v}</Tag> },
    {
      title: 'resultStatus', dataIndex: 'resultStatus', width: 120,
      render: (v: string) => <Tag color={v === 'SUCCESS' ? 'green' : 'red'} size="small">{v}</Tag>,
    },
    {
      title: 'costMs', dataIndex: 'costMs', width: 110,
      // A23：-1 是未知哨兵，不参与排序，展示为「—」
      sorter: (a, b) => (isKnownCost(a.costMs) && isKnownCost(b.costMs)) ? a.costMs - b.costMs : 0,
      render: (v: number) => v === -1 ? <Tag size="small" color="gray">未知（-1 哨兵）</Tag> : `${v} ms`,
    },
    {
      title: '操作', width: 100, fixed: 'right',
      render: (_: unknown, r: OperationLog) => (
        // A8：纯只读，无编辑、无删除
        <Button size="mini" type="text" icon={<IconEye />} onClick={() => setDetail(r)}>明细</Button>
      ),
    },
  ];

  return (
    <PageContainer
      title="操作日志"
      subtitle="本体概念：OperationLog（A8 append-only，禁止更新与删除）"
      axiomNote="A17：读权限仅 AUDIT_ADMIN，且审计员读取日志的行为本身也入日志（防监守自盗）；平台审计员仅可读 PLATFORM 哨兵域自身日志，不得读任何真实租户日志。A23：costMs = -1 是未知/未采集哨兵，不得参与任何耗时聚合、P99、排序或告警阈值计算。A22：重复操作只有 OperationLog 留痕，不产生领域事件。"
      extra={
        <Permission permKey="audit:log:export">
          <Button icon={<IconDownload />} onClick={() => Message.info('A12：导出同样受 A8 脱敏约束')}>导出</Button>
        </Permission>
      }
    >
      <Row gutter={16} style={{ marginBottom: 16 }}>
        <Col span={16}>
          <Input.Search placeholder="按操作人 / 操作 / URI 检索" allowClear onSearch={setKeyword} style={{ maxWidth: 420 }} />
        </Col>
        <Col span={8} style={{ textAlign: 'right', color: 'var(--color-text-3)', fontSize: 13 }}>
          有效耗时样本 {knownCosts.length} 条 · 平均 {avg} ms · 已排除 {unknownCount} 条 -1 哨兵
        </Col>
      </Row>
      <Table rowKey="logId" columns={columns} data={filtered}
        pagination={{ pageSize: 8, showTotal: true }} scroll={{ x: 1400 }} border={{ wrapper: true, cell: true }} />

      <Drawer title="日志明细（脱敏后）" visible={!!detail} onCancel={() => setDetail(null)} footer={null} width={520}>
        {detail && <Descriptions column={1} data={[
          { label: 'logId', value: detail.logId },
          { label: 'occurredAt', value: detail.occurredAt },
          { label: 'tenantId', value: detail.tenantId ?? '—' },
          { label: 'identityId（跨租户自然人）', value: detail.identityId },
          { label: 'userId / username', value: `${detail.userId} / ${detail.username}` },
          { label: 'module / operation', value: `${detail.module} / ${detail.operation}` },
          { label: 'requestUri', value: detail.requestUri },
          { label: 'httpMethod', value: detail.httpMethod },
          { label: 'requestParams（脱敏）', value: detail.requestParams },
          { label: 'resultStatus', value: detail.resultStatus },
          { label: 'errorMsg（截断 2000）', value: detail.errorMsg || '—' },
          { label: 'costMs', value: detail.costMs === -1 ? '未知（哨兵，不参与聚合）' : `${detail.costMs} ms` },
        ]} />}
      </Drawer>
    </PageContainer>
  );
}
