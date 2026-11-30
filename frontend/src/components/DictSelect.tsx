/**
 * 字典下拉（A9：唯一合法的下拉来源）
 * 显示文案来自 DictionaryItem.itemLabel，取值来自 itemValue。
 * 禁止在页面里硬编码 Select.Option 的枚举字面量。
 */
import { useEffect } from 'react';
import { Select, Spin } from '@arco-design/web-react';
import { useDictionaryStore } from '@/store/dictionaryStore';

interface DictSelectProps {
  dictTypeCode: string;
  value?: string;
  onChange?: (value: string) => void;
  placeholder?: string;
  allowClear?: boolean;
  disabled?: boolean;
  style?: React.CSSProperties;
}

export function DictSelect({
  dictTypeCode, value, onChange, placeholder = '请选择',
  allowClear = true, disabled, style,
}: DictSelectProps) {
  const items = useDictionaryStore((s) => s.cache[dictTypeCode]);
  const loading = useDictionaryStore((s) => s.loading[dictTypeCode]);
  const load = useDictionaryStore((s) => s.load);

  useEffect(() => { void load(dictTypeCode); }, [dictTypeCode, load]);

  if (!items && loading) {
    return <Spin size={16} style={{ display: 'inline-block', width: '100%' }} />;
  }

  return (
    <Select
      value={value}
      onChange={(v) => onChange?.(String(v ?? ''))}
      placeholder={placeholder}
      allowClear={allowClear}
      disabled={disabled}
      style={style ?? { width: '100%' }}
    >
      {(items ?? []).map((i) => (
        <Select.Option key={i.dictItemId} value={i.itemValue}>
          {i.itemLabel}
        </Select.Option>
      ))}
    </Select>
  );
}

/** 表格渲染用：把 itemValue 映射成带字典文案的 Tag */
export function useDictLabel() {
  const cache = useDictionaryStore((s) => s.cache);
  return (dictTypeCode: string, itemValue: string): string => {
    const hit = (cache[dictTypeCode] ?? []).find((i) => i.itemValue === itemValue);
    return hit?.itemLabel ?? itemValue;
  };
}
