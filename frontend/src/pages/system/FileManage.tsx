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
      setRejected(`${file.name}：不能上传 0 字节的空文件`);
      return false;
    }
    Message.success(`${file.name}（${formatSize(file.size)}）校验通过`);
    return false; // 演示版不真正上传
  };

  const columns: TableProps<FileResource>['columns'] = [
    { title: 'fileId', dataIndex: 'fileId', width: 100 },
    { title: 'fileName', dataIndex: 'fileName', width: 220 },
    { title: 'mimeType', dataIndex: 'mimeType', width: 220, render: (v: string) => <code style={{ fontSize: 11 }}>{v}</code> },
    { title: 'fileSize', dataIndex: 'fileSize', width: 120, render: (v: number) => <Tag color={v > 0 ? 'green' : 'red'}>{formatSize(v)}</Tag> },
    { title: 'bizModule', dataIndex: 'bizModule', width: 110 },
    { title: 'storageKey', dataIndex: 'storageKey', width: 230, render: (v: string) => <code style={{ fontSize: 12 }}>{v}</code> },
    { title: 'uploadedBy', dataIndex: 'uploadedBy', width: 110 },
    {
      title: '操作', width: 120, fixed: 'right',
      render: (_: unknown, r: FileResource) => (
        <Permission permKey="system:file:delete">
          <Popconfirm
            title="确认删除文件？"
            content="删除后文件将不再显示，存储空间会由系统在后台清理。"
            onOk={() => {
              void mutateApi.deleteFile(r.fileId).then(() => {
                Message.success('已删除');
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
      subtitle="管理已上传文件及其元数据"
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
