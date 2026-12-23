#!/usr/bin/env node
// OBI AI server: holds the OpenAI key and answers the launcher's Studio AI requests, so players use the
// AI without ever seeing the key. Only fixed OBI tasks (design / plan) with OBI's own prompts are
// possible, never free prompts. Limits per player and per IP, keys with higher limits, and a
// daily spending cap. For the own PC: credits exist only in the Cloudflare Worker (services/ai-worker). No dependencies; Node.js >= 20. See README.md.
import http from "node:http";
import { Budget, KINDS, PAINT_SHARE, checkPicture, pictureAnswer, pictureCostUsd, pictureRequest, Limiter, maxBody, checkDesign, checkPlan, costUsd, designRequest, designWithLookup, FREE, loadPrompts, monthEnd, periodEnd, planOf, PREMIUM as PREMIUM_PLAN, Quota, modelFor, tokenList, planRequest, researchCostUsd, responseText, validClient } from "./lib.mjs";

const env = process.env;
const KEY = env.OBI_OPENAI_KEY || env.OPENAI_API_KEY || "";
const MODEL = env.OBI_AI_MODEL || "gpt-6-luna";
const HOST = env.OBI_AI_HOST || "127.0.0.1";
const PORT = Number(env.OBI_AI_PORT || 8788);
const PREMIUM = new Set((env.OBI_PREMIUM_TOKENS || "").split(",").map((s) => s.trim()).filter(Boolean));
const perClient = new Limiter(Number(env.OBI_AI_PER_HOUR || 30), Number(env.OBI_AI_PER_DAY || 150));
const perIp = new Limiter(Number(env.OBI_AI_IP_PER_HOUR || 60), Number(env.OBI_AI_IP_PER_DAY || 400));
const budget = new Budget(Number(env.OBI_AI_DAILY_USD || 0.5));
const prompts = loadPrompts();
const stats = { requests: 0, refused: 0, usd: 0 };

if (!KEY) {
  console.error("OBI_OPENAI_KEY is not set. The key stays on this server only.");
  process.exit(1);
}

function send(res, code, obj) {
  res.writeHead(code, { "Content-Type": "application/json; charset=utf-8", "Cache-Control": "no-store" });
  res.end(JSON.stringify(obj));
}

function readBody(req, max) {
  return new Promise((ok, fail) => {
    let size = 0;
    const parts = [];
    req.on("data", (c) => {
      size += c.length;
      if (size > max) { fail(new Error("too large")); req.destroy(); return; }
      parts.push(c);
    });
    req.on("end", () => { try { ok(JSON.parse(Buffer.concat(parts).toString("utf8") || "{}")); } catch { fail(new Error("bad json")); } });
    req.on("error", fail);
  });
}

async function openai(body) {
  const r = await fetch("https://api.openai.com/v1/chat/completions", {
    method: "POST",
    headers: { "Content-Type": "application/json", Authorization: `Bearer ${KEY}` },
    body: JSON.stringify(body),
    signal: AbortSignal.timeout(60_000),
  });
  const j = await r.json().catch(() => ({}));
  if (!r.ok) throw new Error(`upstream ${r.status}: ${j?.error?.code || j?.error?.type || "error"}`);
  const usd = costUsd(body.model, j.usage);
  budget.add(usd);
  stats.usd += usd;
  const content = j.choices?.[0]?.message?.content;
  return JSON.parse(content);
}

/** Changes a picture or paints a new one. */
async function paint(body) {
  const { path, call } = pictureRequest(body);
  const r = await fetch(`https://api.openai.com/v1/${path}`, {
    method: "POST",
    headers: { "Content-Type": "application/json", Authorization: `Bearer ${KEY}` },
    body: JSON.stringify(call),
    signal: AbortSignal.timeout(90_000),
  });
  const j = await r.json().catch(() => ({}));
  if (j?.error?.code === "moderation_blocked") throw Object.assign(new Error("blocked"), { blocked: true });
  if (!r.ok) throw new Error(`upstream ${r.status}: ${j?.error?.code || j?.error?.type || "error"}`);
  const usd = pictureCostUsd(j.usage);
  budget.add(usd);
  stats.usd += usd;
  return pictureAnswer(j);
}

/** One web search over the Responses API (only when the designer asks for a lookup). */
async function research(body) {
  const r = await fetch("https://api.openai.com/v1/responses", {
    method: "POST",
    headers: { "Content-Type": "application/json", Authorization: `Bearer ${KEY}` },
    body: JSON.stringify(body),
    signal: AbortSignal.timeout(60_000),
  });
  const j = await r.json().catch(() => ({}));
  if (!r.ok) throw new Error(`upstream ${r.status}: ${j?.error?.code || j?.error?.type || "error"}`);
  const usd = researchCostUsd(body.model, j);
  budget.add(usd);
  stats.usd += usd;
  return { text: responseText(j), usd: 0 };
}

const freeClient = new Quota(FREE.requests, FREE.periodMs), freeIp = new Quota(FREE.ipRequests, FREE.periodMs);
const OWNER = tokenList(env.OBI_OWNER_TOKENS), PREMIUM_LIST = [...PREMIUM];
const premiumMonth = new Quota(Number(env.OBI_PREMIUM_PER_PERIOD || PREMIUM_PLAN.monthly), PREMIUM_PLAN.periodMs);
const planFor = (auth) => planOf(auth, PREMIUM_LIST, OWNER);

const server = http.createServer(async (req, res) => {
  const url = new URL(req.url, "http://x");
  if (req.method === "GET" && url.pathname === "/v1/quota") {
    const c = req.headers["x-obi-client"], auth = (req.headers.authorization || "").replace(/^Bearer /, "");
    if (!validClient(c)) return send(res, 400, { error: "missing client id" });
    const plan = planFor(auth), ipq = (env.OBI_AI_TRUST_PROXY ? String(req.headers["x-forwarded-for"] || "").split(",")[0].trim() : "") || req.socket.remoteAddress || "?";
    const now = Date.now();
    if (plan === "owner") return send(res, 200, { plan, premium: true, keyRejected: false, left: null, limit: null, free: FREE.requests, resetsAt: null });
    if (plan === "premium") return send(res, 200, { plan, premium: true, keyRejected: false, left: premiumMonth.left(auth), limit: premiumMonth.max, free: FREE.requests, resetsAt: monthEnd(now) });
    return send(res, 200, { plan, premium: false, keyRejected: !!auth, left: Math.min(freeClient.left(c), freeIp.left(ipq)), limit: FREE.requests, free: FREE.requests, resetsAt: periodEnd(now) });
  }
  if (req.method === "GET" && url.pathname === "/health") return send(res, 200, { ok: true, model: MODEL, kinds: KINDS, images: true, paints: true, open: budget.open() });
  if (req.method !== "POST" || !["/v1/design", "/v1/plan", "/v1/picture"].includes(url.pathname)) return send(res, 404, { error: "not found" });
  const client = req.headers["x-obi-client"];
  if (!validClient(client)) return send(res, 400, { error: "missing client id" });
  const auth = (req.headers.authorization || "").replace(/^Bearer /, "");
  const plan = planFor(auth), premium = plan !== "free";
  const ip = (env.OBI_AI_TRUST_PROXY ? String(req.headers["x-forwarded-for"] || "").split(",")[0].trim() : "") || req.socket.remoteAddress || "?";
  let body;
  try { body = await readBody(req, maxBody(url.pathname)); } catch { return send(res, 400, { error: "invalid request" }); }
  const design = url.pathname === "/v1/design";
  const picture = url.pathname === "/v1/picture";
  const bad = design ? checkDesign(body) : picture ? checkPicture(body) : checkPlan(body);
  if (bad) return send(res, 400, { error: bad });
  if (picture && !premium) return send(res, 402, { error: "pictures need premium", code: "picture-premium" });
  if (picture && (budget.roll(), budget.spent >= budget.daily * PAINT_SHARE)) return send(res, 503, { error: "no more pictures today", code: "picture-budget" });
  if (!budget.open()) { stats.refused++; return send(res, 503, { error: "daily AI budget used up, try again tomorrow" }); }
  const mult = premium ? 5 : 1;
  if (plan === "premium" && premiumMonth.left(auth) <= 0) { stats.refused++; return send(res, 429, { error: "premium AI requests used up", code: "month-used", resetsAt: monthEnd(Date.now()) }); }
  if (plan !== "owner" && (!perClient.take(client, mult) || !perIp.take(ip, mult))) { stats.refused++; return send(res, 429, { error: "AI limit reached, try again later" }); }
  if (!premium) {
    if (freeClient.left(client) <= 0 || freeIp.left(ip) <= 0) { stats.refused++; return send(res, 402, { error: "free AI requests used up", code: "free-used", resetsAt: periodEnd(Date.now()) }); }
    freeClient.take(client); freeIp.take(ip);
  } else if (plan === "premium") premiumMonth.take(auth);
  stats.requests++;
  try {
    if (picture) {
      const out = await paint(body);
      if (plan === "premium") for (let i = 1; i < PREMIUM_PLAN.pictureWeight; i++) premiumMonth.take(auth);
      return send(res, 200, out);
    }
    body.paint = premium && body.v === 2; // decided here, never by the launcher
    const best = modelFor(body.kind, MODEL, budget.spent, budget.daily, env.OBI_AI_STRONG !== "off" && premium, !!body.image);
    const build = (m) => designWithLookup(prompts, m, body, { chat: async (b) => ({ answer: await openai(b), usd: 0 }), research, searchModel: MODEL, allowLookup: premium && env.OBI_AI_WEB !== "off" && budget.open() });
    const out = design
      ? (await build(best).catch((e) => { if (best === MODEL) throw e; console.error("strong model failed:", e.message); return build(MODEL); })).answer
      : await openai(planRequest(prompts, MODEL, body));
    if (out?.looked && plan === "premium") for (let i = 1; i < PREMIUM_PLAN.lookupWeight; i++) premiumMonth.take(auth);
    send(res, 200, out);
  } catch (e) {
    if (e.blocked) return send(res, 422, { error: "this picture is not possible", code: "picture-blocked" });
    console.error(new Date().toISOString(), "AI error:", e.message);
    send(res, 502, { error: "AI not available right now" });
  }
});

server.listen(PORT, HOST, () => console.log(`OBI AI server on http://${HOST}:${PORT} · model ${MODEL} · budget ${budget.daily} USD/day`));
setInterval(() => console.log(new Date().toISOString(), `requests ${stats.requests} · refused ${stats.refused} · spent ${stats.usd.toFixed(4)} USD`), 3_600_000).unref();
