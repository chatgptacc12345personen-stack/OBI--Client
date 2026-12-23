// Numbers for the private overview page (/zahlen): players, downloads, sales. Only sums per day leave the server,
// never a name, a Minecraft id, a key or an order number. sql is the one of the Hub or of the Shop.
const DAY = 86_400_000;
/** Days count in German winter time. */
export const dayOf = (ms) => Math.floor((ms + 3_600_000) / DAY);
export const RANGE = 90;

export class Tally {
  constructor(sql) {
    this.sql = sql;
    sql.exec("CREATE TABLE IF NOT EXISTS tally (day INTEGER, k TEXT, n INTEGER, PRIMARY KEY (day, k))");
    // the last day a player was here, so that everybody counts once a day
    sql.exec("CREATE TABLE IF NOT EXISTS active (id TEXT PRIMARY KEY, day INTEGER)");
  }
  all(q, ...a) { return this.sql.exec(q, ...a).toArray(); }
  add(k, now) { this.sql.exec("INSERT INTO tally VALUES (?, ?, 1) ON CONFLICT (day, k) DO UPDATE SET n = n + 1", dayOf(now), k); }
  /** A player is here. known: the server had seen him before this table existed. */
  here(id, now, known) {
    const was = this.all("SELECT day FROM active WHERE id = ?", id)[0]?.day, day = dayOf(now);
    if (was === day) return;
    this.sql.exec("INSERT OR REPLACE INTO active VALUES (?, ?)", id, day);
    this.add("active", now);
    if (was === undefined && !known) this.add("new", now);
  }
  days(k, now) { return Object.fromEntries(this.all("SELECT day, n FROM tally WHERE k = ? AND day > ?", k, dayOf(now) - RANGE).map((r) => [r.day, r.n])); }
  total(k) { return this.all("SELECT SUM(n) AS n FROM tally WHERE k = ?", k)[0].n ?? 0; }
  since() { return this.all("SELECT MIN(day) AS d FROM tally")[0].d; }
  activeIn(days, now) { return this.all("SELECT COUNT(*) AS n FROM active WHERE day > ?", dayOf(now) - days)[0].n; }
}

/** Sales. Payments in Stripe's test mode are no money and stay apart. */
export function sales(sql, now) {
  const all = (q, ...a) => sql.exec(q, ...a).toArray(), test = (r) => r.id.startsWith("cs_test_");
  const paid = all("SELECT id, what, cents, at FROM pay WHERE code IS NOT NULL ORDER BY at DESC"), live = paid.filter((r) => !test(r));
  const days = {}, what = {};
  for (const r of live) {
    const d = (days[dayOf(r.at)] ??= { cents: 0, n: 0 }), w = (what[r.what] ??= { cents: 0, n: 0 });
    for (const x of [d, w]) { x.cents += r.cents; x.n++; }
  }
  const played = Object.fromEntries(all("SELECT day, COUNT(*) AS n FROM passday WHERE day > ? GROUP BY day", dayOf(now) - RANGE).map((r) => [r.day, r.n]));
  const review = all("SELECT COUNT(*) AS n, AVG(stars) AS stars FROM review WHERE ok = 1")[0];
  return {
    cents: live.reduce((s, r) => s + r.cents, 0), n: live.length, tests: paid.length - live.length, days, what,
    last: paid.slice(0, 8).map((r) => ({ at: r.at, what: r.what, cents: r.cents, test: test(r) })),
    premium: all("SELECT COUNT(*) AS n FROM acct WHERE until > ? OR (pkey IS NOT NULL AND keyok = 1)", now)[0].n,
    // without refunds of payments; what the AI Studio gave back counts against it
    spent: -(all("SELECT SUM(tokens) AS n FROM ledger WHERE what LIKE 'buy %' OR what IN ('ai', 'ai back')")[0].n ?? 0),
    played, reviews: { n: review.n, stars: review.stars ?? 0 },
  };
}