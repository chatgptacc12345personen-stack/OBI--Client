// OBI Discord bot as a Cloudflare Worker: Discord calls POST /discord for buttons and commands (signed, checked here);
// once a minute the bot looks for new members, ended giveaways and new audit log entries. No permanent connection, so
// it fits the free plan. What it cannot see that way: messages that members edit or delete themselves.
import { DurableObject } from "cloudflare:workers";
import { ACTIONS, codeReady, COMMANDS, decided, FAQ, faqMenu, form, giveaway, OG, PARTNER_CREDITS, PARTNER_DAYS, PARTNERS, SELF_ROLES, STEPS, ticketIntro, VIOLET } from "./texts.mjs";
import { hello, PAGES } from "./pages.mjs";
import { AGAIN, FLOOD, HOUR, RAID, rules, SAME, SLOW } from "./guard.mjs";

const API = "https://discord.com/api/v10", EPHEMERAL = 64;
const P = { ADMIN: 8n, MANAGE_CHANNELS: 16n, MANAGE_GUILD: 32n, VIEW: 1024n, SEND: 2048n, MANAGE_MESSAGES: 8192n, EMBED: 16384n, ATTACH: 32768n, HISTORY: 65536n };
// kick, ban, admin, channels, server, messages, roles, webhooks, time-outs
const TEAM_RIGHTS = 2n | 4n | P.ADMIN | P.MANAGE_CHANNELS | P.MANAGE_GUILD | P.MANAGE_MESSAGES | 1n << 28n | 1n << 29n | 1n << 40n;
const READ_WRITE = P.VIEW | P.SEND | P.EMBED | P.ATTACH | P.HISTORY;
const json = (status, body) => new Response(JSON.stringify(body), { status, headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" } });
const bytes = (hex) => Uint8Array.from(hex.match(/../g) || [], (h) => parseInt(h, 16));
const say = (content, extra) => ({ content, flags: EPHEMERAL, allowed_mentions: { parse: [] }, ...extra });
const can = (perms, bit) => { const p = BigInt(perms || 0); return (p & P.ADMIN) !== 0n || (p & bit) !== 0n; };
const isTeam = (i) => can(i.member?.permissions, P.MANAGE_MESSAGES) || can(i.member?.permissions, P.MANAGE_CHANNELS);

/** "30m", "12h", "7d" in milliseconds; 0 if it makes no sense. */
export function duration(s) {
  const m = /^\s*(\d{1,4})\s*(m|min|h|std|d|t)\s*$/i.exec(s || "");
  const ms = m ? +m[1] * { m: 6e4, min: 6e4, h: 36e5, std: 36e5, d: 864e5, t: 864e5 }[m[2].toLowerCase()] : 0;
  return ms >= 6e4 && ms <= 30 * 864e5 ? ms : 0;
}

/** n different entries, every one with the same chance. */
export function draw(list, n) {
  const pool = [...list], out = [];
  while (pool.length && out.length < n) {
    const limit = Math.floor(2 ** 32 / pool.length) * pool.length;
    let r;
    do r = crypto.getRandomValues(new Uint32Array(1))[0]; while (r >= limit);
    out.push(pool.splice(r % pool.length, 1)[0]);
  }
  return out;
}

/** Letters and digits only, so "🎫〢create-ticket" and "create ticket" are the same channel. */
export const plain = (name) => name.toLowerCase().replace(/[^\p{L}\p{Nd}]/gu, "");
const WANTED = {
  welcome: { names: ["willkommen", "welcome"], create: "👋〢welcome" },
  tickets: { names: ["createticket", "ticketerstellen", "ticketöffnen", "tickets", "ticket"], create: "🎫〢create-ticket" },
  logs: { names: ["botlogs", "logs", "log"], create: "📜〢bot-logs", secret: true },
  // used if the server has them; otherwise everything goes to "logs"
  ticketlogs: { names: ["ticketlogs"], secret: true },
  modlogs: { names: ["moderationlogs", "modlogs"], secret: true },
  partner: { names: ["partnershiprequests", "partnerwerden"] },
  tiktok: { names: ["tiktoktokens"], create: "🎬〢tiktok-tokens", beside: "partner", quiet: true },
};
/** The number of a TikTok video; short links from the phone are followed once, only at TikTok. "" if it is not one. */
export async function tiktokId(link) {
  for (let turn = 0, s = link.trim(); turn < 3; turn++) {
    let u;
    try { u = new URL(/^https?:\/\//i.test(s) ? s : "https://" + s); } catch { return ""; }
    if (!/^(www\.|m\.|vm\.|vt\.)?tiktok\.com$/i.test(u.hostname) || u.port) return "";
    const id = /^\/@[\w.-]+\/(?:video|photo)\/(\d{15,22})\/?$/.exec(u.pathname)?.[1];
    if (id) return id;
    if (!/^\/(t\/)?[A-Za-z0-9]{5,20}\/?$/.test(u.pathname)) return "";
    const r = await fetch(`https://${u.hostname}${u.pathname}`, { redirect: "manual" });
    s = r.headers.get("location") || "";
  }
  return "";
}

export async function signed(req, body, key) {
  const sig = req.headers.get("x-signature-ed25519") || "", ts = req.headers.get("x-signature-timestamp") || "";
  if (!/^[0-9a-f]{128}$/i.test(sig) || !/^\d{1,12}$/.test(ts) || Math.abs(Date.now() / 1000 - ts) > 300) return false;
  const k = await crypto.subtle.importKey("raw", bytes(key), { name: "Ed25519" }, false, ["verify"]);
  return crypto.subtle.verify("Ed25519", k, bytes(sig), new TextEncoder().encode(ts + body));
}

const same = async (a, b) => {
  const h = async (s) => new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(s)));
  const [x, y] = [await h(a), await h(b)];
  return x.reduce((d, v, i) => d | (v ^ y[i]), 0) === 0;
};

export default {
  async fetch(req, env, ctx) {
    const path = new URL(req.url).pathname, desk = env.DESK.get(env.DESK.idFromName("main"));
    if (path === "/health") return json(200, { ok: true });
    if (req.method !== "POST") return json(404, { error: "not_found" });
    const body = await req.text();
    if (body.length > (path.startsWith("/admin/") ? 3_000_000 : 100_000)) return json(413, { error: "too_big" });
    if (path === "/discord") {
      const key = await desk.publicKey();
      if (!key || !(await signed(req, body, key))) return json(401, { error: "bad_signature" });
      const i = JSON.parse(body);
      if (i.type === 1) return json(200, { type: 1 });
      if (i.guild_id !== env.GUILD) return json(200, { type: 4, data: say("This bot only works on the OBI server.") });
      const now = quick(i);
      if (now) return json(200, now);
      // the rest talks to Discord first: answer at once, finish afterwards
      ctx.waitUntil(desk.handle(i));
      return json(200, { type: 5, data: { flags: EPHEMERAL } });
    }
    if (path.startsWith("/admin/")) {
      const given = (req.headers.get("authorization") || "").replace(/^Bearer /, "");
      if (!env.ADMIN || !(await same(given, env.ADMIN))) return json(401, { error: "unauthorized" });
      try {
        return json(200, await desk.admin(path.slice(7), body ? JSON.parse(body) : {}));
      } catch (e) {
        return json(400, { error: String(e.message).slice(0, 500) });
      }
    }
    return json(404, { error: "not_found" });
  },
  scheduled(_, env, ctx) {
    ctx.waitUntil(env.DESK.get(env.DESK.idFromName("main")).tick());
  },
};

/** Answers that need nothing from Discord. */
export function quick(i) {
  const id = i.data?.custom_id || "", cmd = i.type === 2 ? i.data.name : "";
  if (cmd === "faq" || id === "faq") return { type: 4, data: { ...faqMenu(), flags: EPHEMERAL } };
  if (id === "faq:pick") {
    const f = FAQ.find((x) => x.id === i.data.values?.[0]);
    return { type: 7, data: { ...faqMenu(), content: "", embeds: f ? [{ color: VIOLET, title: f.q, description: f.a }] : [] } };
  }
  if (cmd === "ticket") return { type: 9, data: form(i.data.options[0].value) };
  if (i.type === 3 && /^ticket:(support|bug|tiktok|partner)$/.test(id)) return { type: 9, data: form(id.slice(7)) };
  if (cmd === "giveaway" && !can(i.member?.permissions, P.MANAGE_GUILD)) return { type: 4, data: say("Only the team can manage giveaways.") };
  if (cmd === "setup" && !can(i.member?.permissions, P.ADMIN)) return { type: 4, data: say("Only admins can do that.") };
  if (id === "claim" && !isTeam(i)) return { type: 4, data: say("Only the team can claim tickets.") };
  if (id.startsWith("pay:") && !isTeam(i)) return { type: 4, data: say("The team decides this.") };
  if (id.startsWith("partner:") && !can(i.member?.permissions, P.ADMIN)) return { type: 4, data: say("Only admins decide on partners.") };
  return null;
}

export class Desk extends DurableObject {
  constructor(ctx, env) {
    super(ctx, env);
    this.env = env;
    this.sql = ctx.storage.sql;
    for (const q of [
      "CREATE TABLE IF NOT EXISTS conf (k TEXT PRIMARY KEY, v TEXT)",
      "CREATE TABLE IF NOT EXISTS member (id TEXT PRIMARY KEY, name TEXT)",
      "CREATE TABLE IF NOT EXISTS ticket (n INTEGER PRIMARY KEY AUTOINCREMENT, user TEXT, kind TEXT, channel TEXT, claimed TEXT, open INTEGER DEFAULT 1, at INTEGER)",
      "CREATE TABLE IF NOT EXISTS drop26 (slot INTEGER PRIMARY KEY,g INTEGER,code TEXT,uid TEXT)",
      "CREATE TABLE IF NOT EXISTS give (id INTEGER PRIMARY KEY AUTOINCREMENT, channel TEXT, message TEXT, prize TEXT, winners INTEGER, ends INTEGER, done INTEGER DEFAULT 0)",
      "CREATE TABLE IF NOT EXISTS entry (g INTEGER, user TEXT, won INTEGER DEFAULT 0, PRIMARY KEY (g, user))",
      // requests for tokens (kind tiktok) and partners: state open, yes or no; n is the number of the ticket
      "CREATE TABLE IF NOT EXISTS ask (n INTEGER PRIMARY KEY, user TEXT, kind TEXT, video TEXT, state TEXT DEFAULT 'open', tokens INTEGER DEFAULT 0, days INTEGER DEFAULT 0, code TEXT, until INTEGER DEFAULT 0, role INTEGER DEFAULT 0)",
      "CREATE TABLE IF NOT EXISTS og (id TEXT PRIMARY KEY)",
      // kind spam or words; at = when the bot acted
      "CREATE TABLE IF NOT EXISTS strike (id INTEGER PRIMARY KEY AUTOINCREMENT, user TEXT, kind TEXT, at INTEGER)",
      "CREATE TABLE IF NOT EXISTS blocked (entry TEXT PRIMARY KEY, user TEXT, at INTEGER)",
    ]) this.sql.exec(q);
    this.making = new Map();
  }
  all(q, ...a) { return [...this.sql.exec(q, ...a)]; }
  conf(k) { return this.all("SELECT v FROM conf WHERE k = ?", k)[0]?.v || ""; }
  keep(k, v) { this.sql.exec("INSERT INTO conf VALUES (?, ?) ON CONFLICT (k) DO UPDATE SET v = excluded.v", k, String(v)); }

  async api(method, path, body, file) {
    const headers = { authorization: "Bot " + this.env.DISCORD_TOKEN, "user-agent": "DiscordBot (https://obi-client.obiclient.workers.dev, 1.0)" };
    let data;
    if (file) {
      data = new FormData();
      if (file.png) { // a sticker: plain fields instead of one JSON part
        for (const [k, v] of Object.entries(body)) data.append(k, String(v));
        data.append("file", new Blob([Uint8Array.from(atob(file.png), (c) => c.charCodeAt(0))], { type: "image/png" }), "sticker.png");
      } else {
        data.append("payload_json", JSON.stringify(body));
        data.append("files[0]", new Blob([file.text], { type: "text/plain" }), file.name);
      }
    } else if (body !== undefined) { headers["content-type"] = "application/json"; data = JSON.stringify(body); }
    for (let turn = 0; ; turn++) {
      const r = await fetch(API + path, { method, headers, body: data });
      if (r.status === 429 && turn < 2) {
        const wait = Math.min(10, +(await r.json().catch(() => ({}))).retry_after || 1);
        await new Promise((ok) => setTimeout(ok, wait * 1000));
        continue;
      }
      const text = await r.text();
      if (!r.ok) throw Object.assign(new Error(`Discord ${r.status} ${method} ${path.split("?")[0]}: ${text.slice(0, 300)}`), { status: r.status });
      return text ? JSON.parse(text) : null;
    }
  }
  async app() {
    if (!this.conf("app")) {
      const a = await this.api("GET", "/applications/@me");
      this.keep("key", a.verify_key);
      this.keep("app", a.id);
    }
    return this.conf("app");
  }
  async publicKey() {
    if (!this.env.DISCORD_TOKEN) return "";
    await this.app();
    return this.conf("key");
  }
  async log(text, where = "logs") {
    const channel = this.conf(where) || this.conf("logs");
    if (!channel) return;
    await this.api("POST", `/channels/${channel}/messages`, { content: text.slice(0, 1900), allowed_mentions: { parse: [] } }).catch((e) => console.log(e.message));
  }

  async handle(i) {
    let answer;
    try {
      answer = await this.act(i);
    } catch (e) {
      console.log(e.message);
      answer = say(e.status === 403 ? "I am missing a permission for that on this server. Please tell the team." : "That did not work. Please try again in a moment.");
    }
    const { flags, ...data } = answer;
    await this.api("PATCH", `/webhooks/${i.application_id}/${i.token}/messages/@original`, data).catch((e) => console.log(e.message));
  }
  async act(i) {
    const id = i.data?.custom_id || "", user = i.member.user;
    if (i.type === 5 && /^open:(support|bug|tiktok|partner)$/.test(id)) {
      const f = {};
      for (const row of i.data.components) for (const c of row.components || [row.component]) f[c.custom_id] = String(c.value || "").trim();
      return /tiktok|partner/.test(id) ? this.ask(user, id.slice(5), f) : this.openTicket(user, id.slice(5), f);
    }
    if (id.startsWith("pay:") || id.startsWith("partner:")) return this.decide(i, user, id.split(":")[1]);
    if (id === "drop26") {
      const row = this.all("SELECT code FROM drop26 WHERE uid=?",user.id)[0];
      return say(row ? "Dein Code für 1.000 Credits im Ingame-Market: ||"+row.code+"||" : "Für dich liegt kein Gewinncode vor.");
    }
    if (id === "codes" || (i.type === 2 && i.data.name === "codes")) return this.codes(user);
    if (id === "claim") return this.claim(i, user);
    if (id === "close") return this.close(i, user);
    if (id.startsWith("role:")) {
      const role = id.slice(5), name = Object.entries(JSON.parse(this.conf("selfroles") || "{}")).find(([, r]) => r === role)?.[0];
      if (!name) return say("This role no longer exists.");
      const has = i.member.roles.includes(role);
      await this.api(has ? "DELETE" : "PUT", `/guilds/${this.env.GUILD}/members/${user.id}/roles/${role}`);
      return say(has ? `You no longer have the role **${name}**.` : `You now have the role **${name}**.`);
    }
    if (id.startsWith("join:")) return this.join(+id.slice(5), user);
    if (i.type === 2 && i.data.name === "setup") { const r = await this.setup(); return say(r.blocked.length ? `Almost done. I cannot write here yet: ${[...new Set(r.blocked)].map((c) => `<#${c}>`).join(", ")}. Please give me that permission and run /setup again.` : `Done. Welcome: <#${r.welcome}>, Tickets: <#${r.tickets}>, Logs: <#${r.logs}>.`); }
    if (i.type === 2 && i.data.name === "giveaway") {
      const sub = i.data.options[0], o = Object.fromEntries((sub.options || []).map((x) => [x.name, x.value]));
      if (sub.name === "start") return this.start(i.channel_id, o, user);
      const g = this.all(o.number ? "SELECT * FROM give WHERE id = ?" : "SELECT * FROM give WHERE ? = 0 ORDER BY id DESC LIMIT 1", o.number || 0)[0];
      if (!g) return say("This giveaway does not exist.");
      if (this.all("SELECT 1 FROM drop26 WHERE g=?",g.id).length) return say("Automatic draw only.");
      if (sub.name === "end") { if (g.done) return say("This giveaway has already ended."); await this.finish(g); return say("The giveaway has ended."); }
      if (!g.done) return say("This giveaway is still running.");
      return (await this.pick(g, 1, true)).length ? say("A new winner has been drawn.") : say("There are no more entries.");
    }
    return say("I do not know that one.");
  }

  // ── Tickets ──
  /** Roles that help with tickets: whoever may already manage messages or channels on this server. */
  async team() {
    const roles = await this.api("GET", `/guilds/${this.env.GUILD}/roles`);
    return roles.filter((r) => !r.managed && r.id !== this.env.GUILD && (can(r.permissions, P.MANAGE_MESSAGES) || can(r.permissions, P.MANAGE_CHANNELS))).map((r) => r.id);
  }
  async hidden(user) {
    const allow = String(READ_WRITE);
    return [
      { id: this.env.GUILD, type: 0, deny: String(P.VIEW), allow: "0" },
      { id: await this.app(), type: 1, allow: String(READ_WRITE | P.MANAGE_CHANNELS | P.MANAGE_MESSAGES), deny: "0" },
      ...(await this.team()).map((id) => ({ id, type: 0, allow, deny: "0" })),
      ...(user ? [{ id: user, type: 1, allow, deny: "0" }] : []),
    ];
  }
  async openTicket(user, kind, f) {
    const open = this.all("SELECT * FROM ticket WHERE user = ? AND kind = ? AND open = 1", user.id, kind)[0];
    if (open) return say(open.channel ? `You already have an open ticket: <#${open.channel}>` : "Your ticket is being created.");
    this.sql.exec("INSERT INTO ticket (user, kind, at) VALUES (?, ?, ?)", user.id, kind, Date.now());
    const { n } = this.all("SELECT n FROM ticket WHERE user = ? AND kind = ? AND open = 1", user.id, kind)[0];
    if (f.proof) this.sql.exec("INSERT INTO ask (n, user, kind, video) VALUES (?, ?, ?, ?)", n, user.id, kind, f.video || "");
    let channel;
    try {
      const parent = this.conf("category");
      channel = await this.api("POST", `/guilds/${this.env.GUILD}/channels`, {
        name: `${kind}-${String(n).padStart(4, "0")}`, type: 0, topic: `Ticket by ${user.username}`, ...(parent && { parent_id: parent }), permission_overwrites: await this.hidden(user.id),
      });
      this.sql.exec("UPDATE ticket SET channel = ? WHERE n = ?", channel.id, n);
      await this.api("POST", `/channels/${channel.id}/messages`, ticketIntro(user.id, kind, f));
    } catch (e) {
      this.sql.exec("UPDATE ticket SET open = 0 WHERE n = ?", n);
      this.sql.exec("DELETE FROM ask WHERE n = ?", n);
      if (channel) await this.api("DELETE", `/channels/${channel.id}`).catch(() => {});
      throw e;
    }
    await this.log(`🎫 Ticket ${n} (${kind}) opened by <@${user.id}>: <#${channel.id}>`, "ticketlogs");
    return say(`Your ticket is open: <#${channel.id}>`);
  }
  async claim(i, user) {
    const t = this.all("SELECT * FROM ticket WHERE channel = ? AND open = 1", i.channel_id)[0];
    if (!t) return say("There is no open ticket here.");
    if (t.claimed) return say(`<@${t.claimed}> is already on it.`);
    this.sql.exec("UPDATE ticket SET claimed = ? WHERE n = ?", user.id, t.n);
    await this.api("POST", `/channels/${i.channel_id}/messages`, { content: `<@${user.id}> is taking care of this ticket.`, allowed_mentions: { parse: [] } });
    return say("You claimed this ticket.");
  }
  async close(i, user) {
    const t = this.all("SELECT * FROM ticket WHERE channel = ? AND open = 1", i.channel_id)[0];
    if (!t) return say("There is no open ticket here.");
    if (t.user !== user.id && !isTeam(i)) return say("Only the team or whoever opened this ticket can close it.");
    if (!this.conf("logs")) return say("There is no log channel for the transcript yet. An admin has to run /setup first.");
    // the conversation goes to the log channel first; only then the channel is deleted
    let before = "", lines = [];
    for (let page = 0; page < 10; page++) {
      const m = await this.api("GET", `/channels/${i.channel_id}/messages?limit=100${before && `&before=${before}`}`);
      for (const x of m) lines.push(`[${x.timestamp.slice(0, 16).replace("T", " ")}] ${x.author.username}: ${[x.content, ...(x.embeds || []).map((e) => [e.title, e.description].filter(Boolean).join(": ")), ...(x.attachments || []).map((a) => a.url)].filter(Boolean).join(" ")}`);
      if (m.length < 100) break;
      before = m.at(-1).id;
    }
    await this.api("POST", `/channels/${this.conf("ticketlogs") || this.conf("logs")}/messages`, { content: `🔒 Ticket ${t.n} (${t.kind}) by <@${t.user}> closed by <@${user.id}>.`, allowed_mentions: { parse: [] } }, { name: `ticket-${t.n}.txt`, text: lines.reverse().join("\n") });
    await this.api("DELETE", `/channels/${i.channel_id}`);
    this.sql.exec("UPDATE ticket SET open = 0 WHERE n = ?", t.n);
    this.sql.exec("UPDATE ask SET state = 'no' WHERE n = ? AND state = 'open'", t.n);
    return say("The ticket is closed.");
  }

  // ── Credits for TikToks, partners ──
  paid(video) { return this.all("SELECT COALESCE(SUM(tokens), 0) AS t FROM ask WHERE video = ? AND state = 'yes'", video)[0].t; }
  partners() { return this.all("SELECT user, MAX(until) AS until FROM ask WHERE kind = 'partner' AND state = 'yes' GROUP BY user HAVING MAX(until) > ?", Date.now()); }
  async ask(user, kind, f) {
    if (!this.env.REWARDS) return say("This is not set up yet.");
    f.proof = "OBI-" + String(crypto.getRandomValues(new Uint32Array(1))[0] % 1e6).padStart(6, "0");
    if (kind === "tiktok") {
      f.video = await tiktokId(f.link);
      if (!f.video) return say("That is not a link to a TikTok video. Open your video, tap Share and then Copy link.");
      const before = this.all("SELECT user, state FROM ask WHERE video = ? AND state <> 'no'", f.video);
      if (before.some((a) => a.user !== user.id)) return say("Someone else has already submitted this video. If it is yours, please open a support ticket.");
      f.paid = this.paid(f.video);
      if (f.paid >= STEPS.at(-1)[1]) return say("You already got the highest reward for this video.");
    } else {
      const mine = this.partners().find((p) => p.user === user.id);
      if (mine && mine.until > Date.now() + 14 * 864e5) return say(`You are already a partner until <t:${Math.floor(mine.until / 1000)}:D>. You can renew in the last 14 days.`);
      if (!mine && this.partners().length >= PARTNERS) return say("All partner spots are taken right now. Please check back later.");
    }
    return this.openTicket(user, kind, f);
  }
  async decide(i, user, what) {
    const a = this.all("SELECT ask.* FROM ask JOIN ticket ON ticket.n = ask.n WHERE ticket.channel = ? AND ticket.open = 1", i.channel_id)[0];
    if (!a || a.kind !== (i.data.custom_id.startsWith("pay:") ? "tiktok" : "partner")) return say("There is nothing to decide here.");
    if (a.state !== "open") return say("This has already been decided.");
    if (a.user === user.id) return say("Someone else has to decide on your own request.");
    const no = what === "0" || what === "no";
    let text, tokens = 0, until = 0;
    if (no) text = `<@${a.user}> Sorry, this was not accepted. The team will tell you why here.`;
    else if (a.kind === "tiktok") {
      const step = STEPS[+what - 1], had = this.paid(a.video);
      if (!step) return say("This reward does not exist.");
      tokens = step[1] - had;
      if (tokens <= 0) return say(`This video already got ${had} credits. This reward would not add anything.`);
      text = `Your TikTok was accepted: **${tokens} credits**. Press the button to get your code. Only you can see it. Redeem it in game: open Market in the lobby.`;
    } else {
      const old = this.partners(), mine = old.find((p) => p.user === a.user);
      if (!mine && old.length >= PARTNERS) return say(`There are already ${PARTNERS} partners.`);
      tokens = PARTNER_CREDITS;
      until = Math.max(Date.now(), mine?.until || 0) + PARTNER_DAYS * 864e5;
      text = `Welcome as an OBI partner! Press the button to get your code for **${PARTNER_CREDITS} credits**. Only you can see it. Redeem it in game: open Market in the lobby.`;
    }
    // written down before anything is sent, so two clicks never count twice
    this.sql.exec("UPDATE ask SET state = ?, tokens = ?, until = ? WHERE n = ?", no ? "no" : "yes", tokens, until, a.n);
    try {
      await this.api("POST", `/channels/${i.channel_id}/messages`, no ? { content: text, allowed_mentions: { users: [a.user] } } : codeReady(a.user, text));
    } catch (e) { this.sql.exec("UPDATE ask SET state = 'open', tokens = 0, until = 0 WHERE n = ?", a.n); throw e; }
    if (i.message?.id) await this.api("PATCH", `/channels/${i.channel_id}/messages/${i.message.id}`, { components: decided() }).catch((e) => console.log(e.message));
    const role = until ? await this.partnerRoles() : true;
    await this.log(`${a.kind === "tiktok" ? "🎬 TikTok" : "🤝 Partner"} by <@${a.user}> (ticket ${a.n}): ${no ? "declined" : !until ? `${tokens} credits` : `accepted until <t:${Math.floor(until / 1000)}:D>`}, decided by <@${user.id}>.`);
    return say(role ? (no ? "Declined. Please write a short reason." : "Done.") : "Accepted. I cannot give the Partner role yet: in the server settings, drag my role above the Partner role. Then I will give it automatically.");
  }
  /** His own codes, made when he first asks for them. */
  async codes(user) {
    const list = this.all("SELECT * FROM ask WHERE user = ? AND state = 'yes' ORDER BY n DESC LIMIT 15", user.id), lines = [];
    for (const a of list) {
      if (!a.code) {
        if (!this.making.has(a.n)) this.making.set(a.n, (async () => {
          const code = await this.env.REWARDS.code(a.tokens, a.days);
          this.sql.exec("UPDATE ask SET code = ? WHERE n = ?", code, a.n);
          return code;
        })().finally(() => this.making.delete(a.n)));
        a.code = await this.making.get(a.n);
      }
      lines.push(`${a.tokens ? `${a.tokens} credits` : "3 months of Premium (from before credits)"}: \`${a.code}\``);
    }
    return say(lines.length ? `**Your codes** (each one works once, so do not share them)\n${lines.join("\n")}\n\nTo redeem: start Minecraft with OBI, open Market in the lobby, connect your account and enter the code. Use /codes to see them again.` : "You do not have any codes yet.");
  }
  /** Gives new partners the role and takes it back when their time is over. false = not allowed yet. */
  async partnerRoles() {
    const now = Date.now(), at = (u) => `/guilds/${this.env.GUILD}/members/${u}/roles/${this.conf("partnerrole")}`;
    if (!this.conf("partnerrole")) return false;
    let ok = true;
    for (const p of this.all("SELECT user, MAX(until) AS until, MIN(role) AS low, MAX(role) AS high FROM ask WHERE kind = 'partner' AND state = 'yes' GROUP BY user")) {
      const on = p.until > now;
      if (on ? p.low === 1 : p.high !== 1) continue; // nothing to change
      const done = await this.api(on ? "PUT" : "DELETE", at(p.user)).then(() => true, (e) => { console.log(e.message); return e.status === 404; });
      if (!done) { ok = false; continue; }
      this.sql.exec("UPDATE ask SET role = ? WHERE kind = 'partner' AND user = ? AND state = 'yes'", on ? 1 : 2, p.user);
      if (!on) await this.log(`🤝 The partnership of <@${p.user}> has ended after 3 months and the role was removed. They can apply again to renew.`);
    }
    return ok;
  }

  // ── Giveaways ──
  entries(g) { return this.all("SELECT user, won FROM entry WHERE g = ?", g); }
  async start(channel, o, user) {
    const ms = duration(o.duration);
    if (!ms) return say("I do not understand the duration. Write for example 30m, 12h or 7d (30 days at most).");
    const g = { prize: o.prize, winners: o.winners || 1, ends: Date.now() + ms };
    this.sql.exec("INSERT INTO give (channel, prize, winners, ends) VALUES (?, ?, ?, ?)", channel, g.prize, g.winners, g.ends);
    g.id = this.all("SELECT MAX(id) AS id FROM give")[0].id;
    try {
      const m = await this.api("POST", `/channels/${channel}/messages`, giveaway(g, 0));
      this.sql.exec("UPDATE give SET message = ? WHERE id = ?", m.id, g.id);
    } catch (e) { this.sql.exec("DELETE FROM give WHERE id = ?", g.id); throw e; }
    await this.log(`🎉 Giveaway ${g.id} ("${g.prize}") started by <@${user.id}>.`);
    return say(`Giveaway number ${g.id} is running.`);
  }
  async join(id, user) {
    const g = this.all("SELECT * FROM give WHERE id = ?", id)[0];
    if (!g || g.done || g.ends <= Date.now()) return say("This giveaway has ended.");
    const there = this.all("SELECT 1 AS x FROM entry WHERE g = ? AND user = ?", id, user.id)[0];
    this.sql.exec(there ? "DELETE FROM entry WHERE g = ? AND user = ?" : "INSERT INTO entry (g, user) VALUES (?, ?)", id, user.id);
    await this.api("PATCH", `/channels/${g.channel}/messages/${g.message}`, giveaway(g, this.entries(id).length)).catch((e) => console.log(e.message));
    return say(there ? "You left the giveaway." : "You are in. Good luck! Press again to leave.");
  }
  async pick(g, n, again) {
    const left = this.entries(g.id).filter((e) => !e.won).map((e) => e.user), won = draw(left, n);
    for (const w of won) this.sql.exec("UPDATE entry SET won = 1 WHERE g = ? AND user = ?", g.id, w);
    if (won.length) await this.api("POST", `/channels/${g.channel}/messages`, { content: `🎉 ${again ? "Rerolled: " : ""}Congratulations ${won.map((w) => `<@${w}>`).join(", ")}! You won **${g.prize}**. Please open a support ticket.`, allowed_mentions: { users: won } });
    await this.log(`🎉 Giveaway ${g.id} ("${g.prize}"): ${won.map((w) => `<@${w}>`).join(", ") || "no entries"}`);
    return won;
  }
  async finish(g) {
    this.sql.exec("UPDATE give SET done = 1 WHERE id = ?", g.id); // first, so nobody is drawn twice
    const prizes=this.all("SELECT * FROM drop26 WHERE g=? ORDER BY slot",g.id);
    if (prizes.length) {
      const users=this.entries(g.id).map(e=>e.user);
      const winners=users.length>=10 ? draw(users,2) : [];
      winners.forEach((uid,i)=>this.sql.exec("UPDATE drop26 SET uid=? WHERE slot=?",uid,i));
      const path="/channels/"+g.channel+"/messages";
      await this.api("PATCH",path+"/"+g.message,giveaway(g,users.length,winners)).catch(()=>this.log("Check giveaway post.").catch(()=>{}));
      for(const [i,uid] of winners.entries()){
        try {
          const dm=await this.api("POST","/users/@me/channels",{recipient_id:uid});
          await this.api("POST","/channels/"+dm.id+"/messages",{content:"🎉 Du hast 1.000 OBI Credits gewonnen! Dein Code für den Ingame-Market: ||"+prizes[i].code+"||"});
        } catch { await this.log("DM unavailable for <@"+uid+">. Use prize button.").catch(()=>{}); }
      }
      if(winners.length) await this.api("POST",path,{content:"🎉 Glückwunsch "+winners.map(u=>"<@"+u+">").join(" & ")+"! Ihr gewinnt je **1.000 Credits**. Schaut in eure DMs oder ruft euren Code privat über den Button im Giveaway ab.",allowed_mentions:{users:winners}});
      return;
    }
    const won = await this.pick(g, g.winners, false);
    await this.api("PATCH", `/channels/${g.channel}/messages/${g.message}`, giveaway(g, this.entries(g.id).length, won)).catch((e) => console.log(e.message));
  }

  // ── once a minute ──
  async tick() {
    if (!this.env.DISCORD_TOKEN || !this.conf("logs")) return;
    for (const job of [() => this.members(), () => this.watch(), () => this.partnerRoles(), async () => { for (const g of this.all("SELECT * FROM give WHERE done = 0 AND ends <= ?", Date.now())) await this.finish(g); }])
      await job().catch((e) => console.log(e.message));
    if (this.conf("guard")) await this.ctx.storage.setAlarm(Date.now() + 20_000);
  }
  /** Between two minutes: spam is seen after 20 seconds at most. */
  async alarm() {
    await this.watch();
    const left = +this.conf("rounds") || 0;
    this.keep("rounds", (left + 1) % 2);
    if (!left) await this.ctx.storage.setAlarm(Date.now() + 20_000); // the second one is set by the next minute
  }
  /** Never twice at the same time, so nobody is punished twice for the same messages. */
  watch() {
    return this.watching ||= (async () => {
      for (const job of [() => this.audit(), () => this.flood()]) await job().catch((e) => console.log(e.message));
    })().finally(() => { this.watching = null; });
  }

  // ── protection ──
  /** Spam: 1 hour time-out, the next time within 30 days a ban. Bad content: 1 hour every time. Never the team or bots. */
  async punish(user, kind, why, since = 0) {
    const G = `/guilds/${this.env.GUILD}`, last = this.all("SELECT * FROM strike WHERE user = ? ORDER BY id DESC LIMIT 1", user)[0];
    if (last && since <= last.at) return false; // already dealt with
    const m = await this.api("GET", `${G}/members/${user}`).catch((e) => { if (e.status === 404) return null; throw e; });
    if (!m || m.user.bot) return false;
    const [roles, guild] = await Promise.all([this.api("GET", `${G}/roles`), this.api("GET", G)]);
    if (guild.owner_id === user || roles.some((r) => m.roles.includes(r.id) && BigInt(r.permissions) & TEAM_RIGHTS)) return false;
    const ban = kind === "spam" && this.all("SELECT 1 AS x FROM strike WHERE user = ? AND kind = 'spam' AND at > ?", user, Date.now() - AGAIN).length > 0;
    if (ban) await this.api("PUT", `${G}/bans/${user}`, { delete_message_seconds: HOUR });
    else if (!(Date.parse(m.communication_disabled_until || "") > Date.now() + 30 * 6e4)) await this.api("PATCH", `${G}/members/${user}`, { communication_disabled_until: new Date(Date.now() + HOUR * 1000).toISOString() });
    this.sql.exec("INSERT INTO strike (user, kind, at) VALUES (?, ?, ?)", user, kind, Date.now());
    await this.log(ban ? `🔨 <@${user}> (${m.user.username}) was banned: ${why}, again after a time-out.` : `⏱️ <@${user}> (${m.user.username}) got a time-out for 1 hour: ${why}.`, "modlogs");
    return true;
  }
  /** What AutoMod blocked (143), from the audit log. */
  async blocks(list) {
    const when = (e) => Number((BigInt(e.id) >> 22n) + 1420070400000n);
    for (const e of list.filter((x) => x.action_type === 143)) {
      const user = e.target_id || e.user_id, type = +e.options?.auto_moderation_rule_trigger_type, at = when(e);
      if (type === 4) await this.punish(user, "words", "slurs or sexual content", at);
      if (type === 5) await this.punish(user, "spam", "mass mentions", at);
      if (type !== 3) continue;
      this.sql.exec("INSERT OR IGNORE INTO blocked VALUES (?, ?, ?)", e.id, user, at);
      if (this.all("SELECT COUNT(*) AS n FROM blocked WHERE user = ? AND at > ?", user, at - 10 * 6e4)[0].n >= 3) await this.punish(user, "spam", "spam was blocked 3 times", at);
    }
    this.sql.exec("DELETE FROM blocked WHERE at < ?", Date.now() - 36e5);
  }
  /** Chats where everyone may write. */
  open(list) {
    const archive = list.find((c) => c.type === 4 && ["archive", "archiv"].includes(plain(c.name)))?.id;
    return list.filter((c) => [0, 2, 15].includes(c.type) && !(archive && c.parent_id === archive) && !(c.permission_overwrites || []).some((o) => o.id === this.env.GUILD && BigInt(o.deny) & (P.VIEW | P.SEND)));
  }
  /** Many messages in a short time, or the same one again and again, in all chats together. */
  async flood() {
    if (!this.conf("guard")) return;
    const now = Date.now(), by = new Map();
    for (const c of this.open(await this.api("GET", `/guilds/${this.env.GUILD}/channels`))) {
      if (c.type === 15 || !c.last_message_id || Number((BigInt(c.last_message_id) >> 22n) + 1420070400000n) < now - 12e4) continue;
      for (const m of await this.api("GET", `/channels/${c.id}/messages?limit=100`)) {
        const at = Date.parse(m.timestamp);
        if (at < now - 12e4 || m.author.bot || m.webhook_id) continue;
        if (!by.has(m.author.id)) by.set(m.author.id, []);
        by.get(m.author.id).push({ at, id: m.id, channel: c.id, text: (m.content || "").toLowerCase().replace(/\s+/g, " ").trim() });
      }
    }
    for (const [user, list] of by) {
      const times = list.map((m) => m.at).sort((a, b) => a - b), texts = new Map();
      for (const m of list) if (m.text) texts.set(m.text, [...(texts.get(m.text) || []), m]);
      const same = [...texts.values()].find((l) => l.length >= SAME), fast = times.some((t, i) => times[i + FLOOD - 1] - t <= 6e4);
      if (!same && !fast) continue;
      if (!(await this.punish(user, "spam", same ? "the same message again and again" : "too many messages", times.at(-1)))) continue;
      const gone = new Map();
      for (const m of same || list) gone.set(m.channel, [...(gone.get(m.channel) || []), m.id]);
      for (const [channel, ids] of gone) await (ids.length > 1 ? this.api("POST", `/channels/${channel}/messages/bulk-delete`, { messages: ids }) : this.api("DELETE", `/channels/${channel}/messages/${ids[0]}`)).catch((e) => console.log(e.message));
    }
  }
  /** Switches the protection on (again): AutoMod rules, slow mode, picture filter for everyone. */
  async protect() {
    const G = `/guilds/${this.env.GUILD}`, [guild, channels, there] = await Promise.all([this.api("GET", G), this.api("GET", `${G}/channels`), this.api("GET", `${G}/auto-moderation/rules`)]);
    const failed = [], made = [];
    for (const r of rules(await this.team(), this.conf("modlogs") || this.conf("logs"))) {
      // Discord allows only one rule of some kinds: an existing one is brought up to date
      const old = there.find((x) => x.name === r.name) || ([3, 4, 5].includes(r.trigger_type) && there.find((x) => x.trigger_type === r.trigger_type));
      const { trigger_type, ...rest } = r;
      await this.api(old ? "PATCH" : "POST", `${G}/auto-moderation/rules${old ? "/" + old.id : ""}`, old ? rest : r).then(() => made.push(r.name), (e) => failed.push(`${r.name}: ${e.message}`));
    }
    await this.api("PATCH", G, { explicit_content_filter: 2, verification_level: Math.max(3, guild.verification_level) }).catch((e) => failed.push(e.message));
    const slow = this.open(channels);
    for (const c of slow) if (c.rate_limit_per_user !== SLOW) await this.api("PATCH", `/channels/${c.id}`, { rate_limit_per_user: SLOW, ...(c.type === 15 && { default_thread_rate_limit_per_user: SLOW }) }).catch((e) => failed.push(`${c.name}: ${e.message}`));
    this.keep("guard", 1);
    return { made, failed, slow: slow.map((c) => c.name) };
  }
  async members() {
    const now = new Map();
    for (let after = "0"; ;) {
      const page = await this.api("GET", `/guilds/${this.env.GUILD}/members?limit=1000&after=${after}`);
      for (const m of page) now.set(m.user.id, { ...m.user, at: m.joined_at || "" });
      if (page.length < 1000) break;
      after = page.at(-1).user.id;
    }
    const known = new Map(this.all("SELECT * FROM member").map((m) => [m.id, m.name])), first = !this.conf("seeded"), og = await this.first(now, known);
    const fresh = first ? 0 : [...now].filter(([id, u]) => !u.bot && !known.has(id)).length;
    if (this.conf("guard") && fresh >= RAID) {
      await this.api("PUT", `/guilds/${this.env.GUILD}/incident-actions`, { invites_disabled_until: new Date(Date.now() + 18e5).toISOString() }).catch((e) => console.log(e.message));
      await this.log(`🚨 ${fresh} people joined within a minute. This may be a raid, so invites are paused for 30 minutes.`, "modlogs");
    }
    for (const [id, u] of now) if (!known.has(id)) {
      this.sql.exec("INSERT INTO member VALUES (?, ?)", id, u.username);
      if (first || u.bot) continue; // whoever was here before the bot is not greeted again
      if (this.conf("welcome")) await this.api("POST", `/channels/${this.conf("welcome")}/messages`, hello(u, [...now.values()].filter((x) => !x.bot).length, og.has(id), (n) => this.at(n))).catch((e) => console.log(e.message));
      await this.log(`📥 <@${id}> (${u.username}) joined.`);
    }
    for (const [id, name] of known) if (!now.has(id)) {
      this.sql.exec("DELETE FROM member WHERE id = ?", id);
      await this.log(`📤 ${name} left the server.`);
    }
    this.keep("seeded", 1);
  }
  /** The role OG for the first 100 people on this server, in the order they joined. Who leaves and comes back keeps it. */
  async first(now, known) {
    const got = new Set(this.all("SELECT id FROM og").map((o) => o.id)), role = this.conf("og"), fresh = new Set();
    if (!role) return fresh;
    for (const [id] of [...now].filter(([id, u]) => !u.bot && (got.has(id) ? !known.has(id) : got.size < OG)).sort(([, a], [, b]) => (a.at < b.at ? -1 : 1))) {
      if (!got.has(id) && got.size >= OG) break;
      try { await this.api("PUT", `/guilds/${this.env.GUILD}/members/${id}/roles/${role}`); } catch (e) { console.log(e.message); if (e.status === 404) continue; break; }
      if (!got.has(id)) { this.sql.exec("INSERT INTO og VALUES (?)", id); got.add(id); }
      fresh.add(id);
    }
    return fresh;
  }
  async audit() {
    const last = this.conf("audit"), me = await this.app();
    const { audit_log_entries: list } = await this.api("GET", `/guilds/${this.env.GUILD}/audit-logs?limit=100`);
    const fresh = list.filter((e) => !last || BigInt(e.id) > BigInt(last)).sort((a, b) => (BigInt(a.id) < BigInt(b.id) ? -1 : 1));
    if (fresh.length) this.keep("audit", fresh.at(-1).id);
    if (!last) { if (!fresh.length) this.keep("audit", "1"); return; }
    if (this.conf("guard")) await this.blocks(fresh);
    const lines = fresh.filter((e) => e.user_id !== me && ACTIONS[e.action_type]).map((e) => {
      const t = e.action_type, who = [20, 22, 23, 24, 25, 28, 72].includes(t) ? ` (<@${e.target_id}>)` : t === 10 || t === 11 ? ` (<#${e.target_id}>)` : "";
      const name = [12, 30, 31, 32].includes(t) ? (e.changes || []).find((c) => c.key === "name") : null;
      return `🛡️ <@${e.user_id}> ${ACTIONS[t]}${who}${name ? ` (${name.new_value || name.old_value})` : ""}${e.reason ? `, reason: ${e.reason}` : ""}`;
    });
    for (let at = 0; at < lines.length; at += 8) await this.log(lines.slice(at, at + 8).join("\n"), "modlogs");
  }

  // ── setup ──
  /** Finds the channels the bot needs and creates only what is missing. Nothing is renamed or deleted. */
  async setup() {
    const G = `/guilds/${this.env.GUILD}`, list = await this.api("GET", `${G}/channels`), blocked = [];
    // the bot may write here even where members may only read. Discord refuses that where the bot itself has no right to
    // write: then an admin has to allow it, and /setup is run again.
    const open = async (c) => this.api("PUT", `/channels/${c.id}/permissions/${await this.app()}`, { type: 1, allow: String(READ_WRITE), deny: "0" }).then(() => true, (e) => { if (e.status !== 403) throw e; blocked.push(c.id); return false; });
    for (const [k, w] of Object.entries(WANTED)) {
      if (list.some((c) => c.id === this.conf(k))) continue;
      const texts = list.filter((c) => c.type === 0 || c.type === 5).sort((a, b) => !a.parent_id - !b.parent_id); // sorted-in channels first
      let c = w.names.map((n) => texts.find((x) => plain(x.name) === n)).find(Boolean);
      // conversations end up in the log: never use a channel that everyone can read
      if (w.secret && c && !(c.permission_overwrites || []).some((o) => o.id === this.env.GUILD && (BigInt(o.deny) & P.VIEW))) c = null;
      if (!c && !w.create) continue;
      const parent = w.beside && list.find((x) => x.id === this.conf(w.beside))?.parent_id;
      c ||= await this.api("POST", `${G}/channels`, { name: w.create, type: 0, ...(parent && { parent_id: parent }), ...(w.secret && { permission_overwrites: await this.hidden() }), ...(w.quiet && { permission_overwrites: [{ id: this.env.GUILD, type: 0, allow: String(P.VIEW), deny: String(P.SEND) }, { id: await this.app(), type: 1, allow: String(READ_WRITE), deny: "0" }] }) });
      if (await open(c)) this.keep(k, c.id);
    }
    if (!list.some((c) => c.id === this.conf("category"))) {
      const c = list.find((x) => x.type === 4 && ["opentickets", "offenetickets"].includes(plain(x.name))) || await this.api("POST", `${G}/channels`, { name: "Open Tickets", type: 4, permission_overwrites: await this.hidden() });
      this.keep("category", c.id);
    }
    if (!this.conf("selfroles") && list.some((c) => c.type === 0 && plain(c.name) === "selfroles")) {
      const roles = await this.api("GET", `${G}/roles`), ids = {};
      for (const [name] of SELF_ROLES) ids[name] = (roles.find((r) => r.name === name && r.permissions === "0") || await this.api("POST", `${G}/roles`, { name, permissions: "0", mentionable: false })).id;
      this.keep("selfroles", JSON.stringify(ids));
    }
    const roles = this.conf("og") && this.conf("partnerrole") ? [] : await this.api("GET", `${G}/roles`);
    if (!this.conf("og")) this.keep("og", (roles.find((r) => r.name === "OG" && r.permissions === "0") || await this.api("POST", `${G}/roles`, { name: "OG", permissions: "0", color: 0xf5b942, mentionable: false })).id);
    if (!this.conf("partnerrole")) { // a partner must never get rights of the team by accident
      const found = roles.find((r) => r.name && plain(r.name) === "partner" && !r.managed && !(BigInt(r.permissions) & TEAM_RIGHTS));
      this.keep("partnerrole", (found || await this.api("POST", `${G}/roles`, { name: "OBI Partner", permissions: "0", color: VIOLET, mentionable: false })).id);
    }
    await this.pages(await this.api("GET", `${G}/channels`), open, blocked);
    return { ...Object.fromEntries(["welcome", "tickets", "logs", "category"].map((k) => [k, this.conf(k)])), blocked };
  }
  /** Where a channel is, by its plain name: "<#id>", or "" if the server does not have it. */
  at(name) { const id = JSON.parse(this.conf("places") || "{}")[name]; return id ? `<#${id}>` : ""; }
  /** Writes every fixed message, or brings the bot's own one up to date. Messages of other people are never touched. */
  async pages(list, open, blocked) {
    const me = await this.app(), archive = list.find((c) => c.type === 4 && ["archive", "archiv"].includes(plain(c.name)))?.id, places = {};
    for (const c of list.filter((c) => [0, 5, 15].includes(c.type) && !(archive && c.parent_id === archive)).sort((a, b) => !a.parent_id - !b.parent_id)) places[plain(c.name)] ||= c.id;
    places.createticket = this.conf("tickets");
    this.keep("places", JSON.stringify(places));
    for (const [k, page] of Object.entries(PAGES)) {
      const id = places[k];
      if (!id) continue;
      const at = `/channels/${id}/messages`, body = page((n) => this.at(n) || `**${n}**`, JSON.parse(this.conf("selfroles") || "{}"));
      const old = this.conf("page:" + k) || (await this.api("GET", `${at}?limit=50`).catch(() => [])).filter((m) => m.author?.id === me).at(-1)?.id;
      const done = old && await this.api("PATCH", `${at}/${old}`, { content: null, embeds: [], ...body }).catch((e) => { console.log(e.message); return null; });
      if (done) { this.keep("page:" + k, old); continue; }
      if (await open({ id })) await this.api("POST", at, body).then((m) => this.keep("page:" + k, m.id), (e) => { if (e.status !== 403) throw e; blocked.push(id); });
    }
  }
  async admin(what, b) {
    const G = `/guilds/${this.env.GUILD}`;
    if (what==="drop26"){
      const existing=this.all("SELECT give.* FROM give JOIN drop26 ON give.id=drop26.g LIMIT 1")[0];
      if(existing || !b.codes) return {giveaway:existing||null};
      if(b.codes.length!==2 || new Set(b.codes).size!==2 || !b.codes.every(c=>/^OBI(-[A-Z0-9]{4}){4}$/.test(c))) throw Error("Invalid prizes");
      const channel="1582414781174915256", ends=Date.now()+432000000;
      this.sql.exec("INSERT INTO give(channel,prize,winners,ends) VALUES (?, 'OBI-DROP-202612', 2, ?)",channel,ends);
      const g=this.all("SELECT * FROM give ORDER BY id DESC LIMIT 1")[0];
      b.codes.forEach((c,i)=>this.sql.exec("INSERT INTO drop26(slot,g,code) VALUES (?,?,?)",i,g.id,c));
      const m=await this.api("POST","/channels/"+channel+"/messages",giveaway(g,0));
      this.sql.exec("UPDATE give SET message=? WHERE id=?",m.id,g.id);
      return {id:m.id,ends};
    }
    if (what === "connect") { // after the token is set: name, commands, where Discord sends clicks, right to see the member list and (for saved tickets) message texts
      if (!/^https:\/\/obi-discord\.[a-z0-9-]+\.workers\.dev\/discord$/.test(b.url || "")) throw new Error("bad url");
      this.sql.exec("DELETE FROM conf WHERE k IN ('app', 'key')");
      const app = await this.app(), { flags } = await this.api("GET", "/applications/@me");
      await this.api("PATCH", "/applications/@me", { interactions_endpoint_url: b.url, flags: (flags || 0) | (1 << 15) | (1 << 19), description: "The bot of the OBI Discord: welcome messages, tickets, bug reports, FAQ, giveaways and logs." });
      for (const k of ["avatar", "banner"]) if (/^data:image\/png;base64,[A-Za-z0-9+/=]+$/.test(b[k] || "")) await this.api("PATCH", "/users/@me", { [k]: b[k] }).catch((e) => console.log(e.message));
      await this.api("PUT", `/applications/${app}/guilds/${this.env.GUILD}/commands`, COMMANDS).catch((e) => { if (e.status !== 403) throw e; }); // 403: not on the server yet
      return { app };
    }
    if (what === "setup") {
      await this.api("PUT", `/applications/${await this.app()}/guilds/${this.env.GUILD}/commands`, COMMANDS);
      return this.setup();
    }
    if (what === "protect") return this.protect();
    if (what === "guarded") return { rules: await this.api("GET", `${G}/auto-moderation/rules`), strikes: this.all("SELECT * FROM strike"), alarm: await this.ctx.storage.getAlarm(), audit: (await this.api("GET", `${G}/audit-logs?limit=100`)).audit_log_entries.filter((e) => [1, 24, 31, 143, 144, 145].includes(e.action_type)), guild: await this.api("GET", G).then((g) => ({ filter: g.explicit_content_filter, level: g.verification_level, incidents: g.incidents_data })) };
    if (what === "state") {
      const [guild, channels, roles, members] = await Promise.all([this.api("GET", G), this.api("GET", `${G}/channels`), this.api("GET", `${G}/roles`), this.api("GET", `${G}/members?limit=1000`)]);
      return {
        name: guild.name, owner: guild.owner_id, conf: Object.fromEntries(this.all("SELECT * FROM conf WHERE k <> 'key'").map((c) => [c.k, c.v])),
        channels: channels.map((c) => ({ id: c.id, name: c.name, type: c.type, parent: c.parent_id, position: c.position, slow: c.rate_limit_per_user, overwrites: c.permission_overwrites })),
        roles: roles.map((r) => ({ id: r.id, name: r.name, position: r.position, permissions: r.permissions, managed: r.managed })),
        members: members.map((m) => ({ id: m.user.id, name: m.user.username, bot: !!m.user.bot, roles: m.roles })),
      };
    }
    // creating and changing channels, roles, invites and the bot's messages; no deleting, no kicks or bans
    if (what === "call") {
      const ok = [["POST", /^\/guilds\/G\/(channels|roles)$/], ["PATCH", /^\/guilds\/G\/(channels|roles)$/], ["PATCH", /^\/guilds\/G\/roles\/\d+$/], ["PATCH", /^\/channels\/\d+$/], ["PUT", /^\/channels\/\d+\/permissions\/\d+$/], ["GET", /^\/channels\/\d+\/messages\?limit=\d+$/], ["POST", /^\/channels\/\d+\/(messages|invites)$/], ["PATCH", /^\/channels\/\d+\/messages\/\d+$/]];
      if (!ok.some(([m, p]) => m === b.method && p.test(b.path || ""))) throw new Error("not allowed");
      return { result: await this.api(b.method, b.path.replace("/guilds/G/", G + "/"), b.body) };
    }
    // what the boosts unlock: looks only, never the name, the owner or the safety settings of the server
    if (what === "look") {
      const allowed = ["icon", "splash", "premium_progress_bar_enabled"], g = b.guild || {};
      if (Object.keys(g).some((k) => !allowed.includes(k))) throw new Error("not allowed");
      if (Object.keys(g).length) await this.api("PATCH", G, g);
      if (b.emoji) await this.api("POST", `${G}/emojis`, { name: b.emoji.name, image: b.emoji.image, roles: [] });
      if (b.sticker) await this.api("POST", `${G}/stickers`, { name: b.sticker.name, description: b.sticker.description, tags: b.sticker.tags }, { png: b.sticker.png });
      const x = await this.api("GET", G);
      return { tier: x.premium_tier, boosts: x.premium_subscription_count, icon: x.icon, splash: x.splash, bar: x.premium_progress_bar_enabled, system: x.system_channel_id, systemFlags: x.system_channel_flags, features: x.features, emojis: x.emojis.map((e) => e.name), stickers: (x.stickers || []).map((s) => s.name) };
    }
    throw new Error("unknown");
  }
}
