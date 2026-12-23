import { describe, expect, it } from "vitest";
import { DatabaseSync } from "node:sqlite";
import { createHash } from "node:crypto";
// @ts-expect-error plain JS module
import { Shop } from "../services/social-worker/src/shop.mjs";
// @ts-expect-error plain JS module
import { Store } from "../services/social-worker/src/store.mjs";

const A = "a".repeat(32), cat = { bundle: 60, packs: [{ id: "t300", tokens: 300, cents: 299 }], items: {}, sets: {} };
const sha = async (s: string) => createHash("sha256").update(s).digest("hex");
function store() {
  const db = new DatabaseSync(":memory:"), sql = { exec: (q: string, ...a: any[]) => { const r = db.prepare(q).all(...a); return { toArray: () => r }; } };
  const shop = new Shop(sql, cat), s = new Store(sql, cat, sha, (...a: any[]) => shop.addCode(...a));
  return { shop, s };
}
/** A PayPal that says what it is told to. */
function fake(over: any = {}) {
  const calls: any[] = [];
  const f: any = async (m: string, path: string, body: any) => {
    calls.push([m, path, body]);
    if (path.endsWith("/orders")) return { ok: true, body: { id: "ORDER12345678", links: [{ rel: "payer-action", href: "https://paypal.test/x" }] } };
    if (over.fail) return { ok: false, body: { details: [{ issue: over.fail }] } };
    return { ok: true, body: { id: "ORDER12345678", purchase_units: [{ payments: { captures: [{ status: over.status ?? "COMPLETED", amount: { currency_code: "EUR", value: over.value ?? "2.99" } }] } }] } };
  };
  f.calls = calls;
  return f;
}
const start = async (s: any, p: any, what = "t300") => {
  await s.order(p, "https://obi.test", { what, agree: true }, 1);
  return { order: "ORDER12345678", k: /k=([0-9a-f]{32})/.exec(p.calls[0][2].payment_source.paypal.experience_context.return_url)![1] };
};

describe("store", () => {
  it("sells a key that works in the game", async () => {
    const { s, shop } = store(), p = fake(), back = await start(s, p);
    expect(p.calls[0][2].purchase_units[0].amount).toEqual({ currency_code: "EUR", value: "2.99" });
    const got = await s.finish(p, back);
    expect(await s.finish(p, back)).toEqual(got); // the page loads again: same key
    shop.redeem(A, await sha(got.code), 2);
    expect(shop.state(A, 3).tokens).toBe(300);
    expect(shop.all("SELECT * FROM code")).toHaveLength(1);
  });
  it("two answers at once make one key", async () => {
    const { s, shop } = store(), p = fake(), back = await start(s, p);
    const [a, b] = await Promise.all([s.finish(p, back), s.finish(p, back)]);
    expect(a).toEqual(b);
    expect(shop.all("SELECT * FROM code")).toHaveLength(1);
    expect(a).toMatchObject({ days: 0, tokens: 300 });
  });
  it("only offers credit packs for new purchases", () => {
    expect(() => store().s.product("premium")).toThrow("not_found");
  });
  it("gives nothing without the money", async () => {
    for (const [over, why] of [[{ fail: "ORDER_NOT_APPROVED" }, "not_paid"], [{ status: "PENDING" }, "pending"], [{ status: "DECLINED" }, "not_paid"], [{ value: "0.01" }, "paypal"]] as any) {
      const { s, shop } = store(), p = fake(over), back = await start(s, p);
      await expect(s.finish(p, back)).rejects.toThrow(why);
      expect(shop.all("SELECT * FROM code")).toHaveLength(0);
    }
  });
  it("nobody else gets the key", async () => {
    const { s } = store(), p = fake(), back = await start(s, p);
    await s.finish(p, back);
    for (const k of ["", "0".repeat(32), undefined]) await expect(s.finish(p, { ...back, k })).rejects.toThrow("not_found");
  });
  it("wants a real product and a yes", async () => {
    const { s } = store();
    await expect(s.order(fake(), "x", { what: "t300" }, 1)).rejects.toThrow("agree");
    await expect(s.order(fake(), "x", { what: "premium", agree: true }, 1)).rejects.toThrow("not_found"); // no longer sold
    await expect(s.order(fake(), "x", { what: "t999999", agree: true }, 1)).rejects.toThrow("not_found");
  });
  it("shows a review right away, and the team can take it down", () => {
    const { s } = store();
    s.write({ name: "Lena", stars: 5, text: "Die Lobby sieht richtig gut aus." }, 1);
    expect(s.reviews()).toMatchObject({ n: 1, stars: 5 });
    s.judge(s.all("SELECT n FROM review")[0].n, false);
    expect(s.reviews()).toMatchObject({ n: 0, list: [] });
    for (const bad of [{ name: "x", stars: 5, text: "lang genug ist das" }, { name: "Lena", stars: 6, text: "lang genug ist das" }, { name: "Lena", stars: 5, text: "kurz" }, {}]) expect(() => s.write(bad, 1)).toThrow("bad_request");
  });
  it("a Premium key from before still counts for the AI Studio, once it is redeemed", async () => {
    const { shop } = store(), h = await sha("OBI-X");
    shop.addCode(h, 0, 30);
    expect(shop.codePremium(h, 1)).toBe(false);
    shop.redeem(A, h, 1);
    expect(shop.codePremium(h, 2)).toBe(true);
    expect(shop.codePremium(h, 31 * 86_400_000)).toBe(false);
  });
});

/** A Stripe that says what it is told to. */
function fakeStripe(over: any = {}) {
  const calls: any[] = [];
  const f: any = async (m: string, path: string, form: any) => {
    calls.push([m, path, form]);
    if (m === "POST") return { ok: true, body: { id: over.session ?? "cs_live_abcdefghijkl", url: over.url ?? "https://checkout.stripe.com/c/pay/cs_live_abcdefghijkl" } };
    return { ok: true, body: { id: "cs_live_abcdefghijkl", status: over.status ?? "complete", payment_status: over.paid ?? "paid", currency: "eur", livemode: over.live ?? true, amount_total: over.total ?? 299, metadata: {what: over.product ?? "t300"}, amount_subtotal: over.cents ?? 299 } };
  };
  f.calls = calls;
  return f;
}
describe("store with stripe", () => {
  const begin = async (s: any, p: any) => {
    const r = await s.orderStripe(p, "https://obi.test", { what: "t300", agree: true }, 1);
    return { r, back: { session: "cs_live_abcdefghijkl", k: /k=([0-9a-f]{32})/.exec(p.calls[0][2].success_url)![1] } };
  };
  it("sells a key that works in the game", async () => {
    const { s, shop } = store(), p = fakeStripe(), { r, back } = await begin(s, p);
    expect(r.url.startsWith("https://checkout.stripe.com/")).toBe(true);
    expect(p.calls[0][2]["line_items[0][price_data][unit_amount]"]).toBe("299");
    const got = await s.finishStripe(p, back);
    expect(await s.finishStripe(p, back)).toEqual(got);
    shop.redeem(A, await sha(got.code), 2);
    expect(shop.state(A, 3).tokens).toBe(300);
  });
  it("gives nothing when unpaid, wrong amount or wrong claim", async () => {
    for (const over of [{ status: "open" }, { paid: "unpaid" }, { cents: 1 }, { live: false }, { total: 0 }, { product: "premium" }, { status: "expired" }]) {
      const { s } = store(), p = fakeStripe(over), { back } = await begin(s, p);
      await expect(s.finishStripe(p, back)).rejects.toThrow();
    }
    const { s } = store(), p = fakeStripe(), { back } = await begin(s, p);
    await expect(s.finishStripe(p, { ...back, k: "0".repeat(32) })).rejects.toThrow();
  });
  it("rejects test sessions in the public shop", async () => {
    const { s } = store();
    await expect(begin(s, fakeStripe({session:"cs_test_abcdefghijkl"}))).rejects.toThrow();
  });
  it("refuses a checkout that is not on stripe", async () => {
    const { s } = store(), p = fakeStripe({ url: "https://evil.test/x" });
    await expect(s.orderStripe(p, "https://obi.test", { what: "t300", agree: true }, 1)).rejects.toThrow();
  });
});