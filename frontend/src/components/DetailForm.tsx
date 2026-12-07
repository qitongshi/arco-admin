/**
 * 只读详情：vertical 表单样式（与新增/编辑弹窗视觉一致）——label 在上，值在浅灰只读框中。
 * 支持单组 data 与多组 sections；值可为字符串或任意 ReactNode（状态标签等）。
 */
import type { ReactNode } from 'react';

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
  /** 列数，默认 1（与新增表单单列一致）；抽屉内可传 2 */
  columns?: number;
  /** 兼容旧调用，vertical 样式下忽略 */
  labelWidth?: number;
}

export function DetailForm({
  data, sections, header, columns = 1,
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
        return (
          <div className="detail-section" key={i}>
            {sec.title && <div className="detail-section-title">{sec.title}</div>}
            <div
              className="detail-grid"
              style={{ gridTemplateColumns: `repeat(${col}, minmax(0, 1fr))` }}
            >
              {sec.fields.map((f, j) => (
                <div className={`detail-field${f.full ? ' detail-field-full' : ''}`} key={j}>
                  <div className="detail-field-label">{f.label}</div>
                  <div className="detail-field-value">{f.value ?? '—'}</div>
                </div>
              ))}
            </div>
          </div>
        );
      })}
    </div>
  );
}
