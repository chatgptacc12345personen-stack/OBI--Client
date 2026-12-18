// OBI Lobby: the public community chat for every OBI player, on Cloudflare Workers (free plan).
// Same HTTP API as services/community-server (API 1), so the launcher talks to it like to a self-hosted
// server. One Durable Object holds the chat; moderation rules come from community-server/moderation.mjs.
// The lobby has one chat everybody is in ("Allgemein", slow mode 15 s). Players create their own chats
// with a short 6-character code (/r/<code>): name and slow mode (0–30 s) are set once at creation.
// A moderation bot mutes rule breakers: 30 minutes first, then longer, finally for good.
import { checkMessage, validName, RateLimiter } from "../../community-server/moderation.mjs";
import { verifyProfile } from "../../social-worker/src/identity.mjs";

const NAME = "OBI Lobby";
const SLOW_SECONDS = 15;
const KEEP = 300;
const CHANNELS = [{ id: "allgemein", de: "Allgemein", en: "General" }];
// moderation bot: mute lengths in minutes per strike (strikes are forgotten after 30 days); then a ban
const LADDER = [30, 120, 720, 4320, 10080];
const STRIKE_DAYS = 30;
// only real rule breaks count as a strike (not too long, too many lines, all caps or a repeat)
const FILTER_VERSION = 2;
const STRIKE_REASONS = ["blocked_word", "link", "spam"];
const RULES = {
  version: 2,
  de: [
    "Sei freundlich. Keine Beleidigungen, kein Mobbing, keine Hassrede.",
    "Kein Spam, keine Werbung und keine Links.",
    "Keine Cheats, Hacks oder Hilfe dabei. OBI ist ein fairer Client.",
    "Teile keine privaten Daten (Adresse, Telefonnummer, Passwörter), auch nicht von anderen.",
    "Keine Inhalte, die nicht für Kinder und Jugendliche geeignet sind.",
    "Slow-Mode: eine Nachricht alle 15 Sekunden.",
    "Der OBI-Bot schaltet Regelbrecher stumm: erst 30 Minuten, dann länger, am Ende für immer.",
  ],
  en: [
    "Be kind. No insults, bullying or hate speech.",
    "No spam, no advertising and no links.",
    "No cheats, hacks or help with them. OBI is a fair client.",
    "Don't share private data (address, phone number, passwords), not even someone else's.",
    "No content that isn't suitable for kids and teens.",
    "Slow mode: one message every 15 seconds.",
    "The OBI bot mutes rule breakers: 30 minutes first, then longer, finally for good.",
  ],
};
const MOD = {
  maxLength: 300, maxLines: 6, allowLinks: false,
  blockedWords: ["hurensohn", "hure", "wichser", "fotze", "missgeburt", "spast", "spasti", "schlampe", "arschloch", "kys", "fick", "ficken", "nigger", "nigge", "nigga", "niga", "neger", "fuck", "cunt", "retard", "faggot", "whore", "slut"],
  duplicateSeconds: 60, autoHideReports: 3,
};
const ORIGINS = ["http://127.0.0.1:1420", "http://localhost:1420", "http://tauri.localhost", "tauri://localhost", "https://tauri.localhost"];
const STATUS = { no_name: 503, old_version: 426, taken: 409, bad_request: 400, unauthorized: 401, banned: 403, muted: 403, forbidden: 403, not_found: 404, rules_changed: 409, too_large: 413, rejected: 422, rate_limited: 429 };

class ApiError extends Error {
  constructor(code, extra = {}) { super(code); this.code = code; this.extra = extra; }
}
const sha = async (s) => [...new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(s)))].map((b) => b.toString(16).padStart(2, "0")).join("");
const token = () => btoa(String.fromCharCode(...crypto.getRandomValues(new Uint8Array(32)))).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");

export default {
  async fetch(request, env) {
    // own servers of players are private rooms: /r/<code>/api/... (same API, own chat, slow mode 3 s)
    const url = new URL(request.url);
    const m = /^\/r\/([a-z0-9]{4,24})(\/api\/.*)$/.exec(url.pathname);
    const room = m ? m[1] : "lobby";
    if (m) url.pathname = m[2];
    const stub = env.LOBBY.get(env.LOBBY.idFromName(m ? "room:" + room : "lobby"));
    const headers = new Headers(request.headers);
    headers.set("x-obi-room", m ? room : "");
    return stub.fetch(new Request(url, { method: request.method, headers, body: request.method === "POST" ? await request.text() : undefined }));
  },
};

export class Lobby {
  constructor(ctx, env) {
    this.ctx = ctx;
    this.env = env;
    this.s = null;
    this.slow = null;
    this.joins = new RateLimiter(10, 3600_000);
    this.reports = new RateLimiter(10, 3600_000);
  }

  async load() {
    if (!this.s) {
      this.s = (await this.ctx.storage.get("state")) || { users: {}, messages: [], nextId: 1, reports: {} };
      // a stricter word filter also hides older messages that it would refuse today (no strike, kept for review)
      if (this.s.filterVersion !== FILTER_VERSION) {
        for (const m of this.s.messages) if (!m.hidden && checkMessage(m.text, MOD).reason === "blocked_word") m.hidden = true;
        this.s.filterVersion = FILTER_VERSION;
        await this.ctx.storage.put("state", this.s);
      }
    }
    return this.s;
  }
  async save() {
    const s = this.s, per = {};
    for (let i = s.messages.length - 1; i >= 0; i--) {
      const m = s.messages[i];
      per[m.channel] = (per[m.channel] || 0) + 1;
      if (per[m.channel] > KEEP) { s.messages.splice(i, 1); delete s.reports[m.id]; }
    }
    await this.ctx.storage.put("state", s);
  }
  /** How others see a player: a linked Minecraft account is marked, a role comes from the OBI team and cannot be typed. */
  who(id) {
    const u = this.s.users[id], role = (u?.mc && this.roles?.[u.mc]) || "";
    return { id, name: u?.name ?? "?", tag: id.slice(0, 4), ...(u?.mc ? { verified: true } : {}), ...(role ? { role } : {}) };
  }
  pub(m) {
    return { id: m.id, channel: m.channel, user: this.who(m.userId), text: m.text, at: m.at };
  }
  hub() { return this.env.HUB?.get(this.env.HUB.idFromName("main")); }
  /** The roles, asked again at most once a minute; without the friends server the chat simply shows none. */
  async loadRoles(now) {
    if (!this.hub() || now - (this.rolesAt || 0) < 60_000) return;
    this.rolesAt = now;
    try { this.roles = await this.hub().roles(); } catch (e) { console.error("roles:", String(e)); }
  }
  async auth(req) {
    const h = req.headers.get("authorization") || "";
    const id = h.startsWith("Bearer ") ? await sha(h.slice(7)) : "";
    const u = id && this.s.users[id];
    if (!u) throw new ApiError("unauthorized");
    if (u.banned) throw new ApiError("banned");
    if (u.rulesVersion !== RULES.version) throw new ApiError("rules_changed", { rulesVersion: RULES.version });
    return { id, u };
  }
  async admin(req) {
    const key = req.headers.get("x-admin-key") || "";
    if (!this.env.OBI_COMMUNITY_ADMIN_KEY || !key || (await sha(key)) !== (await sha(this.env.OBI_COMMUNITY_ADMIN_KEY))) throw new ApiError("forbidden");
  }
  /** Moderation bot: one strike; mutes per LADDER, bans after the last step. Returns the mute end (0 = banned). */
  async strike(u, now) {
    const since = now - STRIKE_DAYS * 86400_000;
    u.strikes = (u.strikes || []).filter((x) => x > since);
    u.strikes.push(now);
    const n = u.strikes.length;
    if (n > LADDER.length) {
      u.banned = true;
      await this.save();
      return 0;
    }
    u.mutedUntil = Math.max(u.mutedUntil || 0, now + LADDER[n - 1] * 60_000);
    await this.save();
    return u.mutedUntil;
  }
  findUser(x) {
    const id = String(x || "");
    if (id.length < 4) return null;
    const hits = Object.keys(this.s.users).filter((k) => k === id || k.startsWith(id));
    return hits.length === 1 ? hits[0] : null;
  }

  async route(req, url, body) {
    const s = await this.load();
    const room = req.headers.get("x-obi-room") || "";
    // own chats: slow mode as set at creation (old rooms without settings: 3 s)
    const slowSec = room ? (s.room ? s.room.slow : 3) : SLOW_SECONDS;
    if (!this.slow || this.slowSec !== slowSec) { this.slow = slowSec ? new RateLimiter(1, slowSec * 1000) : null; this.slowSec = slowSec; }
    const now = Date.now();
    const key = `${req.method} ${url.pathname}`;
    if (["GET /api/messages", "POST /api/messages", "GET /api/me", "POST /api/link"].includes(key)) await this.loadRoles(now);
    switch (key) {
      case "POST /api/link": {
        // links the chat name to a Minecraft account: the launcher proved it to the friends server and shows that token here
        const { id, u } = await this.auth(req);
        const mc = /^[0-9a-f]{64}$/.test(body.proof || "") && this.hub() ? await this.hub().who(body.proof) : "";
        if (!mc) throw new ApiError("forbidden");
        // the name is signed by Mojang, so a linked name is always the real one (launchers before 1.0.1 bring none)
        const real = await verifyProfile(body.profile, mc, now, this.env?.PROFILE_KEY ? [this.env.PROFILE_KEY] : undefined);
        if (!real && !body.profile) throw new ApiError("old_version");
        if (!validName(real)) throw new ApiError("no_name");
        // one chat name per account
        for (const [k, x] of Object.entries(s.users)) if (k !== id && x.mc === mc) delete x.mc;
        u.mc = mc;
        u.name = real;
        await this.save();
        return { user: this.who(id) };
      }
      case "POST /api/create": {
        // a new own chat: code = the room, chosen by the creator; taken codes are refused
        if (!room || !/^[a-z0-9]{6}$/.test(room)) throw new ApiError("bad_request");
        if (s.room || s.nextId > 1) throw new ApiError("taken");
        const name = String(body.name || "").trim().replace(/\s+/g, " ");
        if (name.length < 2 || name.length > 24 || !checkMessage(name, MOD).ok) throw new ApiError("rejected", { reason: "name" });
        const slow = Math.max(0, Math.min(30, Math.round(Number(body.slow) || 0)));
        const wait = this.joins.take(req.headers.get("cf-connecting-ip") || "?");
        if (wait) throw new ApiError("rate_limited", { retryAfter: Math.ceil(wait / 1000) });
        s.room = { name, slow, createdAt: now };
        await this.save();
        return { ok: true, code: room, name, slow };
      }
      case "GET /api/info":
        if (room && !s.room && room.length === 6) throw new ApiError("not_found"); // a code nobody created
        return room
          ? { api: 1, name: s.room ? s.room.name : "OBI Raum " + room.slice(0, 4).toUpperCase(), code: room, channels: CHANNELS.slice(0, 1), rules: { ...RULES, de: RULES.de.filter((r) => !r.startsWith("Slow")), en: RULES.en.filter((r) => !r.startsWith("Slow")) }, limits: { maxLength: MOD.maxLength, messagesPerWindow: 1, windowSeconds: slowSec } }
          : { api: 1, name: NAME, general: true, channels: CHANNELS, rules: RULES, limits: { maxLength: MOD.maxLength, messagesPerWindow: 1, windowSeconds: SLOW_SECONDS } };
      case "POST /api/join": {
        if (!validName(body.name) || !checkMessage(body.name, { ...MOD, allowLinks: true }).ok) throw new ApiError("rejected", { reason: "name" });
        if (body.rulesVersion !== RULES.version) throw new ApiError("rules_changed", { rulesVersion: RULES.version });
        const wait = this.joins.take(req.headers.get("cf-connecting-ip") || "?");
        if (wait) throw new ApiError("rate_limited", { retryAfter: Math.ceil(wait / 1000) });
        const t = token(), id = await sha(t);
        s.users[id] = { name: body.name, rulesVersion: RULES.version, joinedAt: now, mutedUntil: 0, banned: false };
        await this.save();
        return { token: t, user: { id, name: body.name, tag: id.slice(0, 4) } };
      }
      case "POST /api/accept-rules": {
        const h = req.headers.get("authorization") || "";
        const u = s.users[await sha(h.startsWith("Bearer ") ? h.slice(7) : "")];
        if (!u) throw new ApiError("unauthorized");
        if (body.rulesVersion !== RULES.version) throw new ApiError("rules_changed", { rulesVersion: RULES.version });
        u.rulesVersion = RULES.version;
        await this.save();
        return { ok: true };
      }
      case "GET /api/me": {
        const { id, u } = await this.auth(req);
        return { user: this.who(id), mutedUntil: u.mutedUntil > now ? u.mutedUntil : 0 };
      }
      case "GET /api/messages": {
        const channel = url.searchParams.get("channel") || "";
        if (!CHANNELS.some((c) => c.id === channel) || (room && channel !== CHANNELS[0].id)) throw new ApiError("not_found");
        const after = Number(url.searchParams.get("after") || 0) || 0;
        const list = s.messages.filter((m) => m.channel === channel && m.id > after && !m.hidden).slice(-100);
        return { messages: list.map((m) => this.pub(m)), latest: s.nextId - 1 };
      }
      case "POST /api/messages": {
        const { id, u } = await this.auth(req);
        if (!CHANNELS.some((c) => c.id === body.channel) || (room && body.channel !== CHANNELS[0].id)) throw new ApiError("not_found");
        if (u.mutedUntil > now) throw new ApiError("muted", { until: u.mutedUntil });
        const check = checkMessage(body.text, MOD);
        if (!check.ok) {
          if (STRIKE_REASONS.includes(check.reason)) {
            const until = await this.strike(u, now);
            throw new ApiError("rejected", { reason: check.reason, ...(until ? { mutedUntil: until } : { banned: true }) });
          }
          throw new ApiError("rejected", { reason: check.reason });
        }
        const since = now - MOD.duplicateSeconds * 1000;
        if (s.messages.some((m) => m.userId === id && m.at > since && m.text.toLowerCase() === check.text.toLowerCase())) throw new ApiError("rejected", { reason: "duplicate" });
        const wait = this.slow ? this.slow.take(id) : 0;
        if (wait) throw new ApiError("rate_limited", { retryAfter: Math.ceil(wait / 1000) });
        const m = { id: s.nextId++, channel: body.channel, userId: id, text: check.text, at: now, hidden: false };
        s.messages.push(m);
        await this.save();
        return { message: this.pub(m) };
      }
      case "POST /api/report": {
        const { id } = await this.auth(req);
        const m = s.messages.find((x) => x.id === body.messageId);
        if (!m) throw new ApiError("not_found");
        if (m.userId === id) throw new ApiError("rejected", { reason: "own_message" });
        const wait = this.reports.take(id);
        if (wait) throw new ApiError("rate_limited", { retryAfter: Math.ceil(wait / 1000) });
        const list = (s.reports[m.id] ||= []);
        if (!list.some((r) => r.by === id)) list.push({ by: id, reason: String(body.reason || "").slice(0, 200), at: now });
        if (list.length >= MOD.autoHideReports && !m.hidden) {
          m.hidden = true;
          const author = s.users[m.userId];
          if (author) await this.strike(author, now); // hidden by the players: counts as a rule break
        }
        await this.save();
        return { ok: true, hidden: m.hidden };
      }
      case "GET /api/admin/reports":
        await this.admin(req);
        return { reports: Object.entries(s.reports).map(([mid, list]) => { const m = s.messages.find((x) => x.id === Number(mid)); return { message: m && { ...this.pub(m), hidden: m.hidden, userId: m.userId }, reports: list.map((r) => ({ reason: r.reason, at: r.at })) }; }) };
      case "POST /api/admin/hide": {
        await this.admin(req);
        const m = s.messages.find((x) => x.id === body.messageId);
        if (!m) throw new ApiError("not_found");
        m.hidden = body.hidden !== false;
        await this.save();
        return { ok: true, hidden: m.hidden };
      }
      case "POST /api/admin/mute": {
        await this.admin(req);
        const id = this.findUser(body.user);
        if (!id) throw new ApiError("not_found");
        const minutes = Math.max(0, Math.min(43200, Number(body.minutes) || 0));
        s.users[id].mutedUntil = minutes ? now + minutes * 60_000 : 0;
        await this.save();
        return { ok: true, mutedUntil: s.users[id].mutedUntil };
      }
      case "POST /api/admin/ban": {
        await this.admin(req);
        const id = this.findUser(body.user);
        if (!id) throw new ApiError("not_found");
        s.users[id].banned = body.banned !== false;
        if (s.users[id].banned) for (const m of s.messages) if (m.userId === id) m.hidden = true;
        await this.save();
        return { ok: true, banned: s.users[id].banned };
      }
      default:
        throw new ApiError("not_found");
    }
  }

  async fetch(req) {
    const origin = req.headers.get("origin") || "";
    const headers = { "content-type": "application/json; charset=utf-8", "cache-control": "no-store", "x-content-type-options": "nosniff", "referrer-policy": "no-referrer" };
    if (ORIGINS.includes(origin)) Object.assign(headers, { "access-control-allow-origin": origin, "access-control-allow-headers": "authorization, content-type", "access-control-allow-methods": "GET, POST", vary: "Origin" });
    const send = (status, body) => new Response(JSON.stringify(body), { status, headers });
    if (req.method === "OPTIONS") return new Response(null, { status: 204, headers });
    try {
      const url = new URL(req.url);
      let body = {};
      if (req.method === "POST") {
        if (!(req.headers.get("content-type") || "").startsWith("application/json")) throw new ApiError("bad_request");
        const text = await req.text();
        if (text.length > 8192) throw new ApiError("too_large");
        if (text) { try { const v = JSON.parse(text); body = v && typeof v === "object" && !Array.isArray(v) ? v : {}; } catch { throw new ApiError("bad_request"); } }
      }
      return send(200, await this.route(req, url, body));
    } catch (e) {
      if (e instanceof ApiError) return send(STATUS[e.code] || 400, { error: e.code, ...e.extra });
      return send(500, { error: "server" });
    }
  }
}
