// three.js objects for the tool kit preview: the same meshes and atlas texture as in the game,
// with real reflections on top. "hand" view = exactly the player's first-person camera.
import * as THREE from "three";
import { assemble } from "./toolModel";
import { freeSurface, paintToolAtlas, toolAtlasUv, toolLookOf } from "./toolLook";
import { uprightToView } from "./firstPerson";
import type { ToolSpec } from "./toolSpec";
import type { MeshPart } from "./meshKit";
import { defaultSkin, paintSkin } from "./skin";

/** Skin shown on the Minecraft arm in the preview: your OBI skin if saved, else the default one. */
const previewSkin: { pixels: Uint8ClampedArray | null; slim: boolean } = { pixels: null, slim: false };
export function setPreviewSkin(pixels: Uint8ClampedArray | null, slim: boolean) { previewSkin.pixels = pixels; previewSkin.slim = slim; }
function skinTexture() {
  const px = previewSkin.pixels ?? paintSkin(defaultSkin());
  const tex = new THREE.DataTexture(new Uint8Array(px), 64, 64, THREE.RGBAFormat);
  tex.magFilter = THREE.NearestFilter; tex.minFilter = THREE.NearestFilter; tex.colorSpace = THREE.SRGBColorSpace; tex.flipY = true; tex.needsUpdate = true;
  return tex;
}

function geometry(p: MeshPart) {
  const g = new THREE.BufferGeometry();
  g.setAttribute("position", new THREE.Float32BufferAttribute(p.pos, 3));
  g.setAttribute("normal", new THREE.Float32BufferAttribute(p.nrm, 3));
  const uv: number[] = [];
  for (let i = 0; i < p.uv.length; i += 2) { const [u, v] = p.part === "mcarm" ? [p.uv[i], p.uv[i + 1]] : toolAtlasUv(p.part, p.uv[i], p.uv[i + 1]); uv.push(u, 1 - v); }
  g.setAttribute("uv", new THREE.Float32BufferAttribute(uv, 2));
  g.setIndex(p.idx);
  return g;
}

export function toolGroup(spec: ToolSpec, view: "free" | "hand", pull = 0) {
  const L = toolLookOf(spec);
  const a = assemble(spec, { pull, sleeve: view === "hand" ? 1.15 : 0.22, slim: previewSkin.slim });
  const atlas = paintToolAtlas(spec, L);
  const map = new THREE.CanvasTexture(atlas.texture);
  map.colorSpace = THREE.SRGBColorSpace; map.anisotropy = 4;
  const em = atlas.hasGlow ? new THREE.CanvasTexture(atlas.glow) : null;
  if (em) em.colorSpace = THREE.SRGBColorSpace;
  const mats = new Map<string, THREE.MeshPhysicalMaterial>();
  const mat = (part: string) => {
    if (mats.has(part)) return mats.get(part)!;
    if (part === "mcarm") {
      const m = new THREE.MeshStandardMaterial({ map: skinTexture(), metalness: 0, roughness: 0.9, transparent: true, alphaTest: 0.5, side: THREE.DoubleSide });
      mats.set(part, m as unknown as THREE.MeshPhysicalMaterial);
      return m as unknown as THREE.MeshPhysicalMaterial;
    }
    const s = freeSurface(spec, part) ?? (part === "blade" ? L.blade : part === "grip" ? L.grip : part === "hand" || part === "cuff" ? L.hand : part === "skin" ? { metal: 0, rough: 0.6 } : part === "string" ? { metal: 0, rough: 0.8 } : L.guard);
    const m = new THREE.MeshPhysicalMaterial({ map, metalness: s.metal, roughness: s.rough, clearcoat: "clearcoat" in s ? s.clearcoat ?? 0 : 0, envMapIntensity: 1.1, side: THREE.DoubleSide });
    if (em && (spec.free ? !!freeSurface(spec, part) && spec.free.materials[["blade", "guard", "grip", "pommel", "gem"].indexOf(part)]?.glow : part === "blade" || part === "gem")) { m.emissiveMap = em; m.emissive = new THREE.Color(0xffffff); m.emissiveIntensity = L.glowLevel; }
    mats.set(part, m);
    return m;
  };
  const group = new THREE.Group();
  // the tool sits in its own group: inspect and swing spins turn only it in the fingers (like the mod)
  const held = new THREE.Group();
  for (const p of a.tool) held.add(new THREE.Mesh(geometry(p), mat(p.part)));
  group.add(held);
  for (const p of a.hand) group.add(new THREE.Mesh(geometry(p), mat(p.part)));
  return { group, held, spin: a.spin, grip: a.grip, toView: uprightToView(spec.slot, a.grip, spec.model), tool: a.tool };
}
