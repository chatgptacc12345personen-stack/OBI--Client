import { readFileSync } from "node:fs";
import { describe, expect, it } from "vitest";
import { applyAi, cleanChoice, icon, ICON, iconTextures, paint, SLOTS, stand, STYLES, stylesOf } from "../apps/launcher/src/studio/itemPaint";

const neon = { style: "neon", c1: "ff2fd6", c2: "00e5ff", move: true };

describe("item designs", () => {
  it("keeps only known items, styles and colours", () => {
    expect(cleanChoice({ crystal: neon, nothing: neon, totem: { ...neon, style: "x" }, tnt: { ...neon, c1: "red" } })).toEqual({ crystal: neon });
    expect(cleanChoice(null)).toEqual({});
  });

  it("paints every style on every item without losing its shape", () => {
    for (const s of SLOTS) for (const st of stylesOf(s)) {
      const parts = Object.fromEntries(iconTextures(s).map((i) => [i, paint(stand(s.tex[i]), s.tex[i], { ...neon, style: st.id, move: false })]));
      const px = icon(s, parts);
      expect(px.length).toBe(ICON * ICON);
      expect(px.filter((p) => p >>> 24 > 0).length, `${s.id}/${st.id}`).toBeGreaterThan(200);
    }
  });

  it("the AI may dress several items, put them back and never uses a motif where it does not fit", () => {
    const { next, touched } = applyAi({ totem: neon }, {
      changes: [
        { items: ["obsidian", "bow"], reset: false, style: "e_heart", c1: "#111111", c2: "#FF0033", move: false },
        { items: ["totem"], reset: true, style: "classic", c1: "#000000", c2: "#000000", move: false },
        { items: ["dragon"], reset: false, style: "neon", c1: "#111111", c2: "#222222", move: false },
      ],
    });
    expect(next).toEqual({ obsidian: { style: "e_heart", c1: "111111", c2: "ff0033", move: false }, bow: { style: "classic", c1: "111111", c2: "ff0033", move: false } });
    expect(touched.sort()).toEqual(["bow", "obsidian", "totem"]);
    expect(applyAi({}, { changes: "?" }).touched).toEqual([]);
  });

  it("the AI knows exactly the items and styles that exist", () => {
    const schema = JSON.parse(readFileSync(new URL("../services/ai-proxy/prompts/design/items.schema.json", import.meta.url), "utf8")).properties.changes.items.properties;
    expect([...schema.items.items.enum].sort()).toEqual(SLOTS.map((s) => s.id).sort());
    expect([...schema.style.enum].sort()).toEqual(STYLES.map((s) => s.id).sort());
  });
});
