/** 文件管理：A23 款 1（fileSize > 0，0 字节非法）、A12 逻辑删除 + 异步物理清理 */
import { useEffect, useMemo, useState } from 'react';
import { Table, Space, Tag, Button, Message, Popconfirm, Upload, Alert, Input } from '@arco-design/web-react';
import { IconDelete, IconUpload } from '@arco-design/web-react/icon';
import type { TableProps } from '@arco-design/web-react';
import { PageContainer } from '@/components/PageContainer';
import { Permission } from '@/components/Permission';
import { queryApi, mutateApi, type ApiError } from '@/api/client';
import type { FileResource } from '@/types/ontology';

function formatSize(n: number): string {
  if (n < 1024) return `${n} B`;
  if (n < 1024 * 1024) return `${(n / 1024).toFixed(1)} KB`;
  return `${(n / 1024 / 1024).toFixed(2)} MB`;
}

export default function FileManage() {
  const [files, setFiles] = useState<FileResource[]>([]);
  const [keyword, setKeyword] = useState('');
  const [rejected, setRejected] = useState<string | null>(null);

  const reload = () => { void queryApi.files().then(setFiles); };
  useEffect(reload, []);

  const filtered = useMemo(() => files.filter((f) => !keyword || f.fileName.includes(keyword) || f.bizModule.includes(keyword)), [files, keyword]);

  const handleBeforeUpload = (file: File) => {
    // A23 款 1：0 字节空文件为非法值，FileSize 构造期即按 A12 拒绝
    if (file.size <= 0) {
      setRejected(`${file.name}：0 字节空文件违反 A23（fileSize > 0），已在构造期拒绝`);
      return false;
    }
    Message.success(`${file.name}（${formatSize(file.size)}）通过 A23 值域校验；类型白名单由 FileTypeWhitelistSpec 校验`);
    return false; // 演示版不真正上传
  };

  const columns: TableProps<FileResource>['columns'] = [
    { title: 'fileId', dataIndex: 'fileId', width: 100 },
    { title: 'fileName', dataIndex: 'fileName', width: 220 },
    { title: 'mimeType', dataIndex: 'mimeType', width: 220, render: (v: string) => <code style={{ fontSize: 11 }}>{v}</code> },
    { title: 'fileSize', dataIndex: 'fileSize', width: 120, render: (v: number) => <Tag color={v > 0 ? 'green' : 'red'}>{formatSize(v)}</Tag> },
    { title: 'bizModule', dataIndex: 'bizModule', width: 110 },
    { title: 'storageKey（含租户前缀）', dataIndex: 'storageKey', width: 230, render: (v: string) => <code style={{ fontSize: 12 }}>{v}</code> },
    { title: 'tenantId', dataIndex: 'tenantId', width: 110 },
    { title: 'uploadedBy', dataIndex: 'uploadedBy', width: 110 },
    {
      title: '操作', width: 120, fixed: 'right',
      render: (_: unknown, r: FileResource) => (
        <Permission permKey="system:file:delete">
          <Popconfirm
            title="确认删除文件？"
            content="A12：这是逻辑删除，二进制流由 infrastructure 异步物理清理，不做「已彻底清除」的即时反馈。"
            onOk={() => {
              void mutateApi.deleteFile(r.fileId).then(() => {
                Message.success('已逻辑删除；FileDeleted 事件已由领域层产生并按 A8 留痕（A12 异步物理清理由生产适配器承担）');
                reload();
              }).catch((e: unknown) => {
                const err = e as ApiError;
                Message.error(`${err.status} ${err.axiom ?? ''}：${err.message ?? '删除失败'}`);
              });
            }}
          >
            <Button size="mini" type="text" status="danger" icon={<IconDelete />}>删除</Button>
          </Popconfirm>
        </Permission>
      ),
    },
  ];

  return (
    <PageContainer
      title="文件管理"
      subtitle="本体概念：FileResource（只存元数据，不含二进制流）"
      axiomNote="A23 款 1：fileSize 值域 long > 0，0 字节空文件为非法值，上传入口在 FileSize 构造期即拒绝；A12：只存元数据，逻辑删除 + 异步物理清理；A1：storageKey 含租户前缀，按租户隔离（C09 兜底在查询/仓储层）。"
      extra={
        <Space>
          <Permission permKey="system:file:upload">
            <Upload beforeUpload={handleBeforeUpload} showUploadList={false}>
              <Button type="primary" icon={<IconUpload />}>上传文件</Button>
            </Upload>
          </Permission>
        </Space>
      }
    >
      {rejected && <Alert type="error" closable content={rejected} onClose={() => setRejected(null)} style={{ marginBottom: 16 }} />}
      <Input.Search
        placeholder="按文件名 / 业务模块检索"
        allowClear
        onSearch={setKeyword}
        style={{ maxWidth: 320, marginBottom: 16 }}
      />
      <Table
        rowKey="fileId" columns={columns} data={filtered}
        pagination={{ pageSize: 8 }} scroll={{ x: 1450 }} border={{ wrapper: true, cell: true }}
      />
    </PageContainer>
  );
}
