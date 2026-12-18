import { describe, expect, it } from "vitest";
// @ts-expect-error plain JS module
import { Social, cleanLook, cleanStatus, mayAppoint } from "../services/social-worker/src/hub.mjs";
// @ts-expect-error plain JS module
import { verifyIdentity, verifyProfile } from "../services/social-worker/src/identity.mjs";

const A = "a".repeat(32), B = "b".repeat(32), C = "c".repeat(32);
function world(online = [A, B, C]) {
  const own = new Set<string>(), ms = new Set<string>(), block = new Set<string>();
  const parties = new Map<string, any>(), inv: any[] = [];
  const k = (a: string, b: string) => a + b;
  const db = {
    friends: (a: string) => [...new Set([...own, ...ms].filter((x) => x.startsWith(a)).map((x) => x.slice(32)))].map((id) => ({ id, own: own.has(k(a, id)) })),
    lists: (a: string, b: string) => own.has(k(a, b)) || ms.has(k(a, b)),
    own: (a: string, b: string, on: boolean) => (on ? own.add(k(a, b)) : own.delete(k(a, b))),
    ownBy: (b: string) => [...own].filter((x) => x.slice(32) === b).map((x) => x.slice(0, 32)),
    setMs: (a: string, ids: string[]) => { for (const x of [...ms]) if (x.startsWith(a)) ms.delete(x); ids.forEach((b) => ms.add(k(a, b))); },
    blocked: (a: string, b: string) => block.has(k(a, b)),
    block: (a: string, b: string, on: boolean) => (on ? block.add(k(a, b)) : block.delete(k(a, b))),
    party: (p: string) => parties.get(p) ?? null,
    partyOf: (a: string) => [...parties.values()].find((p) => p.members.includes(a)) ?? null,
    saveParty: (p: any) => parties.set(p.id, p),
    dropParty: (p: string) => parties.delete(p),
    invites: (a: string) => inv.filter((i) => i.id === a),
    invite: (pid: string, id: string, from: string) => inv.push({ pid, id, from }),
    uninvite: (pid: string, id: string) => { const i = inv.findIndex((x) => x.pid === pid && x.id === id); if (i >= 0) inv.splice(i, 1); },
  };
  let n = 0;
  return new Social(db, { status: (id: string) => (online.includes(id) ? { mode: "menu", server: "", game: true } : null) }, () => "p" + ++n);
}
const befriend = (s: any, a: string, b: string) => { s.act(a, { t: "add", id: b }); s.act(b, { t: "add", id: a }); };

describe("roles and cosmetics", () => {
  it("only the inventor appoints beta testers, nobody becomes inventor that way", () => {
    expect(mayAppoint("erfinder", undefined, "beta")).toBe(true);
    expect(mayAppoint("erfinder", "beta", "")).toBe(true);
    expect(mayAppoint("erfinder", undefined, "erfinder")).toBe(false);
    expect(mayAppoint("erfinder", "erfinder", "")).toBe(false);
    expect(mayAppoint("beta", undefined, "beta")).toBe(false);
    expect(mayAppoint(undefined, undefined, "beta")).toBe(false);
  });
  it("shows others only what is free, bought or Premium", () => {
    const cat = { items: { "WINGS/free": "f", "HALO/tok": "t500", "HAT/prem": "p400" } };
    const look = { WINGS: "free", HALO: "tok", HAT: "prem", CAPE: "../x", constructor: "y" };
    expect(cleanLook(look, cat)).toEqual({ WINGS: "free" });
    expect(cleanLook(look, cat, ["HALO/tok"], true)).toEqual({ WINGS: "free", HALO: "tok", HAT: "prem" });
    expect(cleanLook("x", cat)).toEqual({});
  });
});

describe("friends", () => {
  it("need both sides; until then it is a request", () => {
    const s = world();
    s.act(A, { t: "add", id: B });
    expect(s.state(A).friends).toEqual([]);
    expect(s.state(A).pending).toEqual([B]);
    expect(s.state(B).requests).toEqual([A]);
    s.act(B, { t: "add", id: A });
    expect(s.state(A).friends[0]).toMatchObject({ id: B, online: true });
    expect(s.state(B).requests).toEqual([]);
  });
  it("claiming somebody as a Microsoft friend alone shows nothing", () => {
    const s = world();
    s.act(A, { t: "ms", ids: [B] });
    expect(s.state(A).friends).toEqual([]);
    expect(s.state(B).requests).toEqual([]);
    s.act(B, { t: "ms", ids: [A] });
    expect(s.state(A).friends).toHaveLength(1);
  });
  it("blocked players can't ask again", () => {
    const s = world();
    s.act(B, { t: "block", id: A });
    expect(() => s.act(A, { t: "add", id: B })).toThrow("not_found");
    expect(() => s.act(A, { t: "add", id: "x" })).toThrow("bad_request");
  });
  it("private addresses stay private", () => {
    expect(cleanStatus({ mode: "multi", server: "192.168.1.5:25565" }).server).toBe("LAN");
    expect(cleanStatus({ mode: "multi", server: "Play.Example.net" }).server).toBe("play.example.net");
    expect(cleanStatus({ mode: "single", server: "x.y" }).server).toBe("");
    expect(cleanStatus({ mode: "hack" }).mode).toBe("menu");
  });
});

describe("party", () => {
  it("invite, join, the leader's world, leaving", () => {
    const s = world();
    befriend(s, A, B);
    expect(() => s.act(A, { t: "invite", id: C })).toThrow("not_friends");
    s.act(A, { t: "invite", id: B });
    const pid = s.state(B).invites[0].party;
    expect(() => s.act(C, { t: "join", party: pid })).toThrow("not_found");
    s.act(B, { t: "join", party: pid });
    expect(s.state(A).party.members).toEqual([A, B]);
    expect(s.state(B).invites).toEqual([]);
    expect(() => s.act(B, { t: "world", open: true })).toThrow("not_leader");
    const touched = s.act(A, { t: "world", open: true });
    expect(touched.has(B)).toBe(true);
    expect(s.state(B).party.host.id).toBe(A);
    s.act(A, { t: "leave" });
    expect(s.state(B).party).toBeNull();
  });
  it("a new leader takes over, only friends in OBI can be invited", () => {
    const s = world([A, B]);
    befriend(s, A, B);
    befriend(s, A, C);
    expect(() => s.act(A, { t: "invite", id: C })).toThrow("not_in_obi");
    const u = world([B]);
    befriend(u, A, B);
    expect(() => u.act(A, { t: "invite", id: B })).toThrow("start_first");
    const t = world();
    befriend(t, A, B);
    befriend(t, A, C);
    for (const x of [B, C]) { t.act(A, { t: "invite", id: x }); t.act(x, { t: "join", party: t.state(x).invites[0].party }); }
    t.gone(A);
    expect(t.state(B).party).toMatchObject({ leader: B, members: [B, C] });
    expect(() => t.act(C, { t: "kick", id: B })).toThrow("not_leader");
  });
});

describe("identity", () => {
  it("accepts only a certificate signed by Mojang's key and our nonce signed with it", async () => {
    const algo = (hash: string) => ({ name: "RSASSA-PKCS1-v1_5", hash, modulusLength: 2048, publicExponent: new Uint8Array([1, 0, 1]) });
    const enc = (b: ArrayBuffer) => btoa(String.fromCharCode(...new Uint8Array(b)));
    const mojang = await crypto.subtle.generateKey(algo("SHA-1"), true, ["sign", "verify"]);
    const own = await crypto.subtle.generateKey(algo("SHA-256"), true, ["sign", "verify"]);
    const der = await crypto.subtle.exportKey("spki", own.publicKey), expires = Date.now() + 1e6;
    const buf = new Uint8Array(24 + der.byteLength);
    for (let i = 0; i < 16; i++) buf[i] = 0xaa;
    new DataView(buf.buffer).setBigUint64(16, BigInt(expires));
    buf.set(new Uint8Array(der), 24);
    const sig = enc(await crypto.subtle.sign("RSASSA-PKCS1-v1_5", mojang.privateKey, buf));
    const proof = enc(await crypto.subtle.sign("RSASSA-PKCS1-v1_5", own.privateKey, new TextEncoder().encode(`obi-social|${A}|n1`)));
    const keys = [enc(await crypto.subtle.exportKey("spki", mojang.publicKey))];
    const ok = { id: A, expires, key: enc(der), sig, nonce: "n1", proof };
    expect(await verifyIdentity(ok, Date.now(), keys)).toBe(true);
    expect(await verifyIdentity({ ...ok, id: B }, Date.now(), keys)).toBe(false);
    expect(await verifyIdentity({ ...ok, nonce: "n2" }, Date.now(), keys)).toBe(false);
    expect(await verifyIdentity(ok, expires + 1, keys)).toBe(false);
    expect(await verifyIdentity(ok)).toBe(false);
  });
  it("takes a name only from a fresh profile Mojang signed for this very account", async () => {
    const enc = (b: ArrayBuffer) => btoa(String.fromCharCode(...new Uint8Array(b)));
    const pair = await crypto.subtle.generateKey({ name: "RSASSA-PKCS1-v1_5", hash: "SHA-1", modulusLength: 2048, publicExponent: new Uint8Array([1, 0, 1]) }, true, ["sign", "verify"]);
    const keys = [enc(await crypto.subtle.exportKey("spki", pair.publicKey))], now = Date.now();
    const sign = async (v: object) => {
      const value = btoa(JSON.stringify(v));
      return { value, signature: enc(await crypto.subtle.sign("RSASSA-PKCS1-v1_5", pair.privateKey, new TextEncoder().encode(value))) };
    };
    const p = await sign({ timestamp: now, profileId: A, profileName: "Echter_Name" });
    expect(await verifyProfile(p, A, now, keys)).toBe("Echter_Name");
    expect(await verifyProfile(p, B, now, keys)).toBe("");
    expect(await verifyProfile(p, A, now + 2 * 86400_000, keys)).toBe("");
    expect(await verifyProfile({ ...p, value: btoa(JSON.stringify({ timestamp: now, profileId: A, profileName: "Anderer" })) }, A, now, keys)).toBe("");
    expect(await verifyProfile(p, A, now)).toBe("");
    expect(await verifyProfile(undefined, A, now, keys)).toBe("");
  });
});
