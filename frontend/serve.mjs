/**
 * 静态部署服务器：服务 frontend/dist，并为 BrowserRouter 提供 SPA fallback。
 *
 * 用途：平台发布 / 任意「单端口静态托管」环境。监听 PORT 环境变量并绑定 0.0.0.0。
 * 与业务无关，不引入任何本体概念；前端为已接通真实后端的 SPA，API 经 /api/v1/* 反向代理到 runtime-service。
 */
import http from 'node:http';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), 'dist');
const port = Number(process.env.PORT || 3000);
/** 后端 runtime-service 地址；静态部署时用环境变量覆盖为网关地址 */
const API_TARGET = process.env.API_TARGET || 'http://127.0.0.1:8080';

const MIME = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.svg': 'image/svg+xml',
  '.png': 'image/png',
  '.jpg': 'image/jpeg',
  '.jpeg': 'image/jpeg',
  '.gif': 'image/gif',
  '.ico': 'image/x-icon',
  '.woff': 'font/woff',
  '.woff2': 'font/woff2',
  '.map': 'application/json',
  '.txt': 'text/plain; charset=utf-8',
};

const server = http.createServer((req, res) => {
  let urlPath;
  try {
    urlPath = decodeURIComponent((req.url || '/').split('?')[0]);
  } catch {
    res.writeHead(400);
    res.end('Bad Request');
    return;
  }

  // API 反向代理：/api/v1/* 原样转发到后端，路径与 frontend/src/api/client.ts 的 API_BASE 一致
  if (urlPath.startsWith('/api/')) {
    let target;
    try {
      target = new URL(req.url || '/', API_TARGET);
    } catch {
      res.writeHead(400);
      res.end('Bad Gateway URL');
      return;
    }
    const proxyReq = http.request(target, {
      method: req.method,
      headers: { ...req.headers, host: target.host },
    }, (proxyRes) => {
      res.writeHead(proxyRes.statusCode || 502, proxyRes.headers);
      proxyRes.pipe(res);
    });
    proxyReq.on('error', () => {
      res.writeHead(502, { 'Content-Type': 'application/json; charset=utf-8' });
      res.end(JSON.stringify({ status: 502, axiom: 'A0', message: '后端 runtime-service 不可用' }));
    });
    req.pipe(proxyReq);
    return;
  }

  const rel = urlPath.replace(/^\/+/, '') || 'index.html';
  const filePath = path.resolve(root, rel);

  // 路径穿越防护：只允许访问 dist 目录内的文件
  if (filePath !== root && !filePath.startsWith(root + path.sep)) {
    res.writeHead(403);
    res.end('Forbidden');
    return;
  }

  if (fs.existsSync(filePath) && fs.statSync(filePath).isFile()) {
    const ext = path.extname(filePath).toLowerCase();
    res.writeHead(200, {
      'Content-Type': MIME[ext] || 'application/octet-stream',
      // 带 hash 的产物可长缓存，index.html 必须每次回源
      'Cache-Control': ext === '.html' ? 'no-cache' : 'public, max-age=31536000, immutable',
    });
    fs.createReadStream(filePath).pipe(res);
    return;
  }

  // SPA fallback：BrowserRouter 的深链接 / 刷新统一回 index.html
  const indexPath = path.join(root, 'index.html');
  if (fs.existsSync(indexPath)) {
    res.writeHead(200, { 'Content-Type': MIME['.html'], 'Cache-Control': 'no-cache' });
    fs.createReadStream(indexPath).pipe(res);
  } else {
    res.writeHead(503);
    res.end('dist/index.html not found - run pnpm build first');
  }
});

server.listen(port, '0.0.0.0', () => {
  console.log(`[ontology-admin] static SPA server on 0.0.0.0:${port}, root=${root}`);
});
