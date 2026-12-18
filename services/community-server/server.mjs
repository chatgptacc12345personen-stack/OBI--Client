#!/usr/bin/env node
// OBI community server: a small, self-hostable chat for the OBI launcher.
// No dependencies; Node.js >= 20. See README.md for setup and the HTTP API.
import http from "node:http";
import crypto from "node:crypto";
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { checkMessage, validName, RateLimiter } from "./moderation.mjs";

export const API_VERSION = 1;

export const defaultOptions = () => ({
  name: "OBI Community",
  host: "127.0.0.1",
  port: 8787,
  dataFile: "",
  channels: [
    { id: "allgemein", de: "Allgemein", en: "General" },
    { id: "hilfe", de: "Hilfe", en: "Help" },
    { id: "designs", de: "Designs", en: "Designs" },
    { id: "mitspieler", de: "Mitspieler suchen", en: "Find players" },
  ],
  rules: {
    version: 1,
    de: [
      "Sei freundlich. Keine Beleidigungen, kein Mobbing, keine Hassrede.",
      "Kein Spam, keine Werbung und keine Links.",
      "Keine Cheats, Hacks oder Hilfe dabei. OBI ist ein fairer Client.",
      "Teile keine privaten Daten (Adresse, Telefonnummer, Passwörter), auch nicht von anderen.",
      "Keine Inhalte, die nicht für Kinder und Jugendliche geeignet sind.",
      "Verstöße werden gemeldet, ausgeblendet und können zum Ausschluss führen.",
    ],
    en: [
      "Be kind. No insults, bullying or hate speech.",
      "No spam, no advertising and no links.",
      "No cheats, hacks or help with them. OBI is a fair client.",
      "Don't share private data (address, phone number, passwords), not even someone else's.",
      "No content that isn't suitable for kids and teens.",
      "Violations get reported, hidden and can lead to a ban.",
    ],
  },
  moderation: {
    maxLength: 500,
    maxLines: 8,
    allowLinks: false,
    blockedWords: [
      "hurensohn", "hure", "wichser", "fotze", "missgeburt", "spast", "spasti",
      "schlampe", "arschloch", "kys", "fick", "ficken", "nigger", "neger",
      "fuck", "cunt", "retard", "faggot", "whore", "slut",
    ],
    messagesPerWindow: 5,
    windowSeconds: 10,
    joinsPerIpPerHour: 10,
    duplicateSeconds: 30,
    autoHideReports: 3,
  },
  keepMessages: 500,
  allowedOrigins: ["http://127.0.0.1:1420", "http://localhost:1420", "http://tauri.localhost", "tauri://localhost"],
  trustProxy: false,
});

const sha = (s) => crypto.createHash("sha256").update(s).digest("hex");
const ERRORS = {
  bad_request: 400,
  unauthorized: 401,
  banned: 403,
  muted: 403,
  forbidden: 403,
  not_found: 404,
  rules_changed: 409,
  too_large: 413,
  rejected: 422,
  rate_limited: 429,
};
class ApiError extends Error {
  constructor(code, extra = {}) {
    super(code);
    this.code = code;
    this.extra = extra;
  }
}

function mergeOptions(base, over) {
  const out = { ...base, ...over };
  out.rules = { ...base.rules, ...(over.rules || {}) };
  out.moderation = { ...base.moderation, ...(over.moderation || {}) };
  return out;
}

/** In-memory state with optional JSON persistence (atomic write, debounced). */
function createStore(file, keep) {
  let state = { users: {}, messages: [], nextId: 1, reports: {} };
  if (file && fs.existsSync(file)) {
    try {
      state = { ...state, ...JSON.parse(fs.readFileSync(file, "utf8")) };
    } catch {
      fs.copyFileSync(file, file + ".broken-" + Date.now());
    }
  }
  let timer;
  const flush = () => {
    clearTimeout(timer);
    timer = undefined;
    if (!file) return;
    fs.mkdirSync(path.dirname(file), { recursive: true });
    const tmp = file + ".tmp";
    fs.writeFileSync(tmp, JSON.stringify(state));
    fs.renameSync(tmp, file);
  };
  return {
    state,
    save() {
      const perChannel = {};
      for (let i = state.messages.length - 1; i >= 0; i--) {
        const m = state.messages[i];
        perChannel[m.channel] = (perChannel[m.channel] || 0) + 1;
        if (perChannel[m.channel] > keep) {
          state.messages.splice(i, 1);
          delete state.reports[m.id];
        }
      }
      if (file && !timer) timer = setTimeout(flush, 500);
    },
    flush,
  };
}

const publicMessage = (m, users) => ({
  id: m.id,
  channel: m.channel,
  user: { id: m.userId, name: users[m.userId]?.name ?? "?", tag: m.userId.slice(0, 4) },
  text: m.text,
  at: m.at,
});

export function createCommunityServer(options = {}, { now = () => Date.now() } = {}) {
  const o = mergeOptions(defaultOptions(), options);
  const adminHash = process.env.OBI_COMMUNITY_ADMIN_KEY || o.adminKey ? sha(process.env.OBI_COMMUNITY_ADMIN_KEY || o.adminKey) : "";
  const store = createStore(o.dataFile, o.keepMessages);
  const s = store.state;
  const messageLimit = new RateLimiter(o.moderation.messagesPerWindow, o.moderation.windowSeconds * 1000, now);
  const joinLimit = new RateLimiter(o.moderation.joinsPerIpPerHour, 3600_000, now);
  const reportLimit = new RateLimiter(10, 3600_000, now);
  const channelIds = new Set(o.channels.map((c) => c.id));

  const readBody = (req) =>
    new Promise((resolve, reject) => {
      let size = 0;
      const chunks = [];
      req.on("data", (c) => {
        size += c.length;
        if (size <= 8192) chunks.push(c);
        else if (size > 1 << 20) req.destroy();
      });
      req.on("end", () => {
        if (size > 8192) return reject(new ApiError("too_large"));
        if (!chunks.length) return resolve({});
        try {
          const v = JSON.parse(Buffer.concat(chunks).toString("utf8"));
          resolve(v && typeof v === "object" && !Array.isArray(v) ? v : {});
        } catch {
          reject(new ApiError("bad_request"));
        }
      });
      req.on("error", reject);
    });

  const ipOf = (req) =>
    (o.trustProxy && String(req.headers["x-forwarded-for"] || "").split(",")[0].trim()) || req.socket.remoteAddress || "?";

  function auth(req) {
    const h = String(req.headers.authorization || "");
    const token = h.startsWith("Bearer ") ? h.slice(7) : "";
    const id = token && s.users[sha(token)] ? sha(token) : null;
    if (!id) throw new ApiError("unauthorized");
    const u = s.users[id];
    if (u.banned) throw new ApiError("banned");
    if (u.rulesVersion !== o.rules.version) throw new ApiError("rules_changed", { rulesVersion: o.rules.version });
    return { id, u };
  }
  function admin(req) {
    const key = String(req.headers["x-admin-key"] || "");
    if (!adminHash || !key) throw new ApiError("forbidden");
    const a = Buffer.from(sha(key)),
      b = Buffer.from(adminHash);
    if (!crypto.timingSafeEqual(a, b)) throw new ApiError("forbidden");
  }
  const findUser = (idOrTag) => {
    const id = String(idOrTag || "");
    if (id.length < 4) return null;
    const hits = Object.keys(s.users).filter((k) => k === id || k.startsWith(id));
    return hits.length === 1 ? hits[0] : null;
  };

  const routes = {
    "GET /api/info": () => ({
      api: API_VERSION,
      name: o.name,
      channels: o.channels,
      rules: o.rules,
      limits: {
        maxLength: o.moderation.maxLength,
        messagesPerWindow: o.moderation.messagesPerWindow,
        windowSeconds: o.moderation.windowSeconds,
      },
    }),
    "POST /api/join": async (req) => {
      const body = await readBody(req);
      if (!validName(body.name)) throw new ApiError("rejected", { reason: "name" });
      const check = checkMessage(body.name, { ...o.moderation, allowLinks: true });
      if (!check.ok) throw new ApiError("rejected", { reason: "name" });
      if (body.rulesVersion !== o.rules.version) throw new ApiError("rules_changed", { rulesVersion: o.rules.version });
      const wait = joinLimit.take(ipOf(req));
      if (wait) throw new ApiError("rate_limited", { retryAfter: Math.ceil(wait / 1000) });
      const token = crypto.randomBytes(32).toString("base64url");
      const id = sha(token);
      s.users[id] = { name: body.name, rulesVersion: o.rules.version, joinedAt: now(), mutedUntil: 0, banned: false };
      store.save();
      return { token, user: { id, name: body.name, tag: id.slice(0, 4) } };
    },
    "POST /api/accept-rules": async (req) => {
      const body = await readBody(req);
      const h = String(req.headers.authorization || "");
      const id = sha(h.startsWith("Bearer ") ? h.slice(7) : "");
      const u = s.users[id];
      if (!u) throw new ApiError("unauthorized");
      if (body.rulesVersion !== o.rules.version) throw new ApiError("rules_changed", { rulesVersion: o.rules.version });
      u.rulesVersion = o.rules.version;
      store.save();
      return { ok: true };
    },
    "GET /api/me": (req) => {
      const { id, u } = auth(req);
      return { user: { id, name: u.name, tag: id.slice(0, 4) }, mutedUntil: u.mutedUntil > now() ? u.mutedUntil : 0 };
    },
    "GET /api/messages": (req, url) => {
      const channel = url.searchParams.get("channel") || "";
      if (!channelIds.has(channel)) throw new ApiError("not_found");
      const after = Number(url.searchParams.get("after") || 0) || 0;
      const list = s.messages.filter((m) => m.channel === channel && m.id > after && !m.hidden).slice(-100);
      return { messages: list.map((m) => publicMessage(m, s.users)), latest: s.nextId - 1 };
    },
    "POST /api/messages": async (req) => {
      const { id, u } = auth(req);
      const body = await readBody(req);
      if (!channelIds.has(body.channel)) throw new ApiError("not_found");
      if (u.mutedUntil > now()) throw new ApiError("muted", { until: u.mutedUntil });
      const check = checkMessage(body.text, o.moderation);
      if (!check.ok) throw new ApiError("rejected", { reason: check.reason });
      const since = now() - o.moderation.duplicateSeconds * 1000;
      if (s.messages.some((m) => m.userId === id && m.at > since && m.text.toLowerCase() === check.text.toLowerCase()))
        throw new ApiError("rejected", { reason: "duplicate" });
      const wait = messageLimit.take(id);
      if (wait) throw new ApiError("rate_limited", { retryAfter: Math.ceil(wait / 1000) });
      const m = { id: s.nextId++, channel: body.channel, userId: id, text: check.text, at: now(), hidden: false };
      s.messages.push(m);
      store.save();
      return { message: publicMessage(m, s.users) };
    },
    "POST /api/report": async (req) => {
      const { id } = auth(req);
      const body = await readBody(req);
      const m = s.messages.find((x) => x.id === body.messageId);
      if (!m) throw new ApiError("not_found");
      if (m.userId === id) throw new ApiError("rejected", { reason: "own_message" });
      const wait = reportLimit.take(id);
      if (wait) throw new ApiError("rate_limited", { retryAfter: Math.ceil(wait / 1000) });
      const reason = String(body.reason || "").slice(0, 200);
      const list = (s.reports[m.id] ||= []);
      if (!list.some((r) => r.by === id)) list.push({ by: id, reason, at: now() });
      if (list.length >= o.moderation.autoHideReports) m.hidden = true;
      store.save();
      return { ok: true, hidden: m.hidden };
    },
    "GET /api/admin/reports": (req) => {
      admin(req);
      return {
        reports: Object.entries(s.reports).map(([mid, list]) => {
          const m = s.messages.find((x) => x.id === Number(mid));
          return { message: m && { ...publicMessage(m, s.users), hidden: m.hidden, userId: m.userId }, reports: list.map((r) => ({ reason: r.reason, at: r.at })) };
        }),
      };
    },
    "POST /api/admin/hide": async (req) => {
      admin(req);
      const body = await readBody(req);
      const m = s.messages.find((x) => x.id === body.messageId);
      if (!m) throw new ApiError("not_found");
      m.hidden = body.hidden !== false;
      store.save();
      return { ok: true, hidden: m.hidden };
    },
    "POST /api/admin/mute": async (req) => {
      admin(req);
      const body = await readBody(req);
      const id = findUser(body.user);
      if (!id) throw new ApiError("not_found");
      const minutes = Math.max(0, Math.min(60 * 24 * 30, Number(body.minutes) || 0));
      s.users[id].mutedUntil = minutes ? now() + minutes * 60_000 : 0;
      store.save();
      return { ok: true, mutedUntil: s.users[id].mutedUntil };
    },
    "POST /api/admin/ban": async (req) => {
      admin(req);
      const body = await readBody(req);
      const id = findUser(body.user);
      if (!id) throw new ApiError("not_found");
      s.users[id].banned = body.banned !== false;
      if (s.users[id].banned) for (const m of s.messages) if (m.userId === id) m.hidden = true;
      store.save();
      return { ok: true, banned: s.users[id].banned };
    },
  };

  const server = http.createServer(async (req, res) => {
    const origin = String(req.headers.origin || "");
    const headers = {
      "content-type": "application/json; charset=utf-8",
      "cache-control": "no-store",
      "x-content-type-options": "nosniff",
      "referrer-policy": "no-referrer",
    };
    if (origin && o.allowedOrigins.includes(origin)) {
      headers["access-control-allow-origin"] = origin;
      headers["access-control-allow-headers"] = "authorization, content-type";
      headers["access-control-allow-methods"] = "GET, POST";
      headers["vary"] = "Origin";
    }
    const send = (status, body) => {
      res.writeHead(status, headers);
      res.end(JSON.stringify(body));
    };
    if (req.method === "OPTIONS") return send(204, {});
    try {
      const url = new URL(req.url || "/", "http://local");
      const route = routes[`${req.method} ${url.pathname}`];
      if (!route) throw new ApiError("not_found");
      if (req.method === "POST" && !String(req.headers["content-type"] || "").startsWith("application/json"))
        throw new ApiError("bad_request");
      send(200, await route(req, url));
    } catch (e) {
      if (e instanceof ApiError) send(ERRORS[e.code] || 400, { error: e.code, ...e.extra });
      else {
        console.error(e);
        send(500, { error: "server" });
      }
    }
  });
  server.requestTimeout = 15_000;
  server.headersTimeout = 10_000;
  server.on("close", () => store.flush());
  return { server, options: o, state: s, flush: store.flush };
}

function loadConfigFile() {
  const i = process.argv.indexOf("--config");
  const file = i > 0 ? process.argv[i + 1] : process.env.OBI_COMMUNITY_CONFIG;
  if (!file) return {};
  const cfg = JSON.parse(fs.readFileSync(file, "utf8"));
  if (cfg.dataFile && !path.isAbsolute(cfg.dataFile)) cfg.dataFile = path.resolve(path.dirname(file), cfg.dataFile);
  return cfg;
}

if (process.argv[1] && fileURLToPath(import.meta.url) === path.resolve(process.argv[1])) {
  const cfg = loadConfigFile();
  if (!cfg.dataFile) cfg.dataFile = path.resolve("obi-community-data.json");
  if (process.env.PORT) cfg.port = Number(process.env.PORT);
  if (process.env.HOST) cfg.host = process.env.HOST;
  const { server, options, flush } = createCommunityServer(cfg);
  server.listen(options.port, options.host, () => {
    console.log(`OBI Community läuft auf http://${options.host}:${options.port}  (Daten: ${options.dataFile})`);
    if (!process.env.OBI_COMMUNITY_ADMIN_KEY && !options.adminKey)
      console.log("Hinweis: Kein Admin-Schlüssel gesetzt (OBI_COMMUNITY_ADMIN_KEY). Admin-Befehle sind deaktiviert.");
  });
  for (const sig of ["SIGINT", "SIGTERM"])
    process.on(sig, () => {
      flush();
      process.exit(0);
    });
}
