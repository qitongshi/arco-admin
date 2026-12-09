/** 操作日志：A8 append-only 只读、A17 审计独占读、A23 costMs=-1 哨兵过滤 */
import { useEffect, useMemo, useState } from 'react';
import { Table, Tag, Button, Message, Drawer, Alert, Space } from '@arco-design/web-react';
import { IconDownload, IconEye, IconRefresh } from '@arco-design/web-react/icon';
import type { TableProps } from '@arco-design/web-react';
import { PageContainer } from '@/components/PageContainer';
import { DetailForm } from '@/components/DetailForm';
import { SearchForm } from '@/components/SearchForm';
import { RowActions } from '@/components/RowActions';
import { Permission } from '@/components/Permission';
import { queryApi } from '@/api/client';
import { useSessionStore } from '@/store/sessionStore';
import type { OperationLog } from '@/types/ontology';

/** A23 款 2：-1 不得参与任何耗时聚合 / P99 / 排序 / 告警阈值计算 */
function isKnownCost(v: number): boolean { return v >= 0; }

export default function AuditLog() {
  const [logs, setLogs] = useState<OperationLog[]>([]);
  const [keyword, setKeyword] = useState('');
  const [detail, setDetail] = useState<OperationLog | null>(null);
  const canReadAudit = useSessionStore((s) => s.canReadAudit);
  const threeAdminsEnabled = useSessionStore((s) => s.session?.threeAdminsEnabled === true);

  const reload = () => { void queryApi.operationLogs().then(setLogs); };
  useEffect(reload, []);

  const filtered = useMemo(() => logs.filter((l) =>
    !keyword || l.username.includes(keyword) || l.operation.includes(keyword) || l.requestUri.includes(keyword),
  ), [logs, keyword]);

  const knownCosts = useMemo(() => filtered.map((l) => l.costMs).filter(isKnownCost), [filtered]);
  const avg = knownCosts.length ? Math.round(knownCosts.reduce((a, b) => a + b, 0) / knownCosts.length) : 0;
  const unknownCount = filtered.length - knownCosts.length;

  if (!canReadAudit()) {
    return (
      <PageContainer>
        <Alert type="error" content={threeAdminsEnabled
          ? '操作日志的完整明细仅审计管理员可查看。请在右上角切换身份为「审计管理员」。'
          : '你没有查看操作日志的权限，请联系管理员开通。'} />
      </PageContainer>
    );
  }

  const columns: TableProps<OperationLog>['columns'] = [
    { title: '日志编号', dataIndex: 'logId', width: 90 },
    { title: '发生时间', dataIndex: 'occurredAt', width: 165 },
    { title: '操作人', dataIndex: 'username', width: 110 },
    { title: '模块', dataIndex: 'module', width: 110 },
    { title: '操作', dataIndex: 'operation', width: 150 },
    { title: '请求地址', dataIndex: 'requestUri', width: 200, render: (v: string) => <code style={{ fontSize: 12 }}>{v}</code> },
    { title: '请求方法', dataIndex: 'httpMethod', width: 110, render: (v: string) => <Tag size="small">{v}</Tag> },
    {
      title: '结果', dataIndex: 'resultStatus', width: 120,
      render: (v: string) => <Tag color={v === 'SUCCESS' ? 'green' : 'red'} size="small">{v}</Tag>,
    },
    {
      title: '耗时', dataIndex: 'costMs', width: 110,
      // A23：-1 是未知哨兵，不参与排序，展示为「—」
      sorter: (a, b) => (isKnownCost(a.costMs) && isKnownCost(b.costMs)) ? a.costMs - b.costMs : 0,
      render: (v: number) => v === -1 ? <Tag size="small" color="gray">未采集</Tag> : `${v} ms`,
    },
    {
      title: '操作', width: 92, fixed: 'right',
      render: (_: unknown, r: OperationLog) => (
        // 纯只读，无编辑、无删除
        <RowActions actions={[{
          key: 'detail', label: '明细', icon: <IconEye />,
          onClick: () => setDetail(r),
        }]} />
      ),
    },
  ];

  return (
    <PageContainer>
      <SearchForm
        fields={[
          { field: 'keyword', label: '关键字', placeholder: '操作人 / 操作 / 请求地址' },
        ]}
        onSearch={(v) => setKeyword(v.keyword ?? '')}
        onReset={() => setKeyword('')}
      />

      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16 }}>
        <Permission permKey="audit:log:export">
          <Button icon={<IconDownload />} onClick={() => Message.info('导出内容已做脱敏处理')}>导出</Button>
        </Permission>
        <Space size={16}>
          <span style={{ color: 'var(--color-text-3)', fontSize: 13 }}>
            有效耗时记录 {knownCosts.length} 条 · 平均 {avg} ms · 未采集 {unknownCount} 条
          </span>
          <Button icon={<IconRefresh />} onClick={reload}>刷新</Button>
        </Space>
      </div>

      <Table rowKey="logId" columns={columns} data={filtered}
        pagination={{ pageSize: 10, showTotal: true }} scroll={{ x: 1265 }} border={{ wrapper: true }} />

      <Drawer title="日志明细（脱敏后）" visible={!!detail} onCancel={() => setDetail(null)} footer={null} width={520}>
        {detail && <DetailForm
          header={{
            title: `${detail.module} / ${detail.operation}`,
            description: `${detail.logId} · ${detail.occurredAt}`,
            extra: <Tag color={detail.resultStatus === 'SUCCESS' ? 'green' : 'red'}>{detail.resultStatus}</Tag>,
          }}
          sections={[
            {
              title: '操作主体',
              fields: [
                { label: '日志编号', value: detail.logId },
                { label: '发生时间', value: detail.occurredAt },
                { label: '身份标识', value: detail.identityId },
                { label: '用户 / 账号', value: `${detail.userId} / ${detail.username}` },
                { label: '模块 / 操作', value: `${detail.module} / ${detail.operation}` },
              ],
            },
            {
              title: '请求信息',
              fields: [
                { label: '请求地址', value: detail.requestUri, full: true },
                { label: '请求方法', value: detail.httpMethod },
                { label: '结果', value: detail.resultStatus },
                { label: '耗时', value: detail.costMs === -1 ? '未采集' : `${detail.costMs} ms` },
                { label: '请求参数（脱敏）', value: detail.requestParams, full: true },
                { label: '错误信息', value: detail.errorMsg || '—', full: true },
              ],
            },
          ]}
        />}
      </Drawer>
    </PageContainer>
  );
}
