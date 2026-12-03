/** 通用页面容器：标题 + 一句说明 + 操作区 + 内容面板 */
import type { ReactNode } from 'react';

interface PageContainerProps {
  title: string;
  subtitle?: string;
  extra?: ReactNode;
  children: ReactNode;
}

export function PageContainer({ title, subtitle, extra, children }: PageContainerProps) {
  return (
    <div>
      <div className="page-head">
        <div>
          <h1 className="page-title">{title}</h1>
          {subtitle && <p className="page-subtitle">{subtitle}</p>}
        </div>
        {extra}
      </div>
      <div className="panel">{children}</div>
    </div>
  );
}
