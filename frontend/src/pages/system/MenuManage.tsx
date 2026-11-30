/** 菜单管理：A20 单父树（允许多个顶级节点）、A5 permKey 仅展示绑定 */
import { useEffect, useMemo, useState } from 'react';
import { Tree, Card, Space, Tag, Button, Descriptions, Grid, Message } from '@arco-design/web-react';
import { PageContainer } from '@/components/PageContainer';
import { Permission } from '@/components/Permission';
import { queryApi } from '@/api/client';
import type { Menu, Permission as Perm } from '@/types/ontology';

const { Row, Col } = Grid;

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
    <PageContainer
      title="菜单管理"
      subtitle="本体概念：Menu（运行时导航资源，与 Permission 分离）"
      axiomNote="A5：按钮/路由判定一律以 Role∩Permission 的 permKey 为准；Menu.permKey 仅展示绑定，不是判定依据；角色可见菜单由权限并集在 Menu 树上投影派生，不存储 Role↔Menu 关系。A20：菜单树允许多个顶级节点，禁止把节点移动到自身子树内。"
      extra={
        <Permission permKey="system:menu:update">
          <Button type="primary" onClick={() => Message.info('A20：新增/移动需通过单父无环规约校验，冲突返回 409')}>新增菜单</Button>
        </Permission>
      }
    >
      <Row gutter={16}>
        <Col span={14}>
          <Card title="菜单树" bordered={false}>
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
              <Descriptions column={1} data={[
                { label: 'menuId', value: selected.menuId },
                { label: 'menuName', value: selected.menuName },
                { label: 'parentId', value: selected.parentId ?? 'null（顶级）' },
                { label: 'routePath', value: selected.routePath },
                { label: 'componentPath', value: selected.componentPath },
                { label: 'permKey', value: selected.permKey ?? '空（A5：全员可见）' },
                { label: 'visible', value: String(selected.visible) },
                { label: 'sortOrder', value: String(selected.sortOrder) },
                { label: 'status', value: selected.status },
              ]} />
            ) : (
              <Space direction="vertical">
                <span style={{ color: 'var(--color-text-3)' }}>点击左侧节点查看本体属性</span>
                <span style={{ color: 'var(--color-text-3)', fontSize: 12 }}>
                  目录节点按子节点反推可见性；permKey 为空且 visible=true → 全员可见。
                </span>
              </Space>
            )}
          </Card>
          <Card title="权限项（Permission）" bordered={false} style={{ marginTop: 16 }}>
            <Space direction="vertical" size={4}>
              {perms.slice(0, 8).map((p) => (
                <Space key={p.permissionId} size={6}>
                  <Tag size="small">{p.permType}</Tag><code style={{ fontSize: 12 }}>{p.permKey}</code>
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
