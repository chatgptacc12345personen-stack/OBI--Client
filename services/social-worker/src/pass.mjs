// The OBI Pass, without any network: tested by tests/pass.test.ts. A season lasts 30 days. Playing and a few tasks give
// points, every 100 points are a level, and a level gives a few credits. The game reports every five minutes of play;
// only what can be true by the clock counts. All 30 levels give 150 credits (as the website says), enough
// for most of the wardrobe's smaller things (scripts/shop-credits.mjs).
const DAY = 86_400_000, START = Date.UTC(2026, 11, 11), LENGTH = 30 * DAY;
const PER = 100, STEP = 5, CAP = 120;
export const REWARDS = Array.from({ length: 30 }, (_, i) => (i === 29 ? 28 : i % 5 === 4 ? 10 : 3));
/** k: what counts, of: how much of it, xp: the points for it. d… starts anew every day, w… every week (Monday, UTC). */
export const TASKS = [
  { k: "dplay", of: 30, xp: 20 },
  { k: "dwear", of: 10, xp: 10 },
  { k: "wdays", of: 4, xp: 60 },
  { k: "wplay", of: 300, xp: 100 },
  { k: "wparty", of: 30, xp: 60 },
];
const MAX = REWARDS.length * PER;

export class Pass {
  /** pay(id, tokens, ref, now): puts credits on an account, once per ref. */
  constructor(sql, pay) {
    this.sql = sql;
    this.pay = pay;
    for (const q of [
      "CREATE TABLE IF NOT EXISTS pass (id TEXT, season INTEGER, xp INTEGER NOT NULL DEFAULT 0, PRIMARY KEY (id, season))",
      "CREATE TABLE IF NOT EXISTS passbeat (id TEXT PRIMARY KEY, at INTEGER)",
      "CREATE TABLE IF NOT EXISTS passday (id TEXT, day INTEGER, play INTEGER NOT NULL DEFAULT 0, wear INTEGER NOT NULL DEFAULT 0, party INTEGER NOT NULL DEFAULT 0, PRIMARY KEY (id, day))",
      "CREATE TABLE IF NOT EXISTS passdone (id TEXT, task TEXT, day INTEGER, PRIMARY KEY (id, task))",
    ]) sql.exec(q);
  }
  all(q, ...a) { return this.sql.exec(q, ...a).toArray(); }

  season(now) { return Math.max(0, Math.floor((now - START) / LENGTH)); }
  xp(id, season) { return this.all("SELECT xp FROM pass WHERE id = ? AND season = ?", id, season)[0]?.xp ?? 0; }

  /** How far this player is with every task. */
  progress(id, now) {
    const day = Math.floor(now / DAY), monday = day - ((day + 3) % 7);
    const week = this.all("SELECT * FROM passday WHERE id = ? AND day >= ?", id, monday), today = week.find((r) => r.day === day);
    const sum = (f) => week.reduce((s, r) => s + f(r), 0);
    const n = { dplay: today?.play ?? 0, dwear: today?.wear ?? 0, wdays: sum((r) => (r.play >= 10 ? 1 : 0)), wplay: sum((r) => r.play), wparty: sum((r) => r.party) };
    return { today: n.dplay, tasks: TASKS.map((t) => ({ ...t, n: Math.min(t.of, n[t.k]) })), ref: (t) => t.k + ":" + (t.k[0] === "d" ? day : monday) };
  }

  state(id, now) {
    const season = this.season(now), xp = this.xp(id, season), p = this.progress(id, now);
    return { season: season + 1, ends: START + (season + 1) * LENGTH, xp, per: PER, rewards: REWARDS, today: p.today, cap: CAP, tasks: p.tasks };
  }

  add(id, xp, now) {
    const season = this.season(now), before = this.xp(id, season), after = Math.min(MAX, before + xp);
    this.sql.exec("INSERT INTO pass VALUES (?, ?, ?) ON CONFLICT (id, season) DO UPDATE SET xp = excluded.xp", id, season, after);
    for (let l = Math.floor(before / PER); l < Math.floor(after / PER); l++) this.pay(id, REWARDS[l], `pass:${season}:${l + 1}:${id}`, now);
  }

  /** The game says: five more minutes were played. Counts only when five minutes have passed since the last time. */
  beat(id, { wear, party }, now) {
    const last = this.all("SELECT at FROM passbeat WHERE id = ?", id)[0]?.at ?? 0;
    if (now - last < STEP * 60_000 - 20_000) return;
    this.sql.exec("INSERT OR REPLACE INTO passbeat VALUES (?, ?)", id, now);
    const day = Math.floor(now / DAY), was = this.all("SELECT play FROM passday WHERE id = ? AND day = ?", id, day)[0]?.play ?? 0;
    this.sql.exec("INSERT INTO passday VALUES (?, ?, ?, ?, ?) ON CONFLICT (id, day) DO UPDATE SET play = play + excluded.play, wear = wear + excluded.wear, party = party + excluded.party",
      id, day, STEP, wear === true ? STEP : 0, party === true ? STEP : 0);
    let xp = was < CAP ? STEP : 0;
    const p = this.progress(id, now);
    for (const t of p.tasks) {
      if (t.n < t.of || this.all("SELECT 1 FROM passdone WHERE id = ? AND task = ?", id, p.ref(t)).length) continue;
      this.sql.exec("INSERT INTO passdone VALUES (?, ?, ?)", id, p.ref(t), day);
      xp += t.xp;
    }
    if (xp) this.add(id, xp, now);
    if (!was) for (const tab of ["passday", "passdone"]) this.sql.exec(`DELETE FROM ${tab} WHERE id = ? AND day < ?`, id, day - 14);
  }
}
