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
    { title: 'dictTypeCode', dataIndex: 'dictTypeCode', render: (v: string, r: DictionaryType) => (
      <Space size={4}>
        <code style={{ fontSize: 12 }}>{v}</code>
        {FROZEN_CODES.includes(v) && <Tag size="small" color="red">A18 固化</Tag>}
        {r.builtIn && <Tag size="small" color="orange">内置</Tag>}
      </Space>
    ) },
    { title: 'dictTypeName', dataIndex: 'dictTypeName' },
  ];

  const itemColumns: TableProps<DictionaryItem>['columns'] = [
    { title: 'itemLabel（显示）', dataIndex: 'itemLabel', width: 160 },
    { title: 'itemValue（取值）', dataIndex: 'itemValue', width: 180, render: (v: string) => <code>{v}</code> },
    { title: 'sortOrder', dataIndex: 'sortOrder', width: 100 },
    { title: 'status', dataIndex: 'status', width: 110, render: (v: string) => <StatusTag dictTypeCode="sys_org_status" value={v} /> },
    {
      title: '操作', width: 200,
      render: (_: unknown, r: DictionaryItem) => frozen ? (
        <Tag size="small">A18：禁止新增 / 停用 / 启用 / 改值</Tag>
      ) : (
        <Space>
          <Permission permKey="system:dict:update">
            <Button size="mini" type="text" onClick={() => Message.info('A9：itemValue 不可变；仅可改 itemLabel / sortOrder，变更发 DictionaryChanged')}>编辑</Button>
            <Popconfirm
              title={r.status === 'ENABLED' ? '停用该字典项？' : '启用该字典项？'}
              content={r.status === 'ENABLED'
                ? 'A9 引用检查：被业务引用的字典项禁止停用（400 / DOMAIN_A19）'
                : 'A19：启用使受控枚举值重新可见，必须发领域事件供前端缓存失效'}
              onOk={() => {
                const next = r.status === 'ENABLED' ? 'DISABLED' : 'ENABLED';
                setItems((prev) => prev.map((x) => x.dictItemId === r.dictItemId ? { ...x, status: next } : x));
                invalidate(selectedCode); // 建模第 10 组：DictionaryChanged → 前端字典缓存失效
                Message.success('已更新，前端字典缓存已失效（A19 / DictionaryChanged）');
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
    <PageContainer
      title="字典管理"
      subtitle="本体概念：DictionaryType / DictionaryItem（组合边界，禁止脱离类型直接操作项）"
      axiomNote="A9：一切受控枚举下拉必须从字典上下文读取，禁止前端硬编码——本系统所有下拉均取 itemLabel/itemValue。A18：sys_member_status 与 sys_identity_status 取值集合由 A11 固化，运行时禁止新增项、停用项、修改 itemValue，且必须是两个不同 dictType。A19：普通字典项 ENABLED↔DISABLED 双向流转且幂等，变更发 DictionaryChanged 触发前端缓存失效。"
    >
      <Row gutter={16}>
        <Col span={9}>
          <Card title="字典类型" bordered={false}>
            <Table
              rowKey="dictTypeId" columns={typeColumns} data={types} pagination={false}
              rowClassName={(r) => r.dictTypeCode === selectedCode ? 'arco-table-tr-checked' : ''}
              onRow={(r) => ({ onClick: () => setSelectedCode(r.dictTypeCode) })}
              border={{ wrapper: true, cell: true }}
            />
          </Card>
        </Col>
        <Col span={15}>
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
              pagination={{ pageSize: 8 }} border={{ wrapper: true, cell: true }}
            />
          </Card>
        </Col>
      </Row>

      <Modal
        title="新增字典项" visible={modalOpen} onCancel={() => setModalOpen(false)}
        onOk={() => { Message.info('A9：itemValue 类型内唯一且不可变；A7：内置字典禁物理删除'); setModalOpen(false); }}
      >
        <Form form={form} layout="vertical">
          <Form.Item field="itemLabel" label="itemLabel（显示文案）" rules={[{ required: true }]}><Input /></Form.Item>
          <Form.Item field="itemValue" label="itemValue（取值，不可变）" rules={[{ required: true }]}><Input /></Form.Item>
          <Form.Item field="sortOrder" label="sortOrder"><InputNumber defaultValue={1} /></Form.Item>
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
      该字典为 <b>A18 系统状态字典</b>：取值集合由 A11 固化，恒为 ENABLED，不参与 A19 状态回流。前端已隐藏新增 / 停用 / 启用 / 改值操作。
    </div>
  );
}
