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
/**
 * 托管网关常剥离 Authorization / Cookie / 自定义头。登录响应经过本代理时记住薄令牌，
 * 后续请求在转发给后端的这一段补回 Authorization，浏览器侧无需暴露令牌参数。
 * 演示环境为单会话模型；令牌按请求携带的平台 Cookie 归档，本地开发落在 local 桶。
 * 生产应改为网关层统一鉴权或服务端 HttpOnly Cookie，不再依赖代理内存态。
 */
const sessionTokens = new Map();
function sessionKey(req) {
  const cookie = req.headers.cookie || '';
  const match = cookie.match(/(?:^|;\s*)__wb_rsc=([^;]+)/);
  return match ? match[1] : 'local';
}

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
    const isLogin = urlPath === '/api/v1/auth/login';
    const isLogout = urlPath === '/api/v1/auth/logout';
    const key = sessionKey(req);
    let target;
    try {
      target = new URL(req.url || '/', API_TARGET);
    } catch {
      res.writeHead(400);
      res.end('Bad Gateway URL');
      return;
    }
    const proxyHeaders = { ...req.headers, host: target.host };
    const storedToken = sessionTokens.get(key);
    if (storedToken && !isLogin) proxyHeaders.authorization = `Bearer ${storedToken}`;

    const proxyReq = http.request(target, {
      method: req.method,
      headers: proxyHeaders,
    }, (proxyRes) => {
      // 登录成功：从响应提取薄令牌，后续请求在代理侧补回 Authorization
      if (isLogin && proxyRes.statusCode === 200) {
        const chunks = [];
        proxyRes.on('data', (chunk) => chunks.push(chunk));
        proxyRes.on('end', () => {
          const payload = Buffer.concat(chunks);
          try {
            const json = JSON.parse(payload.toString('utf8'));
            if (typeof json.token === 'string') sessionTokens.set(key, json.token);
          } catch { /* 非 JSON 响应不更新会话 */ }
          res.writeHead(proxyRes.statusCode || 200, proxyRes.headers);
          res.end(payload);
        });
        return;
      }
      if (isLogout && proxyRes.statusCode === 200) sessionTokens.delete(key);
      if (proxyRes.statusCode === 401 && !isLogin) sessionTokens.delete(key);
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
