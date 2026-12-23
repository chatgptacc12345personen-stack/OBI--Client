// OBI Discord bot (services/discord-worker): real Worker code and SQLite, with a small stand-in for Discord's API.
import { DatabaseSync } from "node:sqlite";
import { generateKeyPairSync, sign } from "node:crypto";
import { afterEach, describe, expect, it, vi } from "vitest";
import worker, { Desk, draw, duration, plain, tiktokId } from "../services/discord-worker/src/index.mjs";
import { existsSync } from "node:fs";
import { PAGES } from "../services/discord-worker/src/pages.mjs";
import { COMMANDS, FAQ } from "../services/discord-worker/src/texts.mjs";

vi.mock("cloudflare:workers", () => ({ DurableObject: class { ctx: any; env: any; constructor(ctx: any, env: any) { this.ctx = ctx; this.env = env; } } }));

const GUILD = "1582412630297944146", TEAM = "32", ROLE = "900";
function discord(channels: any[] = []) {
  const { publicKey, privateKey } = generateKeyPairSync("ed25519");
  const key = publicKey.export({ format: "der", type: "spki" }).subarray(-32).toString("hex");
  const state = { channels, members: [{ user: { id: "1", username: "alt" } }] as any[], audit: [] as any[], calls: [] as any[], messages: [] as any[], next: 5000, fail: "" };
  vi.stubGlobal("fetch", async (url: string, o: any) => {
    const path = url.replace("https://discord.com/api/v10", ""), body = typeof o.body === "string" ? JSON.parse(o.body) : o.body instanceof FormData ? { ...JSON.parse(o.body.get("payload_json") as string), file: await (o.body.get("files[0]") as File).text() } : undefined;
    const call = `${o.method} ${path}`;
    state.calls.push([call, body]);
    const ok = (b: any) => new Response(JSON.stringify(b));
    if (state.fail && call.includes(state.fail)) return new Response("{}", { status: 403 });
    if (path === "/applications/@me") return ok({ id: "77", verify_key: key, flags: 0 });
    if (call === `GET /guilds/${GUILD}/channels`) return ok(state.channels);
    if (call === `POST /guilds/${GUILD}/channels`) { const c = { id: String(state.next++), ...body }; state.channels.push(c); return ok(c); }
    if (call === `POST /guilds/${GUILD}/roles`) return ok({ id: String(state.next++), ...body });
    if (url.startsWith("https://vm.tiktok.com/")) return new Response(null, { status: 301, headers: { location: url.includes("evil") ? "https://evil.test/@a/video/7000000000000000001" : "https://www.tiktok.com/@a/video/7000000000000000001?x=1" } });
    if (path === `/guilds/${GUILD}/roles`) return ok([{ id: GUILD, permissions: "1024" }, { id: ROLE, permissions: "8192" }, { id: "901", permissions: "8", managed: true }, { id: "902", permissions: "1024" }]);
    const one = /members\/(\d+)$/.exec(path);
    if (one && o.method === "GET") return ok(state.members.find((x) => x.user.id === one[1]));
    if (path.endsWith("/auto-moderation/rules") && o.method === "GET") return ok([]);
    if (path.startsWith(`/guilds/${GUILD}/members`)) return ok(state.members);
    if (path.startsWith(`/guilds/${GUILD}/audit-logs`)) return ok({ audit_log_entries: state.audit });
    const m = /^\/channels\/(\d+)\/messages/.exec(path);
    if (m && o.method === "GET") return ok(state.messages.filter((x) => x.channel === m[1]).reverse());
    if (m && o.method === "POST") { const x = { id: String(state.next++), channel: m[1], timestamp: "2026-12-15T20:00:00Z", author: { username: "OBI" }, ...body }; state.messages.push(x); return ok(x); }
    if (o.method === "DELETE") { state.channels = state.channels.filter((c) => !path.endsWith(c.id)); return ok({}); }
    return ok({});
  });
  const db = new DatabaseSync(":memory:");
  const sql = { exec: (q: string, ...a: any[]) => { const s = db.prepare(q); return /^\s*SELECT/i.test(q) ? s.all(...a) : (s.run(...a), []); } };
  const env: any = { GUILD, DISCORD_TOKEN: "test", ADMIN: "a".repeat(64), REWARDS: { code: async (tokens: number, days: number) => { state.calls.push(["CODE", [tokens, days]]); return `CODE-${state.next++}`; } } };
  const desk: any = new (Desk as any)({ storage: { sql, setAlarm: async () => {}, getAlarm: async () => 1 } }, env);
  env.DESK = { idFromName: (n: string) => n, get: () => desk };
  const send = async (i: any, over: any = {}) => {
    const jobs: Promise<any>[] = [], body = JSON.stringify({ application_id: "77", token: "tok", guild_id: GUILD, channel_id: "1", ...i }), ts = String(over.ts ?? Math.floor(Date.now() / 1000));
    const sig = over.sig ?? sign(null, Buffer.from(ts + body), privateKey).toString("hex");
    const r = await worker.fetch(new Request("https://bot.test/discord", { method: "POST", body, headers: { "x-signature-ed25519": sig, "x-signature-timestamp": ts } }), env, { waitUntil: (p: any) => jobs.push(p) } as any);
    await Promise.all(jobs);
    const late = state.calls.filter(([c]) => c.startsWith("PATCH /webhooks/")).at(-1)?.[1];
    const data: any = await r.json();
    return { status: r.status, data, text: data.type === 5 ? late.content : data.data?.content };
  };
  const who = (id: string, permissions = "0") => ({ permissions, user: { id, username: "u" + id } });
  const form = (kind: string, id: string) => send({ type: 5, member: who(id), data: { custom_id: "open:" + kind, components: [{ components: [{ custom_id: "what", value: "Hilfe" }] }] } });
  const press = (custom_id: string, id: string, channel_id = "1", perms = "0") => send({ type: 3, member: who(id, perms), channel_id, data: { custom_id } });
  const give = (name: string, options: any[], perms = TEAM) => send({ type: 2, member: who("9", perms), channel_id: "50", data: { name: "giveaway", options: [{ name, options }] } });
  return { state, desk, env, send, form, press, give, who };
}
afterEach(() => { vi.unstubAllGlobals(); vi.useRealTimers(); });

describe("discord bot", () => {
  it("answers only what Discord signed, and only on the OBI server", async () => {
    const d = discord();
    expect((await d.send({ type: 1 })).data).toEqual({ type: 1 });
    expect((await d.send({ type: 1 }, { sig: "0".repeat(128) })).status).toBe(401);
    expect((await d.send({ type: 1 }, { ts: 1000 })).status).toBe(401);
    expect((await d.send({ type: 3, guild_id: "5", member: d.who("1"), data: { custom_id: "faq" } })).text).toContain("only works on the OBI server");
  });

  it("sets up by using existing channels; a public log channel is never used for conversations", async () => {
    const d = discord([{ id: "10", name: "🎫〢create-ticket", type: 0 }, { id: "11", name: "👋〢willkommen", type: 0 }, { id: "12", name: "logs", type: 0, permission_overwrites: [] }]);
    const r = await d.desk.setup();
    expect([r.tickets, r.welcome]).toEqual(["10", "11"]);
    expect(r.logs).not.toBe("12");
    const log = d.state.channels.find((c) => c.id === r.logs);
    expect(log.permission_overwrites[0]).toMatchObject({ id: GUILD, deny: "1024" });
    const n = d.state.channels.length;
    await d.desk.setup();
    expect(d.state.channels.length).toBe(n);
    expect(d.state.calls.some(([c]) => c.startsWith("DELETE"))).toBe(false);
  });

  it("uses a private ticket log if there is one", async () => {
    const hide = [{ id: GUILD, deny: "1024", allow: "0" }];
    const d = discord([{ id: "30", name: "🎫〢ticket-logs", type: 0, permission_overwrites: hide }, { id: "31", name: "moderation-logs", type: 0, permission_overwrites: [] }]);
    await d.desk.setup();
    expect([d.desk.conf("ticketlogs"), d.desk.conf("modlogs")]).toEqual(["30", ""]);
    await d.form("bug", "7");
    expect(d.state.messages.at(-1)).toMatchObject({ channel: "30" });
  });

  it("gives only the ping roles it made itself, and takes them back", async () => {
    const d = discord([{ id: "20", name: "welcome", type: 0 }, { id: "21", name: "👋〢welcome", type: 0, parent_id: "1" }, { id: "22", name: "🎭〢self-roles", type: 0 }]);
    expect((await d.desk.setup()).welcome).toBe("21");
    d.desk.keep("selfroles", JSON.stringify({ Updates: "600" }));
    const push = (role: string, roles: string[]) => d.send({ type: 3, member: { ...d.who("7"), roles }, data: { custom_id: "role:" + role } });
    expect((await push(ROLE, [])).text).toContain("no longer exists");
    expect((await push("600", [])).text).toContain("You now have");
    expect((await push("600", ["600"])).text).toContain("no longer have");
    const changed = d.state.calls.map(([c]) => c).filter((c) => c.includes("/roles/"));
    expect(changed).toEqual([`PUT /guilds/${GUILD}/members/7/roles/600`, `DELETE /guilds/${GUILD}/members/7/roles/600`]);
    await d.desk.setup();
    expect(d.state.calls.filter(([c]) => c === `POST /guilds/${GUILD}/roles`).length).toBe(5);
  });

  it("sets up the rest when it may not write in one channel, and finishes later", async () => {
    const d = discord([{ id: "21", name: "welcome", type: 0 }]);
    d.state.fail = "PUT /channels/21/permissions";
    const r = await d.desk.setup();
    expect([r.welcome, r.blocked]).toEqual(["", ["21"]]);
    expect(r.logs && r.tickets).toBeTruthy();
    d.state.fail = "";
    expect((await d.desk.setup()).welcome).toBe("21");
  });

  it("opens one private ticket, lets the team claim it and saves the text before deleting", async () => {
    const d = discord();
    await d.desk.setup();
    expect((await d.press("ticket:bug", "7")).data.type).toBe(9);
    expect((await d.form("bug", "7")).text).toContain("Your ticket is open");
    const c = d.state.channels.at(-1);
    expect(c.name).toBe("bug-0001");
    expect(c.permission_overwrites.map((o: any) => o.id)).toEqual([GUILD, "77", ROLE, "7"]);
    expect((await d.form("bug", "7")).text).toContain("already have an open ticket");
    expect((await d.press("claim", "7", c.id)).text).toContain("Only the team can claim");
    expect((await d.press("claim", "9", c.id, "8192")).text).toContain("You claimed");
    expect((await d.press("close", "8", c.id)).text).toContain("Only the team or whoever");
    await d.press("close", "7", c.id);
    expect(d.state.messages.at(-1).file).toContain("Hilfe");
    expect(d.state.channels.some((x) => x.id === c.id)).toBe(false);
    expect((await d.form("bug", "7")).text).toContain("Your ticket is open");
  });

  it("keeps the ticket if its text could not be saved", async () => {
    const d = discord();
    const { logs } = await d.desk.setup();
    await d.form("support", "7");
    const c = d.state.channels.at(-1);
    d.state.fail = `POST /channels/${logs}/messages`;
    expect((await d.press("close", "7", c.id)).text).toContain("missing a permission");
    expect(d.state.channels.some((x) => x.id === c.id)).toBe(true);
  });

  it("runs giveaways: join, leave, end once, draw again", async () => {
    vi.useFakeTimers({ toFake: ["Date"] });
    const d = discord();
    await d.desk.setup();
    const o = [{ name: "prize", value: "500 Tokens" }, { name: "duration", value: "1h" }, { name: "winners", value: 2 }];
    expect((await d.give("start", o, "0")).text).toContain("Only the team");
    expect((await d.give("start", [o[0], { name: "duration", value: "bald" }])).text).toContain("do not understand the duration");
    await d.give("start", o);
    for (const u of ["1", "2", "3", "4"]) expect((await d.press("join:1", u)).text).toContain("You are in");
    expect((await d.press("join:1", "4")).text).toContain("You left");
    vi.setSystemTime(Date.now() + 3_700_000);
    expect((await d.press("join:1", "5")).text).toContain("has ended");
    await d.desk.tick();
    await d.desk.tick();
    const won = d.state.messages.filter((m) => /Congratulations/.test(m.content || ""));
    expect(won.length).toBe(1);
    expect(new Set(won[0].allowed_mentions.users).size).toBe(2);
    expect((await d.give("reroll", [])).text).toContain("new winner");
    expect((await d.give("reroll", [])).text).toContain("no more entries");
  });

  const ask = (d: any, kind: string, id: string, link = "https://www.tiktok.com/@a/video/7000000000000000001") => d.send({ type: 5, member: d.who(id), data: { custom_id: "open:" + kind, components: [["link", link], ["what", "12.000"], ["size", "200"]].map(([custom_id, value]) => ({ components: [{ custom_id, value }] })) } });
  const codes = (d: any) => d.state.calls.filter(([c]: any) => c === "CODE").map(([, v]: any) => v);

  it("pays every TikTok once, up to the highest step, and shows the code only to its owner", async () => {
    const d = discord(), TEAMER = "8192";
    await d.desk.setup();
    expect((await d.press("ticket:tiktok", "7")).data.type).toBe(9);
    expect((await ask(d, "tiktok", "7", "https://evil.test/@a/video/7000000000000000001")).text).toContain("not a link to a TikTok");
    await ask(d, "tiktok", "7", "vm.tiktok.com/ZMabc123/");
    const c = d.state.channels.at(-1);
    expect(c.name).toBe("tiktok-0001");
    expect(JSON.stringify(d.state.messages.filter((m) => m.channel === c.id))).toMatch(/OBI-\d{6}/);
    expect((await ask(d, "tiktok", "8")).text).toContain("Someone else has already");
    expect((await d.press("pay:3", "7", c.id)).text).toContain("The team decides");
    expect((await d.press("pay:3", "7", c.id, TEAMER)).text).toContain("your own request");
    expect((await d.press("partner:yes", "9", c.id, "8")).text).toContain("nothing to decide");
    expect((await d.press("codes", "7")).text).toContain("not have any codes");
    await Promise.all([d.press("pay:3", "9", c.id, TEAMER), d.press("pay:3", "9", c.id, TEAMER)]);
    expect((await d.press("pay:4", "9", c.id, TEAMER)).text).toContain("already been decided");
    expect((await d.press("codes", "8")).text).toContain("not have any codes");
    await Promise.all([d.press("codes", "7"), d.press("codes", "7")]);
    expect((await d.press("codes", "7")).text).toContain("600 credits: `CODE-");
    expect(codes(d)).toEqual([[600, 0]]);
    expect(d.state.messages.some((m) => JSON.stringify(m).includes("CODE-"))).toBe(false);
    // more views later: only the difference
    await d.press("close", "7", c.id);
    await ask(d, "tiktok", "7");
    const again = d.state.channels.at(-1).id;
    expect((await d.press("pay:2", "9", again, TEAMER)).text).toContain("would not add anything");
    await d.press("pay:4", "9", again, TEAMER);
    await d.press("codes", "7");
    expect(codes(d)).toEqual([[600, 0], [1400, 0]]);
    await d.press("close", "7", again);
    expect((await ask(d, "tiktok", "7")).text).toContain("already got the highest");
  });

  it("lets a refused video be sent again and gives nothing for it", async () => {
    const d = discord();
    await d.desk.setup();
    await ask(d, "tiktok", "7");
    const c = d.state.channels.at(-1).id;
    expect((await d.press("pay:0", "9", c, "8192")).text).toContain("Declined");
    expect((await d.press("codes", "7")).text).toContain("not have any codes");
    await d.press("close", "7", c);
    expect((await ask(d, "tiktok", "8")).text).toContain("Your ticket is open");
  });

  it("makes partners for three months: only admins decide, the role comes and goes by itself", async () => {
    vi.useFakeTimers({ toFake: ["Date"] });
    const d = discord();
    await d.desk.setup();
    await ask(d, "partner", "7");
    const c = d.state.channels.at(-1).id, role = d.desk.conf("partnerrole"), put = `PUT /guilds/${GUILD}/members/7/roles/${role}`, count = (x: string) => d.state.calls.filter(([y]) => y === x).length;
    expect((await d.press("partner:yes", "9", c, "8192")).text).toContain("Only admins");
    d.state.fail = put;
    expect((await d.press("partner:yes", "9", c, "8")).text).toContain("in the server settings");
    await d.desk.tick();
    d.state.fail = "";
    await d.desk.tick();
    await d.desk.tick();
    expect(count(put)).toBe(3);
    expect((await d.press("codes", "7")).text).toContain("1500 credits: `CODE-");
    expect(codes(d)).toEqual([[1500, 0]]);
    await d.press("close", "7", c);
    expect((await ask(d, "partner", "7")).text).toContain("already a partner until");
    vi.setSystemTime(Date.now() + 91 * 864e5);
    await d.desk.tick();
    await d.desk.tick();
    expect(count(put.replace("PUT", "DELETE"))).toBe(1);
    expect((await ask(d, "partner", "7")).text).toContain("Your ticket is open");
  });

  it("gives OG to the first 100 people only, in the order they joined, and never to bots", async () => {
    const d = discord();
    await d.desk.setup();
    d.state.members = Array.from({ length: 103 }, (_, n) => ({ user: { id: String(1000 + n), username: "p" + n, bot: n === 0 }, joined_at: `2026-12-15T10:${String(Math.floor(n / 60)).padStart(2, "0")}:${String(n % 60).padStart(2, "0")}` })).reverse();
    await d.desk.tick();
    await d.desk.tick();
    const given = d.state.calls.map(([c]) => /^PUT .*\/members\/(\d+)\/roles/.exec(c)?.[1]).filter(Boolean);
    expect(given).toEqual(Array.from({ length: 100 }, (_, n) => String(1001 + n)));
    // leaves and comes back: keeps it; somebody new does not get the place
    const all = d.state.members;
    d.state.members = all.filter((m) => m.user.id !== "1005");
    await d.desk.tick();
    d.state.members = all;
    await d.desk.tick();
    expect(d.state.calls.filter(([c]) => c.startsWith("PUT") && c.includes("/members/1005/")).length).toBe(2);
    expect(d.state.calls.some(([c]) => c.includes("/members/1102/"))).toBe(false);
  });

  it("reads TikTok links only from TikTok", async () => {
    discord();
    expect(await tiktokId("https://www.tiktok.com/@a.b/video/7000000000000000001?lang=de")).toBe("7000000000000000001");
    for (const bad of ["https://tiktok.com.evil.test/@a/video/7000000000000000001", "vm.tiktok.com/evil12", "https://www.tiktok.com/@a", "x"]) expect(await tiktokId(bad)).toBe("");
  });

  it("greets only new members and logs who leaves and what the team does", async () => {
    const d = discord();
    await d.desk.setup();
    d.state.audit = [{ id: "100", user_id: "9", action_type: 22, target_id: "3" }];
    await d.desk.tick();
    const said = () => d.state.messages.map((m) => m.content || "").join("\n");
    expect(said()).not.toContain("<@1>");
    expect(said()).not.toContain("banned");
    d.state.members = [{ user: { id: "2", username: "neu" } }];
    d.state.audit.push({ id: "101", user_id: "9", action_type: 20, target_id: "4" }, { id: "102", user_id: "77", action_type: 10, target_id: "5" });
    await d.desk.tick();
    await d.desk.tick();
    expect(said().match(/neu\) joined/g)?.length).toBe(1);
    expect(said()).toContain("alt left the server");
    expect(said()).toContain("<@9> kicked someone (<@4>)");
    expect(said()).not.toContain("<@77> created");
  });

  it("stops spam: one hour first, then a ban; the team, bots and quiet people are left alone", async () => {
    const flake = (ms: number) => String(BigInt(ms - 1420070400000) << 22n), now = Date.now();
    const d = discord([{ id: "60", name: "general", type: 0 }, { id: "61", name: "rules", type: 0, permission_overwrites: [{ id: GUILD, deny: "2048" }] }]);
    await d.desk.setup();
    const set = await d.desk.protect();
    expect([set.failed, set.slow.includes("general"), set.slow.includes("rules"), set.made.length]).toEqual([[], true, false, 5]);
    d.state.members = [{ user: { id: "1", username: "spam" }, roles: [] }, { user: { id: "2", username: "mod" }, roles: [ROLE] }, { user: { id: "3", username: "calm" }, roles: [] }];
    const write = (id: string, n: number, ago: number, text = "buy this") => { for (let i = 0; i < n; i++) d.state.messages.push({ id: flake(Date.now() - ago) + i, channel: "60", timestamp: new Date(Date.now() - ago).toISOString(), author: { id }, content: text }); };
    d.state.channels[0].last_message_id = flake(now);
    write("1", 4, 5000); write("2", 12, 5000); write("3", 3, 5000, "hi");
    await d.desk.watch();
    const acts = () => d.state.calls.map(([c]) => c).filter((c) => /^(PUT .*bans|PATCH .*members)/.test(c));
    expect(acts()).toEqual([`PATCH /guilds/${GUILD}/members/1`]);
    await d.desk.watch(); // the same messages never count twice
    expect(acts().length).toBe(1);
    d.state.messages = [];
    vi.useFakeTimers({ now: now + 60 * 6e4 });
    d.state.channels[0].last_message_id = flake(Date.now());
    write("1", 9, 1000, ""); // too many, also without text
    await d.desk.watch();
    expect(acts().at(-1)).toBe(`PUT /guilds/${GUILD}/bans/1`);
    // a word Discord blocked: a time-out each time, never a ban
    d.state.audit = [{ id: "100", user_id: "9", action_type: 22, target_id: "3" }];
    await d.desk.audit();
    for (const later of [1, 2]) {
      vi.setSystemTime(Date.now() + 6e5);
      d.state.audit.push({ id: flake(Date.now()), user_id: "3", action_type: 143, target_id: "3", options: { auto_moderation_rule_trigger_type: "4" } });
      vi.setSystemTime(Date.now() + 1000);
      await d.desk.audit();
      expect(acts().filter((c) => c.endsWith("/members/3")).length).toBe(later);
    }
  });

  it("keeps the admin door shut and without deleting", async () => {
    const d = discord();
    const call = (path: string, body: any, key = "a".repeat(64)) => worker.fetch(new Request("https://bot.test/admin/" + path, { method: "POST", body: JSON.stringify(body), headers: { authorization: "Bearer " + key } }), d.env, {} as any);
    expect((await call("state", {}, "b".repeat(64))).status).toBe(401);
    expect((await call("call", { method: "DELETE", path: "/channels/1" })).status).toBe(400);
    expect((await call("call", { method: "PUT", path: "/guilds/G/bans/1" })).status).toBe(400);
    expect((await call("call", { method: "POST", path: "/channels/1/messages", body: { content: "x" } })).status).toBe(200);
    expect((await call("look", { guild: { owner_id: "1" } })).status).toBe(400);
    expect((await call("connect", { url: "https://evil.test/discord" })).status).toBe(400);
  });

  it("stays within Discord's limits", () => {
    expect([duration("30m"), duration("7d"), duration("31d"), duration("x")]).toEqual([18e5, 6048e5, 0, 0]);
    expect(plain("🎫〢create-ticket")).toBe("createticket");
    expect(draw(["a", "b", "c"], 5).sort()).toEqual(["a", "b", "c"]);
    for (const f of FAQ) expect(f.q.length).toBeLessThanOrEqual(100);
    for (const c of COMMANDS) expect(c.description.length).toBeLessThanOrEqual(100);
    for (const [name, page] of Object.entries(PAGES)) {
      const flat = (x: any): any[] => [x, ...(x.components || []).flatMap(flat), ...(x.accessory ? [x.accessory] : [])], all = page((n: string) => `<#${n}>`, { Updates: "1", Giveaways: "2", Videos: "3" }).components.flatMap(flat);
      expect(all.length, name).toBeLessThanOrEqual(40);
      expect(all.map((x) => x.content || "").join("").length, name).toBeLessThanOrEqual(4000);
      expect(JSON.stringify(all), name).not.toContain("undefined");
      for (const x of all.filter((x) => x.type === 12)) expect(existsSync("apps/website/site/" + x.items[0].media.url.split(".workers.dev/")[1]), name).toBe(true);
    }
  });
});