import { describe, expect, it } from "vitest";
import { buildFreeParts, FREE_MAX_TRIANGLES, MAX_FREE_PARTS, normalizeFree } from "../apps/launcher/src/studio/freeModel";
import { defaultTool, normalizeTool, withModel } from "../apps/launcher/src/studio/toolSpec";
import { gameMesh } from "../apps/launcher/src/studio/toolExport";
import { merge, forAi } from "../apps/launcher/src/studio/design";
import { triangles } from "../apps/launcher/src/studio/meshKit";

const banana = {
  materials: [{ color: "#f5d93b", color2: "#e8c22a", shine: "satin", glow: false }, { color: "#6b4a1e", color2: null, shine: "matte", glow: false }],
  parts: [
    { shape: "tube", mat: 0, at: [0, -0.15, 0], size: [0.07, 0.03, 0.07], rot: [0, 0, 0], path: [[0, 0, 0], [0.05, 0.35, 0], [0.04, 0.7, 0], [-0.06, 1.0, 0]] },
    { shape: "cylinder", mat: 1, at: [0, -0.2, 0], size: [0.03, 0.1, 0.03], rot: [0, 0, 0], path: null },
    { shape: "sphere", mat: 1, at: [-0.06, 0.86, 0], size: [0.025, 0.03, 0.025], rot: [0, 0, 0], path: null },
  ],
};

describe("free AI models (Banane als Schwert)", () => {
  it("normalizes AI answers safely", () => {
    const f = normalizeFree({ materials: [{ color: "nope" }], parts: [{ shape: "box", mat: 9, at: [9, 0], size: [-1, 5, 0.1], rot: [0, 0, 999] }, { shape: "rocket" }, { shape: "tube", path: [[0, 0, 0]] }] })!;
    expect(f.parts).toHaveLength(1);
    expect(f.parts[0].mat).toBe(0);
    expect(f.parts[0].at).toEqual([1.6, 0, 0]);
    expect(f.parts[0].size[0]).toBeGreaterThan(0);
    expect(f.parts[0].size[1]).toBe(1.6);
    expect(f.materials[0].color).toMatch(/^#[0-9a-f]{6}$/);
    expect(normalizeFree({ parts: [] })).toBeUndefined();
    expect(normalizeFree(null)).toBeUndefined();
    const many = normalizeFree({ materials: [{ color: "#ffffff" }], parts: Array.from({ length: 200 }, () => ({ shape: "sphere", mat: 0, at: [0, 0, 0], size: [0.1, 0.1, 0.1], rot: [0, 0, 0] })) })!;
    expect(many.parts.length).toBe(MAX_FREE_PARTS);
  });

  it("builds every shape into a closed, lit mesh within the FPS budget", () => {
    const f = normalizeFree({
      materials: [{ color: "#ff0000" }, { color: "#00ff00" }, { color: "#0000ff", glow: true }],
      parts: ["box", "sphere", "cylinder", "cone", "capsule", "torus"].map((shape, i) => ({ shape, mat: i % 3, at: [0, i * 0.1, 0], size: [0.1, 0.2, 0.05], rot: [10, 20, 30] })).concat([banana.parts[0] as never]),
    })!;
    const parts = buildFreeParts(f);
    expect(parts.map((p) => p.part).sort()).toEqual(["blade", "grip", "guard"]);
    for (const p of parts) {
      expect(p.pos.length).toBe(p.nrm.length);
      expect(p.uv.length / 2).toBe(p.pos.length / 3);
      expect(p.pos.every(Number.isFinite)).toBe(true);
      expect(Math.max(...p.idx)).toBeLessThan(p.pos.length / 3);
    }
    const big = normalizeFree({ materials: [{ color: "#ffffff" }], parts: Array.from({ length: 48 }, () => ({ shape: "tube", mat: 0, at: [0, 0, 0], size: [0.1, 0.1, 0.1], rot: [0, 0, 0], path: Array.from({ length: 12 }, (_, k) => [Math.sin(k), k * 0.1, 0]) })) })!;
    expect(triangles(buildFreeParts(big))).toBeLessThanOrEqual(FREE_MAX_TRIANGLES);
  });

  it("a banana replaces the sword geometry but is held and exported like the base model", () => {
    const spec = normalizeTool({ ...defaultTool("blade", "knife"), free: banana });
    expect(spec.free?.parts).toHaveLength(3);
    const m = gameMesh(spec);
    expect(m.idx.length).toBeGreaterThan(300);
    expect(m.hand?.idx.length).toBeGreaterThan(0);
    // switching to a base model drops the own shape
    expect(withModel(spec, "blade", "katana").free).toBeUndefined();
    // the AI sees the current own shape, so it can edit it
    expect((forAi(spec) as { free: unknown }).free).toBeTruthy();
  });

  it("an AI answer with free builds an own model; free: null goes back to the base model", () => {
    const cur = defaultTool("blade", "knife");
    const ai = { ...forAi(cur), free: banana, name: "Banane" };
    const { spec } = merge(cur, ai, "banane als schwert");
    expect(spec.kind === "tool" && spec.free?.parts.length).toBe(3);
    const back = merge(spec, { ...forAi(spec), free: null }, "wieder normal");
    expect(back.spec.kind === "tool" && back.spec.free).toBeUndefined();
  });
});
