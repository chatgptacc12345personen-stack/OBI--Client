import { orders, receipt } from "./orders.mjs";
// The shop on Cloudflare: GET /shop/state, POST /shop/buy, /shop/redeem, /shop/play for players (signed in like friends are),
// POST /shop/admin/codes and /shop/admin/grant for the OBI team (secret SHOP_ADMIN; without it they are closed).
// For the website, without signing in: /shop/public/* (selling keys with PayPal, reviews). Paying is closed until the
// secrets PAYPAL_ID and PAYPAL_SECRET are there (scripts/paypal-einrichten.ps1).
import { DurableObject } from "cloudflare:workers";
import catalog from "../../../mods/onyx-cosmetics/src/main/resources/assets/obi/shop.json";
import { Shop, ShopError, cleanCode, makeCode, gumroadKey, gumroadProducts, gumroadGrant } from "./shop.mjs";
import { cleanLook } from "./hub.mjs";
import { Pass } from "./pass.mjs";
import { sales } from "./stats.mjs";
import { Store, payPal, stripeApi } from "./store.mjs";

const json = (status, body) => new Response(JSON.stringify(body), { status, headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store", "x-content-type-options": "nosniff" } });
const digest = async (s) => new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(s)));
const sha = async (s) => [...(await digest(s))].map((b) => b.toString(16).padStart(2, "0")).join("");

export class ShopObject extends DurableObject {
  constructor(ctx, env) {
    super(ctx, env);
    this.shop = new Shop(ctx.storage.sql, catalog);
    this.store = new Store(ctx.storage.sql, catalog, sha, (...a) => this.shop.addCode(...a));
    this.pass = new Pass(ctx.storage.sql, (id, tokens, ref, now) => this.shop.log(id, tokens, 0, "pass", ref, now));
    this.rate = new Map();
  }
  /** Which of these wardrobe things may he wear? (called by the Hub, never reachable from outside) */
  look(id, look) {
    const s = this.shop.state(id, Date.now());
    return cleanLook(look, catalog, s.owned, s.premium);
  }
  /** Credits for the AI Studio (called by the AI Worker through Credits in index.mjs, never reachable from outside) */
  credits(id) { return this.shop.acct(id).tokens; }
  spend(id, tokens, ref) {
    try {
      return this.shop.spend(id, tokens, ref, Date.now());
    } catch (e) {
      if (e instanceof ShopError && e.code === "too_few") return false;
      throw e;
    }
  }
  back(id, ref, tokens) { return this.shop.back(id, ref, tokens, Date.now()); }
  /** A code for a TikTok video or a partner (called by the Discord bot, never reachable from outside) */
  async reward(tokens, days) {
    if (!((tokens > 0 && tokens <= 2000 && days === 0) || (tokens === 0 && days === 90))) throw new Error("bad reward");
    const code = makeCode();
    this.shop.addCode(await sha(code), tokens, days);
    return code;
  }
  /** Sums for the private overview (called by the Hub, never reachable from outside) */
  orders(page, mode) { return orders(this.ctx.storage.sql, sha, page, mode); }
  receipt(nr) { return receipt(this.ctx.storage.sql, nr, stripeApi(this.env)); }
  sales() { return sales(this.ctx.storage.sql, Date.now()); }
  slow(key, n, ms) {
    const now = Date.now(), r = this.rate.get(key);
    if (this.rate.size > 5000) this.rate.clear();
    if (!r || now > r.until) { this.rate.set(key, { n: 1, until: now + ms }); return false; }
    return ++r.n > n;
  }
  /** Is this a Premium key of the AI server? null = it does not answer. */
  async premiumKey(key) {
    try {
      const r = await this.env.AI.fetch("https://obi-ai/v1/quota", { headers: { authorization: "Bearer " + key, "x-obi-client": "0".repeat(32) } });
      return r.ok ? !!(await r.json()).premium : null;
    } catch {
      return null;
    }
  }

  /** A Gumroad license key: asked once at Gumroad (only our products, not refunded), then an OBI code like any other. */
  async gumroad(id, key, now) {
    const hash = await sha("gumroad:" + key);
    if (!this.shop.hasCode(hash)) {
      const products = gumroadProducts(this.env.GUMROAD_PRODUCTS);
      let grant = null;
      for (const p of products) {
        const r = await fetch("https://api.gumroad.com/v2/licenses/verify", { method: "POST", body: new URLSearchParams({ product_id: p.id, license_key: key }) });
        if (r.status >= 500) throw new Error("gumroad " + r.status);
        grant = gumroadGrant(await r.json().catch(() => null), products);
        if (grant) break;
      }
      if (!grant) throw new ShopError("bad_code");
      if (!this.shop.hasCode(hash)) this.shop.addCode(hash, grant.tokens, grant.days);
    }
    this.shop.redeem(id, hash, now);
  }

  /** What the website may ask. */
  async open(path, body, ip, now) {
    if (this.slow("p" + ip, 120, 60_000)) return json(429, { error: "rate_limited" });
    const stripe = !!this.env.STRIPE_SECRET;
    const live = /^(sk|rk)_live_[A-Za-z0-9]{20,}$/.test(this.env.STRIPE_SECRET ?? "");
    const pay = !!this.env.SITE && (stripe ? live : !!(this.env.PAYPAL_ID && this.env.PAYPAL_SECRET));
    if (path === "GET info") return json(200, { pay, via: stripe ? "stripe" : "paypal", ...(live && /^pk_live_[A-Za-z0-9]{20,}$/.test(this.env.STRIPE_PUBLIC ?? "") ? { pk: this.env.STRIPE_PUBLIC } : {}) });
    if (path === "GET reviews") return json(200, this.store.reviews());
    if (path === "POST review") {
      if (body.web) return json(200, { done: true }); // only robots fill that field
      if (this.slow("w" + ip, 3, 86_400_000)) return json(429, { error: "rate_limited" });
      this.store.write(body, now);
      return json(200, { done: true });
    }
    if (path === "POST key") {
      const g = gumroadKey(body.key);
      return json(200, { premium: this.shop.codePremium(await sha(g ? "gumroad:" + g : cleanCode(body.key)), now) });
    }
    if (path === "POST order" || path === "POST finish") {
      if (!pay) return json(503, { error: "closed" });
      if (this.slow(path + ip, 30, 3_600_000)) return json(429, { error: "rate_limited" });
      if (path === "POST order" && stripe) return json(200, await this.store.orderStripe(stripeApi(this.env), this.env.SITE, body, now));
      if (path === "POST finish" && body.session) { if (!this.env.STRIPE_SECRET) return json(503, { error: "closed" }); return json(200, await this.store.finishStripe(stripeApi(this.env), body)); }
      const pp = payPal(this.env);
      return json(200, path === "POST order" ? await this.store.order(pp, this.env.SITE, body, now) : await this.store.finish(pp, body));
    }
    return json(404, { error: "not_found" });
  }

  /** x-obi-id: the player, checked by the Worker before. */
  async fetch(req) {
    const path = `${req.method} ${new URL(req.url).pathname}`, id = req.headers.get("x-obi-id"), now = Date.now();
    try {
      let body = {};
      if (req.method === "POST") {
        const text = await req.text();
        if (text.length > 4000) return json(413, { error: "too_large" });
        try { body = JSON.parse(text); } catch { return json(400, { error: "bad_request" }); }
        if (!body || typeof body !== "object" || Array.isArray(body)) return json(400, { error: "bad_request" });
      }
      if (path.startsWith("POST /shop/admin/")) {
        if (this.slow("admin", 60, 60_000)) return json(429, { error: "rate_limited" });
        const given = await digest(req.headers.get("x-obi-admin") || ""), right = await digest(this.env.SHOP_ADMIN || "");
        if (!this.env.SHOP_ADMIN || !crypto.subtle.timingSafeEqual(given, right)) return json(401, { error: "unauthorized" });
        if (path.endsWith("/grant")) return json(200, { done: this.shop.grant(String(body.id), body.tokens ?? 0, body.days ?? 0, body.ref, now) });
        if (path.endsWith("/codes")) {
          const codes = Array.from({ length: Math.min(100, Math.max(1, body.n | 0)) }, () => makeCode()), hashes = await Promise.all(codes.map(sha));
          hashes.forEach((h) => this.shop.addCode(h, body.tokens ?? 0, body.days ?? 0));
          return json(200, { codes });
        }
        if (path.endsWith("/reviews")) return json(200, { waiting: this.store.waiting() });
        if (path.endsWith("/review")) { this.store.judge(body.n | 0, body.ok === true); return json(200, { done: true }); }
        return json(404, { error: "not_found" });
      }
      if (new URL(req.url).pathname.startsWith("/shop/public/")) return await this.open(path.replace("/shop/public/", ""), body, req.headers.get("cf-connecting-ip") || "?", now);
      if (this.slow("a" + id, 60, 60_000)) return json(429, { error: "rate_limited" });
      if (path === "GET /shop/state") {
        const key = this.shop.staleKey(id, now), ok = key ? await this.premiumKey(key) : null;
        if (ok !== null && this.shop.acct(id).pkey === key) this.shop.keyChecked(id, ok, now);
      } else if (path === "POST /shop/play") this.pass.beat(id, body, now);
      else if (path === "POST /shop/buy") this.shop.buy(id, body.item, body.price, now);
      else if (path === "POST /shop/redeem") {
        if (this.slow("r" + id, 10, 3_600_000)) return json(429, { error: "rate_limited" });
        const code = cleanCode(body.code), key = String(body.code ?? "").trim();
        if (code) this.shop.redeem(id, await sha(code), now);
        else if (gumroadKey(body.code)) await this.gumroad(id, gumroadKey(body.code), now);
        else {
          const ok = /^[A-Za-z0-9_-]{8,128}$/.test(key) ? await this.premiumKey(key) : false;
          if (ok === null) return json(503, { error: "server" });
          if (!ok) throw new ShopError("bad_code");
          this.shop.linkKey(id, key, now);
        }
      } else return json(404, { error: "not_found" });
      return json(200, { ...this.shop.state(id, Date.now()), pass: this.pass.state(id, Date.now()) });
    } catch (e) {
      if (e instanceof ShopError) return json(400, { error: e.code });
      console.error(e?.stack || String(e));
      return json(500, { error: "server" });
    }
  }
}
