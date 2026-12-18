import { describe, expect, it } from "vitest";
import { execFileSync } from "node:child_process";
import { mkdtempSync } from "node:fs";
import { join } from "node:path";
import { tmpdir } from "node:os";
import { inspectPose, inspectStyleOf, keysText, normalizeKeys, parseTrack, swingPose, swingStyleOf } from "../apps/launcher/src/studio/animPose";
import { normalizeTool } from "../apps/launcher/src/studio/toolSpec";

const javac = (() => { try { execFileSync("javac", ["-version"], { stdio: "ignore" }); return true; } catch { return false; } })();
const OWN = keysText(normalizeKeys([{ at: 0.35, x: -0.2, y: 0.15, z: -0.1, rx: -30, ry: 50, rz: 10, spin: 200 }, { at: 0.7, x: -0.1, y: 0.05, z: 0, rx: 10, ry: -20, rz: 0, spin: 350 }])!);

describe("tool animations", () => {
  it("every tool slot has its own swing", () => {
    const by = (model: string) => swingStyleOf({ model, swing: "auto" });
    expect(new Set(["knife", "karambit", "butterfly", "katana", "classic", "tomahawk", "spade", "hammer", "trident"].map(by)).size).toBe(9);
    expect(by("recurve")).toBeNull();
    expect(swingStyleOf({ model: "knife", swing: "vanilla" })).toBeNull();
    expect(inspectStyleOf({ model: "karambit", inspect: "auto" })).toBe("fingerspin");
  });

  it("own AI tracks are clamped, framed by rest and end on whole turns (same text as cosmetics.rs)", () => {
    const k = normalizeKeys([{ at: 0.7, x: 0, y: 0, z: 0, rx: 0, ry: 0, rz: 0, spin: 350 }, { at: 0.3, x: -5, y: 0.1, z: 0, rx: -400, ry: 20, rz: 0, spin: 0 }])!;
    expect(keysText(k)).toBe("keys:0,0,0,0,0,0,0,0|0.3,-0.6,0.1,0,-180,20,0,0|0.7,0,0,0,0,0,0,350|1,0,0,0,0,0,0,360");
    expect(normalizeKeys([{ at: "x" }])).toBeNull();
    expect(normalizeKeys([])).toBeNull();
    expect(parseTrack(OWN)).not.toBeNull();
    const p = swingPose(OWN, 1)!;
    expect(p.slice(0, 6).every((v) => Math.abs(v) < 1e-9)).toBe(true);
    expect(p[6]).toBe(360);
    const s = normalizeTool({ model: "knife", swing: "custom", swingKeys: [{ at: 0.5, x: 0, y: 0.1, z: 0, rx: 0, ry: 0, rz: 0, spin: 0 }] });
    expect(s.swing).toBe("custom");
    expect(swingStyleOf(s)).toMatch(/^keys:/);
  });

  it("every built-in swing starts and ends at rest", () => {
    for (const st of ["stab", "hook", "flip", "slash", "chop", "cleave", "scoop", "smash", "thrust"]) {
      for (const t of [0, 1]) {
        const p = swingPose(st, t)!;
        expect(p.slice(0, 6).every((v) => Math.abs(v) < 1e-2), st).toBe(true);
      }
    }
  });

  it.skipIf(!javac)("plays exactly like the game mod (Java twin)", () => {
    const dir = mkdtempSync(join(tmpdir(), "anim-"));
    const fx = "mods/onyx-cosmetics/src/main/java/de/onyx/cosmetics/fx/";
    execFileSync("javac", ["-d", dir, "-cp", dir, fx + "AnimKeys.java", fx + "InspectAnim.java", fx + "ToolSwing.java", "tests/java/AnimPrint.java"], { stdio: "pipe" });
    const java = JSON.parse(execFileSync("java", ["-cp", dir, "AnimPrint", OWN], { encoding: "utf8" })) as { swing: number[][]; inspect: number[][] };
    const swings = ["stab", "hook", "flip", "slash", "chop", "cleave", "scoop", "smash", "thrust", OWN];
    const inspects = ["show", "fingerspin", "flip", "spin", "toss", "heft", "edge", "raise", "twirl", OWN, "keys:broken"];
    let i = 0;
    for (const st of swings) for (let k = 0; k <= 20; k++) {
      const ts = swingPose(st, k / 20)!, j = java.swing[i++];
      ts.forEach((v, n) => expect(v, `${st} ${k} ${n}`).toBeCloseTo(j[n], 2));
    }
    i = 0;
    for (const st of inspects) for (let k = 0; k <= 20; k++) {
      const ts = inspectPose(st, k / 20), j = java.inspect[i++];
      ts.forEach((v, n) => expect(v, `${st} ${k} ${n}`).toBeCloseTo(j[n], 2));
    }
  });
});
