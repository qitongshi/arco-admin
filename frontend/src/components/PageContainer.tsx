/** 通用页面容器：页面名称由面包屑与标签页呈现，容器内只放业务内容 */
import type { ReactNode } from 'react';
import { Card } from '@arco-design/web-react';

export function PageContainer({ children }: { children: ReactNode }) {
  return (
    <Card bordered={false} style={{ borderRadius: 6 }} bodyStyle={{ padding: 20 }}>
      {children}
    </Card>
  );
}
