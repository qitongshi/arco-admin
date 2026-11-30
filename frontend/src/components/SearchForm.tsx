/** 通用搜索表单：Grid + Form.Item(field) + 查询/重置 */
import type { ReactNode } from 'react';
import { Form, Grid, Button, Input, Space } from '@arco-design/web-react';
import { IconSearch, IconRefresh } from '@arco-design/web-react/icon';

const { Row, Col } = Grid;

interface SearchField {
  field: string;
  label: string;
  /** 自定义控件；不传则渲染文本输入框 */
  control?: ReactNode;
  placeholder?: string;
}

interface SearchFormProps {
  fields: SearchField[];
  onSearch: (values: Record<string, string>) => void;
  onReset: () => void;
}

export function SearchForm({ fields, onSearch, onReset }: SearchFormProps) {
  const [form] = Form.useForm();

  return (
    <Form
      form={form}
      layout="inline"
      style={{ marginBottom: 16 }}
      onSubmit={(v) => onSearch(v as Record<string, string>)}
    >
      <Row gutter={16} style={{ width: '100%' }}>
        {fields.map((f) => (
          <Col key={f.field} span={6} style={{ marginBottom: 12 }}>
            <Form.Item field={f.field} label={f.label} style={{ marginBottom: 0 }}>
              {f.control ?? <Input placeholder={f.placeholder ?? `请输入${f.label}`} allowClear />}
            </Form.Item>
          </Col>
        ))}
        <Col span={6} style={{ marginBottom: 12 }}>
          <Form.Item label="" style={{ marginBottom: 0 }}>
            <Space>
              <Button type="primary" htmlType="submit" icon={<IconSearch />}>查询</Button>
              <Button icon={<IconRefresh />} onClick={() => { form.resetFields(); onReset(); }}>重置</Button>
            </Space>
          </Form.Item>
        </Col>
      </Row>
    </Form>
  );
}
