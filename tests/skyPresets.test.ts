import fs from "node:fs";
import { describe, expect, it } from "vitest";
import { normalizeSky, SKY_PRESETS } from "../apps/launcher/src/studio/sky";

describe("sky presets", () => {
  it("has 22 distinct presets that survive normalization unchanged", () => {
    expect(SKY_PRESETS).toHaveLength(22);
    expect(new Set(SKY_PRESETS.map((p) => p.id)).size).toBe(22);
    for (const p of SKY_PRESETS) {
      const s = p.spec();
      expect(normalizeSky(JSON.parse(JSON.stringify(s)))).toEqual(s);
    }
  });
  it("every button has its own picture", () => {
    expect(fs.readdirSync("apps/launcher/public/skies").sort()).toEqual(SKY_PRESETS.map((p) => p.id + ".webp").sort());
  });
});
