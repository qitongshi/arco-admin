/** 通用页面容器：标题 + 说明 + 内容卡片（Arco Admin 页面规范） */
import type { ReactNode } from 'react';
import { Card, Typography, Space, Alert } from '@arco-design/web-react';

const { Title, Text } = Typography;

interface PageContainerProps {
  title: string;
  subtitle?: string;
  /** 本体公理提示，放在内容上方 */
  axiomNote?: string;
  extra?: ReactNode;
  children: ReactNode;
}

export function PageContainer({ title, subtitle, axiomNote, extra, children }: PageContainerProps) {
  return (
    <div>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', marginBottom: 16 }}>
        <Space direction="vertical" size={4}>
          <Title heading={4} style={{ margin: 0 }}>{title}</Title>
          {subtitle && <Text type="secondary">{subtitle}</Text>}
        </Space>
        {extra}
      </div>
      {axiomNote && (
        <Alert type="info" content={axiomNote} style={{ marginBottom: 16 }} />
      )}
      <Card bordered={false} style={{ borderRadius: 6 }} bodyStyle={{ padding: 20 }}>
        {children}
      </Card>
    </div>
  );
}
