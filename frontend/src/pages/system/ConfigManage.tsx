/** 系统配置：A10 按 valueType 渲染控件、A15 平台域隔离、C04 不持久化 tenantId */
import { useEffect, useMemo, useState } from 'react';
import { Table, Space, Tag, Button, Input, InputNumber, Switch, Modal, Form, Message, Select } from '@arco-design/web-react';
import type { TableProps } from '@arco-design/web-react';
import { PageContainer } from '@/components/PageContainer';
import { Permission } from '@/components/Permission';
import { queryApi, mutateApi, isNoop, type ApiError } from '@/api/client';
import type { SystemConfig, ValueType } from '@/types/ontology';

interface Editing {
  config: SystemConfig;
  value: string;
}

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
          Message.info('A22：目标值与当前相同，幂等无操作，不产生 ConfigChanged 事件');
        } else {
          Message.success('已保存；A10 类型匹配 / A15 域隔离已由后端领域层校验');
        }
        setEditing(null); reload();
      })
      .catch((e: unknown) => {
        const err = e as ApiError;
        Message.error(`${err.status} ${err.axiom ?? ''}：${err.message ?? '保存失败'}`);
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
    { title: 'configId', dataIndex: 'configId', width: 100 },
    { title: 'configKey', dataIndex: 'configKey', width: 230, render: (v: string) => <code>{v}</code> },
    {
      title: 'valueType', dataIndex: 'valueType', width: 120,
      render: (v: string) => <Tag color={v === 'JSON' ? 'purple' : 'arcoblue'}>{v}</Tag>,
    },
    {
      title: 'configValue', dataIndex: 'configValue', width: 260,
      render: (v: string, r: SystemConfig) => (
        <Space size={6}>
          <code style={{ fontSize: 12, wordBreak: 'break-all' }}>{v.length > 42 ? `${v.slice(0, 42)}…` : v}</code>
          {r.valueType === 'BOOLEAN' && <Tag size="small" color={v === 'true' ? 'green' : 'red'}>{v}</Tag>}
        </Space>
      ),
    },
    {
      title: 'scope', dataIndex: 'scope', width: 120,
      render: (v: string) => <Tag color={v === 'PLATFORM' ? 'purple' : 'arcoblue'}>{v}</Tag>,
    },
    { title: 'description', dataIndex: 'description', width: 200 },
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
    <PageContainer
      title="系统配置"
      subtitle="本体概念：SystemConfig（键值形态的全局/租户级基础配置）"
      axiomNote="A10：configValue 必须与 valueType 匹配，TENANT 覆盖 PLATFORM；A15：scope=PLATFORM 的配置仅平台域可读写；C04：SystemConfig 不持久化 tenantId（本体 §3 六属性不变，租户维度只是查询参数/事件分区/存储层物理列），前端 TS interface 不含 tenantId 字段；A22：值未变即幂等，不发 ConfigChanged 事件。"
      extra={<Input.Search placeholder="按 configKey / 描述检索" allowClear onSearch={setKeyword} style={{ width: 280 }} />}
    >
      <Table rowKey="configId" columns={columns} data={filtered}
        pagination={{ pageSize: 8 }} scroll={{ x: 1250 }} border={{ wrapper: true, cell: true }} />

      <Modal title={`修改配置 · ${editing?.config.configKey ?? ''}`} visible={!!editing} onCancel={() => setEditing(null)} onOk={save}>
        {editing && (
          <Form layout="vertical">
            <Form.Item label="valueType（不可变）">
              <Select value={editing.config.valueType} disabled>
                <Select.Option value="STRING">STRING</Select.Option>
                <Select.Option value="NUMBER">NUMBER</Select.Option>
                <Select.Option value="BOOLEAN">BOOLEAN</Select.Option>
                <Select.Option value="JSON">JSON</Select.Option>
              </Select>
            </Form.Item>
            <Form.Item label={`configValue（A10：必须与 ${editing.config.valueType} 匹配）`}>
              {renderValueControl(editing)}
            </Form.Item>
            <Form.Item label="scope">
              <Tag color={editing.config.scope === 'PLATFORM' ? 'purple' : 'arcoblue'}>{editing.config.scope}</Tag>
            </Form.Item>
          </Form>
        )}
      </Modal>
    </PageContainer>
  );
}
