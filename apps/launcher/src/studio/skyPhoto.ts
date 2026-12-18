// Photo → sky. Turns any photo (holiday sunset, clouds, a picture of the night sky …) into an OBI sky
// panorama: the sky part of the photo is found automatically (where the ground/buildings start), placed
// above the horizon and mirrored four times around (seamless), the top fades into the photo's own zenith
// color and below the horizon into its fog color. The game mod shows exactly these pixels (SkyMath.photoDomeMesh).
// Runs locally in the launcher, no upload anywhere. No AI vision: the analysis is plain image math.
import { mixRgb, PHOTO_H, PHOTO_LOW, PHOTO_W, photoElevation, smooth } from "./skyMath";
import type { SkyFigure, SkyPhoto } from "./sky";

export interface Pixels { data: Uint8ClampedArray | number[]; width: number; height: number }
const TILES = 4; // 4 × 90°, every second one mirrored → no seam
const MAX_TOP = 75; // highest elevation the photo itself reaches (°)

function at(p: Pixels, x: number, y: number): [number, number, number] {
  const xi = Math.max(0, Math.min(p.width - 1, x)), yi = Math.max(0, Math.min(p.height - 1, y)), i = (yi * p.width + xi) * 4;
  return [p.data[i], p.data[i + 1], p.data[i + 2]];
}
/** Bilinear sample at continuous pixel coords. */
function sample(p: Pixels, fx: number, fy: number): number {
  const x0 = Math.floor(fx), y0 = Math.floor(fy), tx = fx - x0, ty = fy - y0;
  const a = at(p, x0, y0), b = at(p, x0 + 1, y0), c = at(p, x0, y0 + 1), d = at(p, x0 + 1, y0 + 1);
  const ch = (k: number) => Math.round((a[k] * (1 - tx) + b[k] * tx) * (1 - ty) + (c[k] * (1 - tx) + d[k] * tx) * ty);
  return (ch(0) << 16) | (ch(1) << 8) | ch(2);
}
function rowsAverage(p: Pixels, y0: number, y1: number): number {
  let r = 0, g = 0, b = 0, n = 0;
  for (let y = Math.max(0, y0); y < Math.min(p.height, y1); y++)
    for (let x = 0; x < p.width; x++) { const c = at(p, x, y); r += c[0]; g += c[1]; b += c[2]; n++; }
  if (!n) return 0x808080;
  return (Math.round(r / n) << 16) | (Math.round(g / n) << 8) | Math.round(b / n);
}
const hex = (c: number) => "#" + c.toString(16).padStart(6, "0");

/**
 * Where does the sky end? Sky rows have little detail; ground, trees and houses have a lot.
 * Returns the share of the photo height (from the bottom) that is NOT sky, 0..0.7.
 */
export function findHorizon(p: Pixels): number {
  const detail: number[] = [];
  for (let y = 0; y < p.height - 1; y++) {
    let s = 0;
    for (let x = 0; x < p.width - 1; x++) {
      const c = at(p, x, y), r = at(p, x + 1, y), d = at(p, x, y + 1);
      s += Math.abs(c[0] - r[0]) + Math.abs(c[1] - r[1]) + Math.abs(c[2] - r[2]) + Math.abs(c[0] - d[0]) + Math.abs(c[1] - d[1]) + Math.abs(c[2] - d[2]);
    }
    detail.push(s / (p.width - 1));
  }
  const smoothRows = detail.map((_, y) => { let s = 0, n = 0; for (let k = y - 2; k <= y + 2; k++) if (k >= 0 && k < detail.length) { s += detail[k]; n++; } return s / n; });
  const top = smoothRows.slice(0, Math.max(3, Math.round(p.height * 0.2))).sort((a, b) => a - b);
  const base = top[Math.floor(top.length / 2)];
  const limit = base * 3 + 18;
  // first row (below the top 30 %) that stays busy for a while
  const run = Math.max(2, Math.round(p.height * 0.04));
  for (let y = Math.round(p.height * 0.3); y < smoothRows.length - run; y++) {
    let busy = true;
    for (let k = 0; k < run; k++) if (smoothRows[y + k] < limit) { busy = false; break; }
    if (busy) return Math.min(0.7, Math.max(0, (p.height - y) / p.height));
  }
  return 0;
}

/** horizon: share of the photo (from the bottom) that is ground, null = find it automatically. */
export function photoToSky(p: Pixels, name: string, horizon: number | null = null): SkyPhoto {
  const h = horizon ?? findHorizon(p);
  const skyH = Math.max(2, Math.round(p.height * (1 - h)));
  const zenith = rowsAverage(p, 0, Math.max(1, Math.round(skyH * 0.06)));
  const mid = rowsAverage(p, Math.round(skyH * 0.4), Math.round(skyH * 0.6));
  const hor = rowsAverage(p, Math.round(skyH * 0.9), skyH);
  const fog = mixRgb(hor, 0x000000, 0.12);
  const tileW = p.width; // one tile = the whole photo width = 90°
  const top = Math.min(MAX_TOP, (90 * skyH) / tileW);
  const yOf = (el: number) => (1 - el / top) * (skyH - 1); // elevation → photo row (0 = top of photo)
  const out = new Uint8Array(PHOTO_W * PHOTO_H * 3);
  const per = PHOTO_W / TILES;
  for (let i = 0; i < PHOTO_W; i++) {
    const t = Math.floor(i / per), u = ((i % per) + 0.5) / per;
    const fx = (t % 2 ? 1 - u : u) * (p.width - 1);
    const topCol = sample(p, fx, 0), lowCol = sample(p, fx, skyH - 1);
    for (let k = 0; k < PHOTO_H; k++) {
      const el = photoElevation(k);
      let c: number;
      if (el < 0) c = mixRgb(lowCol, fog, smooth(0, -PHOTO_LOW, -el));
      else if (el <= top) c = sample(p, fx, yOf(el));
      else c = mixRgb(topCol, zenith, smooth(top, 90, el));
      const o = (k * PHOTO_W + i) * 3;
      out[o] = (c >> 16) & 255; out[o + 1] = (c >> 8) & 255; out[o + 2] = c & 255;
    }
  }
  return { name: name.slice(0, 60), rgb: toBase64(out), palette: [hex(zenith), hex(mid), hex(hor), hex(fog)], horizon: +h.toFixed(3) };
}

export function toBase64(b: Uint8Array): string {
  let s = "";
  for (let i = 0; i < b.length; i += 0x8000) s += String.fromCharCode(...b.subarray(i, i + 0x8000));
  return btoa(s);
}
export function photoPixels(photo: SkyPhoto): number[] {
  const bin = atob(photo.rgb), out: number[] = new Array(PHOTO_W * PHOTO_H);
  for (let i = 0; i < out.length; i++) out[i] = (bin.charCodeAt(i * 3) << 16) | (bin.charCodeAt(i * 3 + 1) << 8) | bin.charCodeAt(i * 3 + 2);
  return out;
}

export function figurePixels(f: SkyFigure): Uint8Array {
  return Uint8Array.from(atob(f.rgba), (c) => c.charCodeAt(0));
}

export const PHOTO_ACCEPT = "image/png,image/jpeg,image/webp,image/gif,image/bmp";
const MAX_FILE = 40 * 1024 * 1024;

/** Reads an image file into small pixels (analysis and panorama don't need more). */
export async function readPhoto(file: File): Promise<Pixels> {
  if (file.size > MAX_FILE) throw new Error("size");
  const bmp = await createImageBitmap(file).catch(() => { throw new Error("format"); });
  const w = Math.min(320, bmp.width), hgt = Math.max(2, Math.round((bmp.height * w) / bmp.width));
  const c = document.createElement("canvas");
  c.width = w; c.height = hgt;
  const g = c.getContext("2d")!;
  g.imageSmoothingQuality = "high";
  g.drawImage(bmp, 0, 0, w, hgt);
  bmp.close();
  const d = g.getImageData(0, 0, w, hgt);
  return { data: d.data, width: w, height: hgt };
}

/**
 * The photo as a short text for the AI ("Foto nachbauen"): a 12 × 6 grid of average colors, top row
 * first, plus a few facts. Only these numbers leave the PC, never the photo itself.
 */
export function photoGridText(p: Pixels, horizon: number = findHorizon(p)): string {
  const COLS = 12, ROWS = 6, rows: string[] = [];
  let lum = 0, n = 0;
  for (let r = 0; r < ROWS; r++) {
    const y0 = Math.floor((r * p.height) / ROWS), y1 = Math.max(y0 + 1, Math.floor(((r + 1) * p.height) / ROWS));
    const cells: string[] = [];
    for (let c = 0; c < COLS; c++) {
      const x0 = Math.floor((c * p.width) / COLS), x1 = Math.max(x0 + 1, Math.floor(((c + 1) * p.width) / COLS));
      let R = 0, G = 0, B = 0, k = 0;
      for (let y = y0; y < y1; y += 2) for (let x = x0; x < x1; x += 2) { const q = at(p, x, y); R += q[0]; G += q[1]; B += q[2]; k++; }
      R /= k; G /= k; B /= k;
      lum += (0.2126 * R + 0.7152 * G + 0.0722 * B) / 255; n++;
      cells.push(hex((Math.round(R) << 16) | (Math.round(G) << 8) | Math.round(B)));
    }
    rows.push(cells.join(" "));
  }
  // small bright dots on a dark sky = stars
  let dots = 0;
  const skyRows = Math.round(p.height * (1 - horizon));
  for (let y = 1; y < skyRows - 1; y++) for (let x = 1; x < p.width - 1; x++) {
    const c = at(p, x, y), l = c[0] + c[1] + c[2];
    if (l > 450 && at(p, x - 1, y).reduce((a, b) => a + b) < l - 150 && at(p, x + 1, y).reduce((a, b) => a + b) < l - 150) dots++;
  }
  return [
    "PHOTO",
    `rows top to bottom, 12 columns left to right:`,
    ...rows,
    `ground: bottom ${Math.round(horizon * 100)}% of the photo`,
    `brightness: ${Math.round((lum / n) * 100)}%`,
    `star-like dots: ${dots > 60 ? "many" : dots > 12 ? "some" : "none"}`,
    "Rebuild this sky.",
  ].join("\n");
}
