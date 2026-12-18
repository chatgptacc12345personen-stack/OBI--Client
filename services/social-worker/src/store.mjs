// What the website needs from the shop: selling keys with PayPal and reviews. No network here except through the
// "paypal" function given to it, so tests/store.test.ts can run everything. sql is the one of the Shop object.
import { ShopError, makeCode } from "./shop.mjs";

const need = (ok, code) => { if (!ok) throw new ShopError(code); };
const amount = (cents) => (cents / 100).toFixed(2);

export class Store {
  /** hash: async text -> hex. addCode: (hash, tokens, days). */
  constructor(sql, catalog, hash, addCode) {
    Object.assign(this, { sql, cat: catalog, hash, addCode });
    for (const q of [
      "CREATE TABLE IF NOT EXISTS pay (id TEXT PRIMARY KEY, claim TEXT, what TEXT, tokens INTEGER, days INTEGER, cents INTEGER, code TEXT, at INTEGER)",
      "CREATE TABLE IF NOT EXISTS review (n INTEGER PRIMARY KEY AUTOINCREMENT, at INTEGER, name TEXT, stars INTEGER, text TEXT, ok INTEGER NOT NULL DEFAULT 0)",
    ]) sql.exec(q);
  }
  all(q, ...a) { return this.sql.exec(q, ...a).toArray(); }

  product(what) {
    if (what === "premium") return { tokens: 0, days: 30, cents: this.cat.premiumCents, name: "OBI Premium, 30 Tage" };
    const p = this.cat.packs.find((x) => x.id === what);
    need(p, "not_found");
    return { tokens: p.tokens, days: 0, cents: p.cents, name: p.tokens + " OBI Tokens" };
  }

  /** Starts a payment: where the buyer goes to pay. The claim in the way back is what later opens the key. */
  async order(paypal, site, body, now) {
    need(body.agree === true, "agree");
    const what = String(body.what), p = this.product(what), claim = crypto.randomUUID().replace(/-/g, "");
    const back = (page) => `${site}/${page}`;
    const o = await paypal("POST", "/v2/checkout/orders", {
      intent: "CAPTURE",
      purchase_units: [{ custom_id: what, description: p.name, amount: { currency_code: "EUR", value: amount(p.cents) } }],
      payment_source: { paypal: { experience_context: { brand_name: "OBI Client", shipping_preference: "NO_SHIPPING", user_action: "PAY_NOW", return_url: back(`danke.html?k=${claim}`), cancel_url: back(`kauf.html?was=${what}&abbruch=1`) } } },
    });
    const url = o.body?.links?.find((l) => l.rel === "payer-action" || l.rel === "approve")?.href;
    need(o.ok && /^[A-Z0-9]{10,40}$/.test(o.body?.id ?? "") && url, "paypal");
    this.sql.exec("INSERT INTO pay VALUES (?, ?, ?, ?, ?, ?, NULL, ?)", o.body.id, await this.hash(claim), what, p.tokens, p.days, p.cents, now);
    return { url };
  }

  /** The buyer is back from PayPal: takes the money once and gives the key, as often as he asks. */
  async finish(paypal, body) {
    const id = String(body.order ?? ""), row = this.all("SELECT * FROM pay WHERE id = ?", id)[0];
    need(row && row.claim === (await this.hash(String(body.k ?? ""))), "not_found");
    const answer = (r) => ({ code: r.code, what: r.what, tokens: r.tokens, days: r.days });
    if (row.code) return answer(row);
    let o = await paypal("POST", `/v2/checkout/orders/${id}/capture`, {}, id);
    if (!o.ok && o.body?.details?.some((d) => d.issue === "ORDER_ALREADY_CAPTURED")) o = await paypal("GET", `/v2/checkout/orders/${id}`);
    if (!o.ok) throw new ShopError(o.body?.details?.some((d) => d.issue === "ORDER_NOT_APPROVED") ? "not_paid" : "paypal");
    const c = o.body?.purchase_units?.[0]?.payments?.captures?.[0];
    if (c?.status === "PENDING") throw new ShopError("pending");
    need(o.body?.id === id && c?.status === "COMPLETED", "not_paid");
    need(c.amount?.currency_code === "EUR" && c.amount?.value === amount(row.cents), "paypal");
    const code = makeCode(), hash = await this.hash(code);
    const again = this.all("SELECT * FROM pay WHERE id = ?", id)[0];
    if (again.code) return answer(again); // two answers at the same time: the first one counts
    this.addCode(hash, row.tokens, row.days);
    this.sql.exec("UPDATE pay SET code = ? WHERE id = ?", code, id);
    return answer({ ...row, code });
  }

  // ------------------------------------------------------------------ Stripe

  /** Starts a payment at Stripe Checkout (card, PayPal, Apple Pay … whatever is switched on in Stripe). */
  async orderStripe(stripe, site, body, now) {
    need(body.agree === true, "agree");
    const what = String(body.what), p = this.product(what), claim = crypto.randomUUID().replace(/-/g, "");
    const o = await stripe("POST", "/v1/checkout/sessions", {
      mode: "payment",
      "line_items[0][quantity]": "1",
      "line_items[0][price_data][currency]": "eur",
      "line_items[0][price_data][unit_amount]": String(p.cents),
      "line_items[0][price_data][product_data][name]": p.name,
      // Stripe tax code (needed for Managed Payments): Premium ends after 30 days, tokens stay.
      "line_items[0][price_data][product_data][tax_code]": p.days ? "txcd_10201001" : "txcd_10201000",
      "metadata[what]": what,
      ...(body.embed === true
        ? { ui_mode: "embedded", return_url: `${site}/danke.html?k=${claim}&session={CHECKOUT_SESSION_ID}` }
        : { success_url: `${site}/danke.html?k=${claim}&session={CHECKOUT_SESSION_ID}`, cancel_url: `${site}/kauf.html?was=${what}&abbruch=1` }),
    }, claim + (body.embed === true ? "e" : ""));
    const id = o.body?.id ?? "", url = o.body?.url ?? "", secret = o.body?.client_secret ?? "";
    if (!o.ok) console.log("stripe order", o.body?.error?.type, o.body?.error?.code, o.body?.error?.message);
    need(o.ok && /^cs_(test|live)_[A-Za-z0-9]{10,200}$/.test(id) && (body.embed === true ? secret.startsWith(id + "_secret_") : url.startsWith("https://checkout.stripe.com/")), "stripe");
    this.sql.exec("INSERT INTO pay VALUES (?, ?, ?, ?, ?, ?, NULL, ?)", id, await this.hash(claim), what, p.tokens, p.days, p.cents, now);
    return body.embed === true ? { secret } : { url };
  }

  /** The buyer is back from Stripe: asks Stripe whether it is paid and gives the key, as often as he asks. */
  async finishStripe(stripe, body) {
    const id = String(body.session ?? ""), row = this.all("SELECT * FROM pay WHERE id = ?", id)[0];
    need(/^cs_/.test(id) && row && row.claim === (await this.hash(String(body.k ?? ""))), "not_found");
    const answer = (r) => ({ code: r.code, what: r.what, tokens: r.tokens, days: r.days });
    if (row.code) return answer(row);
    const o = await stripe("GET", `/v1/checkout/sessions/${id}`);
    if (!o.ok) throw new ShopError("stripe");
    if (o.body?.status === "open" || (o.body?.status === "complete" && o.body?.payment_status === "unpaid")) throw new ShopError(o.body?.status === "open" ? "not_paid" : "pending");
    need(o.body?.id === id && o.body?.payment_status === "paid", "not_paid");
    need(o.body?.currency === "eur" && o.body?.amount_subtotal === row.cents, "stripe");
    const code = makeCode(), hash = await this.hash(code);
    const again = this.all("SELECT * FROM pay WHERE id = ?", id)[0];
    if (again.code) return answer(again);
    this.addCode(hash, row.tokens, row.days);
    this.sql.exec("UPDATE pay SET code = ? WHERE id = ?", code, id);
    return answer({ ...row, code });
  }
  // ------------------------------------------------------------------ reviews

  /** Somebody wrote a review. It shows right away. */
  write(body, now) {
    const one = (s, n) => String(s ?? "").replace(/[\p{Cc}\p{Cf}]/gu, " ").replace(/\s+/g, " ").trim().slice(0, n + 1);
    const name = one(body.name, 24), text = one(body.text, 400), stars = body.stars;
    need(name.length >= 2 && name.length <= 24 && text.length >= 10 && text.length <= 400 && Number.isInteger(stars) && stars >= 1 && stars <= 5, "bad_request");
    need(this.all("SELECT COUNT(*) AS n FROM review WHERE at > ?", now - 86_400_000)[0].n < 200, "rate_limited");
    // shows right away for everybody; the OBI team can still take one down (judge with ok = false)
    this.sql.exec("INSERT INTO review (at, name, stars, text, ok) VALUES (?, ?, ?, ?, 1)", now, name, stars, text);
  }
  reviews() {
    const s = this.all("SELECT COUNT(*) AS n, AVG(stars) AS stars FROM review WHERE ok = 1")[0];
    return { n: s.n, stars: s.stars ?? 0, list: this.all("SELECT at, name, stars, text FROM review WHERE ok = 1 ORDER BY n DESC LIMIT 60") };
  }
  waiting() { return this.all("SELECT n, at, name, stars, text FROM review WHERE ok = 0 ORDER BY n LIMIT 50"); }
  judge(n, ok) { this.sql.exec(ok ? "UPDATE review SET ok = 1 WHERE n = ?" : "DELETE FROM review WHERE n = ?", n); }
}

/** Talks to PayPal: (method, path, body, once) -> {ok, body}. */
export function payPal(env) {
  const api = env.PAYPAL_API || (env.PAYPAL_MODE === "live" ? "https://api-m.paypal.com" : "https://api-m.sandbox.paypal.com");
  return async (method, path, body, once) => {
    const t = await fetch(api + "/v1/oauth2/token", { method: "POST", headers: { authorization: "Basic " + btoa(`${env.PAYPAL_ID}:${env.PAYPAL_SECRET}`), "content-type": "application/x-www-form-urlencoded" }, body: "grant_type=client_credentials" });
    if (!t.ok) return { ok: false, body: null };
    const headers = { authorization: "Bearer " + (await t.json()).access_token, "content-type": "application/json" };
    if (once) headers["paypal-request-id"] = once;
    const r = await fetch(api + path, { method, headers, body: body && JSON.stringify(body) });
    return { ok: r.ok, body: await r.json().catch(() => null) };
  };
}

/** Talks to Stripe: (method, path, form, once) -> {ok, body}. The secret key stays a Cloudflare secret. */
export function stripeApi(env) {
  return async (method, path, form, once) => {
    const headers = { authorization: "Bearer " + env.STRIPE_SECRET, "stripe-version": "2025-03-31.basil" };
    if (form) headers["content-type"] = "application/x-www-form-urlencoded";
    if (once) headers["idempotency-key"] = once;
    const r = await fetch("https://api.stripe.com" + path, { method, headers, body: form && new URLSearchParams(form).toString() });
    return { ok: r.ok, body: await r.json().catch(() => null) };
  };
}