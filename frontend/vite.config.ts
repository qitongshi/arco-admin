import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const root = path.dirname(fileURLToPath(import.meta.url));

export default defineConfig({
  plugins: [react()],
  resolve: {
    alias: { '@': path.resolve(root, 'src') },
  },
  server: { host: '0.0.0.0', port: 3000 },
  build: {
    // Arco 全量样式与组件库体积较大，按来源拆 chunk 便于浏览器缓存
    chunkSizeWarningLimit: 800,
    rollupOptions: {
      output: {
        manualChunks(id) {
          if (id.includes('node_modules/@arco-design')) return 'arco';
          if (id.includes('node_modules')) return 'vendor';
        },
      },
    },
  },
});
