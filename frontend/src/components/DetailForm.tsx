/**
 * 只读详情：用 Arco Descriptions 渲染成带边框的描述列表（Pro 基础详情页样式）。
 * 支持单组 data 与多组 sections；值可以是字符串或任意 ReactNode（状态 Tag、代码标识等）。
 */
import type { ReactNode } from 'react';
import { Descriptions } from '@arco-design/web-react';

export interface DetailField {
  label: string;
  value: ReactNode;
  /** 占满整行（长文本用） */
  full?: boolean;
}

export interface DetailSection {
  title?: string;
  fields: DetailField[];
  column?: number;
}

export interface DetailHeader {
  title: ReactNode;
  description?: ReactNode;
  extra?: ReactNode;
}

interface DetailFormProps {
  /** 单组字段（兼容旧调用） */
  data?: DetailField[];
  /** 多组字段，带分组标题 */
  sections?: DetailSection[];
  /** 顶部信息头：主标题 + 描述 + 附加内容（如状态标签） */
  header?: DetailHeader;
  /** 单组时的列数，默认 1 */
  columns?: number;
  /** label 列宽，默认 96 */
  labelWidth?: number;
}

const labelStyle = (width: number): React.CSSProperties => ({
  width,
  minWidth: width,
  textAlign: 'right',
  color: 'var(--color-text-3)',
  verticalAlign: 'top',
});

const valueStyle: React.CSSProperties = {
  color: 'var(--color-text-1)',
  wordBreak: 'break-word',
  verticalAlign: 'top',
};

export function DetailForm({
  data, sections, header, columns = 1, labelWidth = 96,
}: DetailFormProps) {
  const groups: DetailSection[] = sections ?? [{ fields: data ?? [] }];

  return (
    <div className="detail-form">
      {header && (
        <div className="detail-header">
          <div className="detail-header-main">
            <div className="detail-header-title">{header.title}</div>
            {header.description && <div className="detail-header-desc">{header.description}</div>}
          </div>
          {header.extra && <div className="detail-header-extra">{header.extra}</div>}
        </div>
      )}

      {groups.map((sec, i) => {
        const col = sec.column ?? columns;
        const descData = sec.fields.map((f, j) => ({
          key: j,
          label: f.label,
          value: f.value ?? '—',
          span: f.full ? col : 1,
        }));
        return (
          <div className="detail-section" key={i}>
            {sec.title && <div className="detail-section-title">{sec.title}</div>}
            <Descriptions
              border
              size="small"
              column={col}
              data={descData}
              labelStyle={labelStyle(labelWidth)}
              valueStyle={valueStyle}
            />
          </div>
        );
      })}
    </div>
  );
}
