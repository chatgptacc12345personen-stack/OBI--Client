// Tool kit → files for the OBI Cosmetics mod: one mesh (v2: tool + optional fake hand for first
// person + idle motion) and one atlas texture (+ glow). Bows get one mesh per pull stage.
import { MeshPart, triangles } from "./meshKit";
import { assemble, BOW_PULLS } from "./toolModel";
import { apply, uprightToItem } from "./firstPerson";
import { paintToolAtlas, toolAtlasUv, toolLookOf } from "./toolLook";
import type { ToolSpec } from "./toolSpec";

export interface MeshData { pos: number[]; nrm: number[]; uv: number[]; idx: number[] }
export interface GameMeshV2 extends MeshData { v: 2; glow: boolean; idle: ToolSpec["idle"]; hand?: MeshData; handSlim?: MeshData; handSkin?: true; spin?: { at: number[]; axis: number[] }; pulls?: (MeshData & { hand?: MeshData; handSlim?: MeshData })[] }

const r4 = (n: number) => Math.round(n * 10000) / 10000;

/** Parts in upright space → one item-space mesh with atlas uvs. */
export function toItemMesh(spec: ToolSpec, parts: MeshPart[], grip: [number, number, number]): MeshData {
  const m = uprightToItem(spec.slot, grip, spec.model);
  const pos: number[] = [], nrm: number[] = [], uv: number[] = [], idx: number[] = [];
  for (const p of parts) {
    const base = pos.length / 3;
    for (let i = 0; i < p.pos.length; i += 3) {
      const q = apply(m, [p.pos[i], p.pos[i + 1], p.pos[i + 2]]);
      pos.push(r4(q[0]), r4(q[1]), r4(q[2]));
      // uniform scale + rotation: normals just turn (and are re-normalized)
      const n = apply(m, [p.nrm[i], p.nrm[i + 1], p.nrm[i + 2]]), o = apply(m, [0, 0, 0]);
      const d = [n[0] - o[0], n[1] - o[1], n[2] - o[2]], l = Math.hypot(d[0], d[1], d[2]) || 1;
      nrm.push(r4(d[0] / l), r4(d[1] / l), r4(d[2] / l));
    }
    for (let i = 0; i < p.uv.length; i += 2) { const [u, v] = p.part === "mcarm" ? [p.uv[i], p.uv[i + 1]] : toolAtlasUv(p.part, p.uv[i], p.uv[i + 1]); uv.push(r4(u), r4(v)); }
    for (const i of p.idx) idx.push(base + i);
  }
  return { pos, nrm, uv, idx };
}

/** Wide and slim Minecraft arm, uvs straight into the 64×64 skin. */
function arms(spec: ToolSpec, grip: [number, number, number], pull = 0) {
  const one = (slim: boolean) => toItemMesh(spec, assemble(spec, { pull, slim }).hand, grip);
  return { hand: one(false), handSlim: one(true) };
}

export function gameMesh(spec: ToolSpec): GameMeshV2 {
  const L = toolLookOf(spec);
  const a = assemble(spec);
  const main = toItemMesh(spec, a.tool, a.grip);
  const out: GameMeshV2 = { v: 2, glow: L.glowLevel > 0, idle: spec.idle, ...main };
  {
    const m = uprightToItem(spec.slot, a.grip, spec.model);
    // item space z points roughly at the camera in first person: the model turns in the screen plane
    // around the ring / grip, so the whole spin stays in view next to the fist
    const at = apply(m, a.spin.at);
    out.spin = { at: at.map(r4), axis: [0, 0, 1] };
  }
  // the arm is drawn with the player's own skin: two variants for wide (4 px) and slim (3 px) arms
  if (a.hand.length) Object.assign(out, arms(spec, a.grip), { handSkin: true });
  if (spec.slot === "bow") {
    out.pulls = BOW_PULLS.slice(1).map((pull) => {
      const b = assemble(spec, { pull });
      return { ...toItemMesh(spec, b.tool, b.grip), ...(b.hand.length ? arms(spec, b.grip, pull) : {}) };
    });
  }
  return out;
}

export const gameTriangles = (m: GameMeshV2) => (m.idx.length + (m.hand?.idx.length ?? 0)) / 3;

async function canvasPng(c: HTMLCanvasElement): Promise<Uint8Array> {
  const blob: Blob = await new Promise((res, rej) => c.toBlob((b) => (b ? res(b) : rej(new Error("PNG failed"))), "image/png"));
  return new Uint8Array(await blob.arrayBuffer());
}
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

export async function exportTool(spec: ToolSpec) {
  const mesh = gameMesh(spec);
  const atlas = paintToolAtlas(spec);
  return {
    mesh: JSON.stringify(mesh),
    png: await canvasPng(atlas.texture),
    glow: atlas.hasGlow ? await canvasPng(glowAlpha(atlas.glow)) : undefined,
    triangles: gameTriangles(mesh),
  };
}
export { triangles };
