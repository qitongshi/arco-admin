/** 字典管理：A9 唯一下拉来源、A18 系统状态字典固化、A19 状态回流双向且幂等 */
import { useEffect, useMemo, useState } from 'react';
import { Table, Space, Tag, Button, Grid, Card, Message, Popconfirm, Modal, Form, Input, InputNumber } from '@arco-design/web-react';
import { IconPlus } from '@arco-design/web-react/icon';
import type { TableProps } from '@arco-design/web-react';
import { PageContainer } from '@/components/PageContainer';
import { StatusTag } from '@/components/StatusTag';
import { Permission } from '@/components/Permission';
import { dictionaryApi } from '@/api/client';
import { useDictionaryStore } from '@/store/dictionaryStore';
import { DICT_MEMBER_STATUS, DICT_IDENTITY_STATUS } from '@/types/ontology';
import type { DictionaryType, DictionaryItem } from '@/types/ontology';

const { Row, Col } = Grid;
const FROZEN_CODES: readonly string[] = [DICT_MEMBER_STATUS, DICT_IDENTITY_STATUS];

export default function DictManage() {
  const [types, setTypes] = useState<DictionaryType[]>([]);
  const [items, setItems] = useState<DictionaryItem[]>([]);
  const [selectedCode, setSelectedCode] = useState<string>(DICT_MEMBER_STATUS);
  const [modalOpen, setModalOpen] = useState(false);
  const [form] = Form.useForm();
  const invalidate = useDictionaryStore((s) => s.invalidate);

  useEffect(() => {
    void Promise.all([dictionaryApi.listTypes(), dictionaryApi.listAllItems()])
      .then(([t, i]) => { setTypes(t); setItems(i); });
  }, []);

  const selectedType = types.find((t) => t.dictTypeCode === selectedCode);
  const frozen = selectedType ? FROZEN_CODES.includes(selectedType.dictTypeCode) : false;
  const builtIn = selectedType?.builtIn ?? false;

  const filteredItems = useMemo(
    () => items.filter((i) => selectedType && i.dictTypeId === selectedType.dictTypeId)
      .sort((a, b) => a.sortOrder - b.sortOrder),
    [items, selectedType],
  );

  const typeColumns: TableProps<DictionaryType>['columns'] = [
    { title: '类型编码', dataIndex: 'dictTypeCode', render: (v: string, r: DictionaryType) => (
      <Space direction="vertical" size={2}>
        <code style={{ fontSize: 12, whiteSpace: 'nowrap' }}>{v}</code>
        {(FROZEN_CODES.includes(v) || r.builtIn) && (
          <Space size={4}>
            {FROZEN_CODES.includes(v) && <Tag size="small" color="red">系统内置</Tag>}
            {r.builtIn && !FROZEN_CODES.includes(v) && <Tag size="small" color="orange">内置</Tag>}
          </Space>
        )}
      </Space>
    ) },
    { title: '类型名称', dataIndex: 'dictTypeName' },
  ];

  const itemColumns: TableProps<DictionaryItem>['columns'] = [
    { title: '显示名称', dataIndex: 'itemLabel', width: 160 },
    { title: '取值', dataIndex: 'itemValue', width: 180, render: (v: string) => <code>{v}</code> },
    { title: '排序', dataIndex: 'sortOrder', width: 100 },
    { title: '状态', dataIndex: 'status', width: 110, render: (v: string) => <StatusTag dictTypeCode="sys_org_status" value={v} /> },
    {
      title: '操作', width: 200,
      render: (_: unknown, r: DictionaryItem) => frozen ? (
        <Tag size="small">系统内置，不可修改</Tag>
      ) : (
        <Space>
          <Permission permKey="system:dict:update">
            <Button size="mini" type="text" onClick={() => Message.info('取值不可修改，仅可编辑显示名称与排序')}>编辑</Button>
            <Popconfirm
              title={r.status === 'ENABLED' ? '停用该字典项？' : '启用该字典项？'}
              content={r.status === 'ENABLED'
                ? '已被业务使用的选项不能停用'
                : '启用后该选项将重新可见'}
              onOk={() => {
                const next = r.status === 'ENABLED' ? 'DISABLED' : 'ENABLED';
                setItems((prev) => prev.map((x) => x.dictItemId === r.dictItemId ? { ...x, status: next } : x));
                invalidate(selectedCode); // 建模第 10 组：DictionaryChanged → 前端字典缓存失效
                Message.success('已更新');
              }}
            >
              <Button size="mini" type="text" status={r.status === 'ENABLED' ? 'danger' : 'success'}>
                {r.status === 'ENABLED' ? '停用' : '启用'}
              </Button>
            </Popconfirm>
          </Permission>
        </Space>
      ),
    },
  ];

  return (
    <PageContainer title="字典管理">
      <Row gutter={16}>
        <Col span={10}>
          <Card title="字典类型" bordered={false}>
            <Table
              rowKey="dictTypeId" columns={typeColumns} data={types} pagination={false}
              rowClassName={(r) => r.dictTypeCode === selectedCode ? 'arco-table-tr-checked' : ''}
              onRow={(r) => ({ onClick: () => setSelectedCode(r.dictTypeCode) })}
              border={{ wrapper: true }}
            />
          </Card>
        </Col>
        <Col span={14}>
          <Card
            title={`字典项 · ${selectedCode}`}
            bordered={false}
            extra={
              <Permission permKey="system:dict:update">
                <Button size="small" type="primary" icon={<IconPlus />}
                  disabled={frozen || builtIn}
                  onClick={() => setModalOpen(true)}>新增字典项</Button>
              </Permission>
            }
          >
            {frozen && <AlertFrozen />}
            <Table
              rowKey="dictItemId" columns={itemColumns} data={filteredItems}
              pagination={{ pageSize: 8 }} border={{ wrapper: true }}
            />
          </Card>
        </Col>
      </Row>

      <Modal
        title="新增字典项" visible={modalOpen} onCancel={() => setModalOpen(false)}
        onOk={() => { Message.info('取值不可重复，新增后不可修改'); setModalOpen(false); }}
      >
        <Form form={form} layout="vertical">
          <Form.Item field="itemLabel" label="显示名称" rules={[{ required: true }]}><Input /></Form.Item>
          <Form.Item field="itemValue" label="取值" rules={[{ required: true }]}><Input /></Form.Item>
          <Form.Item field="sortOrder" label="排序"><InputNumber defaultValue={1} /></Form.Item>
        </Form>
      </Modal>
    </PageContainer>
  );
}

function AlertFrozen() {
  return (
    <div style={{
      background: 'var(--color-warning-light-1)', border: '1px solid var(--color-warning-light-2)',
      borderRadius: 4, padding: '8px 12px', marginBottom: 12, fontSize: 13,
    }}>
      该字典为 <b>系统内置字典</b>：取值由系统固定，不能新增、停用、启用或修改取值。
    </div>
  );
}
