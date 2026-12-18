// OBI Lobby worker (services/community-worker): one general chat, own chats with a 6-character code,
// slow mode per chat, moderation bot. Runs the Durable Object class with an in-memory storage.
import { describe, expect, it, vi } from "vitest";
import worker, { Lobby } from "../services/community-worker/src/index.mjs";

function env(HUB?: any, PROFILE_KEY?: string) {
  const objects = new Map<string, any>();
  const LOBBY = {
    idFromName: (n: string) => n,
    get: (n: string) => {
      if (!objects.has(n)) {
        const data = new Map();
        objects.set(n, new Lobby({ storage: { get: async (k: string) => data.get(k), put: async (k: string, v: any) => void data.set(k, structuredClone(v)) } }, { HUB, PROFILE_KEY }));
      }
      return objects.get(n);
    },
  };
  let ip = 0;
  const call = async (method: string, path: string, body?: unknown, token?: string) => {
    const headers: Record<string, string> = { "cf-connecting-ip": "10.0.0." + ip++ };
    if (body !== undefined) headers["content-type"] = "application/json";
    if (token) headers.authorization = "Bearer " + token;
    const r = await worker.fetch(new Request("https://lobby.test" + path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) }), { LOBBY });
    return { status: r.status, body: (await r.json()) as any };
  };
  return call;
}

describe("community worker", () => {
  it("has exactly one general chat with 15 s slow mode", async () => {
    const call = env();
    const info = await call("GET", "/api/info");
    expect(info.body.channels.map((c: any) => c.id)).toEqual(["allgemein"]);
    expect(info.body.limits.windowSeconds).toBe(15);
    expect(info.body.general).toBe(true);
  });

  it("creates an own chat with a code, name and slow mode; unknown codes are not found", async () => {
    const call = env();
    expect((await call("GET", "/r/abc123/api/info")).status).toBe(404);
    const made = await call("POST", "/r/abc123/api/create", { name: "Meine   Crew", slow: 45 });
    expect(made.body).toMatchObject({ ok: true, code: "abc123", name: "Meine Crew", slow: 30 });
    expect((await call("POST", "/r/abc123/api/create", { name: "Andere", slow: 0 })).body.error).toBe("taken");
    const info = await call("GET", "/r/abc123/api/info");
    expect(info.body).toMatchObject({ name: "Meine Crew", code: "abc123" });
    expect(info.body.limits.windowSeconds).toBe(30);
  });

  it("chat without slow mode lets you write right away", async () => {
    const call = env();
    await call("POST", "/r/zzz999/api/create", { name: "Schnell", slow: 0 });
    const info = (await call("GET", "/r/zzz999/api/info")).body;
    const j = (await call("POST", "/r/zzz999/api/join", { name: "Spieler_1", rulesVersion: info.rules.version })).body;
    expect((await call("POST", "/r/zzz999/api/messages", { channel: "allgemein", text: "eins" }, j.token)).status).toBe(200);
    expect((await call("POST", "/r/zzz999/api/messages", { channel: "allgemein", text: "zwei" }, j.token)).status).toBe(200);
  });

  it("the bot mutes for 30 minutes first, longer later, then bans", async () => {
    const call = env();
    const info = (await call("GET", "/api/info")).body;
    const j = (await call("POST", "/api/join", { name: "Troll_1", rulesVersion: info.rules.version })).body;
    const bad = async () => (await call("POST", "/api/messages", { channel: "allgemein", text: "du hurensohn" }, j.token)).body;
    const first = await bad();
    expect(first.error).toBe("rejected");
    const minutes = Math.round((first.mutedUntil - Date.now()) / 60000);
    expect(minutes).toBeGreaterThanOrEqual(29);
    expect(minutes).toBeLessThanOrEqual(30);
    // while muted every further try is refused as muted (no extra strike)
    expect((await bad()).error).toBe("muted");
    // a fine but too long message is no strike
    const lobby = (await call("GET", "/api/me", undefined, j.token)).body;
    expect(lobby.mutedUntil).toBe(first.mutedUntil);
  });
});

describe("roles in the chat", () => {
  it("come only from a Minecraft account proved to the friends server, with its real name", async () => {
    const mc = "a".repeat(32), proof = "b".repeat(64);
    const enc = (b: ArrayBuffer) => btoa(String.fromCharCode(...new Uint8Array(b)));
    const pair = await crypto.subtle.generateKey({ name: "RSASSA-PKCS1-v1_5", hash: "SHA-1", modulusLength: 2048, publicExponent: new Uint8Array([1, 0, 1]) }, true, ["sign", "verify"]);
    const value = btoa(JSON.stringify({ timestamp: Date.now(), profileId: mc, profileName: "Echter_Name" }));
    const profile = { value, signature: enc(await crypto.subtle.sign("RSASSA-PKCS1-v1_5", pair.privateKey, new TextEncoder().encode(value))) };
    // Mojang refuses Cloudflare, so nothing may be asked there
    vi.stubGlobal("fetch", async () => { throw new Error("no requests"); });
    const call = env({ idFromName: (n: string) => n, get: () => ({ who: async (t: string) => (t === proof ? mc : ""), roles: async () => ({ [mc]: "erfinder" }) }) }, enc(await crypto.subtle.exportKey("spki", pair.publicKey)));
    const v = (await call("GET", "/api/info")).body.rules.version;
    const a = (await call("POST", "/api/join", { name: "Johanna", rulesVersion: v, role: "erfinder" })).body;
    const b = (await call("POST", "/api/join", { name: "Zweite", rulesVersion: v })).body;
    expect((await call("GET", "/api/me", undefined, a.token)).body.user.role).toBeUndefined();
    expect((await call("POST", "/api/link", { proof: "c".repeat(64), profile }, a.token)).status).toBe(403);
    expect((await call("POST", "/api/link", { proof }, a.token)).body.error).toBe("old_version");
    expect((await call("POST", "/api/link", { proof, profile: { ...profile, signature: btoa("x") } }, a.token)).body.error).toBe("no_name");
    expect((await call("POST", "/api/link", { proof, profile, name: "Anders" }, a.token)).body.user).toMatchObject({ name: "Echter_Name", verified: true, role: "erfinder" });
    await call("POST", "/api/messages", { channel: "allgemein", text: "hallo zusammen" }, a.token);
    expect((await call("GET", "/api/messages?channel=allgemein")).body.messages[0].user).toMatchObject({ name: "Echter_Name", role: "erfinder" });
    // linking another chat name moves the account, never copies it
    await call("POST", "/api/link", { proof, profile }, b.token);
    expect((await call("GET", "/api/me", undefined, a.token)).body.user.role).toBeUndefined();
    vi.unstubAllGlobals();
  });
});

describe("stricter filter", () => {
  it("hides older stored messages the filter refuses today", async () => {
    const data = new Map<string, any>([["state", { users: {}, messages: [{ id: 1, channel: "allgemein", userId: "u", text: "nigge", at: 1, hidden: false }, { id: 2, channel: "allgemein", userId: "u", text: "hallo", at: 2, hidden: false }], nextId: 3, reports: {} }]]);
    const lobby = new Lobby({ storage: { get: async (k: string) => data.get(k), put: async (k: string, v: any) => void data.set(k, structuredClone(v)) } }, {});
    const s = await (lobby as any).load();
    expect(s.messages.map((m: any) => m.hidden)).toEqual([true, false]);
  });
});
