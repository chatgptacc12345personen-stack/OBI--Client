// OBI sky geometry, shared 1:1 with the game mod (de.onyx.cosmetics.fx.SkyMath). Both sides build the
// same vertices and colors from the same formulas, so the Studio preview shows what the game draws.
// Everything is placed in real 3D and then projected onto the sky sphere:
//  - sun, moon and star rotation follow vanilla Minecraft's day cycle,
//  - northern lights are curtains ~100–300 km high at real distances (perspective, earth curvature),
//  - planets are lit spheres (ray traced per vertex) with realistic procedural surfaces (gas bands and
//    storms, continents and clouds, polar caps) and a flat banded ring that casts and receives shadow,
//  - milky way with star clouds, warm core and dust lane, plus a dense star field along it.
// tests/skyMath.test.ts compiles the Java twin and checks that both produce the same numbers.

export const SKY_R = 100;
export type V3 = [number, number, number];

const clamp = (x: number, a: number, b: number) => Math.max(a, Math.min(b, x));
export const smooth = (a: number, b: number, x: number) => { const t = clamp((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t); };
const dot = (a: V3, b: V3) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
const cross = (a: V3, b: V3): V3 => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];
const add = (a: V3, b: V3): V3 => [a[0] + b[0], a[1] + b[1], a[2] + b[2]];
const mul = (a: V3, k: number): V3 => [a[0] * k, a[1] * k, a[2] * k];
export const norm = (a: V3): V3 => mul(a, 1 / Math.hypot(a[0], a[1], a[2]));
const onSphere = (d: V3, r: number): V3 => mul(norm(d), r);

// ---------------------------------------------------------------- colors (0xRRGGBB ints)
export function mixRgb(a: number, b: number, t: number): number {
  const ch = (s: number) => Math.round(((a >> s) & 255) * (1 - t) + ((b >> s) & 255) * t);
  return (ch(16) << 16) | (ch(8) << 8) | ch(0);
}
export function scaleRgb(c: number, k: number): number {
  const ch = (s: number) => Math.min(255, Math.round(((c >> s) & 255) * k));
  return (ch(16) << 16) | (ch(8) << 8) | ch(0);
}
export function addRgb(c: number, o: number, k: number): number {
  const ch = (s: number) => Math.min(255, ((c >> s) & 255) + Math.round(((o >> s) & 255) * k));
  return (ch(16) << 16) | (ch(8) << 8) | ch(0);
}

// ---------------------------------------------------------------- vanilla day cycle
/** Vanilla's celestial angle (0 = noon, 0.25 = sunset, 0.5 = midnight, 0.75 = sunrise). */
export function skyAngle(timeOfDay: number): number {
  let f = timeOfDay / 24000 - 0.25;
  f -= Math.floor(f);
  const g = 0.5 - Math.cos(f * Math.PI) / 2;
  return (f * 2 + g) / 3;
}
/** 1 at noon, 0 at night: how bright a bright design's dome is (same as SkyDome in the mod). */
export function daylight(timeOfDay: number): number {
  let f = (((timeOfDay % 24000) + 24000) % 24000) / 24000 - 0.25;
  f -= Math.floor(f);
  return clamp(Math.cos(f * 2 * Math.PI) * 2 + 0.5, 0, 1);
}
/** Star space → world: vanilla rotates the sky by Y(-90°) then X(angle·360°). +X is east, -Z north. */
export function starToWorld(p: V3, angle: number): V3 {
  const t = angle * 2 * Math.PI, c = Math.cos(t), s = Math.sin(t);
  const y = p[1] * c - p[2] * s, z = p[1] * s + p[2] * c;
  return [-z, y, p[0]];
}
/** World → star space (inverse of starToWorld), as a row-major 3×3 matrix for shaders. */
export function worldToStarMatrix(angle: number): number[] {
  const t = angle * 2 * Math.PI, c = Math.cos(t), s = Math.sin(t);
  // star = Rx(-t) · ((x,y,z) → (z, y, -x))
  return [0, 0, 1, -s, c, 0, -c, -s, 0];
}
export const sunDir = (angle: number): V3 => starToWorld([0, 1, 0], angle);
export const moonDir = (angle: number): V3 => starToWorld([0, -1, 0], angle);
/** Vanilla quad sizes at distance 100: sun ±30, moon ±20. */
export const SUN_HALF = 30, MOON_HALF = 20;

// ---------------------------------------------------------------- mesh output
/** Non-indexed triangles: xyz per vertex, color 0xRRGGBB and alpha 0..1 per vertex. */
export interface SkyMesh { pos: number[]; rgb: number[]; a: number[] }
const mesh = (): SkyMesh => ({ pos: [], rgb: [], a: [] });
function vert(m: SkyMesh, p: V3, rgb: number, a: number) { m.pos.push(p[0], p[1], p[2]); m.rgb.push(rgb); m.a.push(clamp(a, 0, 1)); }
/** Grid of cols×rows points → two triangles per cell (same order as the mod). */
function grid(m: SkyMesh, cols: number, rows: number, p: V3[], rgb: number[], a: number[]) {
  for (let i = 0; i + 1 < cols; i++)
    for (let k = 0; k + 1 < rows; k++) {
      const q0 = i * rows + k, q1 = q0 + 1, q2 = q0 + rows, q3 = q2 + 1;
      for (const q of [q0, q1, q3, q0, q3, q2]) vert(m, p[q], rgb[q], a[q]);
    }
}

// ---------------------------------------------------------------- noise (bit-exact twin in Java)
/** Integer hash → 0..1. Math.imul/|0 wrap exactly like Java int math. */
export function hash3(x: number, y: number, z: number): number {
  let h = (Math.imul(x, 374761393) + Math.imul(y, 668265263) + Math.imul(z, 1440662683)) | 0;
  h = Math.imul(h ^ (h >>> 13), 1274126177);
  h ^= h >>> 16;
  return (h & 0xffffff) / 16777216;
}
/** Smooth 3D value noise 0..1. */
export function vnoise(x: number, y: number, z: number): number {
  const ix = Math.floor(x), iy = Math.floor(y), iz = Math.floor(z);
  const fx = x - ix, fy = y - iy, fz = z - iz;
  const u = fx * fx * (3 - 2 * fx), v = fy * fy * (3 - 2 * fy), w = fz * fz * (3 - 2 * fz);
  const l = (a: number, b: number, t: number) => a + (b - a) * t;
  const c = (dx: number, dy: number, dz: number) => hash3(ix + dx, iy + dy, iz + dz);
  return l(l(l(c(0, 0, 0), c(1, 0, 0), u), l(c(0, 1, 0), c(1, 1, 0), u), v), l(l(c(0, 0, 1), c(1, 0, 1), u), l(c(0, 1, 1), c(1, 1, 1), u), v), w);
}
/** Fractal noise, roughly 0..1. */
export function fbm(x: number, y: number, z: number, oct: number): number {
  let s = 0, a = 0.5, f = 1, n = 0;
  for (let i = 0; i < oct; i++) { s += a * vnoise(x * f + i * 17.3, y * f, z * f); n += a; f *= 2.03; a *= 0.5; }
  return s / n;
}
/** Color ramp through evenly spaced stops, t 0..1. */
export function ramp(stops: number[], t: number): number {
  const x = clamp(t, 0, 1) * (stops.length - 1), i = Math.min(stops.length - 2, Math.floor(x));
  return mixRgb(stops[i], stops[i + 1], x - i);
}

// ---------------------------------------------------------------- northern lights
// Two curtains (near and far) like in real photos: sharp, bright lower edge, tall rays that fade upward.
export const AURORA_COLS = 241;
/** Heights along a curtain (0 = lower edge, 1 = top). */
export const AURORA_ROWS = [0, 0.03, 0.1, 0.22, 0.4, 0.62, 0.85, 1];
const AURORA_LAYERS = [{ dist: 3.4, height: 2.2, amp: 2.6, alpha: 1 }, { dist: 5.4, height: 1.6, amp: 1.8, alpha: 0.6 }];
const CURVE = 0.00785; // earth curvature drop per distance² (100 km / (2 · 6371 km))

export function auroraNoise(x: number) {
  return 0.5 + 0.25 * Math.sin(x * 1.7 + 1.3) + 0.15 * Math.sin(x * 3.9 + 0.4) + 0.1 * Math.sin(x * 7.3 + 2.1);
}
export function auroraProfile(u: number) {
  return u < 0.03 ? u / 0.03 : Math.pow(1 - (u - 0.03) / 0.97, 1.3);
}

/**
 * Curtains over the northern half of the sky at time t (seconds), drawn additively (light adds up).
 * Vertex color is A at the lower edge → B at the top, or with `across` A on the left (west) → B on the
 * right (east) along the curtains ("Polarlicht pink zu grün von links nach rechts").
 */
export function auroraMesh(colorA: number, colorB: number, t: number, across = false): SkyMesh {
  const m = mesh(), rows = AURORA_ROWS.length;
  AURORA_LAYERS.forEach((L, k) => {
    const p: V3[] = [], rgb: number[] = [], al: number[] = [];
    for (let i = 0; i < AURORA_COLS; i++) {
      const s = i / (AURORA_COLS - 1);
      const phi = Math.PI * (0.04 + 0.92 * s);
      const dist = L.dist + 0.8 * Math.sin(3 * phi + 0.05 * t + k * 2.1) + 0.45 * Math.sin(5 * phi + 0.13 * t + k) + 0.15 * Math.sin(11 * phi - 0.21 * t);
      const x = Math.cos(phi) * dist, z = -Math.sin(phi) * dist;
      const height = L.height + L.amp * auroraNoise(4 * phi + 0.08 * t + k * 3);
      const fine = vnoise(phi * 90 + t * 0.6, k * 7, 0), coarse = vnoise(phi * 23 - t * 0.3, k * 3 + 1, 0);
      const rays = 0.3 + 0.7 * Math.pow(fine, 1.3) * (0.5 + 0.5 * coarse);
      const env = 0.35 + 0.65 * smooth(0.3, 0.7, vnoise(phi * 3 + t * 0.05, k, 2));
      const edge = smooth(0, 0.12, s) * smooth(0, 0.12, 1 - s);
      for (const u of AURORA_ROWS) {
        const alt = 1 + height * u - CURVE * dist * dist;
        p.push(onSphere([x, alt, z], SKY_R * 0.92));
        const lit = 0.3 * (1 - smooth(0, 0.2, u));
        rgb.push(across ? mixRgb(mixRgb(colorB, colorA, smooth(0.08, 0.92, s)), 0xffffff, lit) : mixRgb(mixRgb(colorA, 0xffffff, lit), colorB, smooth(0.2, 0.8, u)));
        al.push(1.7 * L.alpha * auroraProfile(u) * rays * env * edge);
      }
    }
    grid(m, AURORA_COLS, rows, p, rgb, al);
  });
  return m;
}

// ---------------------------------------------------------------- milky way (star space)
// Wide band of star clouds with a warm bright core and a dark dust lane, like long-exposure photos.
export const MILKY_AXIS: V3 = [0.35, 0.5, 0.8];
const MILKY_SEG = 480, MILKY_ACROSS = 15, MILKY_CORE = 2.2; // angle of the galactic core along the band

function milkyFrame() {
  const axis = norm(MILKY_AXIS), u = norm(cross(axis, [0, 1, 0])), w = norm(cross(axis, u));
  return { axis, u, w };
}
const milkyCore = (a: number) => { const d = Math.atan2(Math.sin(a - MILKY_CORE), Math.cos(a - MILKY_CORE)); return Math.exp(-(d / 0.7) * (d / 0.7)); };
const milkyWidth = (a: number) => 0.32 + 0.08 * Math.sin(2 * a + 1) + 0.12 * milkyCore(a);

/** Glowing part (drawn additively). */
export function milkyWayMesh(): SkyMesh {
  const { axis, u, w } = milkyFrame(), p: V3[] = [], rgb: number[] = [], al: number[] = [];
  for (let i = 0; i <= MILKY_SEG; i++) {
    const a = (2 * Math.PI * i) / MILKY_SEG, core = milkyCore(a), width = milkyWidth(a);
    const d = add(mul(u, Math.cos(a)), mul(w, Math.sin(a)));
    for (let k = 0; k < MILKY_ACROSS; k++) {
      const s = (2 * k) / (MILKY_ACROSS - 1) - 1;
      const q = norm(add(d, mul(axis, s * width)));
      const clouds = smooth(0.3, 0.75, fbm(q[0] * 9 + 3, q[1] * 9, q[2] * 9, 4)) * (0.55 + 0.45 * fbm(q[0] * 34, q[1] * 34 + 2, q[2] * 34, 3));
      const fall = Math.exp(-(s * 1.9) * (s * 1.9));
      const tint = mixRgb(mixRgb(0xaab4f0, 0xd9a6d8, smooth(0.4, 0.8, vnoise(q[0] * 4, q[1] * 4 + 5, q[2] * 4))), 0xf3cf96, core * 0.85);
      p.push(mul(q, SKY_R * 0.98));
      rgb.push(tint);
      al.push(Math.min(1, (0.12 + 0.7 * clouds) * fall * (0.6 + 1.0 * core)));
    }
  }
  const m = mesh();
  grid(m, MILKY_SEG + 1, MILKY_ACROSS, p, rgb, al);
  return m;
}
/** Dark dust lane in the middle of the band (drawn normally, darkens the glow). */
export function milkyDustMesh(): SkyMesh {
  const { axis, u, w } = milkyFrame(), p: V3[] = [], rgb: number[] = [], al: number[] = [];
  for (let i = 0; i <= MILKY_SEG; i++) {
    const a = (2 * Math.PI * i) / MILKY_SEG, core = milkyCore(a), width = milkyWidth(a) * 0.45;
    const d = add(mul(u, Math.cos(a)), mul(w, Math.sin(a)));
    const center = 0.12 * Math.sin(3 * a + 0.5);
    for (let k = 0; k < 7; k++) {
      const s = k / 3 - 1;
      const q = norm(add(d, mul(axis, (center + s) * width)));
      const lumps = smooth(0.35, 0.7, fbm(q[0] * 12 + 9, q[1] * 12, q[2] * 12, 4));
      p.push(mul(q, SKY_R * 0.975));
      rgb.push(0x07060c);
      al.push(0.6 * Math.exp(-(s * 1.8) * (s * 1.8)) * lumps * (0.45 + 0.55 * core));
    }
  }
  const m = mesh();
  grid(m, MILKY_SEG + 1, 7, p, rgb, al);
  return m;
}

/** Many small extra stars, dense along the milky way (star space, drawn additively). */
export const FIELD_BAND = 5000, FIELD_ALL = 2000;
export function starFieldMesh(): SkyMesh {
  const { axis, u, w } = milkyFrame(), m = mesh();
  const colors = [0xa8c4ff, 0xdfe8ff, 0xffffff, 0xffe2b0, 0xffc28a];
  for (let i = 0; i < FIELD_BAND + FIELD_ALL; i++) {
    const h = (k: number) => hash3(i, k, 977);
    let c: V3;
    if (i < FIELD_BAND) {
      const a = h(1) * 2 * Math.PI, s = (h(2) + h(3) + h(4) - 1.5) / 1.5;
      c = norm(add(add(mul(u, Math.cos(a)), mul(w, Math.sin(a))), mul(axis, s * milkyWidth(a) * 1.3)));
    } else {
      const zz = h(1) * 2 - 1, a = h(2) * 2 * Math.PI, r = Math.sqrt(1 - zz * zz);
      c = [Math.cos(a) * r, zz, Math.sin(a) * r];
    }
    const size = 0.1 + 0.22 * Math.pow(h(5), 3);
    const col = colors[Math.min(4, Math.floor(h(6) * 5))];
    const alpha = 0.3 + 0.7 * h(7) * h(7);
    const side = Math.abs(c[1]) > 0.95 ? norm(cross(c, [1, 0, 0])) : norm(cross(c, [0, 1, 0]));
    const up = cross(c, side), center = mul(c, SKY_R * 0.985);
    const q = [[-1, -1], [1, -1], [1, 1], [-1, 1]].map(([x, y]) => add(center, add(mul(side, x * size), mul(up, y * size))));
    for (const k of [0, 1, 2, 0, 2, 3]) vert(m, q[k], col, alpha);
  }
  return m;
}

// ---------------------------------------------------------------- nebulae (star space)
/** Colored gas clouds: direction, angular size, which accent color (0 = A, 1 = B, 0.5 = between). */
export const NEBULAE: { dir: V3; size: number; mix: number }[] = [
  { dir: [0.5, 0.6, -0.62], size: 0.34, mix: 0 },
  { dir: [0.62, 0.38, -0.55], size: 0.22, mix: 1 },
  { dir: [-0.7, 0.45, 0.4], size: 0.3, mix: 0.5 },
  { dir: [-0.2, 0.9, 0.3], size: 0.26, mix: 1 },
  { dir: [0.1, 0.35, 0.93], size: 0.2, mix: 0 },
];
const NEB_RINGS = 10, NEB_SEG = 64;

/** Wispy, lumpy gas (drawn additively). */
export function nebulaMesh(colorA: number, colorB: number): SkyMesh {
  const m = mesh();
  NEBULAE.forEach((n, j) => {
    const c = norm(n.dir), u = norm(cross(c, [0, 1, 0])), v = cross(u, c);
    const col = mixRgb(colorA, colorB, n.mix);
    const p: V3[] = [], rgb: number[] = [], al: number[] = [];
    for (let b = 0; b <= NEB_SEG; b++) {
      const ang = (2 * Math.PI * b) / NEB_SEG;
      const lobe = 1 + 0.28 * Math.sin(3 * ang + n.size * 20) + 0.14 * Math.sin(7 * ang + n.mix * 5);
      for (let a = 0; a <= NEB_RINGS; a++) {
        const rad = (a / NEB_RINGS) * n.size * lobe;
        const q = norm(add(c, add(mul(u, Math.cos(ang) * rad), mul(v, Math.sin(ang) * rad))));
        const wisps = smooth(0.3, 0.8, fbm(q[0] * 14 + j * 5, q[1] * 14, q[2] * 14, 5));
        p.push(mul(q, SKY_R * 0.975));
        rgb.push(mixRgb(col, 0xffffff, 0.3 * (1 - a / NEB_RINGS) * wisps));
        al.push(0.5 * Math.pow(1 - a / NEB_RINGS, 1.4) * (0.25 + 0.75 * wisps));
      }
    }
    grid(m, NEB_SEG + 1, NEB_RINGS + 1, p, rgb, al);
  });
  return m;
}

// ---------------------------------------------------------------- planets (fixed in the sky)
export type PlanetKind = "ringed" | "gas" | "earth" | "mars" | "ice";
export interface PlanetDef { dir: V3; r: number; kind: PlanetKind; seed: number }
/** r = tangent of the angular radius. Realistic surfaces, all procedural (own, no textures). */
export const PLANETS: PlanetDef[] = [
  { dir: [-0.34, 0.33, -0.88], r: 0.14, kind: "ringed", seed: 1 },
  { dir: [0.62, 0.42, -0.68], r: 0.08, kind: "gas", seed: 2 },
  { dir: [0.05, 0.52, -0.85], r: 0.05, kind: "earth", seed: 4 },
  { dir: [0.22, 0.17, -0.96], r: 0.04, kind: "mars", seed: 3 },
  { dir: [-0.78, 0.25, -0.57], r: 0.03, kind: "ice", seed: 5 },
];
/** Each planet is lit from the upper right and a bit from the front (like in space photos): about two thirds lit,
 *  the terminator shows the round shape, and it looks the same all day (not Minecraft's sun). */
const lightOf = (c: V3, u: V3, v: V3): V3 => norm(add(add(mul(u, 0.78), mul(v, 0.32)), mul(c, -0.5)));
const RING_TILT = 0.38, RING_OPEN = 0.24, RING_IN = 1.25, RING_OUT = 2.3;
const DISC_RINGS = 40, DISC_SEG = 128, DISC_FADE = 1.02, RING_SEG = 160, RING_STEPS = 24;

/** Ring opacity at radius rho (planet radii): many fine bands, a dark gap, a faint inner ring. */
export function ringAlphaAt(rho: number) {
  if (rho < RING_IN || rho > RING_OUT) return 0;
  const bands = 0.45 + 0.55 * vnoise(rho * 38, 1, 0);
  const inner = rho < 1.45 ? 0.35 : 1;
  const gap = 1 - 0.92 * smooth(1.93, 1.96, rho) * (1 - smooth(2.0, 2.03, rho));
  const edges = smooth(RING_IN, RING_IN + 0.05, rho) * (1 - smooth(RING_OUT - 0.08, RING_OUT, rho));
  return 0.8 * bands * inner * gap * edges;
}
const ringColorAt = (rho: number) => ramp([0xb89a72, 0xe8d8b4, 0xcdb48a, 0xf0e4c6], vnoise(rho * 21, 3, 0));

/** The 3D frame of a planet: center c (distance 1), radius rad, axis pole and in-plane axes. */
export function planetFrame(pl: PlanetDef) {
  const c = norm(pl.dir), u = norm(cross(c, [0, 1, 0])), v = cross(u, c);
  const tilted = add(mul(u, -Math.sin(RING_TILT)), mul(v, Math.cos(RING_TILT)));
  const pole = norm(add(mul(tilted, Math.cos(RING_OPEN)), mul(c, -Math.sin(RING_OPEN))));
  const e1 = norm(cross(pole, c)), e2 = cross(pole, e1);
  const ang = Math.atan(pl.r);
  return { c, u, v, pole, e1, e2, rad: Math.sin(ang), tanR: pl.r, light: lightOf(c, u, v) };
}
type Frame = ReturnType<typeof planetFrame>;

/** Surface color (unlit) at local coords q = (x, y = toward the pole, z) on the unit sphere. */
export function planetSurface(pl: PlanetDef, q: V3): number {
  const [x, y, z] = q, sd = pl.seed * 7.13;
  switch (pl.kind) {
    case "gas": {
      const warp = fbm(x * 2.5 + sd, y * 9, z * 2.5, 4) - 0.5;
      const yy = y + warp * 0.07;
      const stripe = 0.55 * (0.5 + 0.5 * Math.sin(yy * 6.5 * Math.PI * 2)) + 0.45 * vnoise(sd, yy * 14, 0.5);
      const fine = fbm(x * 6 + sd, yy * 40, z * 6, 3);
      let c = ramp([0x8a5236, 0xb57e55, 0xd9b58c, 0xf1e6d2], stripe * 0.8 + fine * 0.3 - 0.05);
      // a great storm: an oval with a swirl, south of the equator
      const lon = Math.atan2(z, x), dx = (lon - 0.6) * 1.0, dy = (y + 0.35) * 2.2, d = Math.sqrt(dx * dx + dy * dy) / 0.18;
      c = mixRgb(c, mixRgb(0xc0583a, 0xe39a6a, smooth(0.2, 0.8, d)), smooth(1.0, 0.7, d) * 0.85);
      return c;
    }
    case "ringed": {
      const warp = fbm(x * 2 + sd, y * 7, z * 2, 3) - 0.5;
      const yy = y + warp * 0.03;
      const stripe = 0.35 * (0.5 + 0.5 * Math.sin(yy * 5 * Math.PI * 2)) + 0.65 * vnoise(sd, yy * 11, 0.5);
      const c = ramp([0xb08a58, 0xcfb07c, 0xe4d3a8, 0xefe4c6], stripe * 0.85 + fbm(x * 5, yy * 30 + sd, z * 5, 2) * 0.2);
      return mixRgb(c, 0x8f9a98, smooth(0.75, 0.95, Math.abs(y)) * 0.6); // grey-blue poles
    }
    case "earth": {
      const land = smooth(0.5, 0.54, fbm(x * 1.8 + sd, y * 1.8, z * 1.8, 5));
      const ocean = mixRgb(0x0c2a63, 0x1d5fa8, fbm(x * 3, y * 3 + sd, z * 3, 3));
      const ground = ramp([0x2f5a26, 0x4f7a34, 0x8a7a4a, 0xb39a68], fbm(x * 4 + 3, y * 4, z * 4 + sd, 4) + Math.abs(y) * 0.1 - 0.1);
      let c = mixRgb(ocean, ground, land);
      c = mixRgb(c, 0xf2f6fa, smooth(0.8, 0.86, Math.abs(y)));
      const clouds = smooth(0.52, 0.72, fbm(x * 3 + sd, y * 6, z * 3, 5));
      return mixRgb(c, 0xffffff, clouds * 0.85);
    }
    case "mars": {
      const n = fbm(x * 2.5 + sd, y * 2.5, z * 2.5, 5);
      let c = ramp([0x5e2818, 0x8e3f24, 0xb5562f, 0xd0784a], n * 1.2 - 0.1);
      const craters = smooth(0.62, 0.7, fbm(x * 9, y * 9 + sd, z * 9, 3));
      c = scaleRgb(c, 1 - 0.25 * craters);
      return mixRgb(c, 0xf3ece6, smooth(0.86, 0.92, y));
    }
    case "ice": {
      const warp = fbm(x * 2 + sd, y * 5, z * 2, 3) - 0.5;
      const stripe = 0.5 + 0.5 * Math.sin((y * 5 + warp * 0.4) * Math.PI * 2);
      let c = ramp([0x24479e, 0x2f5fd0, 0x4f86ea, 0x7fb0f5], stripe * 0.5 + fbm(x * 6, y * 18 + sd, z * 6, 3) * 0.5);
      const lon = Math.atan2(z, x), dx = lon + 0.8, dy = (y + 0.2) * 2.5, d = Math.sqrt(dx * dx + dy * dy) / 0.2;
      return mixRgb(c, 0x16285e, smooth(1, 0.6, d) * 0.7); // dark storm
    }
  }
}
const ATMOS: Record<PlanetKind, [number, number]> = { ringed: [0xe8d2a0, 0.35], gas: [0xe8c89a, 0.35], earth: [0x6fa8ff, 0.9], mars: [0xd9a07a, 0.35], ice: [0x8fbcff, 0.7] };

/** Color where the ray from the viewer along d meets the planet (ray traced: lit, ring shadow, atmosphere). */
export function planetShade(pl: PlanetDef, f: Frame, d: V3): number {
  const b = dot(d, f.c), disc = b * b - (1 - f.rad * f.rad);
  const t = b - Math.sqrt(Math.max(0, disc));
  const m = add(mul(d, t), mul(f.c, -1)); // surface point relative to the planet center
  const n = mul(m, 1 / f.rad);
  const dl = dot(n, f.light);
  let lit = smooth(-0.12, 0.3, dl) * 0.25 + Math.max(dl, 0) * 0.8;
  if (pl.kind === "ringed") {
    // shadow of the ring on the planet
    const lp = dot(f.light, f.pole);
    if (Math.abs(lp) > 1e-4) {
      const s = -dot(m, f.pole) / lp;
      if (s > 0) {
        const h = add(m, mul(f.light, s));
        lit *= 1 - 0.75 * ringAlphaAt(Math.hypot(h[0], h[1], h[2]) / f.rad);
      }
    }
  }
  const facing = clamp(-dot(n, f.c), 0, 1);
  const limb = pl.kind === "gas" || pl.kind === "ringed" || pl.kind === "ice" ? 0.65 + 0.35 * Math.sqrt(facing) : 0.85 + 0.15 * Math.sqrt(facing);
  const q: V3 = [dot(n, f.e1), dot(n, f.pole), dot(n, f.e2)];
  const col = scaleRgb(planetSurface(pl, q), 0.03 + lit * limb);
  const [atm, strength] = ATMOS[pl.kind];
  return addRgb(col, atm, strength * Math.pow(1 - facing, 2.5) * smooth(-0.25, 0.4, dl));
}

/** Is the ring point (relative to the planet center) in the planet's shadow? Soft edge. */
function ringLit(f: Frame, m: V3) {
  const b = dot(m, f.light);
  if (b > 0) return 1; // on the lit side
  const perp = Math.sqrt(Math.max(0, dot(m, m) - b * b)) / f.rad; // distance from the shadow axis in radii
  return 0.12 + 0.88 * smooth(0.95, 1.05, perp);
}

function addRing(m: SkyMesh, pl: PlanetDef, f: Frame, front: boolean) {
  const rho = (k: number) => RING_IN + ((RING_OUT - RING_IN) * k) / RING_STEPS;
  for (let s = 0; s < RING_SEG; s++) {
    const mid = (2 * Math.PI * (s + 0.5)) / RING_SEG;
    // front half = the half that is closer to the viewer than the planet center
    const towardViewer = dot(add(mul(f.e1, Math.cos(mid)), mul(f.e2, Math.sin(mid))), f.c) < 0;
    if (towardViewer !== front) continue;
    for (let band = 0; band < RING_STEPS; band++) {
      const quad: V3[] = [], col: number[] = [], al: number[] = [];
      for (let corner = 0; corner < 4; corner++) {
        const th = (2 * Math.PI * (s + (corner === 1 || corner === 2 ? 1 : 0))) / RING_SEG;
        const r = rho(band + (corner >= 2 ? 1 : 0));
        const rel = mul(add(mul(f.e1, Math.cos(th)), mul(f.e2, Math.sin(th))), r * f.rad);
        quad.push(onSphere(add(f.c, rel), SKY_R * 0.96));
        col.push(scaleRgb(ringColorAt(r), 0.92 * ringLit(f, rel)));
        al.push(ringAlphaAt(r));
      }
      for (const q of [0, 1, 2, 0, 2, 3]) vert(m, quad[q], col[q], al[q]);
    }
  }
}

/** All planets: back half of the ring, disc, front half of the ring (the sky has no depth test). */
export function planetsMesh(): SkyMesh {
  const m = mesh();
  for (const pl of PLANETS) {
    const f = planetFrame(pl), ring = pl.kind === "ringed";
    if (ring) addRing(m, pl, f, false);
    const p: V3[] = [], rgb: number[] = [], al: number[] = [];
    for (let b = 0; b <= DISC_SEG; b++) {
      const ang = (2 * Math.PI * b) / DISC_SEG;
      // rings get denser towards the limb (where the shading changes fastest); one extra ring just
      // outside the edge fades to transparent, so the outline is smooth instead of jagged
      for (let a = 0; a <= DISC_RINGS + 1; a++) {
        const edge = a > DISC_RINGS;
        const rad = edge ? f.tanR * DISC_FADE : Math.sin((Math.PI / 2) * (a / DISC_RINGS)) * f.tanR;
        const d = norm(add(f.c, add(mul(f.u, Math.cos(ang) * rad), mul(f.v, Math.sin(ang) * rad))));
        p.push(mul(d, SKY_R * 0.96));
        rgb.push(edge ? rgb[rgb.length - 1] : planetShade(pl, f, d));
        al.push(edge ? 0 : 1);
      }
    }
    grid(m, DISC_SEG + 1, DISC_RINGS + 2, p, rgb, al);
    if (ring) addRing(m, pl, f, true);
  }
  return m;
}

// ---------------------------------------------------------------- photo sky
/** Photo panorama grid: columns go once around (east = column 0, counter-clockwise seen from above
 *  like Minecraft's +X → -Z), rows from PHOTO_LOW (below the horizon) up to the zenith. */
export const PHOTO_W = 256, PHOTO_H = 96, PHOTO_LOW = -12;
export function photoElevation(row: number) {
  return PHOTO_LOW + ((90 - PHOTO_LOW) * row) / (PHOTO_H - 1);
}
/** Dome made of the photo pixels (rgb = PHOTO_W·PHOTO_H colors, row 0 = lowest) plus a fog cap below. */
export function photoDomeMesh(rgb: number[], fog: number): SkyMesh {
  const cols = PHOTO_W + 1, rows = PHOTO_H + 1;
  const p: V3[] = [], c: number[] = [], al: number[] = [];
  for (let i = 0; i < cols; i++) {
    const lon = (2 * Math.PI * i) / PHOTO_W, x = i % PHOTO_W;
    for (let k = 0; k < rows; k++) {
      const el = ((k === 0 ? -90 : photoElevation(k - 1)) * Math.PI) / 180;
      p.push([Math.cos(lon) * Math.cos(el) * SKY_R, Math.sin(el) * SKY_R, -Math.sin(lon) * Math.cos(el) * SKY_R]);
      c.push(k === 0 ? fog : rgb[(k - 1) * PHOTO_W + x]);
      al.push(1);
    }
  }
  const m = mesh();
  grid(m, cols, rows, p, c, al);
  return m;
}

// ---------------------------------------------------------------- a figure from a picture
/** Height above the horizon (degrees) of the middle of a figure that is `size` degrees tall: it stands just above the ground. */
export const figureElevation = (size: number) => Math.min(60, size / 2 + 4);
/** The figure as a patch of the sky in the south; rgba = w·h pixels, row 0 = top. Empty parts make no triangles. */
export function figureMesh(w: number, h: number, rgba: ArrayLike<number>, size: number): SkyMesh {
  const c = objectDir(180, figureElevation(size)), { u, w: up } = picFrame(c), m = mesh();
  let hh = Math.tan((size / 2) * DEG), hw = (hh * w) / h;
  const wide = Math.tan(42 * DEG);
  if (hw > wide) { hh *= wide / hw; hw = wide; }
  const p: V3[] = [];
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) p.push(onSphere(add(c, add(mul(u, (((x + 0.5) / w) * 2 - 1) * hw), mul(up, (1 - ((y + 0.5) / h) * 2) * hh))), OBJ_R));
  for (let y = 0; y + 1 < h; y++) for (let x = 0; x + 1 < w; x++) {
    const i = y * w + x, q = [i, i + 1, i + w + 1, i, i + w + 1, i + w];
    if (!(rgba[i * 4 + 3] || rgba[(i + 1) * 4 + 3] || rgba[(i + w) * 4 + 3] || rgba[(i + w + 1) * 4 + 3])) continue;
    for (const k of q) { m.pos.push(...p[k]); m.rgb.push((rgba[k * 4] << 16) | (rgba[k * 4 + 1] << 8) | rgba[k * 4 + 2]); m.a.push(rgba[k * 4 + 3] / 255); }
  }
  return m;
}

// ---------------------------------------------------------------- checks
/** A few numbers of every mesh, compared with the Java twin in tests. */
/** Fixed objects for the TS/Java fingerprint. */
export const TEST_OBJECTS: SkyObj[] = [
  { type: "black_hole", az: 30, el: 35, size: 14, a: 0xffa040, b: 0x7a2fd1, tilt: 12 },
  { type: "galaxy", az: 200, el: 50, size: 10, a: 0xffe0b0, b: 0x5f8bff, tilt: -30 },
  { type: "comet", az: 120, el: 25, size: 4, a: 0xbfe8ff, b: 0x3fa0ff, tilt: 200 },
  { type: "star", az: 300, el: 70, size: 3, a: 0xfff2c0, b: 0x9fd0ff, tilt: 20 },
];

export function fingerprint(): Record<string, number[]> {
  const pick = (m: SkyMesh, step: number) => {
    const out = [m.a.length];
    for (let i = 0; i < m.a.length; i += step) out.push(+m.pos[i * 3].toFixed(3), +m.pos[i * 3 + 1].toFixed(3), +m.pos[i * 3 + 2].toFixed(3), m.rgb[i], +m.a[i].toFixed(3));
    return out;
  };
  const photo = Array.from({ length: PHOTO_W * PHOTO_H }, (_, i) => (i * 2654435761) & 0xffffff);
  return {
    aurora: pick(auroraMesh(0x3fae4f, 0x7a3fd1, 12.5), 197),
    auroraAcross: pick(auroraMesh(0xff4fd8, 0x39ff88, 3.5, true), 211),
    milky: pick(milkyWayMesh(), 89),
    dust: pick(milkyDustMesh(), 61),
    field: pick(starFieldMesh(), 131),
    nebula: pick(nebulaMesh(0x9a4fe0, 0x1f9e95), 71),
    planets: pick(planetsMesh(), 313),
    figure: pick(figureMesh(40, 60, Array.from({ length: 40 * 60 * 4 }, (_, i) => (i * 7919) % 256), 60), 701),
    photo: pick(photoDomeMesh(photo, 0x123456), 997),
    ...(() => {
      const L = objectsMesh(TEST_OBJECTS);
      return { objBack: pick(L.back, 173), objBody: pick(L.body, 37), objFront: pick(L.front, 151) };
    })(),
    time: [skyAngle(0), skyAngle(6000), skyAngle(13000), daylight(0), daylight(12500), ...sunDir(skyAngle(1000)), ...starToWorld([0.2, 0.3, 0.9], 0.3)].map((x) => +x.toFixed(5)),
  };
}

/** Vanilla's star brightness for a celestial angle (0 by day, 0.5 at midnight); the mod scales it. */
export function vanillaStarBrightness(angle: number) {
  const f = clamp(1 - (Math.cos(angle * 2 * Math.PI) * 2 + 0.25), 0, 1);
  return f * f * 0.5;
}

// ---------------------------------------------------------------- own sky objects (AI): black hole, galaxy, comet, star
export const OBJECT_TYPES = ["black_hole", "galaxy", "comet", "star"] as const;
export type SkyObjectType = (typeof OBJECT_TYPES)[number];
/** az: compass degrees (0 = north, 90 = east), el: height above the horizon, size: angular radius in degrees, tilt: turn in the picture. */
export interface SkyObj { type: SkyObjectType; az: number; el: number; size: number; a: number; b: number; tilt: number }
/** Three layers, drawn in this order: back (added light), body (covers, e.g. the black hole's shadow), front (added light). */
export interface ObjectLayers { back: SkyMesh; body: SkyMesh; front: SkyMesh }

const DEG = Math.PI / 180;
const OBJ_R = SKY_R * 0.96;
export const objectDir = (az: number, el: number): V3 => [Math.sin(az * DEG) * Math.cos(el * DEG), Math.sin(el * DEG), -Math.cos(az * DEG) * Math.cos(el * DEG)];
/** Picture frame at a sky direction: u = right, w = up on screen. */
function picFrame(c: V3) {
  const u = norm(cross(c, Math.abs(c[1]) > 0.95 ? [0, 0, -1] : [0, 1, 0])), w = cross(u, c);
  return { u, w };
}
/** Polar patch in the picture plane: f(r01, th) → [dx, dy] (radians), color, alpha. */
function polar(m: SkyMesh, c: V3, nR: number, nS: number, th0: number, th1: number, f: (r: number, th: number) => [number, number, number, number]) {
  const { u, w } = picFrame(c);
  const p: V3[] = [], rgb: number[] = [], al: number[] = [];
  for (let s = 0; s <= nS; s++) {
    const th = th0 + ((th1 - th0) * s) / nS;
    for (let i = 0; i <= nR; i++) {
      const [dx, dy, col, a] = f(i / nR, th);
      p.push(onSphere(add(c, add(mul(u, dx), mul(w, dy))), OBJ_R));
      rgb.push(col);
      al.push(a);
    }
  }
  grid(m, nS + 1, nR + 1, p, rgb, al);
}
const turn = (x: number, y: number, t: number): [number, number] => [x * Math.cos(t) - y * Math.sin(t), x * Math.sin(t) + y * Math.cos(t)];

function blackHole(L: ObjectLayers, o: SkyObj, c: V3) {
  const S = o.size * DEG, R = S * 0.28, tilt = o.tilt * DEG, flat = Math.cos(78 * DEG), TAU = 2 * Math.PI;
  // shadow: covers whatever lies behind it
  polar(L.body, c, 6, 64, 0, TAU, (r, th) => [R * r * Math.cos(th), R * r * Math.sin(th), 0x000000, 1]);
  // photon ring: thin bright circle right at the shadow's edge
  polar(L.back, c, 4, 96, 0, TAU, (r, th) => { const rr = R * (1 + 0.22 * r); const k = Math.sin(Math.PI * r); return [rr * Math.cos(th), rr * Math.sin(th), mixRgb(o.a, 0xffffff, 0.55), 0.95 * k]; });
  // the far side of the disk, bent by gravity over the top of the shadow
  polar(L.back, c, 8, 64, 10 * DEG, 170 * DEG, (r, th) => {
    const rr = R * (1.22 + 0.75 * r), [x, y] = turn(rr * Math.cos(th), rr * Math.sin(th), tilt);
    const ends = Math.sin(((th - 10 * DEG) / (160 * DEG)) * Math.PI);
    return [x, y, mixRgb(mixRgb(o.a, 0xffffff, 0.3), o.b, r), 0.75 * Math.pow(1 - r, 1.4) * ends];
  });
  // accretion disk, seen nearly edge-on; the side that turns toward us is brighter (Doppler)
  const disk = (m: SkyMesh, th0: number, th1: number) => polar(m, c, 18, 128, th0, th1, (r, th) => {
    const rr = R * (1.02 + 3.2 * r), [x, y] = turn(rr * Math.cos(th), rr * Math.sin(th) * flat, tilt);
    const streaks = 0.55 + 0.45 * fbm(th * 4, r * 6, o.az * 0.01, 3);
    const doppler = 0.45 + 0.55 * (0.5 + 0.5 * Math.cos(th));
    const hot = mixRgb(mixRgb(o.a, 0xffffff, 0.45 * (1 - r)), o.b, smooth(0.15, 1, r));
    return [x, y, hot, 0.95 * Math.pow(1 - r, 1.3) * smooth(0, 0.05, r + 0.01) * streaks * doppler];
  });
  disk(L.back, 0, Math.PI); // far half (behind the shadow)
  disk(L.front, Math.PI, TAU); // near half (in front of it)
}

function galaxy(L: ObjectLayers, o: SkyObj, c: V3) {
  const S = o.size * DEG, tilt = o.tilt * DEG, flat = Math.cos(58 * DEG);
  polar(L.back, c, 22, 120, 0, 2 * Math.PI, (r, th) => {
    const [x, y] = turn(S * r * Math.cos(th), S * r * Math.sin(th) * flat, tilt);
    const phase = th - 3.4 * Math.log(r * 8 + 1);
    const arm = Math.pow(0.5 + 0.5 * Math.cos(2 * phase), 3);
    const core = Math.exp(-(r / 0.16) * (r / 0.16));
    const dust = 0.6 + 0.4 * fbm(x / S * 9 + o.az, y / S * 9, 1.7, 3);
    return [x, y, mixRgb(mixRgb(o.b, 0xffffff, 0.2 * arm), mixRgb(o.a, 0xffffff, 0.5), core), Math.min(1, 0.95 * core + 0.6 * arm * Math.pow(1 - r, 1.3) * dust)];
  });
}

function comet(L: ObjectLayers, o: SkyObj, c: V3) {
  const S = o.size * DEG, tilt = o.tilt * DEG, len = S * 3.2;
  const { u, w } = picFrame(c);
  const dir: [number, number] = [Math.cos(tilt), Math.sin(tilt)], side: [number, number] = [-dir[1], dir[0]];
  const p: V3[] = [], rgb: number[] = [], al: number[] = [], NT = 40, NW = 8;
  for (let i = 0; i <= NT; i++) {
    const t = i / NT, half = S * 0.22 * (0.35 + 1.8 * t);
    for (let k = 0; k <= NW; k++) {
      const s = (k / NW) * 2 - 1, dx = dir[0] * len * t + side[0] * half * s, dy = dir[1] * len * t + side[1] * half * s;
      p.push(onSphere(add(c, add(mul(u, dx), mul(w, dy))), OBJ_R));
      rgb.push(mixRgb(o.a, o.b, t));
      al.push(0.8 * Math.pow(1 - t, 1.6) * Math.pow(1 - Math.abs(s), 1.5));
    }
  }
  grid(L.back, NT + 1, NW + 1, p, rgb, al);
  polar(L.front, c, 8, 48, 0, 2 * Math.PI, (r, th) => [S * 0.3 * r * Math.cos(th), S * 0.3 * r * Math.sin(th), mixRgb(0xffffff, o.a, r), Math.pow(1 - r, 2)]);
}

function star(L: ObjectLayers, o: SkyObj, c: V3) {
  const S = o.size * DEG, tilt = o.tilt * DEG;
  polar(L.front, c, 10, 48, 0, 2 * Math.PI, (r, th) => [S * r * Math.cos(th), S * r * Math.sin(th), mixRgb(0xffffff, o.a, smooth(0, 0.6, r)), Math.pow(1 - r, 3)]);
  // four glare spikes
  for (let k = 0; k < 4; k++) {
    const a = tilt + (k * Math.PI) / 2;
    polar(L.front, c, 12, 2, -0.5, 0.5, (r, s) => {
      const along = S * 2.4 * r, wide = S * 0.035 * (1 - r) * s * 2;
      return [Math.cos(a) * along - Math.sin(a) * wide, Math.sin(a) * along + Math.cos(a) * wide, mixRgb(0xffffff, o.b, r), 0.85 * Math.pow(1 - r, 2) * (1 - Math.abs(s) * 2)];
    });
  }
}

/** All own objects of a sky (max 6), fixed in the sky like the planets. */
export function objectsMesh(objs: SkyObj[]): ObjectLayers {
  const L: ObjectLayers = { back: mesh(), body: mesh(), front: mesh() };
  for (const o of objs.slice(0, 6)) {
    const c = objectDir(o.az, o.el);
    if (o.type === "black_hole") blackHole(L, o, c);
    else if (o.type === "galaxy") galaxy(L, o, c);
    else if (o.type === "comet") comet(L, o, c);
    else star(L, o, c);
  }
  return L;
}
