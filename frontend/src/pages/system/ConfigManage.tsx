/** 系统配置：A10 按 valueType 渲染控件、C04 本体六属性保持不变 */
import { useEffect, useMemo, useState } from 'react';
import { Table, Space, Tag, Button, Input, InputNumber, Switch, Modal, Form, Message, Select } from '@arco-design/web-react';
import { IconRefresh } from '@arco-design/web-react/icon';
import type { TableProps } from '@arco-design/web-react';
import { PageContainer } from '@/components/PageContainer';
import { SearchForm } from '@/components/SearchForm';
import { Permission } from '@/components/Permission';
import { queryApi, mutateApi, isNoop, explainError, type ApiError } from '@/api/client';
import type { SystemConfig, ValueType } from '@/types/ontology';

interface Editing {
  config: SystemConfig;
  value: string;
}

const valueTypeLabel: Record<ValueType, string> = {
  STRING: '文本',
  NUMBER: '数字',
  BOOLEAN: '布尔',
  JSON: 'JSON',
};

export default function ConfigManage() {
  const [configs, setConfigs] = useState<SystemConfig[]>([]);
  const [editing, setEditing] = useState<Editing | null>(null);
  const [keyword, setKeyword] = useState('');

  const reload = () => { void queryApi.systemConfigs().then(setConfigs); };
  useEffect(reload, []);
  const filtered = useMemo(() => configs.filter((c) => !keyword || c.configKey.includes(keyword) || c.description.includes(keyword)), [configs, keyword]);

  const save = () => {
    if (!editing) return;
    void mutateApi.changeConfigValue(editing.config.configId, editing.value)
      .then((saved) => {
        if (isNoop(saved as unknown as Record<string, unknown>)) {
          Message.info('配置值未变化，无需保存');
        } else {
          Message.success('已保存');
        }
        setEditing(null); reload();
      })
      .catch((e: unknown) => {
        const err = e as ApiError;
        Message.error(err.message || explainError(err.status));
      });
  };

  const renderValueControl = (e: Editing) => {
    const vt: ValueType = e.config.valueType;
    switch (vt) {
      case 'NUMBER':
        return <InputNumber value={Number(e.value) || 0} onChange={(v) => setEditing({ ...e, value: String(v ?? 0) })} style={{ width: '100%' }} />;
      case 'BOOLEAN':
        return <Switch checked={e.value === 'true'} onChange={(v) => setEditing({ ...e, value: String(v) })} />;
      case 'JSON':
        return <Input.TextArea value={e.value} onChange={(v) => setEditing({ ...e, value: v })} autoSize={{ minRows: 3 }} />;
      default:
        return <Input value={e.value} onChange={(v) => setEditing({ ...e, value: v })} />;
    }
  };

  const columns: TableProps<SystemConfig>['columns'] = [
    { title: '配置编号', dataIndex: 'configId', width: 100 },
    { title: '配置键', dataIndex: 'configKey', width: 230, render: (v: string) => <code>{v}</code> },
    {
      title: '取值类型', dataIndex: 'valueType', width: 120,
      render: (v: string) => <Tag color={v === 'JSON' ? 'purple' : 'arcoblue'}>{valueTypeLabel[v as ValueType]}</Tag>,
    },
    {
      title: '配置值', dataIndex: 'configValue', width: 260,
      render: (v: string, r: SystemConfig) => (
        <Space size={6}>
          <code style={{ fontSize: 12, wordBreak: 'break-all' }}>{v.length > 42 ? `${v.slice(0, 42)}…` : v}</code>
          {r.valueType === 'BOOLEAN' && <Tag size="small" color={v === 'true' ? 'green' : 'red'}>{v}</Tag>}
        </Space>
      ),
    },
    { title: '说明', dataIndex: 'description', width: 200 },
    {
      title: '操作', width: 100, fixed: 'right',
      render: (_: unknown, r: SystemConfig) => (
        <Permission permKey="system:config:update">
          <Button size="mini" type="text" onClick={() => setEditing({ config: r, value: r.configValue })}>修改</Button>
        </Permission>
      ),
    },
  ];

  return (
    <PageContainer title="系统配置">
      <SearchForm
        fields={[
          { field: 'keyword', label: '关键字', placeholder: '配置键 / 说明' },
        ]}
        onSearch={(v) => setKeyword(v.keyword ?? '')}
        onReset={() => setKeyword('')}
      />

      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16 }}>
        <div />
        <Button icon={<IconRefresh />} onClick={reload}>刷新</Button>
      </div>

      <Table rowKey="configId" columns={columns} data={filtered}
        pagination={{ pageSize: 8 }} scroll={{ x: 1010 }} border={{ wrapper: true }} />

      <Modal title={`修改配置 · ${editing?.config.configKey ?? ''}`} visible={!!editing} onCancel={() => setEditing(null)} onOk={save}>
        {editing && (
          <Form layout="vertical">
            <Form.Item label="取值类型">
              <Select value={editing.config.valueType} disabled>
                <Select.Option value="STRING">文本</Select.Option>
                <Select.Option value="NUMBER">数字</Select.Option>
                <Select.Option value="BOOLEAN">布尔</Select.Option>
                <Select.Option value="JSON">JSON</Select.Option>
              </Select>
            </Form.Item>
            <Form.Item label="配置值">
              {renderValueControl(editing)}
            </Form.Item>
          </Form>
        )}
      </Modal>
    </PageContainer>
  );
}
