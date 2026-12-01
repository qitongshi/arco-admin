/// <reference types="vite/client" />

interface ImportMetaEnv {
  /** 静态部署时指向后端网关；缺省走 Vite proxy 的 /api/v1 */
  readonly VITE_API_BASE?: string;
}

interface ImportMeta {
  readonly env: ImportMetaEnv;
}
