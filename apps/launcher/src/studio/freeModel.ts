// Free-form models: the AI can build ANY held object ("eine Banane als Schwert", "Fisch als Axt") out
// of simple 3D shapes. The AI only writes this small parts list; OBI code turns it into the same
// smooth mesh format as the base models, so preview, export and the game mod need nothing new.
// Limits keep it light for FPS: at most MAX_FREE_PARTS shapes and FREE_MAX_TRIANGLES triangles.
import { Builder, MeshPart, PartName, V3, lathe, lerp, mergeParts, mm, rotX, rotY, rotZ, sweep, triangles, xform } from "./meshKit";

export const FREE_SHAPES = ["box", "sphere", "cylinder", "cone", "capsule", "torus", "tube"] as const;
export type FreeShape = (typeof FREE_SHAPES)[number];
export const FREE_SHINES = ["matte", "satin", "polished", "mirror"] as const;
export const MAX_FREE_PARTS = 48;
export const MAX_FREE_MATERIALS = 5;
export const FREE_MAX_TRIANGLES = 24000;
/** Materials go into the five paint areas of the tool atlas (same texture layout as the base models). */
export const FREE_AREAS: PartName[] = ["blade", "guard", "grip", "pommel", "gem"];

export interface FreeMaterial { color: string; color2: string | null; shine: (typeof FREE_SHINES)[number]; glow: boolean }
/**
 * One shape. Units like the base models (a normal sword is about 1.3 long). The hand holds the
 * object at the origin; +y points away from the hand (the tip), x is across, z is the thickness.
 * size = full extent on x, y, z. rot = degrees around x, then y, then z.
 * torus: ring in the xy plane, size[0] = outer diameter, size[1] = tube thickness.
 * tube: bent tube through `path` (points relative to `at`), radius size[0]/2 at the start → size[1]/2 at the end.
 */
export interface FreePart { shape: FreeShape; mat: number; at: V3; size: V3; rot: V3; path: V3[] | null }
export interface FreeModel { materials: FreeMaterial[]; parts: FreePart[] }

const HEX = /^#[0-9a-f]{6}$/i;
const num = (v: unknown, lo: number, hi: number, d: number) => (typeof v === "number" && Number.isFinite(v) ? Math.min(hi, Math.max(lo, v)) : d);
const v3 = (v: unknown, lo: number, hi: number, d: number): V3 => {
  const a = Array.isArray(v) ? v : [];
  return [num(a[0], lo, hi, d), num(a[1], lo, hi, d), num(a[2], lo, hi, d)];
};

/** Anything (AI answer, saved file) → a safe model, or undefined when nothing usable is in it. */
export function normalizeFree(raw: unknown): FreeModel | undefined {
  if (!raw || typeof raw !== "object") return undefined;
  const o = raw as Record<string, unknown>;
  const mats = (Array.isArray(o.materials) ? o.materials : []).slice(0, MAX_FREE_MATERIALS).map((m): FreeMaterial => {
    const x = (m && typeof m === "object" ? m : {}) as Record<string, unknown>;
    const color = typeof x.color === "string" && HEX.test(x.color) ? x.color.toLowerCase() : "#c4c8cf";
    const color2 = typeof x.color2 === "string" && HEX.test(x.color2) ? x.color2.toLowerCase() : null;
    const shine = (FREE_SHINES as readonly unknown[]).includes(x.shine) ? (x.shine as FreeMaterial["shine"]) : "satin";
    return { color, color2, shine, glow: x.glow === true };
  });
  if (!mats.length) mats.push({ color: "#c4c8cf", color2: null, shine: "satin", glow: false });
  const parts: FreePart[] = [];
  for (const p of Array.isArray(o.parts) ? o.parts : []) {
    if (parts.length >= MAX_FREE_PARTS) break;
    const x = (p && typeof p === "object" ? p : {}) as Record<string, unknown>;
    if (!(FREE_SHAPES as readonly unknown[]).includes(x.shape)) continue;
    const shape = x.shape as FreeShape;
    const path = shape === "tube" && Array.isArray(x.path) ? x.path.slice(0, 12).map((q) => v3(q, -1.6, 1.6, 0)) : null;
    if (shape === "tube" && (!path || path.length < 2)) continue;
    parts.push({
      shape,
      mat: Math.round(num(x.mat, 0, mats.length - 1, 0)),
      at: v3(x.at, -1.6, 1.6, 0),
      size: v3(x.size, 0.004, 1.6, 0.05),
      rot: v3(x.rot, -360, 360, 0),
      path,
    });
  }
  return parts.length ? { materials: mats, parts } : undefined;
}

// ---------------- shapes ----------------
const SEG = 18;
function ellipsoid(b: Builder, s: V3) {
  const rx = s[0] / 2, ry = s[1] / 2, prof: [number, number][] = [];
  for (let i = 0; i <= 10; i++) { const a = -Math.PI / 2 + (i / 10) * Math.PI; prof.push([Math.cos(a) * rx, Math.sin(a) * ry]); }
  lathe(b, prof, SEG, undefined, s[2] / s[0]);
}
function cylinder(b: Builder, s: V3, top = 1) {
  const r = s[0] / 2, h = s[1] / 2, e = Math.min(r, h) * 0.12;
  const prof: [number, number][] = [[0, -h], [r - e, -h], [r, -h + e], [r * lerp(1, top, 0.98) || 0.0001, h - e], [Math.max(0, r * top - e), h], [0, h]];
  lathe(b, prof, SEG, undefined, s[2] / s[0]);
}
function capsule(b: Builder, s: V3) {
  const r = s[0] / 2, h = Math.max(s[1] / 2, r), prof: [number, number][] = [];
  for (let i = 0; i <= 5; i++) { const a = -Math.PI / 2 + (i / 5) * (Math.PI / 2); prof.push([Math.cos(a) * r, -h + r + Math.sin(a) * r]); }
  for (let i = 0; i <= 5; i++) { const a = (i / 5) * (Math.PI / 2); prof.push([Math.cos(a) * r, h - r + Math.sin(a) * r]); }
  lathe(b, prof, SEG, undefined, s[2] / s[0]);
}
function box(b: Builder, s: V3) {
  const [x, y, z] = [s[0] / 2, s[1] / 2, s[2] / 2];
  const faces: [V3, V3, V3, V3, V3][] = [
    [[1, 0, 0], [x, -y, -z], [x, y, -z], [x, y, z], [x, -y, z]],
    [[-1, 0, 0], [-x, -y, z], [-x, y, z], [-x, y, -z], [-x, -y, -z]],
    [[0, 1, 0], [-x, y, -z], [-x, y, z], [x, y, z], [x, y, -z]],
    [[0, -1, 0], [-x, -y, z], [-x, -y, -z], [x, -y, -z], [x, -y, z]],
    [[0, 0, 1], [x, -y, z], [x, y, z], [-x, y, z], [-x, -y, z]],
    [[0, 0, -1], [-x, -y, -z], [-x, y, -z], [x, y, -z], [x, -y, -z]],
  ];
  for (const [n, a, c, d, e] of faces) {
    const i = b.v(a, n, 0, 0), j = b.v(c, n, 0, 1), k = b.v(d, n, 1, 1), l = b.v(e, n, 1, 0);
    b.tri(i, j, k); b.tri(i, k, l);
  }
}
function torus(b: Builder, s: V3) {
  const t = Math.min(s[1], s[0] * 0.45) / 2, R = Math.max(s[0] / 2 - t, t * 0.5);
  const path: V3[] = [];
  for (let i = 0; i <= 28; i++) { const a = (i / 28) * Math.PI * 2; path.push([Math.cos(a) * R, Math.sin(a) * R, 0]); }
  sweep(b, path, () => [t, t], 10);
}
/** Catmull-Rom through the points, so a few points already give a smooth bend (banana, horn, hook). */
function smoothPath(p: V3[]): V3[] {
  if (p.length === 2) return [p[0], [(p[0][0] + p[1][0]) / 2, (p[0][1] + p[1][1]) / 2, (p[0][2] + p[1][2]) / 2], p[1]];
  const out: V3[] = [];
  for (let i = 0; i < p.length - 1; i++) {
    const a = p[Math.max(0, i - 1)], b = p[i], c = p[i + 1], d = p[Math.min(p.length - 1, i + 2)];
    for (let k = 0; k < 6; k++) {
      const t = k / 6, t2 = t * t, t3 = t2 * t;
      out.push([0, 1, 2].map((j) => 0.5 * (2 * b[j] + (-a[j] + c[j]) * t + (2 * a[j] - 5 * b[j] + 4 * c[j] - d[j]) * t2 + (-a[j] + 3 * b[j] - 3 * c[j] + d[j]) * t3)) as V3);
    }
  }
  out.push(p[p.length - 1]);
  return out;
}
function tube(b: Builder, s: V3, path: V3[]) {
  const pts = smoothPath(path);
  // rounded ends: the radius closes over the first and last few percent
  sweep(b, pts, (t) => { const r = lerp(s[0], s[1], t) / 2, end = Math.min(1, t / 0.04, (1 - t) / 0.04); const k = Math.sqrt(Math.max(0.02, 1 - (1 - end) ** 2)); return [r * k, r * k * (s[2] / Math.max(s[0], 0.004))]; }, 12);
}

/** Parts list → mesh parts (one per paint area), in the upright model space of the tool kit. */
export function buildFreeParts(m: FreeModel): MeshPart[] {
  const out: MeshPart[] = [];
  for (const p of m.parts) {
    const b = new Builder(FREE_AREAS[p.mat] ?? "blade");
    switch (p.shape) {
      case "box": box(b, p.size); break;
      case "sphere": ellipsoid(b, p.size); break;
      case "cylinder": cylinder(b, p.size); break;
      case "cone": cylinder(b, p.size, 0); break;
      case "capsule": capsule(b, p.size); break;
      case "torus": torus(b, p.size); break;
      case "tube": tube(b, [p.size[0], p.size[1], Math.max(p.size[0], p.size[2])], p.path!); break;
    }
    const d = Math.PI / 180;
    const r = mm(rotZ(p.rot[2] * d), mm(rotY(p.rot[1] * d), rotX(p.rot[0] * d)));
    out.push(xform(b.done(), r, p.at));
  }
  // safety net for FPS: drop shapes from the end until the model fits
  let parts = mergeParts(out);
  for (let n = out.length - 1; triangles(parts) > FREE_MAX_TRIANGLES && n > 0; n--) parts = mergeParts(out.slice(0, n));
  return parts;
}

/** Short text for the chat ("Eigenes Modell aus 12 Formen"). */
export const freeSummary = (m: FreeModel, de: boolean) => de ? `aus ${m.parts.length} Formen` : `${m.parts.length} shapes`;
