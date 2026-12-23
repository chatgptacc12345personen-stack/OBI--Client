import { describe, expect, it } from "vitest";
import { DatabaseSync } from "node:sqlite";
import fs from "node:fs";
// @ts-expect-error plain JS module
import { Shop, cleanCode, makeCode, gumroadKey, gumroadProducts, gumroadGrant } from "../services/social-worker/src/shop.mjs";

const A = "a".repeat(32), B = "b".repeat(32), DAY = 86_400_000;
const cat = {
  bundle: 75,
  items: { "WINGS/free": "f", "WINGS/tok": "t1000", "HALO/tok": "t500", "HAT/prem": "p400" },
  sets: { "SET/all": ["WINGS/tok", "HALO/tok", "HAT/prem"] },
};
function shop() {
  const db = new DatabaseSync(":memory:");
  return new Shop({ exec: (q: string, ...a: any[]) => { const r = db.prepare(q).all(...a); return { toArray: () => r }; } }, cat);
}

describe("shop", () => {
  it("charges once and gives the thing", () => {
    const s = shop();
    expect(() => s.buy(A, "WINGS/tok", 1000, 1)).toThrow("too_few");
    s.grant(A, 1500, 0, "pay-1", 1);
    s.buy(A, "WINGS/tok", 1000, 2);
    s.buy(A, "WINGS/tok", 1000, 3); // a double click
    expect(s.state(A, 4)).toMatchObject({ tokens: 500, owned: ["WINGS/tok"], premium: false });
    expect(s.state(B, 4)).toMatchObject({ tokens: 0, owned: [] });
  });
  it("counts a payment once", () => {
    const s = shop();
    expect(s.grant(A, 500, 0, "pay-1", 1)).toBe(true);
    expect(s.grant(A, 500, 0, "pay-1", 2)).toBe(false);
    expect(s.state(A, 3).tokens).toBe(500);
  });
  it("never trusts the price or the thing from outside", () => {
    const s = shop();
    s.grant(A, 5000, 0, "pay-1", 1);
    for (const p of [0, 1, 999, -1000, 1000.5, Infinity, NaN, "1000", null, undefined]) expect(() => s.buy(A, "WINGS/tok", p, 1)).toThrow("price_changed");
    for (const i of ["WINGS/none", "__proto__", "constructor", undefined]) expect(() => s.buy(A, i, 0, 1)).toThrow("not_found");
    expect(s.state(A, 2).tokens).toBe(5000);
    s.buy(A, "HAT/prem", 400, 3);
    expect(s.state(A, 4)).toMatchObject({ tokens: 4600, owned: ["HAT/prem"] });
  });
  it("sells what used to belong to Premium, and an old price list never makes it dearer", () => {
    const s = shop();
    s.grant(A, 1000, 0, "pay-1", 1);
    s.buy(A, "HAT/prem", 700, 1);
    expect(s.state(A, 2)).toMatchObject({ tokens: 600, owned: ["HAT/prem"] });
  });
  it("Premium somebody still has opens those things until it is over, and only those", () => {
    const s = shop();
    s.grant(A, 0, 30, "pay-1", 0);
    expect(s.state(A, 1)).toMatchObject({ premium: true, owned: ["HAT/prem"] });
    expect(s.state(A, 31 * DAY)).toMatchObject({ premium: false, owned: [] });
  });
  it("takes credits for the AI once per request and gives them back once", () => {
    const s = shop(), ref = "ai:" + "1".repeat(8) + "-1111-1111-1111-" + "1".repeat(12);
    s.grant(A, 50, 0, "pay-1", 1);
    expect(s.spend(A, 40, ref, 1)).toBe(true);
    expect(() => s.spend(A, 40, ref.replace(/1/g, "2"), 1)).toThrow("too_few");
    for (const n of [0, -5, 1.5, "10"]) expect(() => s.spend(A, n, ref, 1)).toThrow("bad_request");
    expect(() => s.back(B, ref, 40, 2)).toThrow("bad_request");
    expect(() => s.back(A, ref, 41, 2)).toThrow("bad_request");
    expect(() => s.back(A, "pay-1", 50, 2)).toThrow("bad_request");
    expect([s.back(A, ref, 40, 2), s.back(A, ref, 40, 3)]).toEqual([true, false]);
    expect(s.state(A, 4).tokens).toBe(50);
  });
  it("an outfit is cheaper and leaves out what you have", () => {
    const s = shop();
    s.grant(A, 5000, 0, "pay-1", 1);
    expect(s.offer(A, "SET/all", 1).price).toBe(1430); // 75 % of 1900, rounded up to tens
    s.buy(A, "HALO/tok", 500, 1);
    expect(s.offer(A, "SET/all", 1).price).toBe(1050);
    s.grant(A, 0, 30, "pay-2", 1); // with Premium the hat is there already
    s.buy(A, "SET/all", 750, 1);
    expect(s.state(A, 2)).toMatchObject({ tokens: 3750, owned: ["HALO/tok", "WINGS/tok", "HAT/prem"] });
    expect(s.owned(A)).not.toContain("HAT/prem");
  });
  it("an outfit has a lowest price, but never costs more than its pieces", () => {
    const s = shop();
    s.cat = { ...cat, bundleMin: 1000000 };
    const o = s.offer(A, "SET/all", 1);
    expect(o.price).toBe(o.get.reduce((a: number, p: string) => a + Number(s.cat.items[p].slice(1)), 0));
  });
  it("an outfit never costs more than the top price", () => {
    const s = shop();
    s.cat = { ...cat, bundleMax: 990 };
    s.grant(A, 990, 0, "pay-1", 1);
    s.buy(A, "SET/all", 990, 1);
    expect(s.state(A, 2)).toMatchObject({ tokens: 0, owned: ["HALO/tok", "HAT/prem", "WINGS/tok"] });
  });
  it("Premium runs out, and a longer one adds up", () => {
    const s = shop();
    s.grant(A, 0, 30, "pay-1", 0);
    s.grant(A, 0, 30, "pay-2", 10 * DAY);
    expect(s.premium(A, 59 * DAY)).toBe(true);
    expect(s.premium(A, 61 * DAY)).toBe(false);
  });
  it("a code works once, for one player", () => {
    const s = shop();
    s.addCode("hash", 500, 0);
    s.redeem(A, "hash", 1);
    expect(() => s.redeem(A, "hash", 2)).toThrow("used_code");
    expect(() => s.redeem(B, "hash", 2)).toThrow("used_code");
    expect(() => s.redeem(B, "nope", 2)).toThrow("bad_code");
    expect(s.state(A, 3).tokens).toBe(500);
    const c = makeCode();
    expect(cleanCode(c.toLowerCase().replace(/-/g, " "))).toBe(c);
    expect(cleanCode("OBI-1234")).toBe("");
  });
  it("a Premium key counts for one account", () => {
    const s = shop();
    s.linkKey(A, "key-12345", 1);
    expect(s.premium(A, 2)).toBe(true);
    s.linkKey(B, "key-12345", 3);
    expect([s.premium(A, 4), s.premium(B, 4)]).toEqual([false, true]);
    expect(s.staleKey(B, 5 + DAY)).toBe("key-12345");
    s.keyChecked(B, false, 6 + DAY);
    expect(s.premium(B, 7 + DAY)).toBe(false);
  });
});

describe("the real price list", () => {
  const real = JSON.parse(fs.readFileSync("mods/onyx-cosmetics/src/main/resources/assets/obi/shop.json", "utf8"));
  it("has few free things; two thirds of what was Premium cost at most one month of the OBI Pass", () => {
    const v = Object.values<string>(real.items), n = (c: string) => v.filter((x) => x[0] === c).length;
    expect(v.every((x) => /^(f|[pt]\d{2,4})$/.test(x))).toBe(true);
    expect(Math.max(...v.map((x) => +x.slice(1)))).toBeLessThanOrEqual(1000); // 9.99 euros at most
    expect(Math.min(...v.filter((x) => x !== "f").map((x) => +x.slice(1)))).toBe(40);
    expect(real).not.toHaveProperty("premiumCents");
    expect([real.bundleMin, real.bundleMax]).toEqual([1000, 3000]);
    expect(n("f")).toBeLessThan(30);
    const was = v.filter((x) => x[0] === "p").map((x) => +x.slice(1)), cheap = was.filter((x) => x <= 150).length / was.length;
    expect(was).toHaveLength(236);
    expect(cheap).toBeGreaterThanOrEqual(0.6);
    expect(cheap).toBeLessThanOrEqual(0.7);
    expect(new Set(was).size).toBeGreaterThan(10); // many steps
    // something good for a month of playing everywhere
    for (const k of ["WINGS/dragon", "HAT/samurai", "CAPE/soulflames", "PET/fox", "AURA/galaxy"]) expect(+real.items[k].slice(1)).toBeLessThanOrEqual(150);
    for (const set of Object.values<string[]>(real.sets)) for (const p of set) expect(real.items).toHaveProperty([p]);
  });
});

describe("gumroad keys", () => {
  const products = gumroadProducts('[{"id":"tok","tokens":500,"days":0},{"id":"prem","tokens":0,"days":30},{"id":"","tokens":5,"days":0},{"id":"x","tokens":-1,"days":0}]');
  it("reads keys and only our own products", () => {
    expect(gumroadKey(" 85db562a-c11d4b06 a2335a6b-8c079166 ")).toBe("85DB562A-C11D4B06-A2335A6B-8C079166");
    expect(gumroadKey("OBI-2345-6789-ABCD-EFGH")).toBe("");
    expect(products.map((p: { id: string }) => p.id)).toEqual(["tok", "prem"]);
    expect(gumroadProducts("kaputt")).toEqual([]);
  });
  it("gives only for a sale that is paid and stays paid", () => {
    const ok = { success: true, purchase: { product_id: "prem", refunded: false, chargebacked: false } };
    expect(gumroadGrant(ok, products)).toEqual({ tokens: 0, days: 30 });
    expect(gumroadGrant({ ...ok, purchase: { ...ok.purchase, refunded: true } }, products)).toBeNull();
    expect(gumroadGrant({ ...ok, purchase: { ...ok.purchase, disputed: true } }, products)).toBeNull();
    expect(gumroadGrant({ ...ok, purchase: { ...ok.purchase, product_id: "other" } }, products)).toBeNull();
    expect(gumroadGrant({ success: false, message: "That license does not exist" }, products)).toBeNull();
  });
  it("a key works once, like a code", () => {
    const s = shop();
    expect(s.hasCode("h")).toBe(false);
    s.addCode("h", 500, 0);
    s.redeem(A, "h", 1);
    expect(() => s.redeem(B, "h", 2)).toThrow("used_code");
    expect(s.state(A, 3).tokens).toBe(500);
  });
});