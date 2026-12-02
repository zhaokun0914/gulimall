#!/usr/bin/env node
/**
 * webpack-dev-server 2.9.1 顶层 require('spdy')，而 spdy -> http-deceiver 使用
 * process.binding('http_parser')，该 binding 在 Node 12+ 已移除。
 * 开发服务器默认走 HTTP，不需要 spdy，所以改成用到 HTTPS 时再 require。
 */
const fs = require('fs');
const path = require('path');

const file = path.join(__dirname, '..', 'node_modules', 'webpack-dev-server', 'lib', 'Server.js');
if (!fs.existsSync(file)) {
  console.log('[patch-wds-spdy] webpack-dev-server 未安装，跳过');
  process.exit(0);
}

let src = fs.readFileSync(file, 'utf8');
const requireLine = "const spdy = require('spdy');";
if (!src.includes(requireLine)) {
  console.log('[patch-wds-spdy] 已是目标状态，跳过');
  process.exit(0);
}

src = src.replace(requireLine, "// spdy is required lazily below (Node 12+ removed process.binding('http_parser'))");
src = src.replace('spdy.createServer(options.https, app)', "require('spdy').createServer(options.https, app)");
fs.writeFileSync(file, src);
console.log('[patch-wds-spdy] 已修改 webpack-dev-server，HTTPS 时才加载 spdy');
