/**
 * 表格操作列：最多平铺 2 个按钮，第 3 个起收进「更多」下拉（项目规范）。
 * 数据驱动——各页只需声明操作数组，组件统一处理权限、危险态与二次确认。
 */
import type { ReactNode } from 'react';
import { Button, Dropdown, Menu, Modal, Popconfirm, Space } from '@arco-design/web-react';
import { IconMore } from '@arco-design/web-react/icon';
import { useSessionStore } from '@/store/sessionStore';

export interface RowAction {
  key: string;
  label: string;
  icon?: ReactNode;
  onClick: () => void;
  /** 权限标识：无权限则该操作不显示 */
  permKey?: string;
  /** 危险操作：红色文字 */
  danger?: boolean;
  disabled?: boolean;
  /** 二次确认；平铺按钮用 Popconfirm，下拉项用 Modal.confirm */
  confirm?: { title: string; content?: string };
}

interface RowActionsProps {
  actions: RowAction[];
  /** 平铺按钮数上限，默认 2（即第 3 个起堆叠） */
  max?: number;
}

export function RowActions({ actions, max = 2 }: RowActionsProps) {
  const can = useSessionStore((s) => s.can);
  // 权限过滤与本体一致：无 permKey 视为全员可见
  const visible = actions.filter((a) => !a.permKey || can(a.permKey));
  if (visible.length === 0) return null;

  const flat = visible.slice(0, max);
  const more = visible.slice(max);

  const flatButton = (a: RowAction) => {
    const btn = (
      <Button
        size="mini"
        type="text"
        status={a.danger ? 'danger' : undefined}
        icon={a.icon}
        disabled={a.disabled}
        onClick={a.confirm ? undefined : a.onClick}
      >
        {a.label}
      </Button>
    );
    return a.confirm ? (
      <Popconfirm key={a.key} title={a.confirm.title} content={a.confirm.content} onOk={a.onClick}>
        {btn}
      </Popconfirm>
    ) : (
      <span key={a.key}>{btn}</span>
    );
  };

  const moreMenu = (
    <Menu
      onClickMenuItem={(key) => {
        const a = more.find((x) => x.key === key);
        if (!a || a.disabled) return;
        if (a.confirm) {
          Modal.confirm({
            title: a.confirm.title,
            content: a.confirm.content,
            onOk: a.onClick,
          });
        } else {
          a.onClick();
        }
      }}
    >
      {more.map((a) => (
        <Menu.Item key={a.key} disabled={a.disabled} className={a.danger ? 'row-action-danger' : ''}>
          {a.icon && <span style={{ marginRight: 6 }}>{a.icon}</span>}{a.label}
        </Menu.Item>
      ))}
    </Menu>
  );

  return (
    <Space size={2} wrap={false}>
      {flat.map(flatButton)}
      {more.length > 0 && (
        <Dropdown trigger="click" droplist={moreMenu} position="br">
          <Button size="mini" type="text" icon={<IconMore />}>更多</Button>
        </Dropdown>
      )}
    </Space>
  );
}
