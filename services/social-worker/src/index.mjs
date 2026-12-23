// OBI Freunde und Party: who of your friends is online and where they play, parties of up to four players, and the
// tunnel that carries a party into the leader's singleplayer world. The Minecraft connection inside the tunnel is
// encrypted end to end by the game itself and the joining player is checked by Mojang as on every server.
import { DurableObject, WorkerEntrypoint } from "cloudflare:workers";
import { verifyIdentity, verifyProfile } from "./identity.mjs";
import { PAGE, PAGE_HEADERS } from "./stats-page.mjs";
import { Tally } from "./stats.mjs";
import { ROLES, Social, SocialError, cleanStatus, isId, mayAppoint } from "./hub.mjs";

const hex = (n) => [...crypto.getRandomValues(new Uint8Array(n))].map((b) => b.toString(16).padStart(2, "0")).join("");
const sha = async (s) => [...new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(s)))].map((b) => b.toString(16).padStart(2, "0")).join("");
const json = (status, body) => new Response(JSON.stringify(body), { status, headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store", "x-content-type-options": "nosniff" } });
const bearer = (req) => (/^Bearer ([0-9a-f]{64})$/.exec(req.headers.get("authorization") || "") || [])[1] || "";
const TOKEN_DAYS = 14, GRACE = 45_000, LAUNCHER_SEEN = 90_000;
// cosmetics of OBI players: written again at most every 5 minutes, forgotten after 12
const LOOK_KEEP = 12 * 60_000, LOOK_FRESH = 5 * 60_000, MAX_ASK = 200;
const isVersion = (v) => typeof v === "string" && /^\d{1,3}\.\d{1,3}\.\d{1,3}$/.test(v);

export { ShopObject } from "./shop-object.mjs";

/** For the Discord bot (service binding only, there is no address for this on the internet): one new code for the shop. */
export class Rewards extends WorkerEntrypoint {
  code(tokens, days) { return this.env.SHOP.get(this.env.SHOP.idFromName("main")).reward(tokens, days); }
}

/** For the AI Worker (service binding only): the credits of a player. token is the one his launcher got when he signed in here. */
export class Credits extends WorkerEntrypoint {
  get shop() { return this.env.SHOP.get(this.env.SHOP.idFromName("main")); }
  who(token) { return /^[0-9a-f]{64}$/.test(token) ? this.env.HUB.get(this.env.HUB.idFromName("main")).who(token) : ""; }
  /** His credits, or null when nobody is signed in with this token. */
  async balance(token) {
    const id = await this.who(token);
    return id ? this.shop.credits(id) : null;
  }
  /** Takes credits for one AI request. false = he has too few or is not signed in. */
  async spend(token, credits, ref) {
    const id = await this.who(token);
    return !!id && this.shop.spend(id, credits, ref);
  }
  /** Gives credits of one of his requests back, once. */
  async back(ref, credits, token) {
    const id = await this.who(token);
    return !!id && this.shop.back(id, ref, credits);
  }
}

export default {
  async fetch(req, env) {
    const url = new URL(req.url), hub = env.HUB.get(env.HUB.idFromName("main"));
    const pipe = /^\/pipe\/([0-9a-f]{16})$/.exec(url.pathname);
    if (pipe) {
      if (req.headers.get("upgrade") !== "websocket") return json(426, { error: "bad_request" });
      const who = await hub.pipe(bearer(req), pipe[1]);
      if (!who) return json(403, { error: "forbidden" });
      const headers = new Headers(req.headers);
      headers.delete("authorization");
      headers.set("x-obi-id", who.id);
      headers.set("x-obi-role", who.role);
      return env.PIPE.get(env.PIPE.idFromName(pipe[1])).fetch(new Request(req, { headers }));
    }
    if (url.pathname.startsWith("/shop/public/")) {
      // the website calls from its own address; nothing here depends on who is signed in
      const cors = { "access-control-allow-origin": "*", "access-control-allow-headers": "content-type", "access-control-max-age": "86400" };
      if (req.method === "OPTIONS") return new Response(null, { status: 204, headers: cors });
      const r = await env.SHOP.get(env.SHOP.idFromName("main")).fetch(req), out = new Response(r.body, r);
      for (const [k, v] of Object.entries(cors)) out.headers.set(k, v);
      return out;
    }
    if (url.pathname.startsWith("/shop/")) {
      const admin = url.pathname.startsWith("/shop/admin/"), id = admin ? "admin" : await hub.who(bearer(req));
      if (!id) return json(401, { error: "unauthorized" });
      const headers = new Headers(req.headers);
      headers.delete("authorization");
      headers.set("x-obi-id", id);
      return env.SHOP.get(env.SHOP.idFromName("main")).fetch(new Request(req, { headers }));
    }
    if (url.pathname === "/zahlen" && req.method === "GET") return new Response(PAGE, { headers: PAGE_HEADERS });
    return hub.fetch(req);
  },
};

export class Hub extends DurableObject {
  constructor(ctx, env) {
    super(ctx, env);
    this.sql = ctx.storage.sql;
    for (const q of [
      "CREATE TABLE IF NOT EXISTS token (hash TEXT PRIMARY KEY, id TEXT, until INTEGER)",
      "CREATE TABLE IF NOT EXISTS listed (a TEXT, b TEXT, ms INTEGER, PRIMARY KEY (a, b, ms))",
      "CREATE INDEX IF NOT EXISTS listed_b ON listed (b)",
      "CREATE TABLE IF NOT EXISTS blocked (a TEXT, b TEXT, PRIMARY KEY (a, b))",
      "CREATE TABLE IF NOT EXISTS party (id TEXT PRIMARY KEY, data TEXT)",
      "CREATE TABLE IF NOT EXISTS member (id TEXT PRIMARY KEY, pid TEXT)",
      "CREATE TABLE IF NOT EXISTS invite (pid TEXT, id TEXT, sender TEXT, PRIMARY KEY (pid, id))",
      "CREATE TABLE IF NOT EXISTS seen (id TEXT PRIMARY KEY, at INTEGER)",
      "CREATE TABLE IF NOT EXISTS leaving (id TEXT PRIMARY KEY, at INTEGER)",
      "CREATE TABLE IF NOT EXISTS secret (k TEXT PRIMARY KEY, v TEXT)",
      "CREATE TABLE IF NOT EXISTS role (id TEXT PRIMARY KEY, role TEXT, at INTEGER)",
      "CREATE TABLE IF NOT EXISTS name (id TEXT PRIMARY KEY, name TEXT UNIQUE, real TEXT)",
      "CREATE TABLE IF NOT EXISTS look (id TEXT PRIMARY KEY, raw TEXT, data TEXT, at INTEGER)",
    ]) this.sql.exec(q);
    this.tally = new Tally(this.sql);
    ctx.setWebSocketAutoResponse(new WebSocketRequestResponsePair("ping", "pong"));
    this.rate = new Map();
    const all = (q, ...a) => this.sql.exec(q, ...a).toArray();
    const party = (pid) => { const r = all("SELECT data FROM party WHERE id = ?", pid)[0]; return r ? JSON.parse(r.data) : null; };
    this.db = {
      friends: (id) => all("SELECT b AS id, MAX(ms = 0) AS own FROM listed WHERE a = ? GROUP BY b", id).map((r) => ({ id: r.id, own: !!r.own })),
      lists: (a, b) => all("SELECT 1 FROM listed WHERE a = ? AND b = ? LIMIT 1", a, b).length > 0,
      own: (a, b, on) => this.sql.exec(on ? "INSERT OR IGNORE INTO listed VALUES (?, ?, 0)" : "DELETE FROM listed WHERE a = ? AND b = ? AND ms = 0", a, b),
      ownBy: (id) => all("SELECT a FROM listed WHERE b = ? AND ms = 0 LIMIT 100", id).map((r) => r.a),
      setMs: (id, ids) => { this.sql.exec("DELETE FROM listed WHERE a = ? AND ms = 1", id); for (const b of ids) this.sql.exec("INSERT OR IGNORE INTO listed VALUES (?, ?, 1)", id, b); },
      blocked: (a, b) => all("SELECT 1 FROM blocked WHERE a = ? AND b = ?", a, b).length > 0,
      block: (a, b, on) => this.sql.exec(on ? "INSERT OR IGNORE INTO blocked VALUES (?, ?)" : "DELETE FROM blocked WHERE a = ? AND b = ?", a, b),
      party,
      partyOf: (id) => { const r = all("SELECT pid FROM member WHERE id = ?", id)[0]; return r ? party(r.pid) : null; },
      saveParty: (p) => {
        this.sql.exec("INSERT OR REPLACE INTO party VALUES (?, ?)", p.id, JSON.stringify(p));
        this.sql.exec("DELETE FROM member WHERE pid = ?", p.id);
        for (const m of p.members) this.sql.exec("INSERT OR REPLACE INTO member VALUES (?, ?)", m, p.id);
      },
      dropParty: (pid) => { for (const t of ["party WHERE id", "member WHERE pid", "invite WHERE pid"]) this.sql.exec(`DELETE FROM ${t} = ?`, pid); },
      invites: (id) => all("SELECT pid, sender FROM invite WHERE id = ?", id).map((r) => ({ pid: r.pid, from: r.sender })),
      invite: (pid, id, from) => this.sql.exec("INSERT OR REPLACE INTO invite VALUES (?, ?, ?)", pid, id, from),
      uninvite: (pid, id) => this.sql.exec("DELETE FROM invite WHERE pid = ? AND id = ?", pid, id),
    };
    this.social = new Social(this.db, { status: (id) => this.status(id) }, () => hex(8));
  }

  status(id) {
    const ws = this.ctx.getWebSockets(id)[0];
    if (ws) return { ...(ws.deserializeAttachment()?.status || { mode: "menu", server: "" }), game: true };
    const r = this.sql.exec("SELECT at FROM seen WHERE id = ?", id).toArray()[0];
    return r && Date.now() - r.at < LAUNCHER_SEEN ? { mode: "launcher", server: "", game: false } : null;
  }

  here(id, now) {
    this.tally.here(id, now, this.sql.exec("SELECT 1 FROM seen WHERE id = ?", id).toArray().length > 0);
  }
  async stats(now) {
    const one = (q, ...a) => this.sql.exec(q, ...a).toArray()[0].n, t = this.tally;
    const inGame = new Set(this.ctx.getWebSockets().map((ws) => ws.deserializeAttachment()?.id).filter(Boolean));
    const launcher = this.sql.exec("SELECT id FROM seen WHERE at > ?", now - LAUNCHER_SEEN).toArray().filter((r) => !inGame.has(r.id)).length;
    return {
      now, since: t.since(),
      players: { all: one("SELECT COUNT(*) AS n FROM (SELECT id FROM seen UNION SELECT id FROM active)"), game: inGame.size, launcher, week: one("SELECT COUNT(*) AS n FROM seen WHERE at > ?", now - 7 * 86_400_000), active: t.days("active", now), fresh: t.days("new", now) },
      downloads: { all: t.total("download"), days: t.days("download", now) },
      shop: await this.env.SHOP.get(this.env.SHOP.idFromName("main")).sales(),
    };
  }

  async who(token) {
    if (!token) return "";
    const r = this.sql.exec("SELECT id, until FROM token WHERE hash = ?", await sha(token)).toArray()[0];
    return r && r.until > Date.now() ? r.id : "";
  }

  // ---- roles and cosmetics

  /** Everyone with a role: {minecraft id: role}. The lobby asks for it too (never reachable from outside). */
  roles() {
    return Object.fromEntries(this.sql.exec("SELECT id, role FROM role ORDER BY at").toArray().map((r) => [r.id, r.role]));
  }
  setRole(id, role) {
    if (role) this.sql.exec("INSERT OR REPLACE INTO role VALUES (?, ?, ?)", id, role, Date.now());
    else this.sql.exec("DELETE FROM role WHERE id = ?", id);
  }

  /** Remembers what this player wears (null = shows nothing any more) and tells which of the others play with OBI right now. */
  async players(id, body, now) {
    const raw = body.look && typeof body.look === "object" ? JSON.stringify(body.look).slice(0, 2000) : null;
    const had = this.sql.exec("SELECT raw, at FROM look WHERE id = ?", id).toArray()[0];
    if (raw === null) { if (had) this.sql.exec("DELETE FROM look WHERE id = ?", id); }
    else if (!had || had.raw !== raw || now - had.at > LOOK_FRESH) {
      const look = await this.env.SHOP.get(this.env.SHOP.idFromName("main")).look(id, body.look);
      this.sql.exec("INSERT OR REPLACE INTO look VALUES (?, ?, ?, ?)", id, raw, JSON.stringify(look), now);
      if (Math.random() < 0.02) {
        this.sql.exec("DELETE FROM look WHERE at < ?", now - LOOK_KEEP);
        this.sql.exec("DELETE FROM name WHERE id NOT IN (SELECT id FROM look)");
      }
    }
    const ids = (Array.isArray(body.ids) ? body.ids : []).filter(isId).slice(0, MAX_ASK), roles = this.roles(), players = {};
    for (const r of this.sql.exec("SELECT id, data FROM look WHERE at > ? AND id IN (SELECT value FROM json_each(?))", now - LOOK_KEEP, JSON.stringify(ids)).toArray())
      players[r.id] = { look: JSON.parse(r.data), role: roles[r.id] || "" };
    // servers with made-up player ids: there the players are found by the name Mojang signed for them
    let name = body.profile ? await verifyProfile(body.profile, id, now, this.env.PROFILE_KEY ? [this.env.PROFILE_KEY] : undefined) : "";
    if (name) {
      this.sql.exec("DELETE FROM name WHERE id = ? OR name = ?", id, name.toLowerCase());
      this.sql.exec("INSERT INTO name VALUES (?, ?, ?)", id, name.toLowerCase(), name);
    } else name = this.sql.exec("SELECT real FROM name WHERE id = ?", id).toArray()[0]?.real || "";
    const names = (Array.isArray(body.names) ? body.names : []).filter((n) => typeof n === "string" && /^[A-Za-z0-9_]{2,16}$/.test(n)).slice(0, MAX_ASK).map((n) => n.toLowerCase()), named = {};
    if (names.length)
      for (const r of this.sql.exec("SELECT n.name, l.id, l.data FROM name n JOIN look l ON l.id = n.id WHERE l.at > ? AND n.name IN (SELECT value FROM json_each(?))", now - LOOK_KEEP, JSON.stringify(names)).toArray())
        named[r.name] = { look: JSON.parse(r.data), role: roles[r.id] || "" };
    return { role: roles[id] || "", name, players, named };
  }

  /** Who may use a party's tunnel (called by the Worker, never reachable from outside). */
  async pipe(token, room) {
    const id = await this.who(token), p = id && this.db.partyOf(id);
    if (!p || p.host?.room !== room) return null;
    return { id, role: p.host.id === id ? "host" : "guest" };
  }

  push(ids) {
    for (const id of ids) {
      const sockets = this.ctx.getWebSockets(id);
      if (!sockets.length) continue;
      const s = JSON.stringify(this.social.state(id));
      for (const ws of sockets) try { ws.send(s); } catch { /* closing */ }
    }
  }

  slow(key, n, ms) {
    const now = Date.now(), r = this.rate.get(key);
    if (this.rate.size > 5000) this.rate.clear();
    if (!r || now > r.until) { this.rate.set(key, { n: 1, until: now + ms }); return false; }
    return ++r.n > n;
  }

  async secret() {
    const r = this.sql.exec("SELECT v FROM secret WHERE k = 'nonce'").toArray()[0];
    if (r) return r.v;
    const v = hex(32);
    this.sql.exec("INSERT INTO secret VALUES ('nonce', ?)", v);
    return v;
  }

  async fetch(req) {
    const url = new URL(req.url), now = Date.now(), ip = req.headers.get("cf-connecting-ip") || "?";
    try {
      const key = `${req.method} ${url.pathname}`;
      if (key === "GET /api/nonce") {
        if (this.slow("n" + ip, 30, 600_000)) return json(429, { error: "rate_limited" });
        return json(200, { nonce: `${now}.${(await sha(`${now}|${await this.secret()}`)).slice(0, 32)}` });
      }
      if (key === "POST /api/get") {
        // somebody pressed Download on the website: one more today, nothing else is kept
        if (!this.slow("g" + ip, 3, 3_600_000) && !/bot|crawl|spider|preview/i.test(req.headers.get("user-agent") || "bot")) this.tally.add("download", now);
        return new Response(null, { status: 204 });
      }
      if (["GET /api/stats","GET /api/orders","GET /api/receipt"].includes(key)) {
        if (this.slow("s" + ip, 60, 60_000)) return json(429, { error: "rate_limited" });
        const admin = this.env.SHOP_ADMIN;
        if (!admin) return json(401, { error: "unauthorized" });
        const provided = await sha(req.headers.get("x-obi-stats") || "");
        const matches = async scope => provided === await sha(await sha(scope + ":" + admin));
        const full = await matches("obi-orders");
        if (key === "GET /api/stats" && (full || await matches("obi-stats"))) {
          const data = await this.stats(now);
          return json(200, { ...data, orders:full, testMode:/^(sk|rk)_test_/.test(this.env.STRIPE_SECRET || "") });
        }
        if (!full) return json(401, { error: "unauthorized" });
        const shop = this.env.SHOP.get(this.env.SHOP.idFromName("main"));
        if (key === "GET /api/receipt") {
          const nr = Number(url.searchParams.get("nr"));
          if (!Number.isSafeInteger(nr) || nr < 1) return json(400, { error:"invalid" });
          const result = await shop.receipt(nr);
          return result ? json(200,result) : json(404,{ error:"unavailable" });
        }
        const page = Number(url.searchParams.get("page") || 0);
        const mode = url.searchParams.get("mode") || "all";
        if (!Number.isInteger(page) || page < 0 || page > 100000 || !["all","live","test","open"].includes(mode))
          return json(400,{ error:"invalid" });
        const data = await shop.orders(page,mode);
        for (const row of data.rows) {
          if (row.redeemedBy) row.redeemedBy = this.sql.exec("SELECT real FROM name WHERE id = ?",row.redeemedBy).toArray()[0]?.real || row.redeemedBy;
        }
        return json(200,data);
      }
      let body = {};
      if (req.method === "POST") {
        const text = await req.text();
        if (text.length > 20_000) return json(413, { error: "too_large" });
        try { body = JSON.parse(text); } catch { return json(400, { error: "bad_request" }); }
        if (!body || typeof body !== "object" || Array.isArray(body)) return json(400, { error: "bad_request" });
      }
      if (key === "POST /api/login") {
        if (this.slow("l" + ip, 30, 600_000)) return json(429, { error: "rate_limited" });
        const [at, mac] = String(body.nonce || "").split(".");
        const good = mac === (await sha(`${at}|${await this.secret()}`)).slice(0, 32) && now - Number(at) < 120_000;
        if (!good || !(await verifyIdentity(body, now, this.env.TEST_KEY ? [this.env.TEST_KEY] : undefined))) return json(401, { error: "unauthorized" });
        const token = hex(32);
        this.sql.exec("DELETE FROM token WHERE until < ?", now);
        this.sql.exec("INSERT INTO token VALUES (?, ?, ?)", await sha(token), body.id, now + TOKEN_DAYS * 86400_000);
        return json(200, { token });
      }
      if (key === "POST /api/admin/role") {
        // the OBI team (secret SHOP_ADMIN): the first inventor, corrections
        if (this.slow("admin", 30, 60_000)) return json(429, { error: "rate_limited" });
        if (!this.env.SHOP_ADMIN || (await sha(req.headers.get("x-obi-admin") || "")) !== (await sha(this.env.SHOP_ADMIN))) return json(401, { error: "unauthorized" });
        if (!isId(body.id) || (body.role && !ROLES.includes(body.role))) return json(400, { error: "bad_request" });
        this.setRole(body.id, body.role || "");
        return json(200, { roles: this.roles() });
      }
      if (key === "POST /api/admin/look") {
        // help with "he does not see my wings": what the server knows about one player (same secret)
        if (this.slow("admin", 30, 60_000)) return json(429, { error: "rate_limited" });
        if (!this.env.SHOP_ADMIN || (await sha(req.headers.get("x-obi-admin") || "")) !== (await sha(this.env.SHOP_ADMIN))) return json(401, { error: "unauthorized" });
        if (!isId(body.id)) return json(400, { error: "bad_request" });
        const l = this.sql.exec("SELECT raw, data, at FROM look WHERE id = ?", body.id).toArray()[0];
        return json(200, {
          look: l ? { sent: l.raw, shown: l.data, secondsAgo: Math.round((now - l.at) / 1000) } : null,
          signedIn: this.sql.exec("SELECT 1 FROM token WHERE id = ? AND until > ?", body.id, now).toArray().length > 0,
          inGame: this.ctx.getWebSockets(body.id).length > 0, role: this.roles()[body.id] || "",
        });
      }
      const id = await this.who(bearer(req));
      if (!id) return json(401, { error: "unauthorized" });
      if (key === "GET /ws") {
        if (req.headers.get("upgrade") !== "websocket") return json(426, { error: "bad_request" });
        for (const old of this.ctx.getWebSockets(id)) old.close(4001, "replaced");
        const [client, server] = Object.values(new WebSocketPair());
        this.ctx.acceptWebSocket(server, [id]);
        server.serializeAttachment({ id, status: { mode: "menu", server: "" } });
        this.here(id, now);
        this.sql.exec("DELETE FROM leaving WHERE id = ?", id);
        server.send(JSON.stringify(this.social.state(id)));
        this.push(this.social.watchers(id));
        return new Response(null, { status: 101, webSocket: client });
      }
      if (this.slow("a" + id, 60, 60_000)) return json(429, { error: "rate_limited" });
      if (key === "POST /api/players") return json(200, await this.players(id, body, now));
      if (key === "GET /api/roles" || key === "POST /api/role") {
        const roles = this.roles();
        if (roles[id] !== "erfinder") return json(403, { error: "forbidden" });
        if (req.method === "POST") {
          if (!isId(body.id) || typeof body.role !== "string" || !mayAppoint(roles[id], roles[body.id], body.role)) return json(400, { error: "bad_request" });
          this.setRole(body.id, body.role);
        }
        return json(200, { roles: this.roles() });
      }
      if (key === "GET /api/state") {
        const was = this.status(id);
        this.here(id, now);
        this.sql.exec("INSERT OR REPLACE INTO seen VALUES (?, ?)", id, now);
        if (!was) this.push(this.social.watchers(id));
        return json(200, this.social.state(id));
      }
      if (key === "POST /api/act") {
        this.push(this.social.act(id, body));
        return json(200, this.social.state(id));
      }
      return json(404, { error: "not_found" });
    } catch (e) {
      if (e instanceof SocialError) return json(400, { error: e.code });
      console.error(e?.stack || String(e));
      return json(500, { error: "server" });
    }
  }

  webSocketMessage(ws, text) {
    const at = ws.deserializeAttachment();
    if (!at || typeof text !== "string" || text.length > 20_000) return ws.close(1009, "too large");
    if (this.slow("w" + at.id, 60, 30_000)) return ws.close(4002, "slow down");
    try {
      const m = JSON.parse(text);
      if (m.t === "status") {
        const status = { ...cleanStatus(m), v: isVersion(m.v) ? m.v : "" }, old = at.status;
        if (status.mode === old.mode && status.server === old.server && status.v === old.v) return;
        ws.serializeAttachment({ ...at, status });
        this.push(this.social.watchers(at.id));
        return;
      }
      this.push(this.social.act(at.id, m));
    } catch (e) {
      try { ws.send(JSON.stringify({ t: "error", error: e instanceof SocialError ? e.code : "bad_request" })); } catch { /* closing */ }
    }
  }

  async webSocketClose(ws) {
    const at = ws.deserializeAttachment();
    if (!at) return;
    if (this.ctx.getWebSockets(at.id).some((x) => x !== ws && x.readyState === 1)) return; // came back already
    const p = this.db.partyOf(at.id);
    if (p?.host?.id === at.id) this.push(this.social.act(at.id, { t: "world", open: false }));
    if (p) {
      this.sql.exec("INSERT OR REPLACE INTO leaving VALUES (?, ?)", at.id, Date.now() + GRACE);
      if (!(await this.ctx.storage.getAlarm())) await this.ctx.storage.setAlarm(Date.now() + GRACE + 500);
    }
    // the closing socket still counts as open in this event: tell the friends a moment later
    setTimeout(() => this.push(this.social.watchers(at.id)), 200);
  }

  webSocketError(ws) { return this.webSocketClose(ws); }

  async alarm() {
    for (const r of this.sql.exec("SELECT id FROM leaving WHERE at <= ?", Date.now()).toArray()) {
      this.sql.exec("DELETE FROM leaving WHERE id = ?", r.id);
      if (!this.ctx.getWebSockets(r.id).length) this.push(this.social.gone(r.id));
    }
    const next = this.sql.exec("SELECT MIN(at) AS at FROM leaving").toArray()[0]?.at;
    if (next) await this.ctx.storage.setAlarm(next + 500);
  }
}

/** One party's world: the host's game on one side, up to three guests on the other. Host frames carry the guest's number in two bytes. */
export class Pipe extends DurableObject {
  async fetch(req) {
    const role = req.headers.get("x-obi-role"), id = req.headers.get("x-obi-id");
    const [client, server] = Object.values(new WebSocketPair());
    if (role === "host") {
      for (const ws of this.ctx.getWebSockets()) ws.close(4001, "host restarted");
      this.ctx.acceptWebSocket(server, ["host"]);
      server.serializeAttachment({ n: 0 });
    } else {
      const host = this.host();
      if (!host) return json(409, { error: "no_host" });
      if (this.ctx.getWebSockets().length > 8) return json(429, { error: "rate_limited" });
      const n = ((await this.ctx.storage.get("n")) || 0) % 65000 + 1;
      await this.ctx.storage.put("n", n);
      this.ctx.acceptWebSocket(server, ["g" + n]);
      server.serializeAttachment({ n });
      host.send(JSON.stringify({ t: "open", n, id }));
    }
    return new Response(null, { status: 101, webSocket: client });
  }
  host() { return this.ctx.getWebSockets("host").find((w) => w.readyState === 1); }
  guest(n) { return this.ctx.getWebSockets("g" + n)[0]; }

  webSocketMessage(ws, data) {
    const n = ws.deserializeAttachment()?.n;
    try {
      if (n === 0) {
        if (typeof data === "string") {
          const m = JSON.parse(data);
          if (m.t === "close") this.guest(m.n)?.close(1000, "closed");
          return;
        }
        if (data.byteLength > 2) this.guest(new DataView(data).getUint16(0))?.send(data.slice(2));
      } else if (typeof data !== "string") {
        const out = new Uint8Array(data.byteLength + 2);
        out[0] = n >> 8;
        out[1] = n & 255;
        out.set(new Uint8Array(data), 2);
        this.host()?.send(out);
      }
    } catch { /* the other side is closing */ }
  }
  webSocketClose(ws) {
    const n = ws.deserializeAttachment()?.n;
    try {
      if (n === 0) for (const g of this.ctx.getWebSockets()) { if (g !== ws) g.close(1001, "host left"); }
      else this.host()?.send(JSON.stringify({ t: "close", n }));
    } catch { /* already gone */ }
  }
  webSocketError(ws) { this.webSocketClose(ws); }
}
