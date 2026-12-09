/**
 * 系统标识：Arco Pro 风格的几何图标 + 系统名。
 * 登录页与侧边栏共用同一份 SVG，避免各页面出现不同版本的图标。
 */
import { useId } from 'react';

interface ArcoLogoProps {
  size?: number;
  title?: string;
  /** 左侧品牌区传 #fff，常规区域传 undefined（走 Arco 文本色变量） */
  titleColor?: string;
}

export default function ArcoLogo({ size = 32, title = '通用后台管理', titleColor }: ArcoLogoProps) {
  const gradientId = `arco-logo-${useId().replace(/:/g, '')}`;
  return (
    <span style={{ display: 'inline-flex', alignItems: 'center', gap: 10, whiteSpace: 'nowrap' }}>
      <svg
        width={size}
        height={size}
        viewBox="0 0 48 48"
        role="img"
        aria-label="系统标识"
        style={{ flex: 'none' }}
      >
        <defs>
          <linearGradient id={gradientId} x1="0" y1="0" x2="1" y2="1">
            <stop offset="0%" stopColor="#4080FF" />
            <stop offset="100%" stopColor="#165DFF" />
          </linearGradient>
        </defs>
        <rect width="48" height="48" rx="12" fill={`url(#${gradientId})`} />
        <path
          d="M12.8 34.4c3.8-11.2 8.5-16.8 14.2-16.8 3.5 0 5.9 1.9 7.1 5.7"
          fill="none"
          stroke="#fff"
          strokeWidth="4.4"
          strokeLinecap="round"
        />
        <path
          d="M18.6 27.8h13.8"
          fill="none"
          stroke="#fff"
          strokeWidth="4.4"
          strokeLinecap="round"
        />
      </svg>
      {title && (
        <span
          style={{
            fontSize: Math.max(14, Math.round(size * 0.52)),
            fontWeight: 600,
            lineHeight: 1.2,
            color: titleColor ?? 'var(--color-text-1)',
          }}
        >
          {title}
        </span>
      )}
    </span>
  );
}
