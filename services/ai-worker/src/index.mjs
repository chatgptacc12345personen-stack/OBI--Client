// OBI AI server as a Cloudflare Worker (free plan). Same API as services/ai-proxy/server.mjs:
//   GET /health, POST /v1/design, POST /v1/plan, POST /v1/picture   (header X-OBI-Client, optional Bearer key;
//   X-OBI-Account and X-OBI-Pay for credits, see billing.mjs)
// The OpenAI key is a Worker secret (OBI_OPENAI_KEY) and never leaves Cloudflare. Limits per player and
// per IP and the daily budget live in one SQLite-backed Durable Object ("Guard").
import { DurableObject } from "cloudflare:workers";
import { CREDITS, KINDS, PAINT_SHARE, checkPicture, pictureAnswer, pictureCostUsd, pictureRequest, PREMIUM, keyLimit, keyWindow, checkDesign, checkPlan, costUsd, designWithLookup, FREE, monthEnd, monthOf, periodEnd, periodOf, planOf, makePrompts, tokenList, maxBody, modelFor, planRequest, researchCostUsd, responseText, validClient } from "../../ai-proxy/core.mjs";
import { FILES } from "./prompts.mjs";
import { Bill } from "./billing.mjs";

const prompts = makePrompts((f) => FILES[f]);
const HOUR = 3_600_000, DAY = 86_400_000;

/** SHA-256 of a premium token, so the counters never hold the token itself. */
async function sha(s) {
  const b = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(s));
  return [...new Uint8Array(b)].slice(0, 16).map((x) => x.toString(16).padStart(2, "0")).join("");
}

const json = (code, obj) =>
  new Response(JSON.stringify(obj), { status: code, headers: { "Content-Type": "application/json; charset=utf-8", "Cache-Control": "no-store" } });

/** Counters and spending, in one place for all players (a few rows; old windows are cleaned up). */
export class Guard extends DurableObject {
  constructor(ctx, env) {
    super(ctx, env);
    this.sql = ctx.storage.sql;
    this.sql.exec("CREATE TABLE IF NOT EXISTS hits (k TEXT, w INTEGER, n INTEGER, PRIMARY KEY (k, w))");
    this.sql.exec("CREATE TABLE IF NOT EXISTS spend (day INTEGER PRIMARY KEY, usd REAL)");
    this.sql.exec("CREATE TABLE IF NOT EXISTS free (k TEXT, p INTEGER, n INTEGER, PRIMARY KEY (k, p))");
  }
  freeUsed(k, p) {
    return this.sql.exec("SELECT n FROM free WHERE k = ? AND p = ?", k, p).toArray()[0]?.n ?? 0;
  }
  /** Free AI requests left for this install in the current period. */
  freeLeft(client, ip) {
    const p = periodOf(Date.now());
    return Math.max(0, Math.min(FREE.requests - this.freeUsed(`c:${client}`, p), FREE.ipRequests - this.freeUsed(`i:${ip}`, p)));
  }
  count(k, w) {
    return this.sql.exec("SELECT n FROM hits WHERE k = ? AND w = ?", k, w).toArray()[0]?.n ?? 0;
  }
  spent(day) {
    return this.sql.exec("SELECT usd FROM spend WHERE day = ?", day).toArray()[0]?.usd ?? 0;
  }
  /** Premium requests left in this key's window (keyed by a hash of the token, never the token). */
  monthLeft(tokenKey, lim) {
    const w = keyWindow(tokenKey, lim, Date.now());
    return Math.max(0, lim.max - this.freeUsed(w.k, w.p));
  }
  /** Checks all limits and counts the request when it may go through. plan: owner | premium (a key) | free | paid (with credits). */
  take(client, ip, plan, limits, tokenKey, lim) {
    const now = Date.now(), h = Math.floor(now / HOUR), d = Math.floor(now / DAY);
    if (this.spent(d) >= limits.dailyUsd) return "budget";
    if (plan === "owner") return "ok";
    const premium = plan === "premium";
    if (premium && this.monthLeft(tokenKey, lim) <= 0) return "month";
    const m = premium || plan === "paid" ? 5 : 1;
    const checks = [
      [`c:${client}`, h, limits.perHour * m], [`c:${client}`, -d, limits.perDay * m],
      [`i:${ip}`, h, limits.ipPerHour * m], [`i:${ip}`, -d, limits.ipPerDay * m],
    ];
    for (const [k, w, max] of checks) if (this.count(k, w) >= max) return "limit";
    if (plan === "free") {
      // a few requests per period, then credits
      const p = Math.floor(now / FREE.periodMs);
      if (this.freeLeft(client, ip) <= 0) return "free";
      for (const k of [`c:${client}`, `i:${ip}`]) this.sql.exec("INSERT INTO free (k, p, n) VALUES (?, ?, 1) ON CONFLICT (k, p) DO UPDATE SET n = n + 1", k, p).toArray();
      if (Math.random() < 0.02) this.sql.exec("DELETE FROM free WHERE p >= 0 AND p < ?", p - 1).toArray();
    } else if (premium) {
      // month windows are stored as negative numbers so they never mix with the free periods
      const w = keyWindow(tokenKey, lim, now);
      this.sql.exec("INSERT INTO free (k, p, n) VALUES (?, ?, 1) ON CONFLICT (k, p) DO UPDATE SET n = n + 1", w.k, w.p).toArray();
    }
    for (const [k, w] of checks) this.sql.exec("INSERT INTO hits (k, w, n) VALUES (?, ?, 1) ON CONFLICT (k, w) DO UPDATE SET n = n + 1", k, w).toArray();
    if (Math.random() < 0.02) this.sql.exec("DELETE FROM hits WHERE (w > 0 AND w < ?) OR (w < 0 AND w > ?)", h - 2, -(d - 1)).toArray();
    return "ok";
  }
  /** A free request did not count after all. */
  giveBack(client, ip) {
    const p = periodOf(Date.now());
    for (const k of [`c:${client}`, `i:${ip}`]) this.sql.exec("UPDATE free SET n = n - 1 WHERE k = ? AND p = ? AND n > 0", k, p).toArray();
  }
  /** Extra monthly weight for a request that needed a web lookup. */
  addMonth(tokenKey, n, lim) {
    const w = keyWindow(tokenKey, lim, Date.now());
    this.sql.exec("INSERT INTO free (k, p, n) VALUES (?, ?, ?) ON CONFLICT (k, p) DO UPDATE SET n = n + ?", w.k, w.p, n, n).toArray();
  }
  add(usd) {
    const d = Math.floor(Date.now() / DAY);
    this.sql.exec("INSERT INTO spend (day, usd) VALUES (?, ?) ON CONFLICT (day) DO UPDATE SET usd = usd + ?", d, usd, usd).toArray();
  }
  /** USD spent today. */
  today() {
    return this.spent(Math.floor(Date.now() / DAY));
  }
  open(dailyUsd) {
    return this.spent(Math.floor(Date.now() / DAY)) < dailyUsd;
  }
}

/** Is this a key from the time of OBI Premium that has not run out? */
async function bought(env, key) {
  try {
    const r = await env.SOCIAL.fetch("https://obi-social/shop/public/key", { method: "POST", body: JSON.stringify({ key }) });
    return r.ok && (await r.json()).premium === true;
  } catch {
    return false;
  }
}

function limitsOf(env) {
  const n = (v, d) => (Number.isFinite(Number(v)) && v !== undefined && v !== "" ? Number(v) : d);
  return {
    perHour: n(env.OBI_AI_PER_HOUR, 30), perDay: n(env.OBI_AI_PER_DAY, 150),
    ipPerHour: n(env.OBI_AI_IP_PER_HOUR, 60), ipPerDay: n(env.OBI_AI_IP_PER_DAY, 400),
    dailyUsd: n(env.OBI_AI_DAILY_USD, 0.5),
    premiumMonth: n(env.OBI_PREMIUM_PER_PERIOD, PREMIUM.monthly),
  };
}

export default {
  // a wish is finished (and paid or given back) even when the launcher does not wait for it
  fetch(req, env, ctx) {
    const done = api.fetch(req, env);
    ctx.waitUntil(done.catch(() => {}));
    return done;
  },
};

const api = {
  async fetch(req, env) {
    const url = new URL(req.url);
    const model = env.OBI_AI_MODEL || "gpt-6-luna";
    const limits = limitsOf(env);
    const guard = env.GUARD.get(env.GUARD.idFromName("global"));
    if (req.method === "GET" && url.pathname === "/health") return json(200, { ok: !!env.OBI_OPENAI_KEY, model, kinds: KINDS, images: true, paints: true, open: await guard.open(limits.dailyUsd) });
    const auth = (req.headers.get("Authorization") || "").replace(/^Bearer /, "");
    // keys with their own limit (key@10/14) live in OBI_LIMITED_TOKENS, so adding one never touches the normal list
    const premiumList = [env.OBI_PREMIUM_TOKENS, env.OBI_LIMITED_TOKENS].filter(Boolean).join(",");
    let plan = planOf(auth, tokenList(premiumList), tokenList(env.OBI_OWNER_TOKENS));
    if (plan === "free" && (/^OBI(-[0-9A-Z]{4}){4}$/i.test(auth) || /^[0-9A-F]{8}(-[0-9A-F]{8}){3}$/i.test(auth)) && (await bought(env, auth))) plan = "premium"; // OBI code or Gumroad key
    const premium = plan !== "free";
    const tokenKey = premium ? await sha(auth) : "";
    // a key can have its own limit (key@10/14 in the list), otherwise the normal one
    const lim = keyLimit(auth, premiumList, limits.premiumMonth);
    const limEnd = () => keyWindow(tokenKey, lim, Date.now()).end;
    const ip = req.headers.get("CF-Connecting-IP") || "?";
    const client = req.headers.get("X-OBI-Client");
    const bill = new Bill({ plan, headers: req.headers, shop: env.CREDITS, take: (p) => guard.take(client, ip, p, limits, tokenKey, lim), giveBack: () => guard.giveBack(client, ip) });
    if (req.method === "GET" && url.pathname === "/v1/quota") {
      if (!validClient(client)) return json(400, { error: "missing client id" });
      const now = Date.now();
      if (plan === "owner") return json(200, { plan, premium, keyRejected: false, left: null, limit: null, free: FREE.requests, resetsAt: null });
      if (premium) return json(200, { plan, premium, keyRejected: false, left: await guard.monthLeft(tokenKey, lim), limit: lim.max, free: FREE.requests, resetsAt: limEnd() });
      return json(200, { plan, premium, keyRejected: !!auth, left: await guard.freeLeft(client, ip), limit: FREE.requests, free: FREE.requests, resetsAt: periodEnd(now), credits: await bill.balance(), prices: CREDITS });
    }
    if (req.method !== "POST" || !["/v1/design", "/v1/plan", "/v1/picture"].includes(url.pathname)) return json(404, { error: "not found" });
    if (!env.OBI_OPENAI_KEY) return json(503, { error: "AI not configured" });
    if (!validClient(client)) return json(400, { error: "missing client id" });
    const max = maxBody(url.pathname);
    if (Number(req.headers.get("Content-Length") || 0) > max) return json(400, { error: "invalid request" });
    let body;
    try {
      const text = await req.text();
      if (text.length > max) return json(400, { error: "invalid request" });
      body = JSON.parse(text || "{}");
    } catch {
      return json(400, { error: "invalid request" });
    }
    const design = url.pathname === "/v1/design";
    const picture = url.pathname === "/v1/picture";
    const bad = design ? checkDesign(body) : picture ? checkPicture(body) : checkPlan(body);
    if (bad) return json(400, { error: bad });
    if (picture && (await guard.today()) >= limits.dailyUsd * PAINT_SHARE) return json(503, { error: "no more pictures today", code: "picture-budget" });
    const verdict = await bill.start(picture);
    if (verdict === "picture-premium" || verdict === "credits-off" || verdict === "credits-needed") return json(402, { error: "this costs credits", code: verdict });
    if (verdict === "down") return json(502, { error: "AI not available right now" });
    if (verdict === "budget") return json(503, { error: "daily AI budget used up, try again tomorrow" });
    if (verdict === "limit") return json(429, { error: "AI limit reached, try again later" });
    if (verdict === "month") return json(429, { error: "premium AI requests used up", code: "month-used", resetsAt: limEnd() });
    if (verdict === "free") return json(402, { error: "free AI requests used up", code: "free-used", resetsAt: periodEnd(Date.now()) });
    const post = async (path, call) => {
      const r = await fetch(`https://api.openai.com/v1/${path}`, {
        method: "POST",
        headers: { "Content-Type": "application/json", Authorization: `Bearer ${env.OBI_OPENAI_KEY}` },
        body: JSON.stringify(call),
      });
      const j = await r.json().catch(() => ({}));
      if (j?.error?.code === "moderation_blocked") throw Object.assign(new Error("blocked"), { blocked: true });
      if (!r.ok) throw new Error(`upstream ${r.status}: ${j?.error?.code || j?.error?.type || "error"}`);
      return j;
    };
    const chat = async (call) => {
      const j = await post("chat/completions", call);
      const usd = costUsd(call.model, j.usage);
      await guard.add(usd);
      return { answer: JSON.parse(j.choices[0].message.content), usd };
    };
    // one web search when the designer does not know how something looks (OBI_AI_WEB=off turns it off)
    const research = async (call) => {
      const j = await post("responses", call);
      const usd = researchCostUsd(call.model, j);
      await guard.add(usd);
      return { text: responseText(j), usd };
    };
    try {
      if (picture) {
        const { path, call } = pictureRequest(body), j = await post(path, call);
        await guard.add(pictureCostUsd(j.usage));
        if (plan === "premium") await guard.addMonth(tokenKey, PREMIUM.pictureWeight - 1, lim);
        await bill.partOf(body.part);
        return json(200, pictureAnswer(j));
      }
      body.paint = design && body.v === 2 && (await bill.allows(CREDITS.picture)); // decided here, never by the launcher
      if (!design) return json(200, (await chat(planRequest(prompts, model, body))).answer);
      // web lookups cost ~3 ct each: never free
      const allowLookup = env.OBI_AI_WEB !== "off" && (await bill.allows(CREDITS.web)) && (await guard.open(limits.dailyUsd));
      // the right model for this area (free requests: the base model); the base model steps in when a strong one fails
      const best = modelFor(body.kind, model, await guard.today(), limits.dailyUsd, env.OBI_AI_STRONG !== "off" && !bill.free, !!body.image);
      const build = (m) => designWithLookup(prompts, m, body, { chat, research, allowLookup, searchModel: model });
      const { answer } = await build(best).catch((e) => {
        if (best === model) throw e;
        console.error("strong model failed:", e.message);
        return build(model);
      });
      if (answer.looked && plan === "premium") await guard.addMonth(tokenKey, PREMIUM.lookupWeight - 1, lim);
      if (answer.looked && !answer.redraw) await bill.looked(); // the picture that follows has its own price
      return json(200, bill.ref ? { ...answer, part: bill.ref } : answer);
    } catch (e) {
      await bill.failed().catch((x) => console.error("credits not given back:", x.message));
      if (e.blocked) return json(422, { error: "this picture is not possible", code: "picture-blocked" });
      console.error("AI error:", e.message);
      return json(502, { error: "AI not available right now" });
    }
  },
};
