// Item designs: paints the game's own textures (end crystal, totem, obsidian, …) in a style and two colours.
// The same painter exists in the mod (ItemPaint.java), which does the real work in the game; this one only
// makes the pictures of the launcher. Keep both in step. Catalogue: the mod's assets/obi/items.json.
import catalogue from "../../../../mods/onyx-cosmetics/src/main/resources/assets/obi/items.json";

export interface Img { w: number; h: number; px: Int32Array } // ARGB
export interface Tex { path: string; tile?: number; split?: string; atlas?: boolean; bright?: boolean; parts?: number[][] }
export interface Icon { kind: string; top?: number; side?: number; crop?: number[]; topCrop?: number[]; sideCrop?: number[] }
export interface Slot { id: string; de: string; en: string; group: string; icon: Icon; tex: Tex[] }
export interface Style { id: string; de: string; en: string; move?: boolean; tile?: boolean }
export interface Palette { id: string; de: string; en: string; c1: string; c2: string }
/** A texture painted by hand in the pixel editor: size and one AARRGGBB hex group per pixel. */
export interface OwnTex { w: number; h: number; px: string }
/** style "own": the player's own pixels (by texture path) instead of a painted style. */
export interface ItemDesign { style: string; c1: string; c2: string; move?: boolean; own?: Record<string, OwnTex> }
export type ItemChoice = Record<string, ItemDesign>;

export const SLOTS = catalogue.slots as unknown as Slot[];
export const GROUPS = catalogue.groups as { id: string; de: string; en: string }[];
export const STYLES = catalogue.styles as Style[];
export const PALETTES = catalogue.palettes as Palette[];
const EMBLEMS = catalogue.emblems as Record<string, string[]>;
export const FRAMES = 12;
const BAYER = [0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5];

/** Emblems only sit on block faces. */
export const stylesOf = (s: Slot) => STYLES.filter((x) => !x.tile || s.tex.some((t) => t.tile));
export const styleOf = (id: string) => STYLES.find((s) => s.id === id);
/** The look made by hand in the pixel editor. */
export const OWN = "own";
export const MAX_OWN = 128;

export function fromOwn(o: OwnTex): Img {
  const px = new Int32Array(o.w * o.h);
  for (let i = 0; i < px.length; i++) px[i] = parseInt(o.px.slice(i * 8, i * 8 + 8), 16) | 0;
  return { w: o.w, h: o.h, px };
}
export function toOwn(i: Img): OwnTex {
  let s = "";
  for (let k = 0; k < i.px.length; k++) s += (i.px[k] >>> 0).toString(16).padStart(8, "0");
  return { w: i.w, h: i.h, px: s };
}
const ownOk = (o: unknown): o is OwnTex => {
  const x = o as OwnTex;
  return !!x && Number.isInteger(x.w) && Number.isInteger(x.h) && x.w > 0 && x.h > 0 && x.w <= MAX_OWN && x.h <= MAX_OWN && typeof x.px === "string" && x.px.length === x.w * x.h * 8 && /^[0-9a-f]+$/i.test(x.px);
};
function doubled(i: Img): Img {
  const px = new Int32Array(i.w * i.h * 4);
  for (let y = 0; y < i.h * 2; y++) for (let x = 0; x < i.w * 2; x++) px[y * i.w * 2 + x] = i.px[(y >> 1) * i.w + (x >> 1)];
  return { w: i.w * 2, h: i.h * 2, px };
}

/** A stored choice, checked: unknown items, styles and colours are dropped. */
export function cleanChoice(v: unknown): ItemChoice {
  const out: ItemChoice = {};
  if (!v || typeof v !== "object") return out;
  for (const s of SLOTS) {
    const d = (v as Record<string, unknown>)[s.id] as ItemDesign | undefined;
    if (d && typeof d === "object" && d.style === OWN) {
      const own: Record<string, OwnTex> = {};
      for (const t of s.tex) if (ownOk(d.own?.[t.path])) own[t.path] = { ...d.own![t.path], px: d.own![t.path].px.toLowerCase() };
      if (Object.keys(own).length) out[s.id] = { style: OWN, c1: "000000", c2: "000000", move: false, own };
      continue;
    }
    if (!d || typeof d !== "object" || !stylesOf(s).some((x) => x.id === d.style)) continue;
    if (!/^[0-9a-f]{6}$/i.test(d.c1) || !/^[0-9a-f]{6}$/i.test(d.c2)) continue;
    out[s.id] = { style: d.style, c1: d.c1.toLowerCase(), c2: d.c2.toLowerCase(), move: d.move === true };
  }
  return out;
}

// ---------------------------------------------------------------- colours and noise (bit-exact with Java)

const clamp = (v: number) => (v < 0 ? 0 : v > 1 ? 1 : v);
const mix = (a: number, b: number, t: number) => {
  t = clamp(t);
  const m = (s: number) => Math.round(((a >> s) & 255) + (((b >> s) & 255) - ((a >> s) & 255)) * t);
  return (m(16) << 16) | (m(8) << 8) | m(0);
};
const STOPS = [0, 0.3, 0.6, 0.85, 1];
/** Dark to light of one colour. */
function ramp(c: number, l: number) {
  l = clamp(l);
  const k = [mix(c, 0x05030a, 0.86), mix(c, 0x05030a, 0.5), c, mix(c, 0xffffff, 0.45), mix(c, 0xffffff, 0.85)];
  let i = 0;
  while (i < 3 && l > STOPS[i + 1]) i++;
  return mix(k[i], k[i + 1], (l - STOPS[i]) / (STOPS[i + 1] - STOPS[i]));
}
function hash(x: number, y: number, s: number) {
  let h = (Math.imul(x, 374761393) + Math.imul(y, 668265263) + Math.imul(s, 1274126177)) | 0;
  h = Math.imul(h ^ (h >>> 13), 1274126177);
  h ^= h >>> 16;
  return (h >>> 0) / 4294967296;
}
const smooth = (a: number, b: number, v: number) => { const t = clamp((v - a) / (b - a)); return t * t * (3 - 2 * t); };
/** Value noise that repeats every 32 pixels. */
function noise(x: number, y: number, cell: number, s: number) {
  const n = 32 / cell, gx = x / cell, gy = y / cell, ix = Math.floor(gx), iy = Math.floor(gy);
  const fx = smooth(0, 1, gx - ix), fy = smooth(0, 1, gy - iy), at = (a: number, b: number) => hash(((a % n) + n) % n, ((b % n) + n) % n, s);
  const top = at(ix, iy) + (at(ix + 1, iy) - at(ix, iy)) * fx, bot = at(ix, iy + 1) + (at(ix + 1, iy + 1) - at(ix, iy + 1)) * fx;
  return top + (bot - top) * fy;
}
const fbm = (x: number, y: number, s: number) => noise(x, y, 16, s) * 0.5 + noise(x, y, 8, s + 1) * 0.3 + noise(x, y, 4, s + 2) * 0.2;
/** Cells of 8 pixels: [how far from the border to the next cell, a random number of this cell]. */
function cells(x: number, y: number) {
  let d1 = 99, d2 = 99, r = 0;
  const cx = Math.floor(x / 8), cy = Math.floor(y / 8);
  for (let j = -1; j <= 1; j++) for (let i = -1; i <= 1; i++) {
    const a = (cx + i + 4) % 4, b = (cy + j + 4) % 4;
    const px = (cx + i + 0.15 + 0.7 * hash(a, b, 21)) * 8, py = (cy + j + 0.15 + 0.7 * hash(a, b, 22)) * 8;
    const d = Math.sqrt((x - px) * (x - px) + (y - py) * (y - py));
    if (d < d1) { d2 = d1; d1 = d; r = hash(a, b, 23); } else if (d < d2) d2 = d;
  }
  return [d2 - d1, r];
}
function hue(h: number) {
  h = (h - Math.floor(h)) * 6;
  const f = (n: number) => { const k = (n + h) % 6; return Math.round(255 * (1 - 0.78 * Math.max(0, Math.min(1, Math.min(k, 4 - k))))); };
  return (f(5) << 16) | (f(3) << 8) | f(1);
}

// ---------------------------------------------------------------- the painter

function kind(p: number, split?: string) {
  if (!split) return 0;
  const r = (p >> 16) & 255, g = (p >> 8) & 255, b = p & 255, hi = Math.max(r, g, b), lo = Math.min(r, g, b), l = (0.3 * r + 0.59 * g + 0.11 * b) / 255;
  if (split === "sat") return hi - lo < 0.25 * hi ? 1 : 0;
  if (split === "lum") return l > 0.22 ? 1 : 0;
  if (split === "warm") return r > 110 && g > 60 && g > b && r > b ? 1 : 0;
  return g > r * 1.15 && g > 60 ? 1 : 0; // green
}

/** One texture in a design: twice as fine as the original; several frames below each other when it moves. */
export function paint(img: Img, tex: Tex, d: ItemDesign): Img & { frames: number } {
  if (d.style === OWN) {
    // own pixels where the player drew them, the Minecraft look elsewhere; twice as fine like every design
    const o = d.own?.[tex.path];
    return { ...doubled(o && ownOk(o) ? fromOwn(o) : first(img, tex)), frames: 1 };
  }
  const st = styleOf(d.style), A = parseInt(d.c1, 16), B = parseInt(d.c2, 16), W = img.w, H = img.h;
  const strip = !!tex.atlas && H > W && H % W === 0 ? H / W : 1; // the game's own animation
  const fh = H / strip, frames = strip === 1 && tex.atlas && d.move && st?.move ? FRAMES : 1;
  // which colour every pixel belongs to, and how bright it is among its kind
  const role = new Uint8Array(W * H), lo = [9, 9, 9], hi = [-1, -1, -1], lum = new Float64Array(W * H);
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
    const p = img.px[y * W + x], i = y * W + x;
    if (p >>> 24 < 8) continue;
    let k = kind(p, tex.split);
    for (const q of tex.parts ?? []) if (x >= q[0] && y >= q[1] && x < q[0] + q[2] && y < q[1] + q[3]) k = q[4];
    role[i] = k;
    const l = (0.3 * ((p >> 16) & 255) + 0.59 * ((p >> 8) & 255) + 0.11 * (p & 255)) / 255;
    lum[i] = l;
    lo[k] = Math.min(lo[k], l);
    hi[k] = Math.max(hi[k], l);
  }
  const out = new Int32Array(W * 2 * H * 2 * frames), S = (tex.tile ?? 16) * 2, glyph = d.style.startsWith("e_") ? EMBLEMS[d.style.slice(2)] : null;
  const empty = (x: number, y: number, top: number) => x < 0 || x >= W || y < top || y >= top + fh || img.px[y * W + x] >>> 24 < 8;
  for (let fr = 0; fr < frames; fr++) for (let oy = 0; oy < H * 2; oy++) for (let ox = 0; ox < W * 2; ox++) {
    const bx = ox >> 1, by = oy >> 1, i = by * W + bx, p = img.px[i], o = (fr * H * 2 + oy) * W * 2 + ox;
    if (p >>> 24 < 8) { out[o] = 0; continue; }
    const k = role[i], l = hi[k] - lo[k] < 0.04 ? 0.6 : Math.pow((lum[i] - lo[k]) / (hi[k] - lo[k]), tex.bright ? 0.4 : 0.85);
    const fi = Math.floor(by / fh), y = oy - fi * fh * 2, x = ox, top = fi * fh;
    const ph = strip > 1 ? fi / strip : fr / frames, tx = x % S, ty = y % S;
    let bd = 9;
    if (tex.tile) bd = Math.min(tx, ty, S - 1 - tx, S - 1 - ty);
    else if (empty(bx - 1, by, top) || empty(bx + 1, by, top) || empty(bx, by - 1, top) || empty(bx, by + 1, top)) bd = 0;
    let c: number;
    if (k === 2) c = ramp(mix(A, 0x50505c, 0.6), l * 0.6);
    else if (k === 1 && d.style !== "rainbow") c = ramp(B, 0.3 + 0.65 * l);
    else c = look(d.style, A, B, l, x, y, tx, ty, S, fh * 2, bd, ph, glyph);
    out[o] = (p & 0xff000000) | c;
  }
  return { w: W * 2, h: H * 2 * frames, px: out, frames };
}

function look(style: string, A: number, B: number, l: number, x: number, y: number, tx: number, ty: number, S: number, H: number, bd: number, ph: number, glyph: string[] | null): number {
  const wave = Math.sin(2 * Math.PI * ph);
  if (glyph) {
    const g = (dx: number, dy: number) => { const gx = Math.floor((tx - (S - 20) / 2 - dx) / 2), gy = Math.floor((ty - (S - 20) / 2 - dy) / 2); return gx >= 0 && gy >= 0 && gx < 10 && gy < 10 && glyph[gy][gx] === "#"; };
    if (g(0, 0)) return ramp(B, 0.68 + 0.14 * wave - 0.008 * (ty - S / 2));
    if (g(1, 1) || g(2, 2)) return ramp(A, 0.04);
    return bd < 2 ? ramp(A, 0.62) : ramp(A, 0.14 + 0.24 * l);
  }
  switch (style) {
    case "fade": return ramp(mix(A, B, y / (H - 1)), 0.1 + 0.85 * l);
    case "neon": return bd < 2 ? ramp(A, 0.78 + 0.1 * wave) : l > 0.74 ? ramp(B, 0.72 - 0.1 * wave) : ramp(A, 0.04 + 0.24 * l);
    case "frame": return bd < 2 ? ramp(B, 0.74) : bd < 4 ? ramp(B, 0.3) : ramp(A, 0.22 + 0.4 * l);
    case "galaxy": {
      let c = ramp(mix(A, B, smooth(0.45, 0.7, fbm(x, y, 5))), smooth(0.25, 0.8, fbm(x, y, 1)) * 0.62 + 0.3 * l);
      if (hash(x, y, 7) > 0.97) c = mix(c, 0xffffff, 0.55 + 0.45 * Math.sin(2 * Math.PI * (ph + hash(x, y, 8))));
      return bd === 0 ? mix(c, ramp(B, 0.7), 0.4) : c;
    }
    case "magma": {
      const [e, r] = cells(x, y), g = 1 - smooth(0.3, 3, e), hot = 0.82 + 0.18 * Math.sin(2 * Math.PI * (ph + r));
      return mix(ramp(mix(A, 0x17131c, 0.78), 0.22 + 0.5 * l), mix(ramp(A, 0.66), ramp(B, 0.8), g * hot), g * hot);
    }
    case "facet": {
      const [e, r] = cells(x, y);
      return e < 1 ? ramp(mix(A, B, 0.35), 0.85) : ramp(r > 0.72 ? B : A, 0.2 + 0.5 * r + 0.28 * l - 0.006 * (ty - S / 2));
    }
    case "metal": {
      const b = 0.5 + 0.5 * Math.sin(2 * Math.PI * ((x - y) / 32 + ph));
      return mix(ramp(A, 0.12 + 0.5 * l + 0.34 * b * b), ramp(B, 0.8), smooth(0.9, 1, b) * 0.7);
    }
    case "waves": return ramp(mix(A, B, 0.5 + 0.5 * Math.sin(2 * Math.PI * (y / 16 + 0.3 * Math.sin((2 * Math.PI * x) / 32) + ph))), 0.2 + 0.65 * l);
    case "rainbow": return ramp(hue((x + y) / 64 + ph), 0.18 + 0.72 * l);
    case "stripes": return ramp((x + y + Math.round(ph * FRAMES) * 2 * (16 / 24)) % 16 < 8 ? A : B, 0.2 + 0.66 * l);
    case "checker": return ramp(((x >> 3) + (y >> 3)) & 1 ? A : B, 0.2 + 0.66 * l);
    case "mosaic": { const h = hash(x >> 2, y >> 2, 3); return ramp(h > 0.76 ? B : A, 0.18 + 0.42 * h + 0.34 * l); }
    case "frost": return mix(ramp(A, 0.25 + 0.6 * l), mix(B, 0xffffff, 0.6), smooth(0.46, 0.66, fbm(x, y, 9)) * 0.8);
    case "shadow": return l > 0.62 ? ramp(mix(A, B, (l - 0.62) * 2), 0.6 + 0.6 * (l - 0.62)) : ramp(mix(A, 0x08070c, 0.82), 0.2 + 0.7 * l);
    case "comic": return bd < 2 ? ramp(A, 0.05) : l > 0.78 ? ramp(B, 0.72) : ramp(A, l > 0.42 ? 0.64 : 0.36);
    case "pastel": return ramp(mix(A, 0xffffff, 0.4), 0.5 + 0.38 * l);
    case "clean": {
      const c = ramp(A, l < 0.3 ? 0.34 : l < 0.62 ? 0.56 : l < 0.86 ? 0.74 : 0.9);
      return bd < 1 ? ramp(A, 0.12) : l >= 0.86 ? mix(c, ramp(B, 0.85), 0.5) : c;
    }
    case "glass": {
      const c = ramp(A, 0.2 + 0.35 * l);
      return bd < 2 ? ramp(B, 0.82) : (((x - y) % 24) + 24) % 24 < 3 ? mix(c, ramp(B, 0.92), 0.6) : c;
    }
    case "glow":
      if (bd === 0) return ramp(A, 0.05);
      return l > 0.55 ? ramp(mix(A, B, smooth(0.55, 1, l)), 0.62 + 0.3 * l + 0.06 * wave) : ramp(A, 0.06 + 0.5 * l);
    case "carbon": {
      const t = (((x >> 2) + (y >> 2)) & 1) === 0 ? (x & 3) / 3 : (y & 3) / 3, c = ramp(A, 0.1 + 0.2 * t + 0.3 * l);
      return l > 0.8 ? mix(c, ramp(B, 0.8), 0.5) : c;
    }
    case "hex": {
      let d1 = 99, d2 = 99;
      const r0 = Math.floor(y / 8);
      for (let j = -1; j <= 1; j++) {
        const r = r0 + j, off = (r & 1) * 4, c0 = Math.floor((x - off) / 8);
        for (let i = -1; i <= 1; i++) {
          const px = (c0 + i) * 8 + off + 4, py = r * 8 + 4, d = Math.sqrt((x - px) * (x - px) + (y - py) * (y - py));
          if (d < d1) { d2 = d1; d1 = d; } else if (d < d2) d2 = d;
        }
      }
      return d2 - d1 < 1.2 ? ramp(B, 0.8) : ramp(A, 0.18 + 0.3 * l + 0.25 * (1 - smooth(0, 5, d1)));
    }
    case "marble": {
      const v = Math.abs(Math.sin((2 * Math.PI * (x + y)) / 32 + 6 * fbm(x, y, 11)));
      return mix(ramp(mix(A, 0xffffff, 0.25), 0.45 + 0.45 * l), ramp(B, 0.45), (1 - smooth(0, 0.18, v)) * 0.85);
    }
    case "camo": {
      const n = fbm(x, y, 13);
      return n < 0.42 ? ramp(A, 0.15 + 0.3 * l) : n < 0.58 ? ramp(A, 0.45 + 0.35 * l) : ramp(B, 0.4 + 0.4 * l);
    }
    case "dots": {
      const dx = (x & 7) - 3.5, dy = (y & 7) - 3.5;
      return dx * dx + dy * dy < 5 ? ramp(B, 0.55 + 0.35 * l) : ramp(A, 0.2 + 0.55 * l);
    }
    case "scales": {
      const fx = (((x + ((y >> 3) & 1) * 4) % 8) + 8) % 8 + 0.5 - 4, fy = (y & 7) + 0.5 - 8, d = Math.sqrt(fx * fx + fy * fy);
      return d > 7.2 ? ramp(A, 0.08) : ramp(mix(B, A, d / 8), 0.25 + 0.4 * l + 0.2 * (1 - d / 8));
    }
    case "aurora": {
      const t = 0.5 + 0.5 * Math.sin(2 * Math.PI * (x / 32 + 0.35 * Math.sin(2 * Math.PI * (y / 32 + ph))));
      return mix(ramp(mix(A, 0x05030a, 0.5), 0.2 + 0.4 * l), ramp(B, 0.75 + 0.15 * l), smooth(0.55, 1, t));
    }
    case "plasma": {
      const v = Math.sin(2 * Math.PI * (x / 32 + ph)) + Math.sin(2 * Math.PI * (y / 32 - ph)) + Math.sin(2 * Math.PI * ((x + y) / 32 + ph));
      return ramp(mix(A, B, 0.5 + v / 6), 0.25 + 0.6 * l);
    }
    case "split": {
      const d = tx + ty - (S - 1);
      return Math.abs(d) < 1 ? mix(A, 0xffffff, 0.85) : ramp(d < 0 ? A : B, 0.2 + 0.68 * l);
    }
    case "ember": {
      const yy = (((y + Math.round(ph * 32)) % 32) + 32) % 32, h = hash(x >> 1, yy >> 1, 43);
      const base = ramp(mix(A, 0x0a0608, 0.5), 0.15 + 0.35 * l + 0.25 * fbm(x, y, 17));
      return h > 0.93 ? mix(base, ramp(B, 0.9), 0.85) : l > 0.8 ? mix(base, ramp(B, 0.7), 0.5) : base;
    }
    case "chrome": {
      const h = ty / S + 0.08 * Math.sin((2 * Math.PI * tx) / S);
      return h < 0.5 ? ramp(mix(B, 0xffffff, 0.35), 0.62 + 0.3 * l - 0.25 * h) : ramp(mix(A, 0x05030a, 0.25), 0.18 + 0.45 * l + 0.2 * (h - 0.5));
    }
    case "dither": {
      const lev = Math.floor((0.15 + 0.8 * l) * 3 + (BAYER[(y & 3) * 4 + (x & 3)] + 0.5) / 16);
      return lev <= 0 ? ramp(A, 0.12) : lev === 1 ? ramp(A, 0.45) : lev === 2 ? ramp(B, 0.55) : ramp(B, 0.85);
    }
    default: return ramp(A, 0.08 + 0.87 * l);
  }
}

// ---------------------------------------------------------------- pictures

export const ICON = 128;
type Face = { img: Img; r: number[] };
function put(out: Int32Array, i: number, p: number, shade: number) {
  const a = p >>> 24;
  if (a < 8) return;
  const c = mix(p & 0xffffff, 0, 1 - shade);
  const q = out[i], qa = q >>> 24;
  out[i] = a >= 250 || qa < 8 ? (a << 24) | c : (Math.max(a, qa) << 24) | mix(q & 0xffffff, c, a / 255);
}
const at = (f: Face, u: number, v: number) => f.img.px[(f.r[1] + Math.min(f.r[3] - 1, Math.floor(v * f.r[3]))) * f.img.w + f.r[0] + Math.min(f.r[2] - 1, Math.floor(u * f.r[2]))];
/** A cube seen from above; (cx, cy) is the middle of its upper face. */
function cube(out: Int32Array, cx: number, cy: number, hw: number, h: number, top: Face, side: Face) {
  const hh = hw / 2;
  for (let y = 0; y < ICON; y++) for (let x = 0; x < ICON; x++) {
    const dx = x + 0.5 - cx, dy = y + 0.5 - cy, u = (dx / hw + dy / hh + 1) / 2, v = (dy / hh - dx / hw + 1) / 2, i = y * ICON + x;
    if (u >= 0 && v >= 0 && u < 1 && v < 1) { put(out, i, at(top, u, v), 1); continue; }
    if (dx < -hw || dx >= hw) continue;
    const left = dx < 0, su = left ? (dx + hw) / hw : dx / hw, sv = (dy - (left ? su * hh : hh - su * hh)) / h;
    if (sv >= 0 && sv < 1) put(out, i, at(side, su, sv), left ? 0.82 : 0.64);
  }
}

/** Which textures the picture of a slot needs. */
export function iconTextures(s: Slot): number[] {
  if (s.icon.kind === "cube") return [...new Set([s.icon.top ?? 0, s.icon.side ?? 0])];
  return [0];
}

/** Only the first frame of a texture the game animates (pictures need no more). */
export function first(img: Img, tex: Tex): Img {
  return tex.atlas && img.h > img.w && img.h % img.w === 0 ? { w: img.w, h: img.w, px: img.px.slice(0, img.w * img.w) } : img;
}

/** The picture of a slot from its painted textures (by index, see iconTextures). */
export function icon(s: Slot, tex: Record<number, Img>): Int32Array {
  const out = new Int32Array(ICON * ICON), ic = s.icon;
  const face = (n: number, crop?: number[]): Face => { const t = tex[n]; return { img: t, r: crop ? crop.map((v) => v * 2) : [0, 0, t.w, Math.min(t.w, t.h)] }; };
  if (ic.kind === "cube") cube(out, 64, 34, 54, 58, face(ic.top ?? 0, ic.topCrop), face(ic.side ?? 0, ic.sideCrop));
  else if (ic.kind === "crystal") {
    const f = (...r: number[]) => face(0, r);
    cube(out, 64, 88, 42, 14, f(24, 32, 24, 24), f(0, 56, 24, 8));
    cube(out, 64, 36, 24, 27, f(80, 0, 16, 16), f(64, 16, 16, 16));
    cube(out, 64, 26, 38, 42, f(16, 0, 16, 16), f(0, 16, 16, 16));
  } else {
    const f = face(0, ic.crop), k = Math.min(116 / f.r[2], 116 / f.r[3]), w = f.r[2] * k, h = f.r[3] * k, x0 = (ICON - w) / 2, y0 = (ICON - h) / 2;
    for (let y = 0; y < ICON; y++) for (let x = 0; x < ICON; x++) {
      const u = (x + 0.5 - x0) / w, v = (y + 0.5 - y0) / h;
      if (u >= 0 && v >= 0 && u < 1 && v < 1) put(out, y * ICON + x, at(f, u, v), 1);
    }
  }
  return out;
}

/** A stand-in when Minecraft 1.21.11 is not installed yet (and in the browser preview): our own simple shapes. */
export function stand(tex: Tex): Img {
  const p = tex.path, [w, h] = p.includes("end_crystal/end_crystal_beam") ? [16, 256] : p.includes("end_crystal/end_crystal") ? [128, 64] : p.includes("shield") || p.includes("chest/ender") ? [64, 64] : p.includes("hotbar") && !p.includes("selection") ? [182, 22] : [16, 16];
  const px = new Int32Array(w * h), solid = !!tex.tile || w > 16;
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
    const dx = (x + 0.5) / w - 0.5, dy = (y + 0.5) / h - 0.5, g = Math.round(60 + 170 * (0.5 * hash(x, y, 31) + 0.5 * hash(x >> 1, y >> 1, 32)));
    if (w === 128 && y < 32 && x < 64) { if (x % 16 > 0 && x % 16 < 15 && y % 16 > 0 && y % 16 < 15) continue; }
    else if (!solid && Math.abs(dx) + Math.abs(dy) > 0.46) continue;
    px[y * w + x] = (255 << 24) | (g << 16) | (g << 8) | g;
  }
  return { w, h, px };
}

/** For the AI: the choice without hand-made pixels (too much to send; it only needs to know they are there). */
export const forAi = (choice: ItemChoice) => Object.fromEntries(Object.entries(choice).map(([k, d]) => [k, d.style === OWN ? { style: "own pixels" } : d]));

/** Items a figure can become, and block faces that can show a picture (the rules of the AI server say the same). */
const FIGURE_ITEMS = ["totem", "gapple", "pearl", "xp", "rocket", "steak", "carrot", "chorus", "cobweb", "wind"], FACE_ITEMS = ["obsidian", "crying", "glowstone", "tnt"];

/** The AI's changes applied to the choice (unknown items, styles and colours are dropped). pics: cuts the figure and the block face out of the picture, at the place the AI named for this entry. */
export function applyAi(choice: ItemChoice, answer: unknown, pics?: ((cut: unknown) => { figure: Img; face: Img } | null) | null): { next: ItemChoice; touched: string[] } {
  const next: Record<string, unknown> = { ...choice }, touched: string[] = [];
  const hex = (v: unknown) => String(v ?? "").replace("#", "").toLowerCase();
  const list = (answer as { changes?: unknown })?.changes;
  for (const c of (Array.isArray(list) ? list : []) as Record<string, unknown>[]) {
    const pic = c?.picture === "cutout" || c?.picture === "fill" ? pics?.(c.cut ?? (answer as { cut?: unknown }).cut) : null;
    for (const id of Array.isArray(c?.items) ? (c.items as string[]) : []) {
      const slot = SLOTS.find((s) => s.id === id);
      if (!slot) continue;
      touched.push(id);
      if (c.reset === true) { delete next[id]; continue; }
      if (pic && c.picture === "cutout" && FIGURE_ITEMS.includes(id)) { next[id] = { style: OWN, c1: "000000", c2: "000000", move: false, own: { [slot.tex[0].path]: toOwn(pic.figure) } }; continue; }
      if (pic && c.picture === "fill" && FACE_ITEMS.includes(id)) {
        const face = toOwn(pic.face);
        next[id] = { style: OWN, c1: "000000", c2: "000000", move: false, own: Object.fromEntries(slot.tex.filter((x) => x.tile).map((x) => [x.path, face])) };
        continue;
      }
      const style = stylesOf(slot).some((s) => s.id === c.style) ? c.style : "classic";
      next[id] = { style, c1: hex(c.c1), c2: hex(c.c2), move: c.move === true };
    }
  }
  const clean = cleanChoice(next);
  return { next: clean, touched: [...new Set(touched)].filter((id) => JSON.stringify(clean[id]) !== JSON.stringify(choice[id])) };
}
