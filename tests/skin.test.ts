import { describe, it, expect } from "vitest";
import {
  applySkinRequest, defaultSkin, normalizeSkin, paintSkin, randomSkin, skinLayout, SKIN_BASES,
} from "../apps/launcher/src/studio/skin";

const alphaAt = (px: Uint8ClampedArray, x: number, y: number) => px[(y * 64 + x) * 4 + 3];

describe("skin builder", () => {
  it("paints every base as a complete 64x64 skin with opaque inner layer", () => {
    for (const base of SKIN_BASES) {
      for (const arms of ["wide", "slim"] as const) {
        const px = paintSkin({ ...defaultSkin(base), arms });
        expect(px.length).toBe(64 * 64 * 4);
        // every pixel of every inner box face is opaque (Minecraft needs that for the base layer)
        for (const [part, u, v, w, h, d] of skinLayout(arms === "slim")) {
          if (["hat", "jacket", "rsleeve", "lsleeve", "rpants", "lpants"].includes(part)) continue;
          for (const [fx, fy, fw, fh] of [[u + d, v, w, d], [u + d + w, v, w, d], [u, v + d, d, h], [u + d, v + d, w, h], [u + d + w, v + d, d, h], [u + 2 * d + w, v + d, w, h]])
            for (let y = fy; y < fy + fh; y++) for (let x = fx; x < fx + fw; x++) expect(alphaAt(px, x, y), `${base} ${part} ${x},${y}`).toBe(255);
        }
      }
    }
  });
  it("leaves unused texture areas transparent", () => {
    const px = paintSkin(defaultSkin("explorer"));
    expect(alphaAt(px, 0, 0)).toBe(0); // corner of the head box
    expect(alphaAt(px, 60, 20)).toBe(0); // right of the arm boxes
  });
  it("is deterministic", () => {
    const s = defaultSkin("knight");
    expect(Array.from(paintSkin(s))).toEqual(Array.from(paintSkin(s)));
  });
  it("reads bases, themes and part colors from sloppy text", () => {
    const cur = defaultSkin();
    expect(applySkinRequest(cur, "ritter rot gold").base).toBe("knight");
    const k = applySkinRequest(cur, "ritter rot gold");
    expect(k.colors.top).toBe("red");
    expect(k.colors.accent).toBe("gold");
    const fire = applySkinRequest(cur, "was mit feuer");
    expect(fire.colors.top).toBe("crimson");
    const hair = applySkinRequest(cur, "blaue haare, hose weiß");
    expect(hair.base).toBe("explorer");
    expect(hair.colors.hair).toBe("blue");
    expect(hair.colors.bottom).toBe("white");
    expect(hair.colors.top).toBe(cur.colors.top);
    const h2 = applySkinRequest(cur, "haare rot");
    expect(h2.colors.hair).toBe("red");
    const slim = applySkinRequest(cur, "schmale arme und lange haare");
    expect(slim.arms).toBe("slim");
    expect(slim.hair).toBe("long");
    const n = applySkinRequest(cur, "hoodie schwarz mit blitz");
    expect(n.base).toBe("hoodie");
    expect(n.colors.top).toBe("black");
    expect(n.emblem).toBe("bolt");
  });
  it("keeps skin tone and arms when switching base", () => {
    const cur = { ...defaultSkin(), arms: "slim" as const, tone: "dark" as const };
    const n = applySkinRequest(cur, "ninja");
    expect(n.base).toBe("ninja");
    expect(n.arms).toBe("slim");
    expect(n.tone).toBe("dark");
  });
  it("normalizes AI or stored input to known values only", () => {
    const s = normalizeSkin({ base: "dragon", arms: "huge", tone: "x", colors: { top: "#ff0000", hair: "blue" }, name: "a".repeat(80) });
    expect(s.base).toBe("explorer");
    expect(s.arms).toBe("wide");
    expect(s.tone).toBe("light");
    expect(s.colors.top).toBe(defaultSkin().colors.top);
    expect(s.colors.hair).toBe("blue");
    expect(s.name.length).toBe(24);
  });
  it("random skins are valid and keep the body", () => {
    let seed = 1;
    const rnd = () => ((seed = (seed * 16807) % 2147483647) / 2147483647);
    for (let i = 0; i < 30; i++) {
      const r = randomSkin({ ...defaultSkin(), arms: "slim" }, rnd);
      expect(normalizeSkin(r)).toEqual(r);
      expect(r.arms).toBe("slim");
      expect(r.colors.accent).not.toBe(r.colors.top);
    }
  });
});

import { readFileSync } from "node:fs";
import { COLOR_NAMES } from "../apps/launcher/src/studio/colors";
import { SKIN_EMBLEMS, SKIN_FINISH, SKIN_HAIR, SKIN_PATTERNS, TONE_NAMES } from "../apps/launcher/src/studio/skin";
it("AI skin schema offers exactly the editor's choices", () => {
  const s = JSON.parse(readFileSync("services/ai-proxy/prompts/design/skin.schema.json", "utf8"));
  expect(s.properties.base.enum).toEqual([...SKIN_BASES]);
  expect(s.properties.tone.enum).toEqual(TONE_NAMES);
  expect(s.properties.hair.enum).toEqual([...SKIN_HAIR]);
  expect(s.properties.pattern.enum).toEqual([...SKIN_PATTERNS]);
  expect(s.properties.emblem.enum).toEqual([...SKIN_EMBLEMS]);
  expect(s.properties.finish.enum).toEqual([...SKIN_FINISH]);
  expect(s.$defs.n.enum).toEqual(COLOR_NAMES);
});
