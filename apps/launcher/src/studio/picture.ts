// A picture from the player for the AI ("make a totem out of this"). A small copy goes to the AI, which says
// what is in it and where the figure stands (cut); the real pixels are cut out here, on this PC.
import type { Img } from "./itemPaint";

export interface Picture { width: number; height: number; data: Uint8ClampedArray }
/** From the AI, in percent of the picture: box [left, top, right, bottom] and the contour of the figure. */
export interface Cut { box: [number, number, number, number]; outline: [number, number][] }
export interface Attached { name: string; pic: Picture; url: string }

export const PICTURE_ACCEPT = "image/png,image/jpeg,image/webp,image/gif,image/bmp";
/** Must stay below MAX_IMAGE of the AI server (services/ai-proxy/core.mjs) and ai.rs. */
export const MAX_URL = 250_000;
const MAX_FILE = 40 * 1024 * 1024;

/** Reads a picture file: pixels for cutting (at most 1024) and the small copy for the AI. */
export async function readPicture(file: File): Promise<Attached> {
  if (file.size > MAX_FILE) throw new Error("size");
  const bmp = await createImageBitmap(file).catch(() => { throw new Error("format"); });
  const draw = (max: number, back: boolean) => {
    const s = Math.min(1, max / Math.max(bmp.width, bmp.height)), c = document.createElement("canvas");
    c.width = Math.max(1, Math.round(bmp.width * s));
    c.height = Math.max(1, Math.round(bmp.height * s));
    const g = c.getContext("2d", { willReadFrequently: true })!;
    if (back) { g.fillStyle = "#808080"; g.fillRect(0, 0, c.width, c.height); } // JPEG has no see-through pixels
    g.imageSmoothingQuality = "high";
    g.drawImage(bmp, 0, 0, c.width, c.height);
    return { c, g };
  };
  const big = draw(1024, false), pic = big.g.getImageData(0, 0, big.c.width, big.c.height);
  let url = "";
  // as sharp as the limit allows: small things in the picture are what the AI overlooks first
  for (const [max, q] of [[1024, 0.82], [896, 0.8], [768, 0.78], [640, 0.75], [512, 0.65], [384, 0.6]]) {
    url = draw(max, true).c.toDataURL("image/jpeg", q);
    if (url.length <= MAX_URL) break;
  }
  bmp.close();
  if (url.length > MAX_URL) throw new Error("size");
  return { name: file.name.replace(/\.[^.]+$/, "").slice(0, 40), pic, url };
}

/** A picture from the AI (data URL) read like an attached one. */
export async function pictureFromUrl(url: string, name: string): Promise<Attached> {
  const m = /^data:(image\/(?:png|jpeg|webp));base64,([A-Za-z0-9+/]+=*)$/.exec(url);
  if (!m) throw new Error("format");
  const b = atob(m[2]), bytes = Uint8Array.from(b, (c) => c.charCodeAt(0));
  return { ...(await readPicture(new File([bytes], "ai", { type: m[1] }))), name };
}

/** Does the picture have a see-through background already? */
export function hasClear(p: Picture): boolean {
  let n = 0;
  for (let i = 3; i < p.data.length; i += 4) if (p.data[i] < 40) n++;
  return n > p.width * p.height * 0.05;
}

const clamp = (v: number, a: number, b: number) => Math.max(a, Math.min(b, v));

/** The AI's answer, checked (null: it named no usable place). */
export function cutOf(v: unknown): Cut | null {
  const o = v as { box?: unknown; outline?: unknown } | null, ok = (x: unknown): x is number => typeof x === "number" && Number.isFinite(x);
  if (!o || !Array.isArray(o.box) || o.box.length !== 4 || !o.box.every(ok)) return null;
  const b = (o.box as number[]).map((x) => clamp(x, 0, 100));
  const box: Cut["box"] = [Math.min(b[0], b[2]), Math.min(b[1], b[3]), Math.max(b[0], b[2]), Math.max(b[1], b[3])];
  if (box[2] - box[0] < 2 || box[3] - box[1] < 2) return null;
  const outline = (Array.isArray(o.outline) ? o.outline : []).filter((p): p is [number, number] => Array.isArray(p) && p.length === 2 && p.every(ok)).slice(0, 64).map(([x, y]) => [clamp(x, 0, 100), clamp(y, 0, 100)] as [number, number]);
  return { box, outline: outline.length >= 6 ? outline : [] };
}

export function crop(p: Picture, x0: number, y0: number, w: number, h: number): Picture {
  const data = new Uint8ClampedArray(w * h * 4);
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
    const u = x + x0, v = y + y0;
    if (u < 0 || v < 0 || u >= p.width || v >= p.height) continue;
    const i = (v * p.width + u) * 4;
    data.set(p.data.subarray(i, i + 4), (y * w + x) * 4);
  }
  return { width: w, height: h, data };
}

/** Smaller (or larger) copy; see-through pixels do not colour their neighbours. */
export function scale(p: Picture, w: number, h: number): Picture {
  const data = new Uint8ClampedArray(w * h * 4), kx = p.width / w, ky = p.height / h;
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
    const x0 = Math.min(p.width - 1, Math.floor(x * kx)), x1 = clamp(Math.ceil((x + 1) * kx), x0 + 1, p.width), y0 = Math.min(p.height - 1, Math.floor(y * ky)), y1 = clamp(Math.ceil((y + 1) * ky), y0 + 1, p.height);
    let r = 0, g = 0, b = 0, a = 0, n = 0;
    for (let v = y0; v < y1; v++) for (let u = x0; u < x1; u++) {
      const i = (v * p.width + u) * 4, k = p.data[i + 3];
      r += p.data[i] * k; g += p.data[i + 1] * k; b += p.data[i + 2] * k; a += k; n++;
    }
    const o = (y * w + x) * 4;
    if (a) { data[o] = r / a; data[o + 1] = g / a; data[o + 2] = b / a; data[o + 3] = a / n; }
  }
  return { width: w, height: h, data };
}

function inside(pts: [number, number][], x: number, y: number): boolean {
  let on = false;
  for (let i = 0, j = pts.length - 1; i < pts.length; j = i++) {
    const [ax, ay] = pts[i], [bx, by] = pts[j];
    if (ay > y !== by > y && x < ((bx - ax) * (y - ay)) / (by - ay) + ax) on = !on;
  }
  return on;
}
/** How many steps every pixel is away from the border of the mask (city blocks; counted on both sides). */
function distance(mask: Uint8Array, w: number, h: number): Int32Array {
  const d = new Int32Array(w * h).fill(1 << 20), q: number[] = [];
  const near = (i: number, f: (j: number) => void) => { const x = i % w; if (x) f(i - 1); if (x < w - 1) f(i + 1); if (i >= w) f(i - w); if (i < w * (h - 1)) f(i + w); };
  for (let i = 0; i < d.length; i++) near(i, (j) => { if (mask[j] !== mask[i] && d[i] > 0) { d[i] = 0; q.push(i); } });
  for (let k = 0; k < q.length; k++) near(q[k], (j) => { if (d[j] > d[q[k]] + 1) { d[j] = d[q[k]] + 1; q.push(j); } });
  return d;
}
/** The main colours of some pixels (k-means, always the same result). */
function palette(p: Picture, list: number[], n: number): number[][] {
  if (!list.length) return [];
  const step = Math.max(1, Math.floor(list.length / 3000)), px = list.filter((_, i) => i % step === 0).map((i) => [p.data[i * 4], p.data[i * 4 + 1], p.data[i * 4 + 2]]);
  let c = Array.from({ length: Math.min(n, px.length) }, (_, i) => px[Math.floor(((i + 0.5) * px.length) / Math.min(n, px.length))]);
  for (let it = 0; it < 6; it++) {
    const sum = c.map(() => [0, 0, 0, 0]);
    for (const q of px) { const s = sum[closest(c, q).i]; s[0] += q[0]; s[1] += q[1]; s[2] += q[2]; s[3]++; }
    c = c.map((old, i) => (sum[i][3] ? [sum[i][0] / sum[i][3], sum[i][1] / sum[i][3], sum[i][2] / sum[i][3]] : old));
  }
  return c;
}
function closest(c: number[][], q: number[]) {
  let i = 0, best = Infinity;
  for (let k = 0; k < c.length; k++) { const d = (c[k][0] - q[0]) ** 2 + (c[k][1] - q[1]) ** 2 + (c[k][2] - q[2]) ** 2; if (d < best) { best = d; i = k; } }
  return { i, d: best };
}

/** The colour of a picture's edge when it is the same nearly everywhere. */
function oneColour(p: Picture): number[] | null {
  const e: number[][] = [], add = (x: number, y: number) => { const i = (y * p.width + x) * 4; e.push([p.data[i], p.data[i + 1], p.data[i + 2]]); };
  for (let x = 0; x < p.width; x++) { add(x, 0); add(x, p.height - 1); }
  for (let y = 0; y < p.height; y++) { add(0, y); add(p.width - 1, y); }
  const mid = [0, 1, 2].map((k) => e.map((c) => c[k]).sort((a, b) => a - b)[e.length >> 1]);
  return e.filter((c) => closest([mid], c).d < 22 * 22).length > e.length * 0.85 ? mid : null;
}

/**
 * The figure without its background. A picture that already has a see-through background keeps it. Otherwise
 * the AI's contour says roughly where the figure is, and near the contour the colours decide pixel by pixel.
 */
export function cutFigure(p: Picture, cut: Cut): Picture {
  const pad = 0.08 * Math.max(p.width, p.height), xs = [cut.box[0], cut.box[2], ...cut.outline.map((q) => q[0])], ys = [cut.box[1], cut.box[3], ...cut.outline.map((q) => q[1])];
  const x0 = Math.max(0, Math.floor((Math.min(...xs) / 100) * p.width - pad)), y0 = Math.max(0, Math.floor((Math.min(...ys) / 100) * p.height - pad));
  const x1 = Math.min(p.width, Math.ceil((Math.max(...xs) / 100) * p.width + pad)), y1 = Math.min(p.height, Math.ceil((Math.max(...ys) / 100) * p.height + pad));
  const bw = Math.max(1, x1 - x0), bh = Math.max(1, y1 - y0), s = Math.min(1, 320 / Math.max(bw, bh));
  const part = crop(p, x0, y0, bw, bh), w = Math.max(1, Math.round(bw * s)), h = Math.max(1, Math.round(bh * s));
  const o = s < 1 ? scale(part, w, h) : part, N = w * h;
  let clear = 0;
  for (let i = 0; i < N; i++) if (o.data[i * 4 + 3] < 40) clear++;
  if (clear > N * 0.05) return trim(o); // cut out already
  if (!cut.outline.length) return o; // no clear figure: the best part as it is
  const pts = cut.outline.map(([x, y]) => [((x / 100) * p.width - x0) * s, ((y / 100) * p.height - y0) * s] as [number, number]);
  let mask = new Uint8Array(N);
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) mask[y * w + x] = inside(pts, x + 0.5, y + 0.5) ? 1 : 0;
  const band = Math.max(2, Math.round(0.035 * Math.max(w, h))), d = distance(mask, w, h), fg: number[] = [], bg: number[] = [];
  for (let i = 0; i < N; i++) if (d[i] > band) (mask[i] ? fg : bg).push(i);
  // the edge of the part is background too, unless the figure runs into it
  for (let x = 0; x < w; x++) for (const i of [x, (h - 1) * w + x]) if (!mask[i] && d[i] <= band) bg.push(i);
  const F = palette(o, fg, 12), B = palette(o, bg, 16);
  const plain = oneColour(p);
  if (plain) {
    // one even background: whatever has its colour near the contour is background, and the mixed rim goes too
    const next = mask.slice();
    for (let i = 0; i < N; i++) if (d[i] <= band) next[i] = closest([plain], [o.data[i * 4], o.data[i * 4 + 1], o.data[i * 4 + 2]]).d < 55 * 55 ? 0 : 1;
    mask = next;
  } else if (F.length && B.length) {
    const next = mask.slice();
    for (let i = 0; i < N; i++) {
      if (d[i] > band) continue;
      const q = [o.data[i * 4], o.data[i * 4 + 1], o.data[i * 4 + 2]], f = Math.sqrt(closest(F, q).d), b = Math.sqrt(closest(B, q).d);
      // the contour is believed more the further away it is
      const lean = ((mask[i] ? 1 : -1) * (10 + (50 * d[i]) / band));
      next[i] = b - f + lean > 0 ? 1 : 0;
    }
    mask = next;
  }
  for (let round = 0; round < 2; round++) {
    const next = mask.slice();
    for (let y = 1; y < h - 1; y++) for (let x = 1; x < w - 1; x++) {
      let n = 0;
      for (let v = -1; v <= 1; v++) for (let u = -1; u <= 1; u++) n += mask[(y + v) * w + x + u];
      next[y * w + x] = n >= 5 ? 1 : 0;
    }
    mask = next;
  }
  // holes inside the figure (a jewel in the colour of the sky) belong to it
  const out = new Uint8Array(N), q: number[] = [];
  const add = (i: number) => { if (!mask[i] && !out[i]) { out[i] = 1; q.push(i); } };
  for (let x = 0; x < w; x++) { add(x); add((h - 1) * w + x); }
  for (let y = 0; y < h; y++) { add(y * w); add(y * w + w - 1); }
  for (let k = 0; k < q.length; k++) { const i = q[k], x = i % w; if (x) add(i - 1); if (x < w - 1) add(i + 1); if (i >= w) add(i - w); if (i < N - w) add(i + w); }
  const low = Math.max(...pts.map((v) => v[1]));
  const data = new Uint8ClampedArray(o.data);
  for (let i = 0; i < N; i++) if (out[i] || i / w > low + 1 || (!mask[i] && !inside(pts, (i % w) + 0.5, Math.floor(i / w) + 0.5))) data[i * 4 + 3] = 0;
  return trim({ width: w, height: h, data });
}

/** Without empty rows and columns around it. */
export function trim(p: Picture): Picture {
  let x0 = p.width, y0 = p.height, x1 = -1, y1 = -1;
  for (let y = 0; y < p.height; y++) for (let x = 0; x < p.width; x++) if (p.data[(y * p.width + x) * 4 + 3] >= 40) { x0 = Math.min(x0, x); x1 = Math.max(x1, x); y0 = Math.min(y0, y); y1 = Math.max(y1, y); }
  return x1 < 0 ? p : crop(p, x0, y0, x1 - x0 + 1, y1 - y0 + 1);
}

/** Pixels of the pictures on items: four times as fine as Minecraft's own. */
export const ITEM_PX = 64;
const argb = (p: Picture, hard: boolean): Img => {
  const px = new Int32Array(p.width * p.height);
  for (let i = 0; i < px.length; i++) {
    const a = hard ? (p.data[i * 4 + 3] >= 110 ? 255 : 0) : 255;
    px[i] = a ? (a << 24) | (p.data[i * 4] << 16) | (p.data[i * 4 + 1] << 8) | p.data[i * 4 + 2] : 0;
  }
  return { w: p.width, h: p.height, px };
};
/** The figure as an item: whole, standing on the lower edge. */
export function figureItem(fig: Picture, n = ITEM_PX): Img {
  const k = Math.min(n / fig.width, n / fig.height), w = Math.max(1, Math.round(fig.width * k)), h = Math.max(1, Math.round(fig.height * k));
  const small = argb(scale(fig, w, h), true), px = new Int32Array(n * n), ox = (n - w) >> 1, oy = n - h;
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) px[(y + oy) * n + x + ox] = small.px[y * w + x];
  return { w: n, h: n, px };
}
/** The part of the picture inside the box as a square block face. */
export function faceItem(p: Picture, cut: Cut, n = ITEM_PX): Img {
  const [l, t, r, b] = [cut.box[0] * p.width, cut.box[1] * p.height, cut.box[2] * p.width, cut.box[3] * p.height].map((v) => v / 100);
  const side = Math.max(1, Math.round(Math.min(Math.max(r - l, b - t), p.width, p.height)));
  const x = Math.round(clamp((l + r - side) / 2, 0, p.width - side)), y = Math.round(clamp((t + b - side) / 2, 0, p.height - side));
  return argb(scale(crop(p, x, y, side, side), n, n), false);
}

/** The figure for the sky: at most `max` pixels, an empty frame around it, and soft edges without a dark rim. */
export function figureSky(fig: Picture, max = 192): Picture {
  const k = Math.min(1, (max - 2) / Math.max(fig.width, fig.height)), w = Math.max(1, Math.round(fig.width * k)), h = Math.max(1, Math.round(fig.height * k));
  const s = crop(scale(fig, w, h), -1, -1, w + 2, h + 2), W = s.width, d = s.data;
  // a figure cut straight across (a bust) fades out below instead of ending like cut off
  let foot = 0;
  for (let x = 0; x < W; x++) if (d[((s.height - 2) * W + x) * 4 + 3] > 127) foot++;
  if (foot > W * 0.3) {
    const from = Math.floor(s.height * 0.84);
    for (let y = from; y < s.height; y++) for (let x = 0; x < W; x++) d[(y * W + x) * 4 + 3] *= 1 - (y - from + 1) / (s.height - 1 - from);
  }
  // see-through pixels next to the figure take its colour
  for (let round = 0; round < 2; round++) {
    const src = d.slice();
    for (let y = 0; y < s.height; y++) for (let x = 0; x < W; x++) {
      const i = (y * W + x) * 4;
      if (src[i + 3] || src[i] || src[i + 1] || src[i + 2]) continue;
      let r = 0, g = 0, b = 0, n = 0;
      for (let v = -1; v <= 1; v++) for (let u = -1; u <= 1; u++) {
        if (x + u < 0 || y + v < 0 || x + u >= W || y + v >= s.height) continue;
        const j = ((y + v) * W + x + u) * 4;
        if (src[j + 3] || src[j] || src[j + 1] || src[j + 2]) { r += src[j]; g += src[j + 1]; b += src[j + 2]; n++; }
      }
      if (n) { d[i] = r / n; d[i + 1] = g / n; d[i + 2] = b / n; }
    }
  }
  return s;
}