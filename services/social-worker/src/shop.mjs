// Credits ("tokens" in the code) and bought cosmetics, without any network: tested by tests/shop.test.ts, run by the Shop object.
// sql: exec(query, ...values).toArray(), as in a Durable Object. Every change is one synchronous step, so a double
// click or a message that arrives twice can never charge or give something twice.
// OBI Premium is no longer sold (2026-12-22). Days somebody already has still count until they are over: the things that
// belonged to Premium ("p" in the price list) are his for that time. For everybody they cost credits like all others.
const DAY = 86_400_000;

export class ShopError extends Error {
  constructor(code) { super(code); this.code = code; }
}
const need = (ok, code) => { if (!ok) throw new ShopError(code); };

// no letters that look alike: OBI-XXXX-XXXX-XXXX-XXXX (80 bits)
const ABC = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
export function makeCode(bytes = crypto.getRandomValues(new Uint8Array(16))) {
  const s = [...bytes].map((b) => ABC[b & 31]).join("");
  return "OBI-" + s.match(/.{4}/g).join("-");
}
/** A Gumroad license key as somebody types it (XXXXXXXX-XXXXXXXX-XXXXXXXX-XXXXXXXX), or "" when it is none. */
export function gumroadKey(s) {
  const c = String(s ?? "").toUpperCase().replace(/[^0-9A-Z]/g, "");
  return c.length === 32 && /^[0-9A-F]+$/.test(c) ? c.match(/.{8}/g).join("-") : "";
}
/** Our Gumroad products from the variable GUMROAD_PRODUCTS: [{"id": "<product id>", "tokens": 500, "days": 0}, …]. */
export function gumroadProducts(text) {
  try {
    const list = JSON.parse(text || "[]");
    return Array.isArray(list) ? list.filter((p) => typeof p?.id === "string" && p.id && Number.isSafeInteger(p.tokens) && Number.isSafeInteger(p.days) && p.tokens >= 0 && p.days >= 0 && p.tokens + p.days > 0) : [];
  } catch {
    return [];
  }
}
/** What a Gumroad verify answer gives: {tokens, days}, or null (not ours, refunded, charged back, disputed, failed). */
export function gumroadGrant(answer, products) {
  const p = answer?.purchase;
  if (answer?.success !== true || !p || p.refunded || p.chargebacked || p.disputed) return null;
  const hit = products.find((x) => x.id === p.product_id);
  return hit ? { tokens: hit.tokens, days: hit.days } : null;
}

/** A code as somebody types it, or "" when it is none. */
export function cleanCode(s) {
  const c = String(s ?? "").toUpperCase().replace(/[^A-Z0-9]/g, "").replace(/^OBI/, "");
  return c.length === 16 && [...c].every((x) => ABC.includes(x)) ? "OBI-" + c.match(/.{4}/g).join("-") : "";
}

export class Shop {
  constructor(sql, catalog) {
    this.sql = sql;
    this.cat = catalog;
    for (const q of [
      "CREATE TABLE IF NOT EXISTS acct (id TEXT PRIMARY KEY, tokens INTEGER NOT NULL DEFAULT 0, until INTEGER NOT NULL DEFAULT 0, pkey TEXT UNIQUE, checked INTEGER NOT NULL DEFAULT 0, keyok INTEGER NOT NULL DEFAULT 0)",
      "CREATE TABLE IF NOT EXISTS owned (id TEXT, item TEXT, PRIMARY KEY (id, item))",
      // everything that ever changed an account; ref makes sure that one payment or code counts once
      "CREATE TABLE IF NOT EXISTS ledger (n INTEGER PRIMARY KEY AUTOINCREMENT, id TEXT, at INTEGER, tokens INTEGER, days INTEGER, what TEXT, ref TEXT UNIQUE)",
      "CREATE TABLE IF NOT EXISTS code (hash TEXT PRIMARY KEY, tokens INTEGER, days INTEGER, usedby TEXT)",
    ]) sql.exec(q);
  }
  all(q, ...a) { return this.sql.exec(q, ...a).toArray(); }

  acct(id) {
    return this.all("SELECT * FROM acct WHERE id = ?", id)[0] ?? { id, tokens: 0, until: 0, pkey: null, checked: 0, keyok: 0 };
  }
  premium(id, now) {
    const a = this.acct(id);
    return a.until > now || (!!a.pkey && !!a.keyok);
  }
  owned(id) { return this.all("SELECT item FROM owned WHERE id = ?", id).map((r) => r.item); }

  /** premium and until are for launchers up to 1.0.5; newer ones only look at the credits and what is his. */
  state(id, now) {
    const a = this.acct(id), premium = this.premium(id, now), owned = this.owned(id);
    if (premium) for (const [k, v] of Object.entries(this.cat.items)) if (v[0] === "p" && !owned.includes(k)) owned.push(k);
    return { tokens: a.tokens, premium, until: a.until > now ? a.until : 0, owned };
  }

  /** What buying this costs this player right now, and what he gets. */
  offer(id, item, now) {
    const { items, sets, bundle, bundleMin = 0, bundleMax = Infinity } = this.cat, has = new Set(this.owned(id)), prem = this.premium(id, now);
    const pieces = Object.hasOwn(sets, item) ? sets[item] : Object.hasOwn(items, item) ? [item] : null;
    need(pieces, "not_found");
    const get = pieces.filter((p) => !has.has(p) && items[p][0] !== "f" && !(prem && items[p][0] === "p"));
    const sum = get.reduce((s, p) => s + Number(items[p].slice(1)), 0);
    return { get, price: pieces[0] === item ? sum : Math.min(sum, bundleMax, Math.max(bundleMin, Math.ceil((sum * bundle) / 1000) * 10)) };
  }

  /** price: what the player was shown. When it costs less by now (older game versions carry an older list), he pays less. */
  buy(id, item, price, now) {
    const o = this.offer(id, String(item), now);
    if (!o.get.length) return; // has it already
    need(Number.isSafeInteger(price) && price >= o.price, "price_changed");
    need(this.acct(id).tokens >= o.price, "too_few");
    this.log(id, -o.price, 0, "buy " + item, null, now);
    for (const p of o.get) this.sql.exec("INSERT OR IGNORE INTO owned VALUES (?, ?)", id, p);
  }

  /** Changes an account and writes it down. False when this ref was there before. */
  log(id, tokens, days, what, ref, now) {
    if (ref && this.all("SELECT 1 FROM ledger WHERE ref = ?", ref).length) return false;
    this.sql.exec("INSERT INTO ledger (id, at, tokens, days, what, ref) VALUES (?, ?, ?, ?, ?, ?)", id, now, tokens, days, what, ref);
    this.sql.exec("INSERT OR IGNORE INTO acct (id) VALUES (?)", id);
    const until = days ? Math.max(this.acct(id).until, now) + days * DAY : this.acct(id).until;
    this.sql.exec("UPDATE acct SET tokens = tokens + ?, until = ? WHERE id = ?", tokens, until, id);
    return true;
  }

  /** The AI Studio takes credits for a request before it does it. ref makes sure that one request is paid once. */
  spend(id, tokens, ref, now) {
    need(Number.isSafeInteger(tokens) && tokens > 0 && tokens <= 1000 && /^ai:[0-9a-f-]{36}$/.test(ref), "bad_request");
    need(this.acct(id).tokens >= tokens, "too_few");
    return this.log(id, -tokens, 0, "ai", ref, now);
  }
  /** Gives this player credits of such a request back, all or a part of them, once. */
  back(id, ref, tokens, now) {
    const r = this.all("SELECT id, tokens FROM ledger WHERE ref = ? AND what = 'ai'", ref)[0];
    need(r?.id === id && Number.isSafeInteger(tokens) && tokens > 0 && tokens <= -r.tokens, "bad_request");
    return this.log(id, tokens, 0, "ai back", "back:" + ref, now);
  }

  /** Payments and corrections by the OBI team. A refund may leave fewer than 0 tokens, so spent money does not come back twice. */
  grant(id, tokens, days, ref, now) {
    need(/^[0-9a-f]{32}$/.test(id) && Number.isSafeInteger(tokens) && Number.isSafeInteger(days) && Math.abs(tokens) <= 100_000 && Math.abs(days) <= 400, "bad_request");
    need(typeof ref === "string" && ref.length > 3 && ref.length < 100, "bad_request");
    return this.log(id, tokens, days, "grant", ref, now);
  }

  addCode(hash, tokens, days) {
    need(Number.isSafeInteger(tokens) && Number.isSafeInteger(days) && tokens >= 0 && days >= 0 && tokens + days > 0 && tokens <= 20_000 && days <= 400, "bad_request");
    this.sql.exec("INSERT INTO code VALUES (?, ?, ?, NULL)", hash, tokens, days);
  }
  hasCode(hash) { return this.all("SELECT hash FROM code WHERE hash = ?", hash).length > 0; }
  redeem(id, hash, now) {
    const c = this.all("SELECT * FROM code WHERE hash = ?", hash)[0];
    need(c, "bad_code");
    need(!c.usedby, "used_code");
    this.sql.exec("UPDATE code SET usedby = ? WHERE hash = ?", id, hash);
    this.log(id, c.tokens, c.days, "code", "code:" + hash, now);
  }

  /** Is this a redeemed code from the time of OBI Premium that has not run out? (The AI server asks: such keys still work there.) */
  codePremium(hash, now) {
    const c = this.all("SELECT * FROM code WHERE hash = ?", hash)[0];
    return !!c?.usedby && c.days > 0 && this.acct(c.usedby).until > now;
  }

  /** The Premium key of the launcher also counts here, for one Minecraft account at a time. */
  linkKey(id, key, now) {
    this.sql.exec("UPDATE acct SET pkey = NULL, keyok = 0 WHERE pkey = ?", key);
    this.sql.exec("INSERT OR IGNORE INTO acct (id) VALUES (?)", id);
    this.sql.exec("UPDATE acct SET pkey = ?, keyok = 1, checked = ? WHERE id = ?", key, now, id);
  }
  /** The key to ask the AI server about again (once a day), or "". */
  staleKey(id, now) {
    const a = this.acct(id);
    return a.pkey && now - a.checked > DAY ? a.pkey : "";
  }
  keyChecked(id, ok, now) { this.sql.exec("UPDATE acct SET keyok = ?, checked = ? WHERE id = ?", ok ? 1 : 0, now, id); }
}
