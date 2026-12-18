// Turns a sword (generated or imported) into the files the OBI Cosmetics mod draws in the hand:
// one mesh JSON (positions, normals, uvs, triangles) + one texture (+ optional glow texture).
// Mesh space = Minecraft item model space: 0..1 block, centred at 0.5, lying diagonally like the
// vanilla sword sprite (tip top-right), so the vanilla hand poses fit without extra tweaks.
import { buildSwordMesh } from "./swordMesh";
import { atlasUv, lookOf, paintAtlas } from "./swordLook";
import type { SwordSpec } from "./swordSpec";
import type { CustomModel } from "./Preview3D";

export const GAME_LENGTH = 1.3;
export const MAX_TRIANGLES = 30000;

export interface GameMesh { v: 1; glow: boolean; pos: number[]; nrm: number[]; uv: number[]; idx: number[] }
export interface GameExport { mesh: string; png: Uint8Array; glow?: Uint8Array; triangles: number }

const r4 = (n: number) => Math.round(n * 10000) / 10000;

/** Upright mesh (tip at +y) → diagonal item-space mesh. */
export function toItemSpace(pos: number[], nrm: number[], minY: number, maxY: number) {
  const mid = (minY + maxY) / 2, k = GAME_LENGTH / (maxY - minY || 1);
  const c = Math.SQRT1_2; // rotate -45° about z: (x,y) → (x·c + y·c, -x·c + y·c)
  const p: number[] = [], n: number[] = [];
  for (let i = 0; i < pos.length; i += 3) {
    const x = pos[i] * k, y = (pos[i + 1] - mid) * k, z = pos[i + 2] * k;
    p.push(r4(0.5 + x * c + y * c), r4(0.5 - x * c + y * c), r4(0.5 + z));
    const nx = nrm[i], ny = nrm[i + 1], nz = nrm[i + 2];
    n.push(r4(nx * c + ny * c), r4(-nx * c + ny * c), r4(nz));
  }
  return { pos: p, nrm: n };
}

async function canvasPng(c: HTMLCanvasElement): Promise<Uint8Array> {
  const blob: Blob = await new Promise((res, rej) => c.toBlob((b) => (b ? res(b) : rej(new Error("PNG failed"))), "image/png"));
  return new Uint8Array(await blob.arrayBuffer());
}

/** The game blends the glow layer by alpha: black = invisible, bright = strong glow. */
function glowAlpha(src: HTMLCanvasElement): HTMLCanvasElement {
  const c = document.createElement("canvas");
  c.width = src.width; c.height = src.height;
  const g = c.getContext("2d")!;
  g.drawImage(src, 0, 0);
  const img = g.getImageData(0, 0, c.width, c.height), d = img.data;
  for (let i = 0; i < d.length; i += 4) {
    const m = Math.max(d[i], d[i + 1], d[i + 2]);
    d[i + 3] = m;
    if (m > 0) { const k = 255 / m; d[i] = Math.min(255, d[i] * k); d[i + 1] = Math.min(255, d[i + 1] * k); d[i + 2] = Math.min(255, d[i + 2] * k); }
  }
  g.putImageData(img, 0, 0);
  return c;
}

/** Generated sword → game files. */
export async function exportSword(spec: SwordSpec): Promise<GameExport> {
  const m = buildSwordMesh(spec, "game");
  const look = lookOf(spec);
  const atlas = paintAtlas(spec, look);
  const pos: number[] = [], nrm: number[] = [], uv: number[] = [], idx: number[] = [];
  for (const p of m.parts) {
    const base = pos.length / 3;
    pos.push(...p.pos);
    nrm.push(...p.nrm);
    for (let i = 0; i < p.uv.length; i += 2) {
      const [u, v] = atlasUv(p.part, p.uv[i], p.uv[i + 1]);
      uv.push(r4(u), r4(v));
    }
    for (const i of p.idx) idx.push(base + i);
  }
  const t = toItemSpace(pos, nrm, m.minY, m.maxY);
  const mesh: GameMesh = { v: 1, glow: atlas.hasGlow, pos: t.pos, nrm: t.nrm, uv, idx };
  return {
    mesh: JSON.stringify(mesh),
    png: await canvasPng(atlas.texture),
    glow: atlas.hasGlow ? await canvasPng(glowAlpha(atlas.glow)) : undefined,
    triangles: idx.length / 3,
  };
}

/** Imported 3D model → game files. The texture is scaled down to at most 512 px. */
export async function exportCustom(m: CustomModel): Promise<GameExport> {
  let lo = Infinity, hi = -Infinity;
  for (let i = 1; i < m.pos.length; i += 3) { lo = Math.min(lo, m.pos[i]); hi = Math.max(hi, m.pos[i]); }
  const t = toItemSpace(m.pos, m.nrm, lo, hi);
  const img = await new Promise<HTMLImageElement>((res, rej) => { const i = new Image(); i.onload = () => res(i); i.onerror = rej; i.src = m.texture; });
  const size = Math.min(512, Math.max(16, img.width));
  const c = document.createElement("canvas");
  c.width = size; c.height = size;
  c.getContext("2d")!.drawImage(img, 0, 0, size, size);
  const mesh: GameMesh = { v: 1, glow: false, pos: t.pos, nrm: t.nrm, uv: m.uv.map(r4), idx: m.idx };
  return { mesh: JSON.stringify(mesh), png: await canvasPng(c), triangles: m.idx.length / 3 };
}
