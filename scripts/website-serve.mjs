// The website on this computer: node scripts/website-serve.mjs [port]
import fs from "node:fs";
import path from "node:path";
import { createServer } from "node:http";

const SITE = path.resolve(import.meta.dirname, "../apps/website/site"), port = Number(process.argv[2] ?? 4173);
const types = { ".webm": "video/webm", ".mp4": "video/mp4", ".jpg": "image/jpeg", ".html": "text/html; charset=utf-8", ".js": "text/javascript; charset=utf-8", ".css": "text/css; charset=utf-8", ".json": "application/json", ".webp": "image/webp", ".svg": "image/svg+xml", ".woff2": "font/woff2" };
createServer((q, r) => {
  const u = decodeURIComponent(q.url.split("?")[0]), f = path.join(SITE, u.endsWith("/") ? u + "index.html" : u);
  if (u === "/premium.html") return r.writeHead(301, { location: "/credits.html" }).end();
  if (!f.startsWith(SITE + path.sep)) return r.writeHead(403).end();
  fs.readFile(f, (e, b) => (e ? r.writeHead(404).end("404") : r.writeHead(200, { "content-type": types[path.extname(f)] ?? "application/octet-stream" }).end(b)));
}).listen(port, "127.0.0.1", () => console.log(`http://127.0.0.1:${port}`));
