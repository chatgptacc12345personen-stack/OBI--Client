// Smooth 3D base models for every tool slot. Each model is built upright (grip along y, working end
// at the top, x = across, z = thickness), in the same units as the swords (a normal sword ≈ 1.3).
// One generator per base model; the spec only changes proportions, paint and parts around it.
// The fake hand (handMesh.ts) is fitted around `grip` afterwards.
import {
  Builder, MeshPart, RibbonOpts, V3, alignY, bounds, gem, lathe, lerp, mergeParts, ribbon, rotAxis, rotY, rotZ, smooth, sweep, triangles, xform,
} from "./meshKit";
import type { ToolSpec } from "./toolSpec";
import { buildFreeParts } from "./freeModel";

export interface ToolMesh {
  parts: MeshPart[];
  /** centre of the hand's grip (fist) and the radius of the handle there */
  grip: V3;
  gripR: number;
  /** model is held with the working end pointing down by default (karambit: index finger in the ring) */
  lo: V3;
  hi: V3;
  /** point the model spins around in the fingers (karambit: its ring); default: the grip */
  spinAt?: V3;
}

type Handle = ToolSpec["handle"];

// ---------------- shared pieces ----------------
/** Handle along y with a surface that tells the material (finger grooves, wraps, rings …). */
function handle(b: Builder, y0: number, y1: number, r: number, style: Handle, scaleZ = 1, grooves = 0) {
  const L = y1 - y0, rings = Math.max(14, Math.round(L * 150));
  const prof: [number, number][] = [];
  for (let i = 0; i <= rings; i++) {
    const t = i / rings;
    let rr = r * (1 - 0.06 * Math.sin(t * Math.PI));
    if (grooves) rr *= 1 - 0.09 * Math.pow(Math.max(0, Math.sin(t * Math.PI * grooves)), 2) * smooth(0, 0.1, t) * smooth(1, 0.75, t);
    if (i === 0 || i === rings) rr *= 0.86;
    prof.push([rr, y0 + t * L]);
  }
  const relief: Record<Handle, (th: number, i: number) => number> = {
    rubber: (th, i) => 0.0007 * Math.sin(th * 14) * Math.sin(i * 1.7),
    wrap: (th, i) => 0.0024 * Math.max(Math.abs(Math.sin(th * 2 + i * 0.8)), Math.abs(Math.sin(th * 2 - i * 0.8))) - 0.0011,
    wood: (th) => 0.0009 * Math.cos(th * 7),
    metal: (_th, i) => (i % 5 === 0 ? 0.0022 : 0),
    carbon: () => 0,
    bone: (_th, i) => 0.0028 * Math.pow(Math.sin((i / rings) * Math.PI * 5), 2),
  };
  lathe(b, prof, 22, (th, i) => (i === 0 || i === rings ? 0 : relief[style](th, i)), scaleZ);
}

/** Round cap / pommel at the bottom of a handle. */
function cap(b: Builder, y: number, r: number, h: number, scaleZ = 1) {
  lathe(b, [[r * 0.9, y], [r * 1.12, y - h * 0.3], [r * 0.95, y - h * 0.8], [0, y - h]], 18, undefined, scaleZ);
}
function ball(b: Builder, c: V3, r: number, sz = 1) {
  lathe(b, Array.from({ length: 11 }, (_, i) => { const a = (i / 10) * Math.PI; return [Math.sin(a) * r, -Math.cos(a) * r] as [number, number]; }), 18, undefined, sz, c);
}
/** Ring collar around a shaft (axe eye, spear socket, ferrules). */
function collar(b: Builder, y0: number, y1: number, r: number, scaleZ = 1) {
  lathe(b, [[r * 0.8, y0], [r, y0 + 0.006], [r, y1 - 0.006], [r * 0.8, y1]], 20, undefined, scaleZ);
}
/** Cone (spike) from base centre `at` along `dir`. */
function spike(b: Builder, at: V3, dir: V3, length: number, r: number) {
  const tmp = new Builder(b.part);
  lathe(tmp, [[r, 0], [r * 0.75, length * 0.35], [r * 0.3, length * 0.8], [0.0006, length]], 12);
  const p = xform(tmp.done(), alignY(dir), at);
  const base = b.count;
  b.pos.push(...p.pos); b.nrm.push(...p.nrm); b.uv.push(...p.uv); b.idx.push(...p.idx.map((i) => i + base));
}
function addInto(b: Builder, p: MeshPart) {
  const base = b.count;
  b.pos.push(...p.pos); b.nrm.push(...p.nrm); b.uv.push(...p.uv); b.idx.push(...p.idx.map((i) => i + base));
}
const line = (n: number, f: (t: number) => V3) => Array.from({ length: n }, (_, i) => f(i / (n - 1)));
/** Curved centre line from a start point, start angle and steady turn (radians over the length). */
function arcPath(x0: number, y0: number, a0: number, length: number, turn: number) {
  const N = 200, pts: [number, number][] = [[x0, y0]];
  for (let i = 1; i <= N; i++) {
    const a = a0 + (turn * (i - 0.5)) / N, d = length / N;
    const [px, py] = pts[i - 1];
    pts.push([px + Math.cos(a) * d, py + Math.sin(a) * d]);
  }
  return (s: number): [number, number] => {
    const f = Math.max(0, Math.min(1, s)) * N, i = Math.min(N - 1, Math.floor(f)), k = f - i;
    return [lerp(pts[i][0], pts[i + 1][0], k), lerp(pts[i][1], pts[i + 1][1], k)];
  };
}
const taper = (s: number, from: number, pow = 0.7) => (s < from ? 1 : Math.pow(Math.max(0, 1 - (s - from) / (1 - from)), pow));

// ---------------- knives & swords ----------------
const frac = (x: number) => x - Math.floor(x);
/**
 * Blade ribbon with the real-knife details the spec asks for: serrations (row of round cut-outs on the
 * edge near the grip), jimping (small grip notches on the spine of one-edged blades) and the fuller.
 * Sizes are in model units, so long and short blades get teeth of the same size.
 */
function bladeRibbon(b: Builder, spec: ToolSpec, L: number, o: RibbonOpts) {
  const sharp = o.sharp ?? "none";
  const serr = spec.edge === "serrated" && sharp !== "none";
  const s0 = 0.05, s1 = Math.min(0.45, s0 + 0.12 / L), period = 0.013 / L, depth = 0.0065;
  const j0 = 0.01, j1 = Math.min(0.2, j0 + 0.045 / L), jp = 0.007 / L;
  const jimp = sharp === "right" || sharp === "left";
  const half = (s: number): [number, number] => {
    let [l, r] = o.half(s);
    if (serr && s > s0 && s < s1) {
      const f = frac((s - s0) / period);
      const cut = depth * Math.sqrt(Math.max(0, 1 - (2 * f - 1) ** 2)) * smooth(s0, s0 + period, s) * smooth(s1, s1 - period, s);
      if (sharp === "left") l -= cut; else r -= cut;
    }
    if (jimp && s > j0 && s < j1) {
      const notch = 0.0016 * Math.pow(Math.sin(Math.PI * frac((s - j0) / jp)), 2) * smooth(j0, j0 + jp, s) * smooth(j1, j1 - jp, s);
      if (sharp === "left") r -= notch; else l -= notch;
    }
    return [l, r];
  };
  ribbon(b, { ...o, half, fuller: spec.detail === "fuller" ? (o.fuller ?? 0.55) : undefined, stations: Math.max(o.stations ?? 64, Math.ceil(L / 0.0022)) });
}

function knife(spec: ToolSpec): ToolMesh {
  const blade = new Builder("blade"), guard = new Builder("guard"), grip = new Builder("grip"), pom = new Builder("pommel");
  const L = 0.34, hw = 0.036, tipX = -0.2 * hw;
  bladeRibbon(blade, spec, L, {
    path: (s) => [0, 0.01 + s * L], sharp: "right", bevel: 0.016, fuller: 0.5,
    half: (s) => {
      const l = s < 0.6 ? hw : lerp(hw, -tipX, Math.pow((s - 0.6) / 0.4, 0.85));
      const r = s < 0.5 ? hw * (1 - 0.06 * s) : tipX + (hw * 0.97 - tipX) * Math.sqrt(Math.max(0, 1 - ((s - 0.5) / 0.5) ** 2));
      return [l, r];
    },
    thick: (s) => 0.010 * (1 - 0.45 * s),
  });
  sweep(guard, line(14, (t) => [lerp(-0.044, 0.05, t), 0.006 + (t > 0.7 ? -0.03 * (t - 0.7) : 0), 0]), (t) => [0.009 + 0.003 * t, 0.012], 10);
  handle(grip, -0.24, 0, 0.024, spec.handle, 0.72, spec.handle === "rubber" ? 4 : 0);
  cap(pom, -0.24, 0.022, 0.03, 0.72);
  return finish([blade, guard, grip, pom], [0, -0.115, 0], 0.024);
}

function karambit(spec: ToolSpec): ToolMesh {
  const blade = new Builder("blade"), guard = new Builder("guard"), grip = new Builder("grip");
  const L = 0.3, hw = 0.036;
  bladeRibbon(blade, spec, L, {
    path: arcPath(0, 0.004, Math.PI / 2 - 0.12, L, -1.85), sharp: "right", bevel: 0.015,
    half: (s) => { const w = hw * (1 - 0.3 * s) * taper(s, 0.45, 0.8); return [w * 0.95, w]; },
    thick: (s) => 0.010 * (1 - 0.5 * s),
  });
  handle(grip, -0.2, 0.006, 0.024, spec.handle, 0.74, spec.handle === "rubber" ? 3 : 0);
  const bolster = new Builder("guard");
  collar(bolster, -0.208, -0.196, 0.022, 0.74);
  sweep(guard, line(10, (t) => [lerp(-0.03, 0.036, t), 0.006, 0]), () => [0.007, 0.011], 10); // small finger guard
  // a real karambit handle curves with the blade (one crescent, edge on the inside): bend it toward +x
  const C = 0.9, bend = (y: number) => (y < 0 ? C * y * y : 0);
  for (let i = 0; i < grip.pos.length; i += 3) grip.pos[i] += bend(grip.pos[i + 1]);
  for (let i = 0; i < bolster.pos.length; i += 3) bolster.pos[i] += bend(bolster.pos[i + 1]);
  addInto(guard, bolster.done());
  // ring at the end of the handle (the index finger goes through it), turned with the handle's end
  const yEnd = -0.2, rc0: V3 = [0, -0.236, 0];
  const ringB = new Builder("guard");
  sweep(ringB, line(41, (t) => { const a = t * Math.PI * 2; return [rc0[0] + Math.sin(a) * 0.031, rc0[1] + Math.cos(a) * 0.031, 0]; }), () => [0.0085, 0.0085], 12);
  const tilt = Math.atan(-2 * C * yEnd), shift: V3 = [bend(yEnd), 0, 0];
  addInto(guard, xform(ringB.done(), rotZ(tilt), shift, [0, yEnd, 0]));
  const rc: V3 = [shift[0] + Math.sin(tilt) * (yEnd - rc0[1]), yEnd - Math.cos(tilt) * (yEnd - rc0[1]), 0];
  // grip centre chosen so that, held flipped, the top finger (index) sits in the ring
  const gy = rc0[1] + 0.04;
  return { ...finish([blade, guard, grip], [bend(gy), gy, 0], 0.024), spinAt: rc };
}

function butterfly(spec: ToolSpec): ToolMesh {
  const blade = new Builder("blade"), guard = new Builder("guard"), grip = new Builder("grip");
  const L = 0.3, hw = 0.028;
  bladeRibbon(blade, spec, L, {
    path: (s) => [0, 0.012 + s * L], sharp: "right", bevel: 0.014,
    half: (s) => [hw * taper(s, 0.72, 0.9) * 0.95, hw * (1 - 0.05 * s) * taper(s, 0.62, 0.65)],
    thick: (s) => 0.008 * (1 - 0.4 * s),
  });
  // two handle halves (slotted bars) on both sides of the blade tang, pivot pins and a latch
  for (const z of [-0.0155, 0.0155]) sweep(grip, line(30, (t) => [0, lerp(-0.3, 0.008, t), z]), (t) => [0.025 * (t > 0.96 ? 0.85 : 1), 0.0062], 12);
  for (const x of [-0.016, 0.016]) {
    const pin = new Builder("guard");
    lathe(pin, [[0, -0.026], [0.0045, -0.026], [0.0052, -0.022], [0.0052, 0.022], [0.0045, 0.026], [0, 0.026]], 10);
    addInto(guard, xform(pin.done(), [1, 0, 0, 0, 0, -1, 0, 1, 0], [x, 0.0, 0])); // pin along z
  }
  sweep(guard, line(12, (t) => [0.0, -0.3 - 0.012 * Math.sin(t * Math.PI), lerp(-0.024, 0.024, t)]), () => [0.006, 0.004], 8, [1, 0, 0]); // latch
  return finish([blade, guard, grip], [0, -0.13, 0], 0.026);
}

function katana(spec: ToolSpec): ToolMesh {
  const blade = new Builder("blade"), guard = new Builder("guard"), grip = new Builder("grip"), pom = new Builder("pommel");
  const L = 0.95, hw = 0.027;
  const cx = (s: number) => -0.07 * L * s * s;
  bladeRibbon(blade, spec, L, {
    path: (s) => [cx(s), 0.03 + s * L], sharp: "right", bevel: 0.012, stations: 110,
    half: (s) => {
      if (s < 0.9) return [hw, hw * (1 - 0.15 * s)];
      const k = (s - 0.9) / 0.1, xl = -hw + hw * 0.4 * k * k, xr = xl + 2 * hw * 0.85 * Math.sqrt(Math.max(0, 1 - k * k));
      return [-xl, xr];
    },
    thick: (s) => 0.0135 * (1 - 0.5 * s),
  });
  collar(guard, 0.006, 0.04, 0.03, 0.5); // habaki
  lathe(guard, [[0, -0.008], [0.058, -0.008], [0.064, -0.004], [0.064, 0.004], [0.058, 0.008], [0, 0.008]], 32, (th, i) => (i >= 2 && i <= 3 ? 0.005 * Math.cos(th * 6) : 0), 0.8, [0, 0, 0]);
  handle(grip, -0.33, -0.008, 0.022, spec.handle, 0.8);
  cap(pom, -0.33, 0.021, 0.022, 0.8);
  return finish([blade, guard, grip, pom], [0, -0.1, 0], 0.022);
}

function sword(spec: ToolSpec): ToolMesh {
  const blade = new Builder("blade"), guard = new Builder("guard"), grip = new Builder("grip"), pom = new Builder("pommel"), gm = new Builder("gem");
  const L = 0.86, hw = 0.045;
  bladeRibbon(blade, spec, L, {
    path: (s) => [0, 0.012 + s * L], sharp: "both", bevel: 0.02, fuller: 0.72, stations: 96,
    half: (s) => { const w = hw * (1 - 0.28 * s) * taper(s, 0.88, 0.75); return [w, w]; },
    thick: (s) => 0.012 * (1 - 0.5 * s),
  });
  const g = 0.13;
  sweep(guard, line(24, (t) => [lerp(-g, g, t), 0.0 + 0.03 * Math.pow(Math.abs(2 * t - 1), 2.2), 0]), (t) => { const e = Math.abs(2 * t - 1); return [0.016 - 0.005 * e, 0.017 - 0.005 * e]; }, 12);
  ball(guard, [-g, 0.03, 0], 0.016); ball(guard, [g, 0.03, 0], 0.016);
  handle(grip, -0.25, -0.012, 0.021, spec.handle, 0.84);
  ball(pom, [0, -0.28, 0], 0.032, 0.8);
  gem(gm, [0, -0.28, 0.024], 0.016, 0.01, 8, true);
  gem(gm, [0, -0.28, -0.024], 0.016, -0.01, 8, true);
  return finish([blade, guard, grip, pom, gm], [0, -0.12, 0], 0.021);
}

function dagger(spec: ToolSpec): ToolMesh {
  const blade = new Builder("blade"), guard = new Builder("guard"), grip = new Builder("grip"), pom = new Builder("pommel");
  const L = 0.33, hw = 0.03;
  bladeRibbon(blade, spec, L, {
    path: (s) => [0, 0.01 + s * L], sharp: "both", bevel: 0.024,
    half: (s) => { const w = hw * (1 - 0.35 * s) * taper(s, 0.7, 0.85); return [w, w]; },
    thick: (s) => 0.012 * (1 - 0.5 * s),
  });
  sweep(guard, line(20, (t) => { const x = lerp(-0.07, 0.07, t); return [x, 0.002 + 0.025 * Math.pow(Math.abs(x) / 0.07, 2), 0]; }), (t) => { const e = Math.abs(2 * t - 1); return [0.012 - 0.006 * e, 0.013 - 0.006 * e]; }, 10);
  handle(grip, -0.17, -0.004, 0.02, spec.handle, 0.86);
  ball(pom, [0, -0.19, 0], 0.024, 0.86);
  return finish([blade, guard, grip, pom], [0, -0.09, 0], 0.02);
}

function machete(spec: ToolSpec): ToolMesh {
  const blade = new Builder("blade"), guard = new Builder("guard"), grip = new Builder("grip"), pom = new Builder("pommel");
  const L = 0.56, hw = 0.045;
  bladeRibbon(blade, spec, L, {
    path: (s) => [0.006 * s, 0.01 + s * L], sharp: "right", bevel: 0.02, stations: 80,
    half: (s) => {
      const l = hw * 0.85;
      let r = hw * (0.9 + 0.45 * smooth(0.1, 0.8, s));
      if (s > 0.86) { const k = (s - 0.86) / 0.14; r = lerp(r, -l, Math.pow(k, 1.3)); }
      return [l * (s > 0.95 ? 1 - (s - 0.95) * 4 : 1), r];
    },
    thick: (s) => 0.009 * (1 - 0.35 * s),
  });
  collar(guard, -0.008, 0.012, 0.026, 0.6);
  handle(grip, -0.24, -0.006, 0.024, spec.handle, 0.74, spec.handle === "rubber" ? 4 : 0);
  cap(pom, -0.24, 0.023, 0.03, 0.74);
  return finish([blade, guard, grip, pom], [0, -0.12, 0], 0.024);
}

// ---------------- long-handled tools ----------------
const HAFT = { y0: -0.86, gripY: -0.72 };
function haft(grip: Builder, style: Handle, top = 0.04, r = 0.021) {
  handle(grip, HAFT.y0, top, r, style, 0.92);
}

function pickaxe(spec: ToolSpec): ToolMesh {
  const blade = new Builder("blade"), guard = new Builder("guard"), grip = new Builder("grip"), gm = new Builder("gem"), pom = new Builder("pommel");
  haft(grip, spec.handle);
  cap(pom, HAFT.y0, 0.021, 0.024, 0.92);
  if (spec.model !== "classic") collar(guard, -0.045, 0.05, 0.032, 0.92);
  if (spec.model === "warpick") {
    ribbon(blade, {
      path: (s) => [lerp(0.03, 0.47, s), 0.012 - 0.14 * s * s], round: true, stations: 60,
      half: (s) => { const w = 0.034 * Math.pow(1 - s, 0.75) + 0.003; return [w, w]; }, thick: (s) => (0.03 * Math.pow(1 - s, 0.75) + 0.003),
    });
    const ham = new Builder("blade");
    lathe(ham, [[0, 0], [0.034, 0], [0.036, 0.01], [0.036, 0.1], [0.032, 0.11], [0, 0.11]], 8);
    addInto(blade, xform(ham.done(), rotZ(Math.PI / 2), [0.0, 0.01, 0])); // hammer face pointing to -x
  } else if (spec.model === "crystal") {
    for (const side of [-1, 1]) {
      const b = new Builder("blade");
      ribbon(b, {
        path: (s) => [lerp(0.03, 0.4, s), 0.012 - 0.06 * s * s], sharp: "both", bevel: 0.03, stations: 40,
        half: (s) => { const w = 0.045 * Math.pow(1 - s, 0.9) + 0.002; return [w, w]; }, thick: (s) => 0.026 * Math.pow(1 - s, 0.8) + 0.002,
      });
      addInto(blade, side > 0 ? b.done() : xform(b.done(), rotY(Math.PI)));
    }
    gem(gm, [0, 0.012, 0], 0.05, 0.05, 8, true);
    gem(gm, [0, 0.012, 0], 0.05, -0.05, 8, true);
  } else {
    // a real forged pick head: pointed pick on the right, flat chisel (adze) on the left, thick in the
    // middle where a square eye holds the haft, a wedge on top and two rivets
    const pickW = (s: number) => 0.040 * (1 - Math.pow((s - 0.5) / 0.5, 1.5)) + 0.0035;
    ribbon(blade, {
      path: (s) => [lerp(-0.4, 0.44, s), 0.035 - 0.16 * (2 * s - 1) ** 2 + (s > 0.5 ? -0.02 * ((s - 0.5) / 0.5) ** 2 : 0)], round: true, stations: 96, cols: 16,
      half: (s) => { const w = s < 0.5 ? lerp(0.034, 0.044, smooth(0, 0.5, s)) : pickW(s); return [w, w]; },
      thick: (s) => (s < 0.5 ? lerp(0.0045, 0.036, smooth(0.0, 0.42, s)) : 0.036 * (1 - Math.pow((s - 0.5) / 0.5, 1.4)) + 0.003),
    });
    const eye = new Builder("guard");
    lathe(eye, [[0, -0.06], [0.036, -0.06], [0.041, -0.052], [0.041, 0.07], [0.036, 0.078], [0, 0.078]], 4, undefined, 0.95);
    addInto(guard, xform(eye.done(), rotY(Math.PI / 4)));
    sweep(guard, line(6, (t) => [lerp(-0.016, 0.016, t), 0.081, 0]), () => [0.006, 0.02], 6); // wedge in the eye
    ball(guard, [0, 0.0, 0.039], 0.006); ball(guard, [0, 0.0, -0.039], 0.006);
  }
  return finish([blade, guard, grip, gm, pom], [0, HAFT.gripY, 0], 0.021);
}

function axe(spec: ToolSpec): ToolMesh {
  const blade = new Builder("blade"), guard = new Builder("guard"), grip = new Builder("grip"), pom = new Builder("pommel");
  haft(grip, spec.handle, 0.1);
  cap(pom, HAFT.y0, 0.021, 0.024, 0.92);
  collar(guard, -0.05, 0.075, 0.03, 0.92);
  const bit = (len: number, up: (s: number) => number, down: (s: number) => number): MeshPart => {
    const b = new Builder("blade");
    ribbon(b, { path: (s) => [lerp(0.012, len, s), 0.012 - 0.025 * s], tipSharp: true, stations: 48, half: (s) => [up(s), down(s)], thick: (s) => 0.022 * (1 - 0.55 * s) });
    return b.done();
  };
  if (spec.model === "double") {
    const p = bit(0.24, (s) => 0.045 + 0.1 * s ** 1.8, (s) => 0.045 + 0.1 * s ** 1.8);
    addInto(blade, p);
    addInto(blade, xform(p, rotY(Math.PI)));
    spike(guard, [0, 0.07, 0], [0, 1, 0], 0.08, 0.016);
  } else if (spec.model === "tomahawk") {
    addInto(blade, bit(0.18, (s) => 0.03 + 0.04 * s, (s) => 0.034 + 0.07 * s ** 1.5));
    const b = new Builder("blade");
    ribbon(b, { path: (s) => [lerp(-0.01, -0.17, s), 0.012 + 0.03 * s * s], round: true, half: (s) => { const w = 0.022 * (1 - s) + 0.002; return [w, w]; }, thick: (s) => 0.018 * (1 - s) + 0.002 });
    addInto(blade, b.done());
  } else {
    addInto(blade, bit(0.27, (s) => 0.045 + 0.055 * s ** 1.5, (s) => 0.05 + 0.18 * s ** 2.2));
    const poll = new Builder("blade");
    ribbon(poll, { path: (s) => [lerp(-0.075, 0.012, s), 0.008], round: true, half: () => [0.042, 0.045], thick: () => 0.026 });
    addInto(blade, poll.done());
  }
  return finish([blade, guard, grip, pom], [0, HAFT.gripY, 0], 0.021);
}

function shovel(spec: ToolSpec): ToolMesh {
  const blade = new Builder("blade"), guard = new Builder("guard"), grip = new Builder("grip"), pom = new Builder("pommel");
  haft(grip, spec.handle, 0.02);
  cap(pom, HAFT.y0, 0.021, 0.024, 0.92);
  lathe(guard, [[0.021, -0.05], [0.024, -0.02], [0.03, 0.03], [0.05, 0.05], [0.0, 0.055]], 16, undefined, 0.5);
  const trench = spec.model === "trench";
  ribbon(blade, {
    path: (s) => [0, 0.04 + s * (trench ? 0.3 : 0.34)], tipSharp: true, stations: 50, cols: 18, bevel: 0.01,
    half: (s) => {
      const w = trench ? 0.08 * (1 - Math.pow(s, 1.4)) + 0.002 : 0.088 * (s < 0.62 ? 1 - 0.05 * s : Math.sqrt(Math.max(0, 1 - ((s - 0.62) / 0.38) ** 2))) + 0.001;
      return [w, w];
    },
    thick: () => 0.006,
    zOff: (s, u) => (trench ? 0.012 : 0.03) * (2 * u - 1) ** 2 * (1 - 0.4 * s),
  });
  return finish([blade, guard, grip, pom], [0, HAFT.gripY, 0], 0.021);
}

function mace(spec: ToolSpec): ToolMesh {
  const blade = new Builder("blade"), guard = new Builder("guard"), grip = new Builder("grip"), pom = new Builder("pommel"), gm = new Builder("gem");
  handle(grip, -0.62, 0.04, 0.023, spec.handle, 0.92);
  cap(pom, -0.62, 0.025, 0.03, 0.92);
  collar(guard, -0.4, -0.36, 0.027, 0.92);
  collar(guard, 0.0, 0.05, 0.03, 0.92);
  if (spec.model === "morningstar") {
    ball(blade, [0, 0.15, 0], 0.075);
    const n = 16, ga = Math.PI * (3 - Math.sqrt(5));
    for (let i = 0; i < n; i++) {
      const y = 1 - (i / (n - 1)) * 2 * 0.85 - 0.075, r = Math.sqrt(1 - y * y), a = i * ga;
      const d: V3 = [Math.cos(a) * r, y, Math.sin(a) * r];
      spike(guard, [d[0] * 0.065, 0.15 + d[1] * 0.065, d[2] * 0.065], d, 0.06, 0.014);
    }
  } else if (spec.model === "hammer") {
    const head = new Builder("blade");
    lathe(head, [[0, -0.13], [0.04, -0.13], [0.048, -0.12], [0.05, -0.02], [0.04, 0.0], [0.04, 0.02], [0.05, 0.04], [0.05, 0.12], [0.044, 0.13], [0, 0.13]], 8);
    addInto(blade, xform(head.done(), rotZ(Math.PI / 2), [0, 0.12, 0]));
    spike(guard, [0, 0.16, 0], [0, 1, 0], 0.09, 0.02);
    gem(gm, [0, 0.12, 0.05], 0.018, 0.012, 8, true);
    gem(gm, [0, 0.12, -0.05], 0.018, -0.012, 8, true);
  } else {
    lathe(blade, Array.from({ length: 13 }, (_, i) => { const a = (i / 12) * Math.PI; return [Math.sin(a) * 0.045, 0.14 - Math.cos(a) * 0.1] as [number, number]; }), 16);
    const n = 7;
    for (let k = 0; k < n; k++) {
      const f = new Builder("blade");
      ribbon(f, { path: (s) => [0, 0.05 + s * 0.2], sharp: "right", bevel: 0.012, stations: 24, cols: 8, half: (s) => [-0.03, 0.03 + 0.07 * Math.pow(Math.sin(Math.PI * Math.min(1, s * 1.1)), 0.7)], thick: () => 0.007 });
      addInto(blade, xform(f.done(), rotY((k / n) * Math.PI * 2)));
    }
    spike(guard, [0, 0.235, 0], [0, 1, 0], 0.06, 0.016);
  }
  return finish([blade, guard, grip, pom, gm], [0, -0.48, 0], 0.023);
}

function spear(spec: ToolSpec): ToolMesh {
  const blade = new Builder("blade"), guard = new Builder("guard"), grip = new Builder("grip"), pom = new Builder("pommel");
  handle(grip, -0.5, 0.66, 0.018, spec.handle, 1);
  spike(pom, [0, -0.5, 0], [0, -1, 0], 0.05, 0.018);
  collar(guard, -0.1, -0.08, 0.021); collar(guard, 0.1, 0.12, 0.021);
  lathe(guard, [[0.019, 0.62], [0.024, 0.64], [0.02, 0.7], [0.011, 0.72], [0, 0.725]], 14);
  if (spec.model === "trident") {
    sweep(guard, line(16, (t) => [lerp(-0.075, 0.075, t), 0.72, 0]), () => [0.01, 0.012], 10);
    ribbon(blade, { path: (s) => [0, 0.71 + s * 0.28], sharp: "both", bevel: 0.012, half: (s) => { const w = 0.016 * taper(s, 0.75, 0.8) + (s > 0.62 && s < 0.75 ? 0.012 * (1 - Math.abs(s - 0.685) / 0.065) : 0); return [w, w]; }, thick: (s) => 0.009 * (1 - 0.5 * s) });
    for (const side of [-1, 1]) {
      const p = new Builder("blade");
      ribbon(p, { path: (s) => [side * (0.075 - 0.02 * Math.sin(s * Math.PI * 0.8)), 0.715 + s * 0.2], sharp: "both", bevel: 0.01, half: (s) => { const w = 0.013 * taper(s, 0.6, 0.8); return [w, w]; }, thick: (s) => 0.008 * (1 - 0.5 * s) });
      addInto(blade, p.done());
    }
  } else {
    ribbon(blade, {
      path: (s) => [0, 0.71 + s * 0.3], sharp: "both", bevel: 0.02, stations: 50,
      half: (s) => { const w = 0.045 * Math.pow(Math.sin(Math.PI * Math.min(1, 0.15 + s * 0.85) * 0.62), 1.1) * taper(s, 0.55, 0.95) + 0.003; return [w, w]; },
      thick: (s) => 0.011 * (1 - 0.6 * s),
    });
    if (spec.model === "winged")
      for (const side of [-1, 1]) {
        const w = new Builder("guard");
        ribbon(w, { path: (s) => [side * lerp(0.012, 0.075, s), 0.66 + 0.03 * s], round: true, half: (s) => { const h = 0.014 * (1 - s) + 0.003; return [h, h]; }, thick: (s) => 0.01 * (1 - s) + 0.002 });
        addInto(guard, w.done());
      }
  }
  return finish([blade, guard, grip, pom], [0, 0, 0], 0.018);
}

/** Bow: limbs bend toward -x, string on the +x side (the archer's side). pull 0..1 draws the string. */
function bow(spec: ToolSpec, pull = 0): ToolMesh {
  const blade = new Builder("blade"), guard = new Builder("guard"), grip = new Builder("grip"), str = new Builder("string"), pom = new Builder("pommel");
  const H = spec.model === "longbow" ? 0.74 : spec.model === "compound" ? 0.5 : 0.6;
  const bend = spec.model === "compound" ? 0.1 : 0.17;
  const limbX = (y: number) => {
    const t = Math.abs(y) / H;
    let x = -bend * (1 - t * t) * (1 - 0.35 * pull) - (pull * 0.04) * (1 - t);
    if (spec.model === "recurve" && t > 0.76) x -= 0.06 * ((t - 0.76) / 0.24) ** 2;
    return x;
  };
  const limb = line(60, (t) => { const y = lerp(-H, H, t); return [limbX(y), y, 0]; });
  sweep(blade, limb, (t) => { const e = Math.abs(2 * t - 1); return [0.017 * (1 - 0.55 * e) + 0.004 + (e < 0.18 ? 0.012 * (1 - e / 0.18) : 0), 0.026 * (1 - 0.45 * e) + 0.004]; }, 12);
  const rx = limbX(0);
  handle(grip, -0.085, 0.085, 0.024, spec.handle, 1);
  for (let i = 0; i < grip.pos.length; i += 3) grip.pos[i] += rx - 0.008;
  sweep(guard, line(8, (t) => [rx + lerp(0.0, 0.035, t), 0.095, 0]), (t) => [0.008 * (1 - t * 0.5), 0.01], 8); // arrow rest
  const tipTop = limb[limb.length - 1], tipBot = limb[0];
  if (spec.model === "compound") {
    for (const tp of [tipTop, tipBot]) {
      const wheel = new Builder("guard");
      lathe(wheel, [[0, -0.008], [0.03, -0.008], [0.034, 0], [0.03, 0.008], [0, 0.008]], 20);
      addInto(guard, xform(wheel.done(), [1, 0, 0, 0, 0, -1, 0, 1, 0], tp));
    }
  }
  const nock: V3 = [tipTop[0] + 0.015 + pull * 0.3, 0, 0];
  sweep(str, [[tipTop[0] + 0.012, tipTop[1], 0], nock, [tipBot[0] + 0.012, tipBot[1], 0]], () => [0.0035, 0.0035], 6);
  if (spec.model === "compound") sweep(str, [[tipTop[0] + 0.03, tipTop[1] - 0.01, 0.01], [nock[0] - 0.04, 0, 0.01], [tipBot[0] + 0.03, tipBot[1] + 0.01, 0.01]], () => [0.0025, 0.0025], 6);
  if (pull > 0) {
    const tipX = nock[0] - 0.72;
    sweep(pom, line(4, (t) => [lerp(nock[0], tipX + 0.06, t), 0.0, 0]), () => [0.0055, 0.0055], 8);
    const head = new Builder("guard");
    ribbon(head, { path: (s) => [lerp(tipX + 0.065, tipX, s), 0], sharp: "both", bevel: 0.01, half: (s) => { const w = 0.016 * (1 - s) + 0.001; return [w, w]; }, thick: () => 0.004 });
    addInto(guard, head.done());
    for (const a of [0, (2 * Math.PI) / 3, (4 * Math.PI) / 3]) {
      const f = new Builder("pommel");
      ribbon(f, { path: (s) => [lerp(nock[0] - 0.02, nock[0] - 0.11, s), 0], round: true, half: (s) => [-0.004, 0.006 + 0.012 * Math.sin(Math.PI * s)], thick: () => 0.0015, stations: 10, cols: 4 });
      addInto(pom, xform(f.done(), rotAxis([1, 0, 0], a), [0, 0, 0]));
    }
  }
  return finish([blade, guard, grip, str, pom], [rx - 0.008, 0, 0], 0.024);
}

function finish(bs: Builder[], grip: V3, gripR: number): ToolMesh {
  const parts = mergeParts(bs.map((b) => b.done()));
  const { lo, hi } = bounds(parts);
  return { parts, grip, gripR, lo, hi };
}

// katana: its edge (and with it the curve) is built at +x like the knives; turned, the edge leads the
// slash away from the player and the tip curves back toward the spine like a real katana in hand
const FORWARD_HEADS = new Set(["classic", "warpick", "crystal", "bearded", "double", "tomahawk", "katana"]);
function turned(m: ToolMesh): ToolMesh {
  const parts = m.parts.map((p) => xform(p, rotY(Math.PI), [0, 0, 0], m.grip));
  return { ...m, parts, ...bounds(parts) };
}

const SCALE = { small: 0.86, normal: 1, large: 1.16 };

/** The complete tool in its upright pose (before the hand pose flips it). */
export function buildToolMesh(spec: ToolSpec, opts: { pull?: number } = {}): ToolMesh {
  let m: ToolMesh;
  if (spec.free) {
    // own AI shape: held at the origin like a handle of normal thickness
    const parts = buildFreeParts(spec.free);
    m = { parts, grip: [0, 0, 0], gripR: 0.022, ...bounds(parts) };
  } else switch (spec.model) {
    case "knife": m = knife(spec); break;
    case "karambit": m = karambit(spec); break;
    case "butterfly": m = butterfly(spec); break;
    case "katana": m = katana(spec); break;
    case "sword": m = sword(spec); break;
    case "dagger": m = dagger(spec); break;
    case "machete": m = machete(spec); break;
    case "classic": case "warpick": case "crystal": m = pickaxe(spec); break;
    case "bearded": case "double": case "tomahawk": m = axe(spec); break;
    case "spade": case "trench": m = shovel(spec); break;
    case "flanged": case "morningstar": case "hammer": m = mace(spec); break;
    case "leaf": case "winged": case "trident": m = spear(spec); break;
    default: m = bow(spec, opts.pull ?? 0);
  }
  // pick and axe heads are built with the working end at +x, which in Minecraft's first-person view
  // points back at the player. Turn the head half around the handle so the point and the blade face
  // forward, away from the camera (like the vanilla sprites and a real swing).
  if (!spec.free && FORWARD_HEADS.has(spec.model)) m = turned(m);
  const k = SCALE[spec.size];
  if (k === 1) return m;
  // scale around the grip so the hand keeps its place; the hand itself is not scaled
  const g = m.grip;
  const parts = m.parts.map((p) => xform(p, [k, 0, 0, 0, k, 0, 0, 0, k], [0, 0, 0], g));
  const { lo, hi } = bounds(parts);
  const spinAt: V3 | undefined = m.spinAt && [g[0] + (m.spinAt[0] - g[0]) * k, g[1] + (m.spinAt[1] - g[1]) * k, g[2] + (m.spinAt[2] - g[2]) * k];
  return { parts, grip: g, gripR: m.gripR * k, lo, hi, spinAt };
}

export const toolTriangles = (m: ToolMesh) => triangles(m.parts);
