// Shared building blocks for smooth 3D meshes (swords, tools, the fake hand). Pure math, no
// three.js: the same triangles are shown in the preview and written for the game mod.
export type PartName = "blade" | "guard" | "grip" | "pommel" | "gem" | "hand" | "cuff" | "skin" | "string" | "mcarm";
export interface MeshPart {
  part: PartName;
  pos: number[]; // xyz
  nrm: number[]; // xyz
  uv: number[]; // 0..1 inside the part's own texture area
  idx: number[];
}
export type V3 = [number, number, number];

export class Builder {
  pos: number[] = []; nrm: number[] = []; uv: number[] = []; idx: number[] = [];
  constructor(public part: PartName) {}
  get count() { return this.pos.length / 3; }
  v(p: V3, n: V3, u: number, w: number) { this.pos.push(...p); this.nrm.push(...n); this.uv.push(u, w); return this.count - 1; }
  tri(a: number, b: number, c: number) { this.idx.push(a, b, c); }
  done(): MeshPart { return { part: this.part, pos: this.pos, nrm: this.nrm, uv: this.uv, idx: this.idx }; }
}

export const sub = (a: V3, b: V3): V3 => [a[0] - b[0], a[1] - b[1], a[2] - b[2]];
export const add = (a: V3, b: V3): V3 => [a[0] + b[0], a[1] + b[1], a[2] + b[2]];
export const mul = (a: V3, s: number): V3 => [a[0] * s, a[1] * s, a[2] * s];
export const cross = (a: V3, b: V3): V3 => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];
export const dot = (a: V3, b: V3) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
export const len = (a: V3) => Math.hypot(a[0], a[1], a[2]);
export const norm = (a: V3): V3 => { const l = len(a) || 1; return [a[0] / l, a[1] / l, a[2] / l]; };
export const lerp = (a: number, b: number, t: number) => a + (b - a) * t;
export const smooth = (e0: number, e1: number, x: number) => { const t = Math.max(0, Math.min(1, (x - e0) / (e1 - e0))); return t * t * (3 - 2 * t); };

/** A grid of points (rows × cols) as a surface with smooth normals computed from its own triangles. */
export function grid(b: Builder, pts: V3[][], uvs: [number, number][][], flip = false, closeCols = false) {
  const rows = pts.length, cols = pts[0].length;
  const n: V3[][] = pts.map((r) => r.map(() => [0, 0, 0] as V3));
  const cc = closeCols ? cols : cols - 1;
  for (let i = 0; i < rows - 1; i++)
    for (let j = 0; j < cc; j++) {
      const j1 = (j + 1) % cols;
      const a = pts[i][j], bb = pts[i][j1], c = pts[i + 1][j1], d = pts[i + 1][j];
      let fn = cross(sub(bb, a), sub(d, a));
      if (len(fn) < 1e-12) fn = cross(sub(c, bb), sub(d, bb));
      if (flip) fn = mul(fn, -1);
      for (const [r, k] of [[i, j], [i, j1], [i + 1, j1], [i + 1, j]] as const) n[r][k] = add(n[r][k], fn);
    }
  const base = b.count;
  for (let i = 0; i < rows; i++) for (let j = 0; j < cols; j++) b.v(pts[i][j], norm(n[i][j]), uvs[i][j][0], uvs[i][j][1]);
  for (let i = 0; i < rows - 1; i++)
    for (let j = 0; j < cc; j++) {
      const j1 = (j + 1) % cols;
      const a = base + i * cols + j, bb = base + i * cols + j1, c = base + (i + 1) * cols + j1, d = base + (i + 1) * cols + j;
      if (flip) { b.tri(a, d, c); b.tri(a, c, bb); } else { b.tri(a, bb, c); b.tri(a, c, d); }
    }
}

/** Surface of revolution around the y axis. prof = [radius, y][]; r(θ, i) may add relief (wraps, ridges). */
export function lathe(b: Builder, prof: [number, number][], seg = 24, relief?: (theta: number, i: number) => number, scaleZ = 1, at: V3 = [0, 0, 0]) {
  const pts: V3[][] = [], uvs: [number, number][][] = [];
  const total = prof.reduce((s, p, i) => (i ? s + Math.hypot(p[0] - prof[i - 1][0], p[1] - prof[i - 1][1]) : 0), 0) || 1;
  let acc = 0;
  prof.forEach(([r, y], i) => {
    if (i) acc += Math.hypot(r - prof[i - 1][0], y - prof[i - 1][1]);
    const row: V3[] = [], urow: [number, number][] = [];
    for (let k = 0; k < seg; k++) {
      const th = (k / seg) * Math.PI * 2;
      const rr = Math.max(0, r + (relief ? relief(th, i) : 0));
      row.push([at[0] + Math.cos(th) * rr, at[1] + y, at[2] + Math.sin(th) * rr * scaleZ]);
      urow.push([k / seg, acc / total]);
    }
    pts.push(row); uvs.push(urow);
  });
  grid(b, pts, uvs, true, true);
}

/** Tube along a path with an elliptical cross-section (rx across, rz in depth). Ends are rounded. */
export function sweep(b: Builder, path: V3[], radius: (t: number) => [number, number], sides = 10, up: V3 = [0, 0, 1]) {
  const pts: V3[][] = [], uvs: [number, number][][] = [];
  const n = path.length;
  for (let i = 0; i < n; i++) {
    const t = i / (n - 1);
    const T = norm(sub(path[Math.min(n - 1, i + 1)], path[Math.max(0, i - 1)]));
    let N = cross(up, T);
    if (len(N) < 1e-6) N = cross([1, 0, 0], T);
    N = norm(N);
    const B = norm(cross(T, N));
    const [rx, rz] = radius(t);
    const row: V3[] = [], urow: [number, number][] = [];
    for (let k = 0; k < sides; k++) {
      const a = (k / sides) * Math.PI * 2;
      row.push(add(path[i], add(mul(N, Math.cos(a) * rx), mul(B, Math.sin(a) * rz))));
      urow.push([k / sides, t]);
    }
    pts.push(row); uvs.push(urow);
  }
  grid(b, pts, uvs, false, true);
}

/** Faceted gem (brilliant cut), flat shaded. */
export function gem(b: Builder, at: V3, r: number, h: number, facets = 8, axisZ = false) {
  const ring = (y: number, rad: number, off: number): V3[] =>
    Array.from({ length: facets }, (_, k) => {
      const a = ((k + off) / facets) * Math.PI * 2;
      const p: V3 = [Math.cos(a) * rad, y, Math.sin(a) * rad];
      return axisZ ? [at[0] + p[0], at[1] + p[2], at[2] + p[1]] : [at[0] + p[0], at[1] + p[1], at[2] + p[2]];
    });
  const pt = (y: number): V3 => (axisZ ? [at[0], at[1], at[2] + y] : [at[0], at[1] + y, at[2]]);
  const table = ring(h * 0.55, r * 0.55, 0.5), girdle = ring(0, r, 0), top = pt(h * 0.55), bottom = pt(-h);
  const face = (a: V3, c: V3, d: V3) => {
    const n = norm(cross(sub(c, a), sub(d, a)));
    const i = b.v(a, n, 0.2, 0.2), j = b.v(c, n, 0.8, 0.5), k = b.v(d, n, 0.4, 0.9);
    b.tri(i, j, k);
  };
  for (let k = 0; k < facets; k++) {
    const k1 = (k + 1) % facets;
    // crown: girdle → table, table top
    face(girdle[k], table[k], girdle[k1]);
    face(table[k], table[k1], girdle[k1]);
    face(table[k], top, table[k1]);
    // pavilion
    face(girdle[k1], bottom, girdle[k]);
  }
  // make sure faces point outwards (gem is convex, test against center)
  const c = pt(0);
  for (let i = 0; i < b.idx.length; i += 3) {
    const [a, d, e] = [b.idx[i], b.idx[i + 1], b.idx[i + 2]];
    const P = (q: number): V3 => [b.pos[q * 3], b.pos[q * 3 + 1], b.pos[q * 3 + 2]];
    const n = cross(sub(P(d), P(a)), sub(P(e), P(a)));
    const mid = mul(add(add(P(a), P(d)), P(e)), 1 / 3);
    if (n[0] * (mid[0] - c[0]) + n[1] * (mid[1] - c[1]) + n[2] * (mid[2] - c[2]) < 0) {
      b.idx[i + 1] = e; b.idx[i + 2] = d;
      for (const q of [a, d, e]) for (let x = 0; x < 3; x++) b.nrm[q * 3 + x] *= -1;
    }
  }
}


// ---------------- ribbons: blades, axe bits, flanges, spades ----------------
/**
 * A flat body along a centre line in the xy plane (knife blades, axe bits, mace flanges …).
 * u runs across (0 = left of the walking direction, 1 = right), s along (0..1).
 * Faces are ground down to an edge on the sharp sides; "round" gives a rounded cross-section.
 */
export interface RibbonOpts {
  path: (s: number) => [number, number];
  half: (s: number) => [number, number]; // [left, right] distance from the centre line
  thick: (s: number) => number; // half thickness at the spine
  sharp?: "left" | "right" | "both" | "none";
  tipSharp?: boolean; // the far end (s = 1) is an edge too (axe bit, spade)
  round?: boolean; // rounded cross-section instead of flat faces
  bevel?: number; // ground width in model units
  fuller?: number; // groove length 0..1
  zOff?: (s: number, u: number) => number; // bends the whole body in z (spade scoop)
  stations?: number;
  cols?: number;
}

export function ribbon(b: Builder, o: RibbonOpts) {
  const S = o.stations ?? 64, C = o.cols ?? 14, sharp = o.sharp ?? "none";
  const top: V3[][] = [], bot: V3[][] = [], uvs: [number, number][][] = [];
  const eps = 1e-3;
  for (let i = 0; i <= S; i++) {
    const s = i / S;
    const p = o.path(s);
    const q = o.path(Math.min(1, s + eps)), r0 = o.path(Math.max(0, s - eps));
    const T = norm([q[0] - r0[0], q[1] - r0[1], 0]);
    const N: V3 = [-T[1], T[0], 0]; // left of the walking direction
    const [l, r] = o.half(s);
    const width = Math.max(1e-4, l + r);
    const bev = Math.min(0.45, (o.bevel ?? 0.022) / width);
    const th0 = Math.max(0.0008, o.thick(s));
    const rt: V3[] = [], rb: V3[] = [], ru: [number, number][] = [];
    for (let j = 0; j <= C; j++) {
      const u = j / C;
      const off = lerp(l, -r, u);
      let z = th0;
      if (o.round) z = th0 * Math.pow(Math.max(0, 1 - Math.pow(Math.abs(2 * u - 1), 2.2)), 0.45);
      else {
        if ((sharp === "right" || sharp === "both") && u > 1 - bev) z = lerp(th0, 0.0010, smooth(1 - bev, 1, u));
        if ((sharp === "left" || sharp === "both") && u < bev) z = lerp(th0, 0.0010, smooth(bev, 0, u));
        if ((sharp === "right" || sharp === "none") && u < 0.08) z *= 0.8 + 0.2 * Math.sin((u / 0.08) * Math.PI * 0.5);
        if ((sharp === "left" || sharp === "none") && u > 0.92) z *= 0.8 + 0.2 * Math.sin(((1 - u) / 0.08) * Math.PI * 0.5);
      }
      if (o.fuller && s < o.fuller) {
        const c = sharp === "right" ? 0.32 : sharp === "left" ? 0.68 : 0.5;
        const d = Math.abs(u - c) / 0.13;
        if (d < 1) z -= th0 * 0.36 * (0.5 + 0.5 * Math.cos(d * Math.PI)) * smooth(o.fuller, o.fuller - 0.08, s) * smooth(0, 0.05, s);
      }
      if (o.tipSharp) z = lerp(z, 0.0010, smooth(0.8, 1, s));
      if (s >= 0.999 && !o.tipSharp && l + r < 0.004) z = 0.0006;
      z = Math.max(0.0006, z);
      const zo = o.zOff ? o.zOff(s, u) : 0;
      const x = p[0] + N[0] * off, y = p[1] + N[1] * off;
      rt.push([x, y, zo + z]);
      rb.push([x, y, zo - z]);
      ru.push([u, s]);
    }
    top.push(rt); bot.push(rb); uvs.push(ru);
  }
  // which way the faces point depends on the turn direction of the centre line: test once
  const a = top[0][0], bb = top[0][C], c = top[1][0];
  const fn = cross(sub(bb, a), sub(c, a));
  const flip = fn[2] < 0;
  grid(b, top, uvs, !flip);
  grid(b, bot, uvs, flip);
  for (const j of [0, C]) {
    const pts = top.map((rw, i) => [rw[j], bot[i][j]]);
    const uv = top.map((_, i) => [[j / C, i / S], [j / C, i / S]] as [number, number][]);
    grid(b, pts, uv, (j === 0) !== flip);
  }
  grid(b, [top[0], bot[0]], [uvs[0], uvs[0]], flip);
  grid(b, [top[S], bot[S]], [uvs[S], uvs[S]], !flip);
}

// ---------------- moving parts around ----------------
export type M3 = [number, number, number, number, number, number, number, number, number]; // row-major
export const I3: M3 = [1, 0, 0, 0, 1, 0, 0, 0, 1];
export function mm(a: M3, b: M3): M3 {
  const o = new Array(9).fill(0) as M3;
  for (let r = 0; r < 3; r++) for (let c = 0; c < 3; c++) for (let k = 0; k < 3; k++) o[r * 3 + c] += a[r * 3 + k] * b[k * 3 + c];
  return o;
}
export const mv = (m: M3, v: V3): V3 => [m[0] * v[0] + m[1] * v[1] + m[2] * v[2], m[3] * v[0] + m[4] * v[1] + m[5] * v[2], m[6] * v[0] + m[7] * v[1] + m[8] * v[2]];
export const rotX = (a: number): M3 => { const c = Math.cos(a), s = Math.sin(a); return [1, 0, 0, 0, c, -s, 0, s, c]; };
export const rotY = (a: number): M3 => { const c = Math.cos(a), s = Math.sin(a); return [c, 0, s, 0, 1, 0, -s, 0, c]; };
export const rotZ = (a: number): M3 => { const c = Math.cos(a), s = Math.sin(a); return [c, -s, 0, s, c, 0, 0, 0, 1]; };
/** Rotation about any axis (Rodrigues). */
export function rotAxis(axis: V3, a: number): M3 {
  const [x, y, z] = norm(axis), c = Math.cos(a), s = Math.sin(a), t = 1 - c;
  return [t * x * x + c, t * x * y - s * z, t * x * z + s * y, t * x * y + s * z, t * y * y + c, t * y * z - s * x, t * x * z - s * y, t * y * z + s * x, t * z * z + c];
}
/** Rotation that turns +y into dir. */
export function alignY(dir: V3): M3 {
  const d = norm(dir);
  const ax = cross([0, 1, 0], d);
  const s = len(ax);
  if (s < 1e-9) return d[1] > 0 ? I3 : rotX(Math.PI);
  return rotAxis(ax, Math.atan2(s, d[1]));
}
const det3 = (m: M3) => m[0] * (m[4] * m[8] - m[5] * m[7]) - m[1] * (m[3] * m[8] - m[5] * m[6]) + m[2] * (m[3] * m[7] - m[4] * m[6]);

/** p' = m·(p − pivot) + pivot + t, normals turned along; mirrors keep faces pointing outwards. */
export function xform(p: MeshPart, m: M3, t: V3 = [0, 0, 0], pivot: V3 = [0, 0, 0]): MeshPart {
  const pos: number[] = [], nrm: number[] = [];
  for (let i = 0; i < p.pos.length; i += 3) {
    const q = mv(m, [p.pos[i] - pivot[0], p.pos[i + 1] - pivot[1], p.pos[i + 2] - pivot[2]]);
    pos.push(q[0] + pivot[0] + t[0], q[1] + pivot[1] + t[1], q[2] + pivot[2] + t[2]);
    const n = norm(mv(m, [p.nrm[i], p.nrm[i + 1], p.nrm[i + 2]]));
    nrm.push(...n);
  }
  let idx = p.idx;
  if (det3(m) < 0) { idx = p.idx.slice(); for (let i = 0; i < idx.length; i += 3) [idx[i + 1], idx[i + 2]] = [idx[i + 2], idx[i + 1]]; }
  return { part: p.part, pos, nrm, uv: p.uv.slice(), idx };
}

/** Build into a fresh builder, then place the result. */
export function placed(part: PartName, m: M3, t: V3, build: (b: Builder) => void): MeshPart {
  const b = new Builder(part);
  build(b);
  return xform(b.done(), m, t);
}

/** Joins parts with the same name (fewer draw batches, smaller files). */
export function mergeParts(parts: MeshPart[]): MeshPart[] {
  const by = new Map<PartName, MeshPart>();
  for (const p of parts) {
    if (!p.idx.length) continue;
    const o = by.get(p.part);
    if (!o) { by.set(p.part, { part: p.part, pos: p.pos.slice(), nrm: p.nrm.slice(), uv: p.uv.slice(), idx: p.idx.slice() }); continue; }
    const base = o.pos.length / 3;
    o.pos.push(...p.pos); o.nrm.push(...p.nrm); o.uv.push(...p.uv);
    for (const i of p.idx) o.idx.push(i + base);
  }
  return [...by.values()];
}

export function bounds(parts: MeshPart[]) {
  const lo: V3 = [Infinity, Infinity, Infinity], hi: V3 = [-Infinity, -Infinity, -Infinity];
  for (const p of parts) for (let i = 0; i < p.pos.length; i += 3) for (let k = 0; k < 3; k++) { lo[k] = Math.min(lo[k], p.pos[i + k]); hi[k] = Math.max(hi[k], p.pos[i + k]); }
  return { lo, hi };
}
export const triangles = (parts: MeshPart[]) => parts.reduce((s, p) => s + p.idx.length / 3, 0);
