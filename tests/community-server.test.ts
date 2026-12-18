import { describe, it, expect, beforeEach, afterEach } from "vitest";
import fs from "node:fs";
import os from "node:os";
import path from "node:path";
// @ts-ignore plain ESM module without types
import { createCommunityServer } from "../services/community-server/server.mjs";
// @ts-ignore plain ESM module without types
import { checkMessage, normalizeWord, tokens, RateLimiter, validName } from "../services/community-server/moderation.mjs";

const rules = { maxLength: 500, maxLines: 8, allowLinks: false, blockedWords: ["hurensohn", "wichser", "hure"] };

describe("community moderation", () => {
  it("lets normal chat through", () => {
    for (const t of ["Hallo zusammen!", "Wer spielt heute SMP?", "1.21.11 mit Fabric läuft super", "Das Schwert ist heil geblieben", "ok"])
      expect(checkMessage(t, rules)).toMatchObject({ ok: true });
  });
  it("catches insults even with tricks", () => {
    for (const t of ["du wichser", "W1CHS3R", "wiiiichser", "h u r e", "h.u.r.e", "duhurensohn lol", "HÜRE"])
      expect(checkMessage(t, rules).ok, t).toBe(false);
  });
  it("blocks links, caps, spam and overlong text", () => {
    expect(checkMessage("komm auf discord.gg/abc", rules)).toEqual({ ok: false, reason: "link" });
    expect(checkMessage("schau www.beispiel.de", rules)).toEqual({ ok: false, reason: "link" });
    expect(checkMessage("WARUM SCHREIBT KEINER ZURÜCK", rules)).toEqual({ ok: false, reason: "caps" });
    expect(checkMessage("aaaaaaaaaaaaaaaa", rules)).toEqual({ ok: false, reason: "spam" });
    expect(checkMessage("x".repeat(9) + " " + "y ".repeat(300), rules)).toEqual({ ok: false, reason: "too_long" });
    expect(checkMessage("   ", rules)).toEqual({ ok: false, reason: "empty" });
    expect(checkMessage("a\nb\nc\nd\ne\nf\ng\nh\ni", rules)).toEqual({ ok: false, reason: "too_many_lines" });
  });
  it("normalizes words and removes control characters", () => {
    expect(normalizeWord("Wiiichs3r!")).toBe("wichser");
    expect(tokens("h u r e und mehr")).toEqual(["hure", "und", "mehr"]);
    expect(checkMessage("hi‮there\u0007", rules)).toEqual({ ok: true, text: "hithere" });
  });
  it("validates names and limits rates", () => {
    expect(validName("Steve_123")).toBe(true);
    expect(validName("ab")).toBe(false);
    expect(validName("bad name")).toBe(false);
    let now = 0;
    const r = new RateLimiter(2, 1000, () => now);
    expect(r.take("a")).toBe(0);
    expect(r.take("a")).toBe(0);
    expect(r.take("a")).toBe(1000);
    expect(r.take("b")).toBe(0);
    now = 1001;
    expect(r.take("a")).toBe(0);
  });
});

describe("community server", () => {
  let base = "", dir = "", close = () => {}, now = 1_000_000;
  const req = async (method: string, p: string, body?: object, headers: Record<string, string> = {}) => {
    const r = await fetch(base + p, {
      method,
      headers: { ...(body ? { "content-type": "application/json" } : {}), ...headers },
      body: body ? JSON.stringify(body) : undefined,
    });
    return { status: r.status, body: await r.json() };
  };
  const join = async (name: string) => (await req("POST", "/api/join", { name, rulesVersion: 1 })).body;
  const as = (token: string) => ({ authorization: "Bearer " + token });
  beforeEach(async () => {
    dir = fs.mkdtempSync(path.join(os.tmpdir(), "obi-community-"));
    const { server, flush } = createCommunityServer(
      { dataFile: path.join(dir, "data.json"), adminKey: "geheim", moderation: { autoHideReports: 2, messagesPerWindow: 3 } },
      { now: () => now },
    );
    await new Promise<void>((r) => server.listen(0, "127.0.0.1", r));
    base = `http://127.0.0.1:${(server.address() as any).port}`;
    close = () => {
      flush();
      server.close();
    };
  });
  afterEach(() => {
    close();
    fs.rmSync(dir, { recursive: true, force: true });
  });

  it("joins after accepting the rules and chats between two users", async () => {
    const info = (await req("GET", "/api/info")).body;
    expect(info.rules.de.length).toBeGreaterThan(3);
    expect(info.channels.map((c: any) => c.id)).toContain("allgemein");
    expect((await req("POST", "/api/join", { name: "Alex", rulesVersion: 0 })).status).toBe(409);
    expect((await req("POST", "/api/join", { name: "x y", rulesVersion: 1 })).status).toBe(422);
    const a = await join("Alex"), b = await join("Bea");
    expect((await req("POST", "/api/messages", { channel: "allgemein", text: "Hallo Bea" }, as(a.token))).status).toBe(200);
    now += 1000;
    expect((await req("POST", "/api/messages", { channel: "allgemein", text: "Hi Alex!" }, as(b.token))).status).toBe(200);
    const list = (await req("GET", "/api/messages?channel=allgemein")).body;
    expect(list.messages.map((m: any) => `${m.user.name}: ${m.text}`)).toEqual(["Alex: Hallo Bea", "Bea: Hi Alex!"]);
    const after = (await req("GET", `/api/messages?channel=allgemein&after=${list.messages[0].id}`)).body;
    expect(after.messages).toHaveLength(1);
    expect((await req("POST", "/api/messages", { channel: "allgemein", text: "x" }, as("falsch"))).status).toBe(401);
    expect((await req("POST", "/api/messages", { channel: "geheim", text: "x" }, as(a.token))).status).toBe(404);
  });

  it("rejects insults, duplicates and floods", async () => {
    const a = await join("Alex");
    const send = (text: string) => req("POST", "/api/messages", { channel: "allgemein", text }, as(a.token));
    expect((await send("du wichser")).body).toEqual({ error: "rejected", reason: "blocked_word" });
    expect((await send("eins")).status).toBe(200);
    expect((await send("eins")).body).toEqual({ error: "rejected", reason: "duplicate" });
    await send("zwei");
    await send("drei");
    const flood = await send("vier");
    expect(flood.status).toBe(429);
    expect(flood.body.retryAfter).toBeGreaterThan(0);
  });

  it("hides a message after enough reports and lets admins mute and ban", async () => {
    const a = await join("Alex"), b = await join("Bea"), c = await join("Cem");
    const m = (await req("POST", "/api/messages", { channel: "allgemein", text: "nervig" }, as(a.token))).body.message;
    expect((await req("POST", "/api/report", { messageId: m.id, reason: "Spam" }, as(a.token))).status).toBe(422);
    expect((await req("POST", "/api/report", { messageId: m.id, reason: "Spam" }, as(b.token))).body.hidden).toBe(false);
    expect((await req("POST", "/api/report", { messageId: m.id, reason: "Spam" }, as(b.token))).body.hidden).toBe(false);
    expect((await req("POST", "/api/report", { messageId: m.id, reason: "Spam" }, as(c.token))).body.hidden).toBe(true);
    expect((await req("GET", "/api/messages?channel=allgemein")).body.messages).toHaveLength(0);

    expect((await req("GET", "/api/admin/reports", undefined, { "x-admin-key": "falsch" })).status).toBe(403);
    const reports = (await req("GET", "/api/admin/reports", undefined, { "x-admin-key": "geheim" })).body.reports;
    expect(reports[0].reports).toHaveLength(2);
    expect((await req("POST", "/api/admin/mute", { user: a.user.tag + a.user.id.slice(4, 12), minutes: 10 }, { "x-admin-key": "geheim" })).status).toBe(200);
    expect((await req("POST", "/api/messages", { channel: "allgemein", text: "hallo?" }, as(a.token))).body.error).toBe("muted");
    now += 11 * 60_000;
    expect((await req("POST", "/api/messages", { channel: "allgemein", text: "wieder da" }, as(a.token))).status).toBe(200);
    expect((await req("POST", "/api/admin/ban", { user: a.user.id }, { "x-admin-key": "geheim" })).status).toBe(200);
    expect((await req("POST", "/api/messages", { channel: "allgemein", text: "hallo?" }, as(a.token))).status).toBe(403);
    expect((await req("GET", "/api/messages?channel=allgemein")).body.messages).toHaveLength(0);
  });

  it("asks users to accept changed rules again and keeps data after restart", async () => {
    const a = await join("Alex");
    await req("POST", "/api/messages", { channel: "hilfe", text: "Wie installiere ich Fabric?" }, as(a.token));
    close();
    const { server } = createCommunityServer({ dataFile: path.join(dir, "data.json"), rules: { version: 2 } }, { now: () => now });
    await new Promise<void>((r) => server.listen(0, "127.0.0.1", r));
    base = `http://127.0.0.1:${(server.address() as any).port}`;
    close = () => server.close();
    expect((await req("GET", "/api/messages?channel=hilfe")).body.messages[0].text).toBe("Wie installiere ich Fabric?");
    const blocked = await req("POST", "/api/messages", { channel: "hilfe", text: "Danke" }, as(a.token));
    expect(blocked.body).toEqual({ error: "rules_changed", rulesVersion: 2 });
    expect((await req("POST", "/api/accept-rules", { rulesVersion: 2 }, as(a.token))).status).toBe(200);
    expect((await req("POST", "/api/messages", { channel: "hilfe", text: "Danke" }, as(a.token))).status).toBe(200);
  });

  it("rejects big bodies and unknown routes and sets CORS only for allowed origins", async () => {
    expect((await req("POST", "/api/join", { name: "A".repeat(10000) })).status).toBe(413);
    expect((await req("GET", "/api/nope")).status).toBe(404);
    const ok = await fetch(base + "/api/info", { headers: { origin: "http://127.0.0.1:1420" } });
    expect(ok.headers.get("access-control-allow-origin")).toBe("http://127.0.0.1:1420");
    const bad = await fetch(base + "/api/info", { headers: { origin: "https://evil.example" } });
    expect(bad.headers.get("access-control-allow-origin")).toBeNull();
  });
});

describe("slur filter", () => {
  it("catches shortened and spaced forms but not Nigeria, night or negative", async () => {
    const { checkMessage } = await import("../services/community-server/moderation.mjs");
    const r = { maxLength: 500, maxLines: 8, allowLinks: false, blockedWords: [] };
    for (const s of ["nigge", "n1gga", "niggas", "N I G G E R", "nigg", "n.i.g.g.a"]) expect(checkMessage(s, r).ok).toBe(false);
    for (const s of ["Nigeria", "good night", "negative"]) expect(checkMessage(s, r).ok).toBe(true);
  });
});
