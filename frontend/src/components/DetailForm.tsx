/**
 * 只读详情表单：把字段渲染成带浅底边框的只读输入样式，读起来像一张表单。
 * 值可以是字符串或任意 ReactNode（如状态 Tag、代码标识）。
 */
import type { ReactNode } from 'react';

export interface DetailField {
  label: string;
  value: ReactNode;
  /** 占满整行（长文本用） */
  full?: boolean;
}

interface DetailFormProps {
  data: DetailField[];
  /** 每行几列，默认 1 */
  columns?: 1 | 2;
  /** label 宽度，默认 92 */
  labelWidth?: number;
}

export function DetailForm({ data, columns = 1, labelWidth = 92 }: DetailFormProps) {
  return (
    <div style={{
      display: 'grid',
      gridTemplateColumns: `repeat(${columns}, minmax(0, 1fr))`,
      columnGap: 16,
      rowGap: 14,
    }}>
      {data.map((f) => (
        <div
          key={f.label}
          style={{
            display: 'flex',
            alignItems: 'flex-start',
            gridColumn: f.full ? '1 / -1' : undefined,
          }}
        >
          <label style={{
            width: labelWidth,
            flex: '0 0 auto',
            paddingTop: 7,
            paddingRight: 12,
            textAlign: 'right',
            color: 'var(--color-text-3)',
            fontSize: 13,
            lineHeight: '18px',
          }}>
            {f.label}
          </label>
          <div style={{
            flex: 1,
            minWidth: 0,
            minHeight: 32,
            padding: '5px 12px',
            background: 'var(--color-fill-2)',
            border: '1px solid var(--color-border-2)',
            borderRadius: 4,
            color: 'var(--color-text-1)',
            fontSize: 13,
            lineHeight: '20px',
            wordBreak: 'break-word',
          }}>
            {f.value ?? '—'}
          </div>
        </div>
      ))}
    </div>
  );
}
