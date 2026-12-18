// Import a real 3D model (.glb / .gltf / .obj / .stl / .fbx) as a sword. Everything is merged
// into one mesh with one texture atlas, stood upright (longest side = blade direction) and scaled
// to sword size. Nothing leaves the computer.
import * as THREE from "three";
import { GLTFLoader } from "three/examples/jsm/loaders/GLTFLoader.js";
import { OBJLoader } from "three/examples/jsm/loaders/OBJLoader.js";
import { STLLoader } from "three/examples/jsm/loaders/STLLoader.js";
import { FBXLoader } from "three/examples/jsm/loaders/FBXLoader.js";
import type { CustomModel } from "./Preview3D";
import { GAME_LENGTH, MAX_TRIANGLES } from "./swordExport";

export const IMPORT_ACCEPT = ".glb,.gltf,.obj,.stl,.fbx";
const ATLAS = 1024;

export class ImportError extends Error {}

async function load(file: File): Promise<THREE.Object3D> {
  const ext = file.name.toLowerCase().split(".").pop() ?? "";
  const buf = await file.arrayBuffer();
  if (ext === "glb" || ext === "gltf") {
    const g = await new GLTFLoader().parseAsync(ext === "glb" ? buf : new TextDecoder().decode(buf), "");
    return g.scene;
  }
  if (ext === "obj") return new OBJLoader().parse(new TextDecoder().decode(buf));
  if (ext === "stl") {
    const geo = new STLLoader().parse(buf);
    return new THREE.Mesh(geo, new THREE.MeshStandardMaterial({ color: 0xb8bcc4 }));
  }
  if (ext === "fbx") return new FBXLoader().parse(buf, "");
  throw new ImportError("format");
}

type Cell = { image?: CanvasImageSource & { width: number; height: number }; color: THREE.Color };
interface Piece { geo: THREE.BufferGeometry; cell: number; group?: { start: number; count: number } }

/** Reads the file and returns an upright, sword-sized model with one atlas texture. */
export async function importModel(file: File): Promise<CustomModel> {
  if (file.size > 60 * 1024 * 1024) throw new ImportError("size");
  const root = await load(file);
  root.updateMatrixWorld(true);
  const cells: Cell[] = [];
  const cellOf = new Map<THREE.Material, number>();
  const pieces: Piece[] = [];
  let tris = 0;
  root.traverse((o) => {
    const mesh = o as THREE.Mesh;
    if (!mesh.isMesh || !mesh.geometry?.attributes?.position) return;
    const geo = mesh.geometry.clone();
    geo.applyMatrix4(mesh.matrixWorld);
    if (!geo.attributes.normal) geo.computeVertexNormals();
    const mats = Array.isArray(mesh.material) ? mesh.material : [mesh.material];
    const groups = Array.isArray(mesh.material) && geo.groups.length ? geo.groups : [{ start: 0, count: geo.index ? geo.index.count : geo.attributes.position.count, materialIndex: 0 }];
    for (const g of groups) {
      const mat = mats[g.materialIndex ?? 0] ?? mats[0];
      let c = cellOf.get(mat);
      if (c === undefined) {
        const m = mat as THREE.MeshStandardMaterial;
        const img = m.map?.image as Cell["image"] | undefined;
        let color = m.color ? m.color.clone() : new THREE.Color(0xb8bcc4);
        // no texture but vertex colors: use their average
        if (!img && geo.attributes.color) {
          const a = geo.attributes.color, avg = new THREE.Color(0, 0, 0);
          for (let i = 0; i < a.count; i++) { avg.r += a.getX(i); avg.g += a.getY(i); avg.b += a.getZ(i); }
          avg.multiplyScalar(1 / Math.max(1, a.count));
          color = color.multiply(avg);
        }
        c = cells.length;
        cells.push({ image: img && img.width ? img : undefined, color });
        cellOf.set(mat, c);
      }
      pieces.push({ geo, cell: c, group: { start: g.start, count: g.count } });
      tris += g.count / 3;
    }
  });
  if (!pieces.length) throw new ImportError("empty");
  if (tris > MAX_TRIANGLES) throw new ImportError("triangles:" + Math.round(tris));
  if (cells.length > 64) throw new ImportError("materials");

  // ---- texture atlas: one grid cell per material
  const grid = Math.ceil(Math.sqrt(cells.length)), size = Math.floor(ATLAS / grid), pad = 2;
  const canvas = document.createElement("canvas");
  canvas.width = canvas.height = ATLAS;
  const g2 = canvas.getContext("2d")!;
  cells.forEach((c, i) => {
    const x = (i % grid) * size, y = Math.floor(i / grid) * size;
    const css = "#" + c.color.getHexString(THREE.SRGBColorSpace);
    if (c.image) {
      g2.drawImage(c.image, x, y, size, size);
      if (css !== "#ffffff") { g2.globalCompositeOperation = "multiply"; g2.fillStyle = css; g2.fillRect(x, y, size, size); g2.globalCompositeOperation = "source-over"; }
    } else {
      g2.fillStyle = css;
      g2.fillRect(x, y, size, size);
    }
  });

  // ---- merge into one indexed buffer, uvs moved into the cells
  const pos: number[] = [], nrm: number[] = [], uv: number[] = [], idx: number[] = [];
  // glTF uvs start at the top like the atlas; OBJ/STL/FBX start at the bottom
  const fmt = file.name.toLowerCase().split(".").pop();
  const bottomOrigin = fmt !== "glb" && fmt !== "gltf";
  for (const p of pieces) {
    const P = p.geo.attributes.position, N = p.geo.attributes.normal, U = p.geo.attributes.uv;
    const I = p.geo.index;
    const cx = (p.cell % grid) * size + pad, cy = Math.floor(p.cell / grid) * size + pad, cs = size - 2 * pad;
    const list: number[] = [];
    for (let k = p.group!.start; k < p.group!.start + p.group!.count; k++) list.push(I ? I.getX(k) : k);
    // one vertex per corner keeps repeating textures right (each triangle wraps on its own)
    for (let t = 0; t + 2 < list.length; t += 3) {
      const tri = [list[t], list[t + 1], list[t + 2]];
      const us = tri.map((v) => (U ? [U.getX(v), U.getY(v)] : [0.5, 0.5]));
      const fu = Math.floor(Math.min(...us.map((q) => q[0]))), fv = Math.floor(Math.min(...us.map((q) => q[1])));
      tri.forEach((v, j) => {
        pos.push(P.getX(v), P.getY(v), P.getZ(v));
        nrm.push(N.getX(v), N.getY(v), N.getZ(v));
        const u = Math.min(1, Math.max(0, us[j][0] - fu)), w = Math.min(1, Math.max(0, us[j][1] - fv));
        const top = bottomOrigin ? 1 - w : w;
        uv.push((cx + u * cs) / ATLAS, (cy + top * cs) / ATLAS);
        idx.push(pos.length / 3 - 1);
      });
    }
  }
  const model: CustomModel = { name: file.name.replace(/\.[^.]+$/, "").slice(0, 24), pos, nrm, uv, idx, texture: canvas.toDataURL("image/png") };
  return upright(model);
}

/** Longest side → y (blade direction), thinnest side → z, centred, scaled to sword length. */
export function upright(m: CustomModel): CustomModel {
  const box = bounds(m.pos);
  const ext = [box.max[0] - box.min[0], box.max[1] - box.min[1], box.max[2] - box.min[2]];
  const order = [0, 1, 2].sort((a, b) => ext[b] - ext[a]); // longest, middle, thinnest
  const map = [order[1], order[0], order[2]]; // new x ← middle, y ← longest, z ← thinnest
  const centre = [0, 1, 2].map((a) => (box.max[a] + box.min[a]) / 2);
  const k = GAME_LENGTH / (ext[order[0]] || 1);
  const re = (src: number[], move: boolean) => {
    const out: number[] = [];
    for (let i = 0; i < src.length; i += 3) for (const a of map) out.push(move ? (src[i + a] - centre[a]) * k : src[i + a]);
    return out;
  };
  // swapping two axes mirrors the model: flip the triangle winding back
  const parity = map.join("") === "012" || map.join("") === "120" || map.join("") === "201";
  const idx = parity ? m.idx : flipWinding(m.idx);
  return { ...m, pos: re(m.pos, true), nrm: re(m.nrm, false), idx };
}

/** Turn buttons in the editor: 90° steps around x, y or z, or flip the tip. */
export function rotate(m: CustomModel, axis: "x" | "y" | "z", deg: 90 | 180): CustomModel {
  const r = new THREE.Matrix4().makeRotationAxis(new THREE.Vector3(axis === "x" ? 1 : 0, axis === "y" ? 1 : 0, axis === "z" ? 1 : 0), (deg * Math.PI) / 180);
  const v = new THREE.Vector3();
  const apply = (src: number[], normal: boolean) => {
    const out: number[] = [];
    for (let i = 0; i < src.length; i += 3) {
      v.set(src[i], src[i + 1], src[i + 2]);
      if (normal) v.transformDirection(r); else v.applyMatrix4(r);
      out.push(v.x, v.y, v.z);
    }
    return out;
  };
  return recentre({ ...m, pos: apply(m.pos, false), nrm: apply(m.nrm, true) });
}

function recentre(m: CustomModel): CustomModel {
  // re-centre and re-scale only, keep the orientation the user chose
  const box = bounds(m.pos);
  const centre = [0, 1, 2].map((a) => (box.max[a] + box.min[a]) / 2);
  const k = GAME_LENGTH / (Math.max(box.max[0] - box.min[0], box.max[1] - box.min[1], box.max[2] - box.min[2]) || 1);
  return { ...m, pos: m.pos.map((p, i) => (p - centre[i % 3]) * k) };
}

function bounds(pos: number[]) {
  const min = [Infinity, Infinity, Infinity], max = [-Infinity, -Infinity, -Infinity];
  for (let i = 0; i < pos.length; i++) { const a = i % 3; min[a] = Math.min(min[a], pos[i]); max[a] = Math.max(max[a], pos[i]); }
  return { min, max };
}
const flipWinding = (idx: number[]) => { const o = idx.slice(); for (let i = 0; i + 2 < o.length; i += 3) [o[i + 1], o[i + 2]] = [o[i + 2], o[i + 1]]; return o; };
