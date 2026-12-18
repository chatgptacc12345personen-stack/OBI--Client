// Pure moderation helpers for the OBI community server (no I/O, unit-tested).

const LEET = { 0: "o", 1: "i", 3: "e", 4: "a", 5: "s", 7: "t", 8: "b", "@": "a", $: "s", "!": "i", "€": "e" };

/** Lowercase, strip accents, map leetspeak and collapse repeated letters. */
export function normalizeWord(word) {
  const trimmed = word.replace(/^[^\p{L}\p{N}@$€]+|[^\p{L}\p{N}@$€]+$/gu, "");
  return [...trimmed.toLowerCase().normalize("NFKD").replace(/[̀-ͯ]/g, "").replace(/ß/g, "ss")]
    .map((c) => LEET[c] ?? c)
    .join("")
    .replace(/[^a-z0-9äöü]/g, "")
    .replace(/(.)\1+/g, "$1");
}

/**
 * Tokens of a message for filtering. Single characters separated by spaces,
 * dots or dashes ("h u r e", "h.u.r.e") are joined so spacing tricks fail.
 */
export function tokens(text) {
  const raw = text.split(/\s+/).filter(Boolean);
  const out = [];
  let run = "";
  const flush = () => {
    if (run.length > 1) out.push(run);
    run = "";
  };
  for (const part of raw) {
    const n = normalizeWord(part);
    const spaced = part.replace(/[._\-*]/g, " ").trim().split(/\s+/);
    if (spaced.length > 1 && spaced.every((s) => normalizeWord(s).length <= 1)) {
      run += spaced.map(normalizeWord).join("");
      continue;
    }
    if (n.length === 1) {
      run += n;
      continue;
    }
    flush();
    if (n) out.push(n);
  }
  flush();
  return out;
}

const SLUR_STEMS = ["nige", "niga", "nigr", "nigu", "neger", "negr"];

const LINK = /(https?:\/\/|www\.|\b[a-z0-9-]+\.(com|de|net|org|gg|io|xyz|ru|tk|ly|me)\b|discord\.gg)/i;

/** Remove control characters, trim, limit blank lines. */
export function cleanText(text) {
  return String(text ?? "")
    .replace(/\r\n?/g, "\n")
    .replace(/[\u0000-\u0009\u000b-\u001f\u007f​-‏‪-‮⁦-⁩]/g, "")
    .replace(/\n{3,}/g, "\n\n")
    .trim();
}

/**
 * Check a message against the server rules.
 * Returns { ok: true, text } or { ok: false, reason } where reason is a stable code.
 */
export function checkMessage(text, rules) {
  const t = cleanText(text);
  if (!t) return { ok: false, reason: "empty" };
  if ([...t].length > rules.maxLength) return { ok: false, reason: "too_long" };
  if (t.split("\n").length > rules.maxLines) return { ok: false, reason: "too_many_lines" };
  if (!rules.allowLinks && LINK.test(t)) return { ok: false, reason: "link" };
  const letters = t.replace(/[^A-Za-zÄÖÜäöü]/g, "");
  if (letters.length >= 12 && letters.replace(/[^A-ZÄÖÜ]/g, "").length / letters.length > 0.7)
    return { ok: false, reason: "caps" };
  if (/(.)\1{9,}/u.test(t)) return { ok: false, reason: "spam" };
  const blocked = new Set(rules.blockedWords.map(normalizeWord).filter(Boolean));
  const words = tokens(t);
  const joined = words.join("");
  for (const w of words) if (blocked.has(w)) return { ok: false, reason: "blocked_word" };
  // Slur stems with endings or shortened ("nigg", "n1gga", "niggas"), not "Nigeria" or "night".
  for (const w of words.map((x) => x.replace(/(.)\1+/g, "$1"))) if ((w === "nig" || SLUR_STEMS.some((s) => w.startsWith(s))) && !w.startsWith("nigeria")) return { ok: false, reason: "blocked_word" };
  // Longer blocked words are also caught inside other words ("duhurensohn").
  for (const b of blocked) if (b.length >= 6 && joined.includes(b)) return { ok: false, reason: "blocked_word" };
  return { ok: true, text: t };
}

/** Minecraft-like display name: 3–16 letters, digits or underscore. */
export const validName = (name) => typeof name === "string" && /^[A-Za-z0-9_]{3,16}$/.test(name);

/** Sliding-window rate limiter keyed by user or IP. */
export class RateLimiter {
  constructor(limit, windowMs, now = () => Date.now()) {
    this.limit = limit;
    this.windowMs = windowMs;
    this.now = now;
    this.hits = new Map();
  }
  /** Returns 0 when allowed, otherwise milliseconds until the next allowed call. */
  take(key) {
    const now = this.now();
    const list = (this.hits.get(key) || []).filter((t) => now - t < this.windowMs);
    if (list.length >= this.limit) {
      this.hits.set(key, list);
      return list[0] + this.windowMs - now;
    }
    list.push(now);
    this.hits.set(key, list);
    if (this.hits.size > 10000) for (const [k, v] of this.hits) if (!v.some((t) => now - t < this.windowMs)) this.hits.delete(k);
    return 0;
  }
}
