/** 菜单管理：A20 单父树（允许多个顶级节点）、A5 permKey 仅展示绑定 */
import { useEffect, useMemo, useState } from 'react';
import { Tree, Card, Space, Tag, Button, Grid, Message } from '@arco-design/web-react';
import { IconPlus } from '@arco-design/web-react/icon';
import { PageContainer } from '@/components/PageContainer';
import { DetailForm } from '@/components/DetailForm';
import { Permission } from '@/components/Permission';
import { queryApi } from '@/api/client';
import type { Menu, Permission as Perm } from '@/types/ontology';

const { Row, Col } = Grid;

const permTypeLabel = (t: string) => (t === 'MENU' ? '菜单' : t === 'BUTTON' ? '按钮' : t === 'API' ? '接口' : t);

export default function MenuManage() {
  const [menus, setMenus] = useState<Menu[]>([]);
  const [perms, setPerms] = useState<Perm[]>([]);
  const [selected, setSelected] = useState<Menu | null>(null);

  useEffect(() => {
    void Promise.all([queryApi.menus(), queryApi.permissions()])
      .then(([m, p]) => { setMenus(m); setPerms(p); });
  }, []);

  const treeData = useMemo(() => {
    const build = (parentId?: string): any[] =>
      menus.filter((m) => m.parentId === parentId)
        .sort((a, b) => a.sortOrder - b.sortOrder)
        .map((m) => ({
          key: m.menuId,
          title: (
            <Space size={6}>
              <span>{m.menuName}</span>
              {m.permKey ? <Tag size="small" color="arcoblue">{m.permKey}</Tag> : <Tag size="small">全员可见</Tag>}
              {!m.visible && <Tag size="small" color="gray">隐藏</Tag>}
            </Space>
          ),
          children: build(m.menuId),
        }));
    return build(undefined);
  }, [menus]);

  return (
    <PageContainer>
      <Row gutter={16}>
        <Col span={14}>
          <Card
            title="菜单树"
            bordered={false}
            extra={
              <Permission permKey="system:menu:update">
                <Button type="primary" icon={<IconPlus />} onClick={() => Message.info('新增菜单功能暂未开放')}>新增菜单</Button>
              </Permission>
            }
          >
            <Tree
              treeData={treeData}
              defaultExpandedKeys={menus.filter((m) => menus.some((c) => c.parentId === m.menuId)).map((m) => m.menuId)}
              onSelect={(_, info) => {
                const hit = menus.find((m) => m.menuId === String(info.node.key));
                setSelected(hit ?? null);
              }}
              blockNode
            />
          </Card>
        </Col>
        <Col span={10}>
          <Card title="节点详情" bordered={false}>
            {selected ? (
              <DetailForm labelWidth={76} sections={[
                {
                  title: '基本信息',
                  fields: [
                    { label: '菜单编号', value: selected.menuId },
                    { label: '菜单名称', value: selected.menuName },
                    { label: '上级菜单', value: selected.parentId ?? '顶级' },
                    { label: '是否显示', value: selected.visible ? '是' : '否' },
                    { label: '排序', value: String(selected.sortOrder) },
                    { label: '状态', value: selected.status === 'ENABLED' ? '启用' : '停用' },
                  ],
                },
                {
                  title: '路由与权限',
                  fields: [
                    { label: '路由路径', value: selected.routePath, full: true },
                    { label: '组件路径', value: selected.componentPath, full: true },
                    { label: '权限标识', value: selected.permKey ?? '空（全员可见）', full: true },
                  ],
                },
              ]} />
            ) : (
              <Space direction="vertical">
                <span style={{ color: 'var(--color-text-3)' }}>点击左侧节点查看详情</span>
                <span style={{ color: 'var(--color-text-3)', fontSize: 12 }}>
                  目录节点的可见性由子节点决定；未绑定权限标识且可见时，所有人均可见。
                </span>
              </Space>
            )}
          </Card>
          <Card title="权限项" bordered={false} style={{ marginTop: 16 }}>
            <Space direction="vertical" size={4}>
              {perms.slice(0, 8).map((p) => (
                <Space key={p.permissionId} size={6}>
                  <Tag size="small">{permTypeLabel(p.permType)}</Tag><code style={{ fontSize: 12 }}>{p.permKey}</code>
                </Space>
              ))}
              <span style={{ color: 'var(--color-text-3)', fontSize: 12 }}>共 {perms.length} 项，完整列表见角色授权弹窗</span>
            </Space>
          </Card>
        </Col>
      </Row>
    </PageContainer>
  );
}
