/** 通用搜索表单：垂直标签 + 多列字段 + 右侧按钮列（参考 Arco Pro 查询列表页） */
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
      layout="vertical"
      style={{ marginBottom: 20 }}
      onSubmit={(v) => onSearch(v as Record<string, string>)}
    >
      <Row gutter={16} align="end">
        {fields.map((f) => (
          <Col key={f.field} span={8} xs={24} md={8}>
            <Form.Item field={f.field} label={f.label} style={{ marginBottom: 0 }}>
              {f.control ?? <Input placeholder={f.placeholder ?? `请输入${f.label}`} allowClear />}
            </Form.Item>
          </Col>
        ))}
        <Col span={8} xs={24} md={8}>
          <Space size={8} style={{ paddingBottom: 0 }}>
            <Button type="primary" htmlType="submit" icon={<IconSearch />}>查询</Button>
            <Button icon={<IconRefresh />} onClick={() => { form.resetFields(); onReset(); }}>重置</Button>
          </Space>
        </Col>
      </Row>
    </Form>
  );
}
