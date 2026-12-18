import { describe, expect, it } from "vitest";
import { readFileSync } from "node:fs";
import { join } from "node:path";
import { applySoundRequest, normalizeSound, PRESETS as SOUNDS, RATE, render, soundLength, toWav } from "../apps/launcher/src/studio/sound";
import { applyPresetRequest, heaviness, normalizePreset, PRESETS } from "../apps/launcher/src/studio/preset";
import { defaultVisuals, normalizeVisuals, visualsForGame } from "../apps/launcher/src/studio/visuals";
import { KINDS } from "../services/ai-proxy/core.mjs";

describe("sound designer", () => {
  it("renders every starter sound as clean, short audio", () => {
    for (const s of Object.values(SOUNDS)) {
      const a = render(s);
      expect(a.length).toBe(Math.round(soundLength(s) * RATE));
      expect(a.length).toBeLessThanOrEqual(2 * RATE);
      let peak = 0;
      for (const x of a) { expect(Number.isFinite(x)).toBe(true); peak = Math.max(peak, Math.abs(x)); }
      expect(peak).toBeGreaterThan(0.5);
      expect(peak).toBeLessThanOrEqual(0.81);
      expect(Math.abs(a[a.length - 1])).toBeLessThan(0.01); // fades out, no click
    }
  });
  it("is deterministic and clamps AI recipes", () => {
    expect(render(SOUNDS.hit)).toEqual(render(SOUNDS.hit));
    const s = normalizeSound({ event: "rocket", layers: Array(9).fill({ wave: "laser", freq: 1e9, decay: -1, volume: 5 }), drive: 3 });
    expect(s.layers).toHaveLength(4);
    expect(s.layers[0]).toMatchObject({ wave: "sine", freq: 8000, decay: 0.02, volume: 1 });
    expect(s.drive).toBe(1);
    expect(s.event).toBe("hit");
  });
  it("writes a valid 16-bit WAV and understands simple words", () => {
    const w = toWav(new Float32Array([0, 1, -1]));
    expect(String.fromCharCode(...w.slice(0, 4))).toBe("RIFF");
    expect(w.length).toBe(44 + 6);
    const deeper = applySoundRequest(SOUNDS.hit, "tiefer mit echo");
    expect(deeper.layers[0].freq).toBeLessThan(SOUNDS.hit.layers[0].freq);
    expect(deeper.echo).toBeGreaterThan(0);
  });
});

describe("graphics preset", () => {
  it("keeps every value inside the vanilla menu ranges", () => {
    const p = normalizePreset({ renderDistance: 99, brightness: 5, fov: 200, graphics: "ultra", maxFps: 1 });
    expect(p).toMatchObject({ renderDistance: 32, brightness: 1, fov: 110, graphics: "fancy", maxFps: 10 });
  });
  it("reads FPS and PvP wishes without the AI", () => {
    const f = applyPresetRequest(PRESETS.balanced, "mehr fps auf meinem laptop");
    expect(f.graphics).toBe("fast");
    expect(heaviness(f)).toBeLessThan(heaviness(PRESETS.pretty));
    expect(applyPresetRequest(PRESETS.balanced, "pvp mit fov 90").fov).toBe(90);
    expect(applyPresetRequest(PRESETS.balanced, "12 chunks").renderDistance).toBe(12);
  });
});

describe("own pixel crosshair and cape motif", () => {
  const rows = Array.from({ length: 15 }, (_, i) => (i === 7 ? ".......1......." : "..............."));
  it("keeps valid pixel art and drops broken art", () => {
    const v = normalizeVisuals({ crosshair: { style: "pixel", pixels: rows, palette: ["#FF0000"] } });
    expect(v.crosshair.style).toBe("pixel");
    expect(v.crosshair.palette![0]).toBe("#ff0000");
    expect(v.crosshair.palette).toHaveLength(4);
    expect(visualsForGame(v).crosshair).toMatchObject({ style: "pixel", pixels: rows });
    expect(normalizeVisuals({ crosshair: { style: "pixel", pixels: rows.slice(1) } }).crosshair.style).toBe("cross");
    expect(normalizeVisuals({ crosshair: { style: "pixel", pixels: rows.map(() => "...............") } }).crosshair.pixels).toBeUndefined();
    const art = Array.from({ length: 16 }, () => "...1111...");
    const c = normalizeVisuals({ ...defaultVisuals(), cape: { on: true, style: "gradient", a: "navy", b: "black", art, palette: ["#f2c33d"] } }).cape;
    expect(c.art).toEqual(art);
    expect(normalizeVisuals({ cape: { art: art.slice(2) } }).cape.art).toBeUndefined();
  });
});

describe("AI kinds for the new areas", () => {
  const dir = join(__dirname, "../services/ai-proxy/prompts/design");
  const worker = readFileSync(join(__dirname, "../services/ai-worker/src/prompts.mjs"), "utf8");
  const rust = readFileSync(join(__dirname, "../apps/launcher/src-tauri/src/ai.rs"), "utf8");
  it("every kind has rules, a strict schema, the Worker bundle and the launcher check", () => {
    for (const k of KINDS) {
      expect(readFileSync(join(dir, `${k}-rules.txt`), "utf8").length).toBeGreaterThan(100);
      const schema = JSON.parse(readFileSync(join(dir, `${k}.schema.json`), "utf8"));
      const strict = (o: Record<string, unknown>) => {
        if (o.type === "object") {
          expect(o.additionalProperties).toBe(false);
          expect([...(o.required as string[])].sort()).toEqual(Object.keys(o.properties as object).sort());
        }
        for (const v of Object.values(o)) if (v && typeof v === "object") strict(v as Record<string, unknown>);
      };
      strict(schema);
      expect(worker).toContain(`design/${k}.schema.json`);
      expect(rust).toContain(`"${k}"`);
    }
  });
});

describe("the AI answer is the design", () => {
  it("tool: no keyword rule overrides the AI, exact colors and own animations stay", async () => {
    const { merge, fresh, forAi } = await import("../apps/launcher/src/studio/design");
    const cur = fresh("tool");
    const ai = { ...forAi(cur), model: "tomahawk", colors: { ...forAi(cur).colors, main: "#ff66cc" }, swing: "custom", swingKeys: [{ at: 0.4, x: 0, y: 0.1, z: -0.2, rx: -40, ry: 0, rz: 0, spin: 0 }], reply: "Axt!", lookup: null };
    // the words name a karambit, the AI chose an axe: the AI wins now
    const { spec } = merge(cur, ai, "karambit rot");
    expect(spec.kind === "tool" && spec.model).toBe("tomahawk");
    expect(spec.kind === "tool" && spec.colors.main).toBe("#ff66cc");
    expect(spec.kind === "tool" && spec.swingKeys?.length).toBe(1);
    // keys without "custom" are dropped
    const plain = merge(cur, { ...ai, swing: "auto" }, "x").spec;
    expect(plain.kind === "tool" && plain.swingKeys).toBeUndefined();
  });

  it("skin: the AI's pixels land on the skin, broken faces are ignored", async () => {
    const { normalizeSkin, paintSkin, defaultSkin } = await import("../apps/launcher/src/studio/skin");
    const eyes = ["........", "........", "........", ".00..00.", "........", "...11...", "........", "........"];
    const s = normalizeSkin({ ...defaultSkin(), paint: { palette: ["#ff0000", "#00ff00"], head: { front: eyes, back: null, side: ["bad"], top: null }, body: {}, arm: {}, leg: {} } });
    expect(s.paint?.head.front).toEqual(eyes);
    expect(s.paint?.head.side).toBeNull();
    const px = paintSkin(s);
    const at = (x: number, y: number) => Array.from(px.slice((y * 64 + x) * 4, (y * 64 + x) * 4 + 4));
    expect(at(8 + 1, 8 + 3)).toEqual([255, 0, 0, 255]); // head front starts at (8, 8)
    expect(at(8 + 3, 8 + 5)).toEqual([0, 255, 0, 255]);
    expect(normalizeSkin({ ...defaultSkin(), paint: { palette: [], head: { front: eyes } } }).paint).toBeUndefined();
  });

  it("outline styles: gradient flows, heartbeat beats", async () => {
    const { outlineLook } = await import("../apps/launcher/src/studio/visuals");
    expect(outlineLook("gradient", "#ff0000", "#0000ff", 0).color).toBe("#ff0000");
    expect(outlineLook("gradient", "#ff0000", "#0000ff", 1500).color).toBe("#0000ff");
    const beats = Array.from({ length: 140 }, (_, i) => outlineLook("heartbeat", "#ffffff", "#000000", i * 10).alpha);
    expect(Math.max(...beats)).toBeGreaterThan(0.95);
    expect(Math.min(...beats)).toBeLessThan(0.5);
  });
});

describe("sky objects", () => {
  it("keeps valid AI objects, clamps numbers, drops unknown types and exports them for the mod", async () => {
    const { normalizeSky, skyForGame } = await import("../apps/launcher/src/studio/sky");
    const s = normalizeSky({ objects: [
      { type: "black_hole", az: 400, el: 99, size: 80, color: "#ffaa00", color2: "#ffffff", tilt: 12 },
      { type: "ufo", az: 0, el: 30, size: 5, color: "#ffffff", color2: "#ffffff", tilt: 0 },
    ] });
    expect(s.objects).toHaveLength(1);
    expect(s.objects![0]).toMatchObject({ type: "black_hole", az: 40, el: 88, size: 35 });
    expect(skyForGame(s).objects[0].color).toBe("ffaa00");
    expect(normalizeSky({ objects: null }, s).objects).toBeUndefined();
  });
});
