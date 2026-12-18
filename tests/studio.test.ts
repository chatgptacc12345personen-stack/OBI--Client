import { describe, expect, it } from "vitest";
import { findColors } from "../apps/launcher/src/studio/colors";
import { applyRequest, BLADES, defaultSword, GUARDS, ITEMS, normalizeSword, POMMELS, readSwordRequest, themeLook, withItem } from "../apps/launcher/src/studio/swordSpec";
import { buildSwordMesh, triangleCount } from "../apps/launcher/src/studio/swordMesh";
import { applySkyRequest, defaultSky, MOODS, normalizeSky, readSkyRequest, skyForGame, skyPalette } from "../apps/launcher/src/studio/sky";
import { fixTypos, forAi, fresh, merge, summary } from "../apps/launcher/src/studio/design";
import type { SwordSpec } from "../apps/launcher/src/studio/swordSpec";
import type { SkySpec } from "../apps/launcher/src/studio/sky";
import { applyVisualsRequest, defaultVisuals, normalizeVisuals, visualsForGame } from "../apps/launcher/src/studio/visuals";
import { toItemSpace } from "../apps/launcher/src/studio/swordExport";
import { rotate, upright } from "../apps/launcher/src/studio/modelImport";

describe("color words", () => {
  it("finds German colors with endings and ignores look-alikes", () => {
    expect(findColors("Rote Katana mit goldenem Griff").map((c) => c.name)).toEqual(["red", "gold"]);
    expect(findColors("ein Brot und Karotten").map((c) => c.name)).toEqual([]);
    expect(findColors("dunkelblaue Klinge").map((c) => c.name)).toEqual(["navy"]);
    expect(findColors("Polarlichter lila statt grün").map((c) => c.name)).toEqual(["purple"]);
  });
});

describe("sword requests (no AI)", () => {
  it("maps colors to the right parts", () => {
    const r = readSwordRequest("Eine rote Katana mit goldenem Griff");
    expect(r.blade).toBe("katana");
    expect(r.colors).toEqual({ blade: "red", grip: "gold" });
    const s = readSwordRequest("Schwarzes Schwert mit lila Neon-Kanten");
    expect(s.colors?.blade).toBe("black");
    expect(s.colors?.edge ?? s.colors?.glow).toBe("purple");
    expect(s.glow).toBe("soft");
  });
  it("'goldenes Schwert' is a gold blade, material words need word starts", () => {
    expect(readSwordRequest("goldenes Schwert").bladeMaterial).toBe("gold");
    expect(readSwordRequest("ein Steinschwert").bladeMaterial).toBe("stone");
    expect(readSwordRequest("Edelstein im Knauf").bladeMaterial).toBeUndefined();
  });
  it("small edits keep the rest", () => {
    const base = { ...defaultSword("netherite"), name: "Nacht", colors: { blade: "red" as const } };
    const next = applyRequest(base, readSwordRequest("Griff schwarz"));
    expect(next.colors).toEqual({ blade: "red", grip: "black" });
    expect(next.bladeMaterial).toBe("netherite");
    expect(next.name).toBe("Nacht");
  });
  it("vague theme words give a whole look without AI", () => {
    for (const w of ["feuer", "eis schwert", "drache", "so wie bei piraten halt", "ninja", "💀"]) expect(themeLook(w), w).not.toBeNull();
    const { spec } = merge(defaultSword("iron"), null, "was cooles mit feuer");
    expect(spec.kind === "sword" && spec.glow).not.toBe("none");
    expect(spec.kind === "sword" && spec.item).toBe("iron");
  });
  it("explicit words override a wrong AI answer, 'default' colors stay unset", () => {
    const ai = { ...forAi(defaultSword()), blade: "classic", colors: { blade: "default", edge: "default", guard: "default", grip: "default", gem: "default", glow: "default" } };
    const { spec } = merge(defaultSword(), ai, "rote katana");
    expect(spec.kind === "sword" && spec.blade).toBe("katana");
    expect(spec.kind === "sword" && spec.colors).toEqual({ blade: "red" });
  });
  it("normalizes nonsense and old 0.0.6 designs safely", () => {
    const s = normalizeSword({ blade: "laser", length: "giant", colors: { blade: "rainbow" }, name: 5 });
    expect(s).toEqual({ ...defaultSword(), name: "" });
    const old = normalizeSword({ kind: "sword", material: "gold", blade: "curved", length: 20, width: 2, finish: "neon", colors: { handle: "black" } });
    expect([old.item, old.blade, old.length, old.width, old.glow, old.colors.grip]).toEqual(["gold", "sabre", "long", "thin", "soft", "black"]);
  });
  it("switching the sword type keeps the shape", () => {
    const s = withItem({ ...defaultSword(), blade: "katana" }, "netherite");
    expect([s.item, s.blade, s.bladeMaterial]).toEqual(["netherite", "katana", "netherite"]);
  });
});

describe("3D sword mesh", () => {
  it("builds every blade, guard and pommel as a valid, light mesh", () => {
    for (const blade of BLADES)
      for (const guard of GUARDS) {
        const pommel = POMMELS[(BLADES.indexOf(blade) + GUARDS.indexOf(guard)) % POMMELS.length];
        const m = buildSwordMesh({ ...defaultSword(), blade, guard, pommel, length: "huge" }, "game");
        expect(triangleCount(m), `${blade}/${guard}`).toBeLessThan(15000);
        for (const p of m.parts) {
          const n = p.pos.length / 3;
          expect(p.nrm.length).toBe(p.pos.length);
          expect(p.uv.length).toBe(n * 2);
          expect(p.idx.every((i) => i >= 0 && i < n)).toBe(true);
          expect(p.pos.every(Number.isFinite) && p.uv.every((u) => u >= -0.01 && u <= 1.01)).toBe(true);
        }
      }
  });
  it("lies diagonally inside the item box like the vanilla sword", () => {
    const m = buildSwordMesh(defaultSword(), "game");
    const pos = m.parts.flatMap((p) => p.pos), nrm = m.parts.flatMap((p) => p.nrm);
    const t = toItemSpace(pos, nrm, m.minY, m.maxY);
    for (const v of t.pos) { expect(v).toBeGreaterThan(-0.05); expect(v).toBeLessThan(1.05); }
    // tip (highest y before) ends up top-right
    let tip = 1;
    for (let i = 1; i < pos.length; i += 3) if (pos[i] > pos[tip]) tip = i;
    expect(t.pos[tip - 1]).toBeGreaterThan(0.85);
    expect(t.pos[tip]).toBeGreaterThan(0.85);
  });
  it("is deterministic", () => {
    const a = buildSwordMesh({ ...defaultSword(), blade: "serrated" }, "game");
    const b = buildSwordMesh({ ...defaultSword(), blade: "serrated" }, "game");
    expect(JSON.stringify(a)).toBe(JSON.stringify(b));
  });
});

describe("imported 3D models", () => {
  const box = { name: "stick", pos: [0, 0, 0, 3, 0, 0, 0, 0.4, 0, 3, 0.4, 0.1], nrm: [0, 0, 1, 0, 0, 1, 0, 0, 1, 0, 0, 1], uv: [0, 0, 1, 0, 0, 1, 1, 1], idx: [0, 1, 2, 1, 3, 2], texture: "" };
  it("stands the longest side up and scales to sword length", () => {
    const m = upright(box);
    const ys = m.pos.filter((_, i) => i % 3 === 1);
    expect(Math.max(...ys) - Math.min(...ys)).toBeCloseTo(1.3, 5);
    const xs = m.pos.filter((_, i) => i % 3 === 0);
    expect(Math.max(...xs) - Math.min(...xs)).toBeLessThan(0.3);
  });
  it("turn buttons keep the size", () => {
    const m = rotate(rotate(upright(box), "x", 180), "y", 90);
    const ext = [0, 1, 2].map((a) => { const v = m.pos.filter((_, i) => i % 3 === a); return Math.max(...v) - Math.min(...v); });
    expect(Math.max(...ext)).toBeGreaterThan(1.29);
    expect(Math.max(...ext)).toBeLessThan(1.31);
  });
});

describe("sky (no AI)", () => {
  it("'Himmel nur gelb' tints the whole sky yellow", () => {
    const s = applySkyRequest(defaultSky(), readSkyRequest("Himmel nur gelb"));
    expect(s.tint).toBe("yellow");
    const g = skyForGame(s);
    for (const k of ["zenith", "mid", "horizon"] as const) {
      const n = parseInt(g[k], 16), r = n >> 16, gr = (n >> 8) & 255, b = n & 255;
      expect(r, k).toBeGreaterThan(b);
      expect(gr, k).toBeGreaterThan(b);
    }
  });
  it("aurora night sky", () => {
    const s = applySkyRequest(defaultSky(), readSkyRequest("Nachthimmel mit grünen Polarlichtern"));
    expect([s.aurora, s.mood, s.sun, s.auroraColors[0]]).toEqual(["strong", "starry_night", false, "green"]);
    expect(summary(s, true)).toContain("Polarlichter grün");
    expect(skyForGame(s).dark).toBe(true);
  });
  it("aurora color swap keeps the rest", () => {
    const base = normalizeSky({ mood: "starry_night", aurora: "strong", auroraColors: ["emerald", "teal"], stars: "many", sun: false });
    const s = applySkyRequest(base, readSkyRequest("Polarlichter lila statt grün"));
    expect(s.auroraColors[0]).toBe("purple");
    expect([s.mood, s.stars]).toEqual(["starry_night", "many"]);
  });
  it("sunset without clouds", () => {
    const s = applySkyRequest(defaultSky(), readSkyRequest("Sonnenuntergang ohne Wolken"));
    expect([s.mood, s.clouds]).toEqual(["sunset", false]);
  });
  it("every mood gives a valid game file", () => {
    for (const mood of MOODS) {
      const g = skyForGame({ ...defaultSky(), mood });
      for (const k of ["zenith", "mid", "horizon", "fog", "top"] as const) expect(g[k], mood).toMatch(/^[0-9a-f]{6}$/);
      expect(skyPalette({ ...defaultSky(), mood }).zenith).toMatch(/^#/);
    }
  });
  it("old 0.0.6 skies still open", () => {
    const s = normalizeSky({ kind: "sky", top: "black", horizon: "navy", fog: "navy", aurora: "strong", auroraColors: ["green", "teal"], stars: "many", sun: false });
    expect(s.aurora).toBe("strong");
    expect(s.sun).toBe(false);
  });
});

describe("ITEMS", () => {
  it("covers all six vanilla swords", () => expect(ITEMS).toEqual(["wood", "stone", "iron", "gold", "diamond", "netherite"]));
});

describe("sloppy sentences from the owner", () => {
  it("fixes typos without touching normal words", () => {
    expect(fixTypos("färbe den stiel schwazr")).toBe("färbe den stiel schwarz");
    expect(fixTypos("gelbennn griff")).toBe("gelben griff");
    expect(fixTypos("mach griff weiß doch")).toBe("mach griff weiß doch");
    expect(fixTypos("ein stein im stil von")).toBe("ein stein im stil von");
  });
  it("karambit with golden glowing blade and yellow grip", () => {
    const s = merge(fresh("sword"), null, "mach mir ein karasmbit aus CS was eine gold lecuhten klinge hat und gelbennn griffddff").spec as SwordSpec;
    expect(s.blade).toBe("karambit");
    expect(s.colors.grip).toBe("yellow");
    expect(s.colors.blade).toBe("gold");
    expect(s.glow).not.toBe("none");
  });
  it("planets, sunset stars and black sky with light streaks", () => {
    const p = merge(fresh("sky"), null, "erstlele mir ein colles himelbildk von vielen planetnen und so").spec as SkySpec;
    expect(p.planets).toBe(true);
    expect(p.mood).toBe("deep_space");
    const s = merge(fresh("sky"), null, "erstlele mir einen coollen sternen himmel in der sonnentuntergnsagspohase").spec as SkySpec;
    expect(s.mood).toBe("sunset");
    expect(s.stars).toBe("many");
    const b = merge(fresh("sky"), null, "erstlele mir einen schjwarzne hintergrund mit enem farbverlsauf von geld zu weiss in licht dings streifen oder so").spec as SkySpec;
    expect(b.mood).toBe("void");
    expect(b.aurora).toBe("strong");
    expect(b.auroraColors).toEqual(["yellow", "white"]);
    expect(skyForGame(p).planets).toBe(true);
  });
});

describe("OBI visual effects", () => {
  it("reads chat requests per topic", () => {
    let v = defaultVisuals();
    v = applyVisualsRequest(v, "fadenkreuz pink mit punkt");
    expect(v.crosshair.style).toBe("cross_dot");
    expect(v.crosshair.color).toBe("pink");
    v = applyVisualsRequest(v, "schlag animation sanft ohne wackeln");
    expect(v.swing.style).toBe("smooth");
    expect(v.swing.noEquipDip).toBe(true);
    v = applyVisualsRequest(v, "umhang mit sternen blau lila");
    expect(v.cape).toMatchObject({ on: true, style: "stars", a: "blue", b: "purple" });
    v = applyVisualsRequest(v, "block umrandung regenbogen pulsierend");
    expect(v.outline).toMatchObject({ on: true, rainbow: true, pulse: true });
    v = applyVisualsRequest(v, "kein umhang");
    expect(v.cape.on).toBe(false);
    expect(v.crosshair.style).toBe("cross_dot");
  });
  it("clamps bad values and exports hex colors for the mod", () => {
    const v = normalizeVisuals({ crosshair: { style: "aimbot", size: 999, color: "nope" }, swing: { speed: -4 } });
    expect(v.crosshair.style).toBe("vanilla");
    expect(v.crosshair.size).toBe(12);
    expect(v.swing.speed).toBe(0.4);
    expect(visualsForGame(normalizeVisuals({ outline: { on: true, color: "red" } })).outline.color).toMatch(/^[0-9a-f]{6}$/);
  });  it("understands jump circles, step tiles, inspect, wings and crown", () => {
    let v = defaultVisuals();
    v = applyVisualsRequest(v, "sprungkreise lila doppelt");
    expect(v.jump).toMatchObject({ on: true, color: "purple", double: true });
    v = applyVisualsRequest(v, "schritt kacheln regenbogen länger");
    expect(v.steps).toMatchObject({ on: true, rainbow: true, fade: 1.7 });
    v = applyVisualsRequest(v, "karambit inspect animation taste h");
    expect(v.inspect).toMatchObject({ on: true, style: "karambit", key: "H" });
    expect(v.swing.style).toBe("vanilla"); // "animation" here means inspect, not the swing
    v = applyVisualsRequest(v, "flügel kristall blau weiß");
    expect(v.wings).toMatchObject({ on: true, style: "crystal", a: "blue", b: "white" });
    v = applyVisualsRequest(v, "goldene krone mit roten steinen");
    expect(v.crown).toMatchObject({ on: true, style: "crown", color: "gold" });
    v = applyVisualsRequest(v, "heiligenschein");
    expect(v.crown.style).toBe("halo");
    v = applyVisualsRequest(v, "keine flügel");
    expect(v.wings.on).toBe(false);
    expect(v.jump.on).toBe(true);
  });
  it("clamps the new effects and exports them for the mod", () => {
    const v = normalizeVisuals({
      jump: { on: true, size: 50, color: "nope" }, steps: { on: true, fade: -1 },
      inspect: { on: true, style: "aimbot", key: "F1", speed: 9 }, wings: { on: true, style: "jetpack", size: 0 },
      crown: { on: true, style: "x", gem: "blue" },
    });
    expect(v.jump.size).toBe(2);
    expect(v.jump.color).toBe("violet");
    expect(v.steps.fade).toBe(0.5);
    expect(v.inspect).toMatchObject({ style: "karambit", key: "G", speed: 2 });
    expect(v.wings).toMatchObject({ style: "feather", size: 0.6 });
    expect(v.crown).toMatchObject({ style: "crown", gem: "blue" });
    const g = visualsForGame(v);
    expect(g.jump.color).toMatch(/^[0-9a-f]{6}$/);
    expect(g.wings.a).toMatch(/^[0-9a-f]{6}$/);
    expect(g.crown.gem).toMatch(/^[0-9a-f]{6}$/);
    expect(g.inspect.key).toBe("G");
    // old saved settings without the new keys still load, everything new is off
    const old = normalizeVisuals({ crosshair: { style: "dot" } });
    expect([old.jump.on, old.steps.on, old.inspect.on, old.wings.on, old.crown.on]).toEqual([false, false, false, false, false]);
  });
});
