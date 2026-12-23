import { describe, expect, it } from "vitest";
import { DatabaseSync } from "node:sqlite";
// @ts-expect-error plain JS module
import { Pass, REWARDS } from "../services/social-worker/src/pass.mjs";
// @ts-expect-error plain JS module
import { Shop } from "../services/social-worker/src/shop.mjs";

const A = "a".repeat(32), MIN = 60_000, DAY = 86_400_000, T0 = Date.UTC(2026, 11, 14, 8); // a Monday
function setup() {
  const db = new DatabaseSync(":memory:");
  const sql = { exec: (q: string, ...a: any[]) => { const r = db.prepare(q).all(...a); return { toArray: () => r }; } };
  const shop = new Shop(sql, { items: {}, sets: {} });
  return { shop, pass: new Pass(sql, (id: string, t: number, ref: string, now: number) => shop.log(id, t, 0, "pass", ref, now)) };
}
const play = (p: any, from: number, minutes: number, o = {}) => { for (let i = 5; i <= minutes; i += 5) p.beat(A, o, from + i * MIN); };

describe("the OBI Pass", () => {
  it("gives 150 credits a season, as the website says", () => {
    expect(REWARDS).toHaveLength(30);
    expect(REWARDS.reduce((a: number, b: number) => a + b)).toBe(150);
  });
  it("counts play only as fast as the clock runs, and only two hours a day", () => {
    const { pass } = setup();
    for (let i = 0; i < 50; i++) pass.beat(A, {}, T0 + i * 1000);
    expect(pass.state(A, T0)).toMatchObject({ xp: 5, today: 5 });
    play(pass, T0, 600);
    // 120 for playing, 20 for today's task, 100 for five hours in the week
    expect(pass.state(A, T0 + 600 * MIN).xp).toBe(240);
  });
  it("pays a level once, and tasks once", () => {
    const { pass, shop } = setup();
    play(pass, T0, 70, { wear: true }); // 70 + 20 + 10 = level 1
    expect(shop.state(A, T0).tokens).toBe(3);
    play(pass, T0 + 80 * MIN, 5);
    expect(pass.state(A, T0 + 86 * MIN).xp).toBe(105);
    expect(shop.state(A, T0).tokens).toBe(3);
  });
  it("a whole season with three hours a day gives everything, and stops there", () => {
    const { pass, shop } = setup();
    for (let d = 0; d < 26; d++) play(pass, T0 + d * DAY, 180, { wear: true, party: true });
    expect(pass.state(A, T0 + 26 * DAY).xp).toBe(3000);
    expect(shop.state(A, T0).tokens).toBe(150);
  });
  it("starts anew with the next season and the next day", () => {
    const { pass } = setup();
    play(pass, T0, 30);
    expect(pass.state(A, T0 + DAY).tasks.map((t: any) => t.n)).toEqual([0, 0, 1, 30, 0]);
    expect(pass.state(A, T0)).toMatchObject({ season: 1, xp: 50 });
    expect(pass.state(A, T0 + 30 * DAY)).toMatchObject({ season: 2, xp: 0 });
  });
});
