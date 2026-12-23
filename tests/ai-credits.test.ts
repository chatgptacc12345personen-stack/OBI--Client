import { afterEach, describe, expect, it, vi } from "vitest";
import { DatabaseSync } from "node:sqlite";
import fs from "node:fs";
vi.mock("cloudflare:workers", () => ({ DurableObject: class { constructor(public ctx: any, public env: any) {} } }));
vi.mock("../services/ai-worker/src/prompts.mjs", () => ({ FILES: new Proxy({}, { get: (_, f: string) => fs.readFileSync("services/ai-proxy/prompts/" + f, "utf8") }) }));
// @ts-expect-error plain JS module
import worker, { Guard } from "../services/ai-worker/src/index.mjs";
// @ts-expect-error plain JS module
import { Shop } from "../services/social-worker/src/shop.mjs";

const ME = "a".repeat(32), TOKEN = "1".repeat(64), STRANGER = "2".repeat(64);
const sql = () => { const db = new DatabaseSync(":memory:"); return { exec: (q: string, ...a: any[]) => { const r = db.prepare(q).all(...a); return { toArray: () => r as any[] }; } }; };

/** The real AI Worker with the real counters and the real shop; only OpenAI is played by "answers". */
function setup(credits = 0) {
  const shop = new Shop(sql(), { items: {}, sets: {} }), asked: any[] = [];
  if (credits) shop.grant(ME, credits, 0, "pay-1", 1);
  const who = (t: string) => (t === TOKEN ? ME : "");
  const env: any = { OBI_OPENAI_KEY: "test", OBI_AI_DAILY_USD: "100", OBI_AI_PER_HOUR: "100", OBI_OWNER_TOKENS: "owner-key-0123456789", CREDITS: {
    balance: async (t: string) => (who(t) ? shop.acct(ME).tokens : null),
    spend: async (t: string, n: number, ref: string) => { try { return !!who(t) && shop.spend(ME, n, ref, 2); } catch { return false; } },
    back: async (ref: string, n: number, t: string) => !!who(t) && shop.back(ME, ref, n, 3),
  } };
  const guard = new Guard({ storage: { sql: sql() } }, env);
  env.GUARD = { idFromName: () => 0, get: () => guard };
  const s = { shop, asked, answer: { reply: "ok" } as any, fail: false, env };
  vi.stubGlobal("fetch", async (url: string, init: any) => {
    const body = JSON.parse(init.body);
    asked.push([url.split("/v1/")[1], body.model]);
    if (s.fail) return new Response("{}", { status: 500 });
    if (url.includes("images")) return Response.json({ data: [{ b64_json: "AAAA" }], usage: {} });
    if (url.endsWith("responses")) return Response.json({ output: [{ type: "message", content: [{ type: "output_text", text: "pink" }] }], usage: {} });
    return Response.json({ choices: [{ message: { content: JSON.stringify(s.answer) } }], usage: {} });
  });
  const call = async (path: string, body: any, headers: any) => {
    const r = await worker.fetch(new Request("https://ai.test" + path, { method: body ? "POST" : "GET", headers: { "X-OBI-Client": "c".repeat(32), ...headers }, ...(body && { body: JSON.stringify(body) }) }), env, { waitUntil: () => {} });
    return { status: r.status, ...(await r.json()) } as any;
  };
  const pays = { "X-OBI-Account": TOKEN, "X-OBI-Pay": "40" };
  return Object.assign(s, {
    pays, left: () => shop.acct(ME).tokens,
    quota: (h: any = pays) => call("/v1/quota", null, h),
    wish: (h: any = pays, kind = "tool") => call("/v1/design", { kind, text: "ein Schwert", current: {}, v: 2 }, h),
    paint: (h: any = pays, part?: string) => call("/v1/picture", { text: "a dragon", image: null, cutout: true, ratio: 1, part }, h),
    async useFree() { for (let i = 0; i < 20; i++) expect((await this.wish({})).status).toBe(200); asked.length = 0; },
  });
}
afterEach(() => { vi.unstubAllGlobals(); });

describe("what the AI costs", () => {
  it("20 free requests with the small model, then a normal wish costs 10 credits and gets the strong one", async () => {
    const s = setup(100);
    expect(await s.quota()).toMatchObject({ left: 20, limit: 20, credits: 100, prices: { normal: 10, web: 25, picture: 40 } });
    await s.wish();
    expect(s.asked).toEqual([["chat/completions", "gpt-6-luna"]]);
    expect(s.left()).toBe(100);
    for (let i = 0; i < 19; i++) await s.wish();
    expect(await s.quota()).toMatchObject({ left: 0, credits: 100 });
    s.asked.length = 0;
    expect((await s.wish()).status).toBe(200);
    expect(s.asked[0][1]).toBe("gpt-6.1-terra");
    expect(s.left()).toBe(90);
  });
  it("never takes credits the player did not allow, does not have or that are not his", async () => {
    const s = setup(100);
    await s.useFree();
    for (const h of [{}, { "X-OBI-Account": TOKEN }, { ...s.pays, "X-OBI-Pay": "0" }, { ...s.pays, "X-OBI-Pay": "-40" }]) expect(await s.wish(h)).toMatchObject({ status: 402, code: "free-used" });
    expect(await s.wish({ ...s.pays, "X-OBI-Account": STRANGER })).toMatchObject({ status: 402, code: "credits-needed" });
    expect(await s.paint({})).toMatchObject({ status: 402, code: "picture-premium" }); // launchers up to 1.0.5
    expect(await s.paint({ ...s.pays, "X-OBI-Pay": "0" })).toMatchObject({ status: 402, code: "credits-off" });
    expect(s.left()).toBe(100);
    expect(s.asked).toEqual([]);
    const poor = setup(9);
    await poor.useFree();
    expect(await poor.wish()).toMatchObject({ status: 402, code: "credits-needed" });
    expect(poor.left()).toBe(9);
  });
  it("a web lookup costs 25 altogether and is never free", async () => {
    const s = setup(100);
    s.answer = { reply: "ok", lookup: "axolotl" };
    await s.wish({});
    expect(s.asked.some(([p]) => p === "responses")).toBe(false);
    await s.wish();
    expect(s.left()).toBe(75);
    expect((await s.quota()).left).toBe(19); // this one did not use up a free request
    for (let i = 0; i < 19; i++) await s.wish({});
    await s.wish();
    expect(s.left()).toBe(50);
  });
  it("a picture costs 40 together with the wish it came from, once", async () => {
    const s = setup(200);
    await s.useFree();
    s.answer = { reply: "ok", redraw: { how: "new", prompt: "a dragon", cutout: true } };
    const { part } = await s.wish(s.pays, "items");
    expect(s.left()).toBe(190);
    expect((await s.paint(s.pays, part)).status).toBe(200);
    expect(s.left()).toBe(160);
    await s.paint(s.pays, part);
    expect(s.left()).toBe(120);
  });
  it("costs nothing when nothing comes out", async () => {
    const s = setup(100);
    s.fail = true;
    expect((await s.wish()).status).toBe(502);
    expect((await s.quota()).left).toBe(20);
    expect((await s.paint()).status).toBe(502);
    expect(s.left()).toBe(100);
    s.fail = false;
    await s.useFree();
    s.fail = true;
    expect((await s.wish()).status).toBe(502);
    expect(s.left()).toBe(100);
  });
  it("still answers when the credits cannot be asked", async () => {
    const s = setup(100), down = async () => { throw new Error("down"); };
    Object.assign(s.env.CREDITS, { balance: down, spend: down });
    expect(await s.quota()).toMatchObject({ left: 20, credits: null });
    expect((await s.wish()).status).toBe(200);
  });
  it("keys of the team pay nothing", async () => {
    const s = setup(100);
    expect((await s.paint({ ...s.pays, Authorization: "Bearer owner-key-0123456789" })).status).toBe(200);
    expect(s.left()).toBe(100);
  });
});
