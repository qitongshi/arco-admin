/** 状态标签：仅做视觉映射，文案优先取字典缓存（A9），不定义业务枚举 */
import { Tag } from '@arco-design/web-react';
import { useDictLabel } from './DictSelect';

const COLOR_BY_VALUE: Record<string, string> = {
  ACTIVE: 'green', ENABLED: 'green', SUCCESS: 'green',
  LOCKED: 'orange', DISABLED: 'red', FAILED: 'red',
  DEPT_AND_CHILD: 'arcoblue', SELF: 'gray',
};

interface StatusTagProps {
  dictTypeCode: string;
  value: string;
}

export function StatusTag({ dictTypeCode, value }: StatusTagProps) {
  const label = useDictLabel();
  return <Tag color={COLOR_BY_VALUE[value] ?? 'gray'}>{label(dictTypeCode, value)}</Tag>;
}

/** 无需字典的纯展示标签（三员类型等本体已明确中文名的场景由字典提供） */
export function PlainTag({ value, dictTypeCode }: { value: string; dictTypeCode?: string }) {
  const label = useDictLabel();
  const text = dictTypeCode ? label(dictTypeCode, value) : value;
  return <Tag color={COLOR_BY_VALUE[value] ?? 'arcoblue'}>{text}</Tag>;
}
