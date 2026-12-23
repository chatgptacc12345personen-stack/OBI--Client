import { DatabaseSync } from "node:sqlite";
import { describe, expect, it } from "vitest";
// @ts-expect-error plain JS module
import { Tally, dayOf, sales } from "../services/social-worker/src/stats.mjs";
// @ts-expect-error plain JS module
import { PAGE } from "../services/social-worker/src/stats-page.mjs";

const open = () => { const db = new DatabaseSync(":memory:"); return { exec: (q: string, ...a: any[]) => { const s = db.prepare(q); const rows = /^\s*SELECT/i.test(q) ? s.all(...a) : (s.run(...a), []); return { toArray: () => rows as any[] }; } }; };
const NOW = Date.UTC(2026, 11, 15, 12), DAY = 86_400_000;

describe("private overview", () => {
  it("counts every player once a day and new ones once", () => {
    const t = new Tally(open());
    t.here("a", NOW, false); t.here("a", NOW + 1000, false); t.here("b", NOW, true); t.here("a", NOW + DAY, false);
    expect(t.days("active", NOW)).toEqual({ [dayOf(NOW)]: 2, [dayOf(NOW) + 1]: 1 });
    expect(t.total("new")).toBe(1);
  });
  it("counts only paid live orders as money and gives away no key", () => {
    const sql = open();
    for (const q of ["CREATE TABLE pay (id TEXT, claim TEXT, what TEXT, tokens INTEGER, days INTEGER, cents INTEGER, code TEXT, at INTEGER)", "CREATE TABLE passday (id TEXT, day INTEGER)", "CREATE TABLE review (stars INTEGER, ok INTEGER)", "CREATE TABLE acct (until INTEGER, pkey TEXT, keyok INTEGER)", "CREATE TABLE ledger (tokens INTEGER, what TEXT)"]) sql.exec(q);
    for (const [n, w] of [[500, "code"], [-100, "buy HAT/cap"], [-40, "ai"], [40, "ai back"], [-10, "ai"], [-500, "grant"]]) sql.exec("INSERT INTO ledger VALUES (?, ?)", n, w);
    const pay = (id: string, code: string | null) => sql.exec("INSERT INTO pay VALUES (?, 'c', 'premium', 0, 30, 499, ?, ?)", id, code, NOW);
    pay("cs_live_1", "OBI-SECRET"); pay("cs_live_2", null); pay("cs_test_3", "OBI-SECRET");
    const s = sales(sql, NOW);
    expect(s).toMatchObject({ cents: 499, n: 1, tests: 1, spent: 110, what: { premium: { cents: 499, n: 1 } } });
    expect(JSON.stringify(s)).not.toMatch(/SECRET|cs_/);
  });
  it("the page itself holds no key and no numbers", () => expect(PAGE).not.toMatch(/SHOP_ADMIN|[0-9a-f]{64}/));
});