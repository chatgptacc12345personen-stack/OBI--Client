import { describe, expect, it } from "vitest";
import { colours, fill, fromPicture } from "../apps/launcher/src/studio/PixelEditor";
import { applyAi, cleanChoice, fromOwn, OWN, paint, SLOTS, toOwn } from "../apps/launcher/src/studio/itemPaint";
import { b64ToPixels, defaultSkin, normalizeSkin, paintSkin, pixelsToB64 } from "../apps/launcher/src/studio/skin";

const RED = 0xffff0000 | 0, BLUE = 0xff0000ff | 0;
const img = (w: number, h: number, px: number[]) => ({ w, h, px: Int32Array.from(px) });

describe("pixel editor", () => {
  it("fills only the connected area", () => {
    expect([...fill(img(3, 1, [0, RED, 0]), 0, 0, BLUE).px]).toEqual([BLUE, RED, 0]);
  });
  it("turns a picture into pixels and keeps the outline of the item", () => {
    const pic = { width: 2, height: 2, data: new Uint8ClampedArray([255, 0, 0, 255, 255, 0, 0, 255, 255, 0, 0, 255, 255, 0, 0, 255]) };
    expect([...fromPicture(pic, img(2, 1, [0, BLUE]), true).px]).toEqual([0, RED]);
    expect([...fromPicture(pic, img(2, 1, [0, BLUE]), false).px]).toEqual([RED, RED]);
  });
  it("lists the colours a texture uses most first", () => {
    expect(colours(img(3, 1, [RED, BLUE, RED]))).toEqual(["#ff0000", "#0000ff"]);
  });
  it("keeps own pixels of an item through saving, and drops broken ones", () => {
    const slot = SLOTS.find((s) => s.id === "totem")!, path = slot.tex[0].path, own = { [path]: toOwn(img(2, 1, [RED, 0x80112233 | 0])) };
    const c = cleanChoice({ totem: { style: OWN, own }, pearl: { style: OWN, own: { "item/ender_pearl": { w: 9, h: 9, px: "ff" } } } });
    expect([...fromOwn(c.totem.own![path]).px]).toEqual([RED, 0x80112233 | 0]);
    expect(c.pearl).toBeUndefined();
    const p = paint(img(2, 1, [0, 0]), slot.tex[0], c.totem);
    expect([p.w, p.h, p.px[0], p.px[1]]).toEqual([4, 2, RED, RED]);
    expect(applyAi(c, { changes: [] }).next.totem.style).toBe(OWN);
  });
  it("wears the hand painted skin until a new look replaces it", () => {
    const px = new Uint8ClampedArray(64 * 64 * 4).fill(77), s = normalizeSkin({ ...defaultSkin(), pixels: pixelsToB64(px) });
    expect(paintSkin(s)).toEqual(px);
    expect(b64ToPixels(s.pixels!)).toEqual(px);
    expect(normalizeSkin({ base: s.base }, s).pixels).toBeUndefined();
  });
});
