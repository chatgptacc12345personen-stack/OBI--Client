import { describe, expect, it } from "vitest";
import { applyAi, forAi, fromOwn } from "../apps/launcher/src/studio/itemPaint";
import { cutFigure, cutOf, faceItem, figureItem, figureSky, Picture } from "../apps/launcher/src/studio/picture";
import { defaultSky, normalizeSky, skyForGame } from "../apps/launcher/src/studio/sky";
import { toBase64 } from "../apps/launcher/src/studio/skyPhoto";

/** A red disc (with a background-coloured hole) on a two-coloured background. */
function disc(alpha = false): Picture {
  const width = 200, height = 160, data = new Uint8ClampedArray(width * height * 4);
  for (let y = 0; y < height; y++) for (let x = 0; x < width; x++) {
    const d = Math.hypot(x - 100, y - 80), on = d < 50 && d > 6;
    data.set(on ? [210, 30, 40, 255] : [40, 90 + (y > 80 ? 60 : 0), 160, alpha ? 0 : 255], (y * width + x) * 4);
  }
  return { width, height, data };
}
const at = (p: Picture, x: number, y: number) => p.data[(y * p.width + x) * 4 + 3];
// a rough contour, about 4 pixels too wide
const outline = Array.from({ length: 24 }, (_, i) => [50 + (54 * Math.cos((i * Math.PI) / 12)) / 2, 50 + (54 * Math.sin((i * Math.PI) / 12)) / 1.6]);

describe("a picture for the AI", () => {
  it("checks the place the AI names", () => {
    expect(cutOf(null)).toBeNull();
    expect(cutOf({ box: [1, 2, 3] })).toBeNull();
    expect(cutOf({ box: [10, 10, 10.5, 90], outline: [] })).toBeNull();
    expect(cutOf({ box: [90, 120, 10, -5], outline: [["a", 1]] })).toEqual({ box: [10, 0, 90, 100], outline: [] });
  });
  it("cuts the figure along its colours, keeps holes inside and fits it on an item", () => {
    const fig = cutFigure(disc(), cutOf({ box: [23, 17, 77, 83], outline })!);
    expect(Math.abs(fig.width - 100)).toBeLessThan(5);
    expect(Math.abs(fig.height - 100)).toBeLessThan(5);
    expect(at(fig, 1, 1)).toBe(0);
    expect(at(fig, fig.width >> 1, fig.height >> 1)).toBe(255);
    const it = figureItem(fig);
    expect([it.w, it.h]).toEqual([64, 64]);
    expect(it.px[0]).toBe(0);
    expect(it.px[63 * 64 + 32] >>> 24).toBe(255); // stands on the lower edge
    expect(new Set([...it.px].map((p) => p >>> 24))).toEqual(new Set([0, 255]));
  });
  it("keeps a background that is see-through already", () => {
    const fig = cutFigure(disc(true), cutOf({ box: [0, 0, 100, 100], outline: [] })!);
    expect([fig.width, fig.height]).toEqual([99, 99]);
  });
  it("puts the picture on the items the AI named, and only there", () => {
    const pic = disc(), cut = cutOf({ box: [23, 17, 77, 83], outline })!, asked: unknown[] = [], pics = { figure: figureItem(cutFigure(pic, cut)), face: faceItem(pic, cut) };
    const look = { reset: false, style: "neon", c1: "#112233", c2: "#445566", move: false };
    const take = (c: unknown) => { asked.push(c); return pics; };
    const { next } = applyAi({}, { changes: [{ items: ["totem", "sword"], ...look, picture: "cutout", cut: "knight" }, { items: ["tnt"], ...look, picture: "fill", cut: "cat" }, { items: ["cobweb"], ...look, picture: "none", cut: null }] }, take);
    expect(asked).toEqual(["knight", "cat"]); // every entry has its own place in the picture
    expect(next.totem.style).toBe("own");
    expect(fromOwn(next.totem.own!["item/totem_of_undying"]).px).toEqual(pics.figure.px);
    expect(next.sword.style).toBe("neon");
    expect(Object.keys(next.tnt.own!)).toHaveLength(3);
    expect(applyAi({}, { changes: [{ items: ["totem"], ...look, picture: "cutout" }] }).next.totem.style).toBe("neon"); // no picture, no pixels
    expect(JSON.stringify(forAi(next)).length).toBeLessThan(400);
  });
  it("stands a figure in the sky and checks stored ones", () => {
    const f = figureSky(cutFigure(disc(), cutOf({ box: [23, 17, 77, 83], outline })!));
    expect(Math.max(f.width, f.height)).toBeLessThanOrEqual(192);
    expect(at(f, 0, 0)).toBe(0);
    const s = normalizeSky({ figure: { name: "x", w: f.width, h: f.height, rgba: toBase64(new Uint8Array(f.data.buffer)), size: 500, copies: 9 } }, defaultSky());
    expect(s.figure).toMatchObject({ size: 80, copies: 4 });
    expect(skyForGame(s).figure).toMatchObject({ w: f.width });
    expect(normalizeSky({ mood: "noir" }, s).figure).toBeTruthy();
    expect(normalizeSky({ figure: null }, s).figure).toBeUndefined();
    expect(normalizeSky({ figure: { w: 10, h: 10, rgba: "AAAA" } }, defaultSky()).figure).toBeUndefined();
  });
});