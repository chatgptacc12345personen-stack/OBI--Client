// Smooth 3D sword generator. Pure math, no three.js: the same triangles are shown in the preview
// and written for the game mod. Sword stands upright: pommel at y=0, tip at the top, x = across the
// blade, z = blade thickness. Units: a normal sword is about 1.3 long.
import type { SwordSpec } from "./swordSpec";

import { Builder, MeshPart, V3, add, cross, gem, grid, lathe, lerp, mul, norm, smooth, sub, sweep } from "./meshKit";
export type { MeshPart, PartName } from "./meshKit";

// ---------------- Blade ----------------
const BLADE_LEN = { short: 0.62, normal: 0.88, long: 1.08, huge: 1.3 };
const HALF_W = { thin: 0.04, normal: 0.056, wide: 0.078 };

interface Outline { xl: number; xr: number } // left/right outline at a station
export interface BladeShape {
  length: number;
  single: boolean; // single-edged: left side is the blunt spine
  thick: number; // half thickness at the base
  fuller: number; // fuller length 0..1 (0 = none)
  diamond: boolean; // diamond cross-section (rapier)
  at: (s: number) => Outline;
}

export function bladeShape(spec: SwordSpec): BladeShape {
  const L0 = BLADE_LEN[spec.length], w = HALF_W[spec.width];
  const tipTaper = (s: number, from: number, pow = 0.65) => (s < from ? 1 : Math.pow(Math.max(0, 1 - (s - from) / (1 - from)), pow));
  const sym = (hw: number, cx = 0): Outline => ({ xl: cx - hw, xr: cx + hw });
  switch (spec.blade) {
    case "long":
      return { length: L0 * 1.12, single: false, thick: 0.013, fuller: 0.72, diamond: false, at: (s) => sym(w * 0.86 * (1 - 0.3 * s) * tipTaper(s, 0.9)) };
    case "broad":
      return { length: L0 * 1.02, single: false, thick: 0.016, fuller: 0.6, diamond: false, at: (s) => sym(w * 1.45 * (1 - 0.12 * s) * tipTaper(s, 0.86, 0.5)) };
    case "katana": {
      const hw = w * 0.62;
      return {
        length: L0 * 1.08, single: true, thick: 0.017, fuller: 0, diamond: false,
        at: (s) => {
          const cx = -0.075 * L0 * s * s; // curves back towards the spine
          if (s < 0.9) return { xl: cx - hw, xr: cx + hw * (1 - 0.15 * s) };
          const k = (s - 0.9) / 0.1; // kissaki: edge sweeps up into the spine
          return { xl: cx - hw + hw * 0.4 * k * k, xr: cx - hw + hw * 0.4 * k * k + 2 * hw * 0.85 * Math.sqrt(Math.max(0, 1 - k * k)) };
        },
      };
    }
    case "sabre": {
      const hw = w * 0.72;
      return {
        length: L0 * 1.02, single: true, thick: 0.015, fuller: 0.55, diamond: false,
        at: (s) => {
          const cx = -0.12 * L0 * s * s;
          const t = tipTaper(s, 0.82, 0.8);
          return { xl: cx - hw * (s < 0.82 ? 1 : 0.4 + 0.6 * t), xr: cx - hw + 2 * hw * (1 - 0.1 * s) * t };
        },
      };
    }
    case "scimitar": {
      return {
        length: L0 * 0.98, single: true, thick: 0.014, fuller: 0, diamond: false,
        at: (s) => {
          const cx = -0.16 * L0 * s * s;
          const hw = w * (0.62 + 0.85 * smooth(0, 0.78, s));
          const t = tipTaper(s, 0.78, 0.55);
          return { xl: cx - w * 0.62 + (s > 0.78 ? (s - 0.78) * 0.4 * w : 0), xr: cx - w * 0.62 + 2 * hw * t };
        },
      };
    }
    case "rapier":
      return { length: L0 * 1.18, single: false, thick: 0.011, fuller: 0, diamond: true, at: (s) => sym(w * 0.3 * (1 - 0.55 * s) * tipTaper(s, 0.92)) };
    case "cleaver": {
      const hw = w * 1.55;
      return {
        length: L0 * 0.86, single: true, thick: 0.014, fuller: 0, diamond: false,
        at: (s) => {
          const ww = 2 * hw * (0.82 + 0.18 * smooth(0, 0.3, s));
          if (s < 0.9) return { xl: -hw, xr: -hw + ww };
          const k = (s - 0.9) / 0.1; // angled clip from the edge corner up to the spine
          return { xl: -hw, xr: -hw + ww * (1 - k * 0.97) };
        },
      };
    }
    case "serrated":
      return {
        length: L0, single: false, thick: 0.014, fuller: 0.6, diamond: false,
        at: (s) => {
          const hw = w * 1.05 * (1 - 0.15 * s) * tipTaper(s, 0.86);
          const tooth = s > 0.06 && s < 0.78 ? 0.32 * hw * (1 - ((s * 15) % 1)) : 0; // saw teeth on the left
          return { xl: -hw - tooth, xr: hw };
        },
      };
    case "leaf":
      return { length: L0 * 0.95, single: false, thick: 0.014, fuller: 0.45, diamond: false, at: (s) => sym(w * (0.72 + 0.62 * Math.sin(Math.PI * Math.min(1, s / 0.62) * 0.5)) * tipTaper(s, 0.62, 0.85)) };
    case "flame":
      return {
        length: L0 * 1.05, single: false, thick: 0.013, fuller: 0, diamond: false,
        at: (s) => {
          const hw = w * 0.95 * (1 - 0.25 * s) * tipTaper(s, 0.88);
          return sym(hw, w * 0.42 * Math.sin(s * Math.PI * 8) * smooth(0.05, 0.2, s) * (1 - s));
        },
      };
    case "falchion":
      return {
        length: L0 * 0.92, single: true, thick: 0.015, fuller: 0, diamond: false,
        at: (s) => {
          const hw = w * (0.85 + 0.55 * s);
          if (s < 0.8) return { xl: -w * 0.85, xr: -w * 0.85 + 2 * hw };
          const k = (s - 0.8) / 0.2; // clipped point: spine drops, edge rises
          return { xl: -w * 0.85 + 2 * hw * 0.55 * k, xr: -w * 0.85 + 2 * hw * (1 - 0.45 * k * k) };
        },
      };
    case "karambit": {
      // short claw knife: the blade hooks forward, sharp edge on the inside of the curve
      const L = L0 * 0.62;
      return {
        length: L, single: true, thick: 0.013, fuller: 0, diamond: false,
        at: (s) => {
          const cx = 0.42 * L * s * s;
          const hw = w * 0.95 * (1 - 0.25 * s) * tipTaper(s, 0.55, 0.75);
          return { xl: cx - hw, xr: cx + hw * 0.9 };
        },
      };
    }
    case "dagger":
      return { length: L0 * 0.55, single: false, thick: 0.013, fuller: 0.5, diamond: false, at: (s) => sym(w * 1.1 * (1 - 0.2 * s) * tipTaper(s, 0.7, 0.8)) };
    default:
      return { length: L0, single: false, thick: 0.014, fuller: 0.68, diamond: false, at: (s) => sym(w * (1 - 0.2 * s) * tipTaper(s, 0.86)) };
  }
}

/** Half thickness across the blade (u 0..1, left→right). Bevels to sharp edges, optional fuller groove. */
function thickness(sh: BladeShape, s: number, u: number, width: number): number {
  const th = sh.thick * (1 - 0.6 * s);
  if (sh.diamond) return Math.max(0.0008, th * (1 - Math.abs(2 * u - 1)) + 0.0008);
  const bevel = Math.min(0.42, 0.03 / Math.max(width, 0.001)); // bevel width as part of the blade width
  let z = th;
  if (u > 1 - bevel) z = lerp(th, 0.0012, smooth(1 - bevel, 1, u)); // right edge always sharp
  if (!sh.single && u < bevel) z = lerp(th, 0.0012, smooth(bevel, 0, u));
  if (sh.single && u < 0.08) z = th * (0.82 + 0.18 * Math.sin((u / 0.08) * Math.PI * 0.5)); // rounded spine
  if (sh.fuller > 0 && s < sh.fuller) {
    const c = sh.single ? 0.32 : 0.5, fw = sh.single ? 0.12 : 0.13;
    const d = Math.abs(u - c) / fw;
    if (d < 1) z -= th * 0.38 * (0.5 + 0.5 * Math.cos(d * Math.PI)) * smooth(sh.fuller, sh.fuller - 0.08, s) * smooth(0, 0.04, s);
  }
  return Math.max(0.0008, z);
}

function blade(spec: SwordSpec, y0: number, stations = 96, cols = 18): MeshPart {
  const sh = bladeShape(spec);
  const b = new Builder("blade");
  const top: V3[][] = [], bot: V3[][] = [], uvT: [number, number][][] = [];
  for (let i = 0; i <= stations; i++) {
    const s = i / stations;
    const { xl, xr } = sh.at(s);
    const width = Math.max(0, xr - xl);
    const rt: V3[] = [], rb: V3[] = [], ru: [number, number][] = [];
    for (let j = 0; j <= cols; j++) {
      const u = j / cols;
      const x = lerp(xl, xr, u), z = s >= 0.999 ? 0.0006 : thickness(sh, s, u, width);
      rt.push([x, y0 + s * sh.length, z]);
      rb.push([x, y0 + s * sh.length, -z]);
      ru.push([u, s]);
    }
    top.push(rt); bot.push(rb); uvT.push(ru);
  }
  grid(b, top, uvT, true);
  grid(b, bot, uvT, false);
  // sides (spine and edges) join the two faces
  for (const j of [0, cols]) {
    const pts = top.map((r, i) => [r[j], bot[i][j]]);
    const uvs = top.map((_, i) => [[j / cols, i / stations], [j / cols, i / stations]] as [number, number][]);
    grid(b, pts, uvs, j === 0);
  }
  // base cap (sits inside the guard)
  grid(b, [top[0], bot[0]], [uvT[0], uvT[0]], false);
  return b.done();
}

// ---------------- Guard ----------------
function guard(spec: SwordSpec, y: number, bladeHalfW: number): MeshPart[] {
  const b = new Builder("guard");
  const out: MeshPart[] = [];
  const g = Math.max(0.15, bladeHalfW * 2.6);
  const line = (n: number, f: (t: number) => V3) => Array.from({ length: n }, (_, i) => f(i / (n - 1)));
  const ball = (p: V3, r: number) => lathe(b, Array.from({ length: 9 }, (_, i) => { const a = (i / 8) * Math.PI; return [Math.sin(a) * r, -Math.cos(a) * r] as [number, number]; }), 12, undefined, 1, p);
  const collar = () => lathe(b, [[0, -0.012], [0.03, -0.012], [0.034, 0], [0.03, 0.014], [0, 0.014]], 20, undefined, 0.75, [0, y, 0]);
  switch (spec.guard) {
    case "none":
      collar();
      break;
    case "cross":
      sweep(b, line(24, (t) => [lerp(-g, g, t), y, 0]), (t) => { const e = Math.abs(2 * t - 1); return [0.017 + 0.007 * e * e, 0.019]; });
      ball([-g, y, 0], 0.024); ball([g, y, 0], 0.024);
      break;
    case "curved":
      sweep(b, line(28, (t) => { const x = lerp(-g * 1.05, g * 1.05, t); return [x, y + 0.07 * Math.pow(Math.abs(x) / g, 2.2), 0]; }), (t) => { const e = Math.abs(2 * t - 1); return [0.02 - 0.009 * e, 0.019 - 0.007 * e]; });
      ball([-g * 1.05, y + 0.077, 0], 0.016); ball([g * 1.05, y + 0.077, 0], 0.016);
      break;
    case "wings":
      sweep(b, line(10, (t) => [lerp(-0.06, 0.06, t), y, 0]), () => [0.024, 0.022]);
      for (const side of [-1, 1])
        for (let f = 0; f < 3; f++) {
          const reach = g * (1.15 - f * 0.22), lift = 0.05 + f * 0.05;
          sweep(b, line(16, (t) => [side * (0.04 + t * reach), y - 0.01 + lift * Math.sin(t * Math.PI * 0.6) + t * t * 0.04 * f, -0.004 * f]),
            (t) => [0.016 * (1 - t) + 0.002, 0.012 * (1 - t) + 0.002]);
        }
      break;
    case "disc":
      lathe(b, [[0, -0.011], [g * 0.5, -0.011], [g * 0.56, -0.006], [g * 0.56, 0.006], [g * 0.5, 0.011], [0, 0.011]], 32, (th, i) => (i >= 2 && i <= 3 ? 0.006 * Math.cos(th * 8) : 0), 0.78, [0, y, 0]);
      break;
    case "crescent":
      sweep(b, line(30, (t) => { const a = lerp(-1.25, 1.25, t); return [Math.sin(a) * g * 0.85, y + 0.085 * (1 - Math.cos(a)) - 0.012, 0]; }), (t) => { const e = Math.abs(2 * t - 1); return [0.022 * (1 - e * 0.85), 0.017 * (1 - e * 0.7)]; });
      break;
    case "spiked":
      sweep(b, line(24, (t) => [lerp(-g, g, t), y, 0]), () => [0.02, 0.021]);
      for (const side of [-1, 1]) {
        for (const [dx, dy, l] of [[g, 0, 0.06], [g * 0.55, 0.012, 0.045], [g * 0.55, -0.012, 0.04]] as V3[]) {
          const dir = norm([side * 0.9, dy > 0 ? 0.6 : dy < 0 ? -0.5 : 0.15, 0]);
          sweep(b, line(8, (t) => add([side * dx, y + dy, 0], mul(dir, t * l))), (t) => [0.016 * (1 - t) + 0.0008, 0.016 * (1 - t) + 0.0008]);
        }
      }
      break;
    case "ornate": {
      sweep(b, line(30, (t) => { const x = lerp(-g, g, t); return [x, y + 0.05 * Math.pow(Math.abs(x) / g, 2), 0]; }), (t) => { const e = Math.abs(2 * t - 1); return [0.019 - 0.006 * e, 0.018 - 0.006 * e]; });
      for (const side of [-1, 1]) // spiral curls at the ends
        sweep(b, line(26, (t) => { const a = t * Math.PI * 1.6, r = 0.04 * (1 - t * 0.6); return [side * (g + Math.sin(a) * r), y + 0.05 + 0.04 - Math.cos(a) * r - 0.04 * 0, 0]; }), (t) => [0.011 * (1 - t * 0.6), 0.011 * (1 - t * 0.6)]);
      // centre setting with a gem
      lathe(b, [[0, -0.03], [0.026, -0.03], [0.03, 0], [0.026, 0.03], [0, 0.03]], 20, undefined, 0.55, [0, y, 0]);
      const gb = new Builder("gem");
      gem(gb, [0, y, 0.014], 0.017, 0.012, 8, true);
      gem(gb, [0, y, -0.014], 0.017, -0.012, 8, true);
      out.push(gb.done());
      break;
    }
  }
  out.unshift(b.done());
  return out;
}

// ---------------- Grip ----------------
function grip(spec: SwordSpec, y0: number, length: number): MeshPart {
  const b = new Builder("grip");
  const rings = Math.max(12, Math.round(length * 160));
  const prof: [number, number][] = [];
  for (let i = 0; i <= rings; i++) {
    const t = i / rings;
    prof.push([0.021 * (1 - 0.1 * Math.sin(t * Math.PI)) + (i === 0 || i === rings ? -0.004 : 0), y0 + t * length]);
  }
  const k = rings / 3;
  const relief: Record<SwordSpec["grip"], (th: number, i: number) => number> = {
    leather: (th, i) => 0.0028 * Math.pow(Math.max(0, Math.sin(th + (i / rings) * Math.PI * 2 * k * 0.33 * 3)), 6) - 0.0008 * Math.cos(i * 1.1),
    cord: (th, i) => 0.0026 * Math.max(Math.abs(Math.sin(th * 2 + i * 0.8)), Math.abs(Math.sin(th * 2 - i * 0.8))) - 0.0012,
    wood: (th) => 0.0012 * Math.cos(th * 8),
    metal: (_th, i) => (i % 4 === 0 ? 0.0024 : 0),
    bone: (_th, i) => 0.0034 * Math.pow(Math.sin((i / rings) * Math.PI * 4), 2),
  };
  lathe(b, prof, 24, (th, i) => (i === 0 || i === rings ? 0 : relief[spec.grip](th, i)), 0.82);
  return b.done();
}

// ---------------- Pommel ----------------
function pommel(spec: SwordSpec, yTop: number): { parts: MeshPart[]; bottom: number } {
  const b = new Builder("pommel");
  const parts: MeshPart[] = [];
  const sphere = (cy: number, r: number, sz = 1) => lathe(b, Array.from({ length: 11 }, (_, i) => { const a = (i / 10) * Math.PI; return [Math.sin(a) * r, cy - Math.cos(a) * r] as [number, number]; }), 20, undefined, sz);
  let bottom = yTop;
  switch (spec.pommel) {
    case "none":
      lathe(b, [[0, yTop - 0.012], [0.02, yTop - 0.012], [0.024, yTop - 0.004], [0.022, yTop]], 20, undefined, 0.82);
      bottom = yTop - 0.012;
      break;
    case "round":
      sphere(yTop - 0.03, 0.034, 0.9);
      bottom = yTop - 0.064;
      break;
    case "spike":
      lathe(b, [[0.022, yTop], [0.03, yTop - 0.012], [0.02, yTop - 0.03], [0.004, yTop - 0.085], [0, yTop - 0.088]], 16, undefined, 0.8);
      bottom = yTop - 0.088;
      break;
    case "ring": {
      lathe(b, [[0.022, yTop], [0.018, yTop - 0.01], [0.016, yTop - 0.014]], 16, undefined, 0.8);
      const c: V3 = [0, yTop - 0.05, 0];
      sweep(b, Array.from({ length: 33 }, (_, i) => { const a = (i / 32) * Math.PI * 2; return [c[0] + Math.sin(a) * 0.032, c[1] + Math.cos(a) * 0.032, 0] as V3; }), () => [0.009, 0.009], 10);
      bottom = yTop - 0.092;
      break;
    }
    case "disc": {
      // wheel pommel facing forward: lathe around y, then swap y/z
      const tmp = new Builder("pommel");
      lathe(tmp, [[0, -0.014], [0.04, -0.014], [0.046, -0.006], [0.046, 0.006], [0.04, 0.014], [0, 0.014]], 28);
      const cy = yTop - 0.044;
      for (let i = 0; i < tmp.pos.length; i += 3) {
        const [x, yy, z] = [tmp.pos[i], tmp.pos[i + 1], tmp.pos[i + 2]];
        tmp.pos[i + 1] = cy + z; tmp.pos[i + 2] = yy; tmp.pos[i] = x;
        const [nx, ny, nz] = [tmp.nrm[i], tmp.nrm[i + 1], tmp.nrm[i + 2]];
        tmp.nrm[i + 1] = nz; tmp.nrm[i + 2] = ny; tmp.nrm[i] = nx;
      }
      // swapping two axes mirrors the mesh: reverse triangle order to keep faces outward
      for (let i = 0; i < tmp.idx.length; i += 3) [tmp.idx[i + 1], tmp.idx[i + 2]] = [tmp.idx[i + 2], tmp.idx[i + 1]];
      const base = b.count;
      b.pos.push(...tmp.pos); b.nrm.push(...tmp.nrm); b.uv.push(...tmp.uv); b.idx.push(...tmp.idx.map((x) => x + base));
      const gb = new Builder("gem");
      gem(gb, [0, cy, 0.014], 0.02, 0.009, 8, true);
      gem(gb, [0, cy, -0.014], 0.02, -0.009, 8, true);
      parts.push(gb.done());
      bottom = cy - 0.046;
      break;
    }
    case "gem":
    case "claw": {
      lathe(b, [[0.022, yTop], [0.03, yTop - 0.01], [0.026, yTop - 0.02], [0.012, yTop - 0.026]], 16, undefined, 0.85);
      const gb = new Builder("gem");
      const cy = yTop - 0.05;
      gem(gb, [0, cy, 0], 0.03, 0.028, 8);
      parts.push(gb.done());
      if (spec.pommel === "claw")
        for (let k = 0; k < 4; k++) {
          const a = (k / 4) * Math.PI * 2 + Math.PI / 4;
          sweep(b, Array.from({ length: 12 }, (_, i) => { const t = i / 11, ang = lerp(0.2, 2.6, t), r = 0.034; return [Math.cos(a) * Math.sin(ang) * r, cy + 0.024 - (1 - Math.cos(ang)) * r * 0.9, Math.sin(a) * Math.sin(ang) * r] as V3; }),
            (t) => [0.008 * (1 - t * 0.7), 0.008 * (1 - t * 0.7)], 8);
        }
      bottom = cy - 0.03;
      break;
    }
  }
  parts.unshift(b.done());
  return { parts, bottom };
}

export interface SwordMesh { parts: MeshPart[]; minY: number; maxY: number; bladeStart: number; bladeLength: number }

export function gripLength(spec: SwordSpec) {
  if (spec.blade === "dagger") return 0.16;
  if (spec.blade === "karambit") return 0.2;
  if (spec.blade === "broad" || spec.length === "huge") return 0.34;
  if (spec.blade === "katana") return 0.3;
  return 0.24;
}

/** The complete sword. Guard sits at y = 0; grip and pommel below, blade above. */
export function buildSwordMesh(spec: SwordSpec, detail: "preview" | "game" = "preview"): SwordMesh {
  const sh = bladeShape(spec);
  const base = sh.at(0);
  const halfW = Math.max(Math.abs(base.xl), Math.abs(base.xr));
  const guardTop = spec.guard === "none" ? 0.014 : spec.guard === "disc" ? 0.011 : 0.016;
  const parts: MeshPart[] = [];
  parts.push(blade(spec, guardTop - 0.004, detail === "game" ? 72 : 110, detail === "game" ? 14 : 20));
  parts.push(...guard(spec, 0, halfW));
  const gl = gripLength(spec);
  parts.push(grip(spec, -0.012 - gl, gl));
  const p = pommel(spec, -0.012 - gl);
  parts.push(...p.parts);
  return { parts: parts.filter((x) => x.idx.length), minY: p.bottom, maxY: guardTop - 0.004 + sh.length, bladeStart: guardTop, bladeLength: sh.length };
}

export const triangleCount = (m: SwordMesh) => m.parts.reduce((s, p) => s + p.idx.length / 3, 0);
