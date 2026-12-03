/** 文件管理：A23 款 1（fileSize > 0，0 字节非法）、A12 逻辑删除 + 异步物理清理 */
import { useEffect, useMemo, useState } from 'react';
import { Table, Tag, Button, Message, Popconfirm, Upload, Alert } from '@arco-design/web-react';
import { IconDelete, IconUpload, IconRefresh } from '@arco-design/web-react/icon';
import type { TableProps } from '@arco-design/web-react';
import { PageContainer } from '@/components/PageContainer';
import { SearchForm } from '@/components/SearchForm';
import { Permission } from '@/components/Permission';
import { queryApi, mutateApi, explainError, type ApiError } from '@/api/client';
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
    { title: '文件编号', dataIndex: 'fileId', width: 100 },
    { title: '文件名', dataIndex: 'fileName', width: 200 },
    { title: '媒体类型', dataIndex: 'mimeType', width: 160, render: (v: string) => <code title={v} style={{ fontSize: 11, display: 'block', overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{v}</code> },
    { title: '大小', dataIndex: 'fileSize', width: 110, render: (v: number) => <Tag color={v > 0 ? 'green' : 'red'}>{formatSize(v)}</Tag> },
    { title: '业务模块', dataIndex: 'bizModule', width: 100 },
    { title: '存储路径', dataIndex: 'storageKey', width: 210, render: (v: string) => <code title={v} style={{ fontSize: 12, display: 'block', overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{v}</code> },
    { title: '上传人', dataIndex: 'uploadedBy', width: 100 },
    {
      title: '操作', width: 110, fixed: 'right',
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
                Message.error(err.message || explainError(err.status));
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
    <PageContainer title="文件管理">
      {rejected && <Alert type="error" closable content={rejected} onClose={() => setRejected(null)} style={{ marginBottom: 16 }} />}
      <SearchForm
        fields={[
          { field: 'keyword', label: '关键字', placeholder: '文件名 / 业务模块' },
        ]}
        onSearch={(v) => setKeyword(v.keyword ?? '')}
        onReset={() => setKeyword('')}
      />

      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16 }}>
        <Permission permKey="system:file:upload">
          <Upload beforeUpload={handleBeforeUpload} showUploadList={false}>
            <Button type="primary" icon={<IconUpload />}>上传文件</Button>
          </Upload>
        </Permission>
        <Button icon={<IconRefresh />} onClick={reload}>刷新</Button>
      </div>

      <Table
        rowKey="fileId" columns={columns} data={filtered}
        pagination={{ pageSize: 8 }} scroll={{ x: 1090 }} border={{ wrapper: true }}
      />
    </PageContainer>
  );
}
