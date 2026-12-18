// Rotatable 3D player for the skin editor: the real Minecraft box model with both layers,
// textured from the painted 64x64 skin. Renders only on change or drag (no idle loop).
import { useEffect, useRef } from "react";
import * as THREE from "three";
import { skinLayout } from "./skin";

type Props = { pixels: Uint8ClampedArray; slim: boolean; outer: boolean; label: string; cape?: HTMLCanvasElement | null; yaw0?: number; voxels?: boolean };
type Rect = [number, number, number, number];

/** Texture rects for one box in BoxGeometry face order: +x, -x, +y, -y, +z, -z. */
function rects(u: number, v: number, w: number, h: number, d: number): Rect[] {
  const right: Rect = [u, v + d, d, h], front: Rect = [u + d, v + d, w, h], left: Rect = [u + d + w, v + d, d, h];
  const back: Rect = [u + 2 * d + w, v + d, w, h], top: Rect = [u + d, v, w, d], bottom: Rect = [u + d + w, v, w, d];
  return [left, right, top, bottom, front, back];
}

export function box(geo: [number, number, number, number, number, number], grow: number, mat: THREE.Material) {
  const [u, v, w, h, d] = geo;
  const g = new THREE.BoxGeometry(w + grow * 2, h + grow * 2, d + grow * 2);
  const uv = g.attributes.uv as THREE.BufferAttribute;
  rects(u, v, w, h, d).forEach(([rx, ry, rw, rh], f) => {
    for (let i = 0; i < 4; i++) {
      const ix = i % 2, iy = Math.floor(i / 2);
      uv.setXY(f * 4 + i, (rx + ix * rw) / 64, 1 - (ry + iy * rh) / 64);
    }
  });
  uv.needsUpdate = true;
  return new THREE.Mesh(g, mat);
}

const OUTER = (part: string) => part === "hat" || part === "jacket" || part.endsWith("sleeve") || part.endsWith("pants");

/**
 * 3D skin layer: every visible pixel of the outer layer becomes a small cube standing on the body,
 * like the 3D Skin Layers mod draws it in game. One instanced mesh for all pixels of one part.
 */
export function voxelPart(geo: [number, number, number, number, number, number], pixels: Uint8ClampedArray, hat: boolean) {
  const [u, v, w, h, d] = geo;
  const cells: [number, number, number, number][] = []; // x, y, z, pixel index
  const add = (px: number, py: number, x: number, y: number, z: number) => {
    const i = (py * 64 + px) * 4;
    if (pixels[i + 3] > 20) cells.push([x, y, z, i]);
  };
  const out = hat ? 0.6 : 0.45; // cube centre this far outside the body surface
  for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
    add(u + d + i, v + d + j, -w / 2 + i + 0.5, h / 2 - j - 0.5, d / 2 + out); // front
    add(u + 2 * d + w + i, v + d + j, w / 2 - i - 0.5, h / 2 - j - 0.5, -d / 2 - out); // back
  }
  for (let j = 0; j < h; j++) for (let i = 0; i < d; i++) {
    add(u + d + w + i, v + d + j, w / 2 + out, h / 2 - j - 0.5, d / 2 - i - 0.5); // +x
    add(u + i, v + d + j, -w / 2 - out, h / 2 - j - 0.5, -d / 2 + i + 0.5); // -x
  }
  for (let j = 0; j < d; j++) for (let i = 0; i < w; i++) {
    add(u + d + i, v + j, -w / 2 + i + 0.5, h / 2 + out, -d / 2 + j + 0.5); // top
    add(u + d + w + i, v + j, -w / 2 + i + 0.5, -h / 2 - out, d / 2 - j - 0.5); // bottom
  }
  const s = hat ? 1.12 : 1.05;
  const mesh = new THREE.InstancedMesh(new THREE.BoxGeometry(s, s, s), new THREE.MeshLambertMaterial(), Math.max(1, cells.length));
  const m = new THREE.Matrix4(), col = new THREE.Color();
  cells.forEach(([x, y, z, i], n) => {
    mesh.setMatrixAt(n, m.makeTranslation(x, y, z));
    mesh.setColorAt(n, col.setRGB(pixels[i] / 255, pixels[i + 1] / 255, pixels[i + 2] / 255, THREE.SRGBColorSpace));
  });
  mesh.count = cells.length;
  return mesh;
}

/** Minecraft cape (10 × 16 × 1 px box, texture 64 × 32) hanging from the shoulders, outside facing back. */
function capeMesh(tex: THREE.Texture) {
  const g = new THREE.BoxGeometry(10, 16, 1);
  const uv = g.attributes.uv as THREE.BufferAttribute;
  rects(0, 0, 10, 16, 1).forEach(([rx, ry, rw, rh], f) => {
    for (let i = 0; i < 4; i++) {
      const ix = i % 2, iy = Math.floor(i / 2);
      uv.setXY(f * 4 + i, (rx + ix * rw) / 64, 1 - (ry + iy * rh) / 32);
    }
  });
  uv.needsUpdate = true;
  const m = new THREE.Mesh(g, new THREE.MeshLambertMaterial({ map: tex }));
  m.position.set(0, -8, -0.5);
  const pivot = new THREE.Group();
  pivot.position.set(0, 24, -2.05);
  pivot.rotation.set(0.2, Math.PI, 0); // outside of the cape faces backwards, slightly blown out
  pivot.add(m);
  return pivot;
}

export default function SkinPreview3D({ pixels, slim, outer, label, cape, yaw0 = 0.45, voxels = false }: Props) {
  const host = useRef<HTMLDivElement>(null);
  const ctx = useRef<{ root: THREE.Group; tex: THREE.DataTexture; render: () => void; dispose: () => void } | null>(null);

  useEffect(() => {
    const el = host.current!;
    let renderer: THREE.WebGLRenderer;
    try {
      renderer = new THREE.WebGLRenderer({ antialias: true, alpha: true, preserveDrawingBuffer: true });
    } catch {
      el.textContent = "3D-Vorschau braucht WebGL.";
      return;
    }
    renderer.setPixelRatio(Math.min(2, window.devicePixelRatio));
    renderer.outputColorSpace = THREE.SRGBColorSpace;
    el.appendChild(renderer.domElement);
    const scene = new THREE.Scene();
    scene.add(new THREE.HemisphereLight(0xffffff, 0x404050, 2.2));
    const sun = new THREE.DirectionalLight(0xffffff, 1.6);
    sun.position.set(2, 3, 4);
    scene.add(sun);
    const camera = new THREE.PerspectiveCamera(30, 1, 1, 400);
    const root = new THREE.Group();
    scene.add(root);
    const tex = new THREE.DataTexture(new Uint8Array(64 * 64 * 4), 64, 64, THREE.RGBAFormat);
    tex.magFilter = THREE.NearestFilter;
    tex.minFilter = THREE.NearestFilter;
    tex.colorSpace = THREE.SRGBColorSpace;
    tex.flipY = true;
    let yaw = yaw0, pitch = 0.08, zoom = 1;
    const render = () => {
      const w = el.clientWidth || 300, h = el.clientHeight || 300;
      renderer.setSize(w, h, false);
      camera.aspect = w / h;
      root.rotation.set(0, yaw, 0);
      const dist = 92 / zoom;
      camera.position.set(0, 16 + Math.sin(pitch) * dist, Math.cos(pitch) * dist);
      camera.lookAt(0, 16, 0);
      camera.updateProjectionMatrix();
      renderer.render(scene, camera);
    };
    let drag: { x: number; y: number } | null = null;
    const down = (e: PointerEvent) => { drag = { x: e.clientX, y: e.clientY }; el.setPointerCapture(e.pointerId); };
    const move = (e: PointerEvent) => {
      if (!drag) return;
      yaw += (e.clientX - drag.x) * 0.012;
      pitch = Math.max(-0.6, Math.min(0.9, pitch + (e.clientY - drag.y) * 0.006));
      drag = { x: e.clientX, y: e.clientY };
      render();
    };
    const up = () => (drag = null);
    const wheel = (e: WheelEvent) => { e.preventDefault(); zoom = Math.max(0.7, Math.min(2.2, zoom * (e.deltaY < 0 ? 1.08 : 0.93))); render(); };
    el.addEventListener("pointerdown", down);
    el.addEventListener("pointermove", move);
    el.addEventListener("pointerup", up);
    el.addEventListener("pointercancel", up);
    el.addEventListener("wheel", wheel, { passive: false });
    const ro = new ResizeObserver(render);
    ro.observe(el);
    const dispose = () => {
      root.traverse((o) => { const m = o as THREE.Mesh; m.geometry?.dispose?.(); });
      root.clear();
    };
    ctx.current = { root, tex, render, dispose };
    return () => {
      ro.disconnect();
      el.removeEventListener("pointerdown", down);
      el.removeEventListener("pointermove", move);
      el.removeEventListener("pointerup", up);
      el.removeEventListener("pointercancel", up);
      el.removeEventListener("wheel", wheel);
      dispose();
      tex.dispose();
      renderer.dispose();
      renderer.domElement.remove();
      ctx.current = null;
    };
  }, []);

  // rebuild the model when arms/layer change
  useEffect(() => {
    const c = ctx.current;
    if (!c) return;
    c.dispose();
    const inner = new THREE.MeshLambertMaterial({ map: c.tex });
    const outerMat = new THREE.MeshLambertMaterial({ map: c.tex, transparent: true, alphaTest: 0.05, side: THREE.DoubleSide });
    const a = slim ? 3 : 4;
    // centers in pixels (feet at y=0), Minecraft proportions; arms slightly out
    const place: Record<string, [number, number, number, number]> = {
      head: [0, 28, 0, 0], hat: [0, 28, 0, 0], body: [0, 18, 0, 0], jacket: [0, 18, 0, 0],
      rarm: [-(4 + a / 2), 18, 0, -0.09], rsleeve: [-(4 + a / 2), 18, 0, -0.09],
      larm: [4 + a / 2, 18, 0, 0.09], lsleeve: [4 + a / 2, 18, 0, 0.09],
      rleg: [-2, 6, 0, 0], rpants: [-2, 6, 0, 0], lleg: [2, 6, 0, 0], lpants: [2, 6, 0, 0],
    };
    for (const [part, ...geo] of skinLayout(slim)) {
      const isOuter = OUTER(part);
      if (isOuter && (!outer || voxels)) continue;
      const m = box(geo as unknown as [number, number, number, number, number, number], isOuter ? (part === "hat" ? 0.5 : 0.25) : 0, isOuter ? outerMat : inner);
      const [x, y, z, rz] = place[part];
      m.position.set(x, y, z);
      m.rotation.z = rz;
      c.root.add(m);
    }
    c.render();
  }, [slim, outer, voxels]);

  // 3D layer: rebuilt when the skin changes (a few hundred cubes, only on change)
  useEffect(() => {
    const c = ctx.current;
    if (!c || !voxels || !outer) return;
    const a = slim ? 3 : 4;
    const g = new THREE.Group();
    const place: Record<string, [number, number, number]> = {
      hat: [0, 28, 0], jacket: [0, 18, 0], rsleeve: [-(4 + a / 2), 18, -0.09], lsleeve: [4 + a / 2, 18, 0.09], rpants: [-2, 6, 0], lpants: [2, 6, 0],
    };
    for (const [part, ...geo] of skinLayout(slim)) {
      if (!OUTER(part)) continue;
      const m = voxelPart(geo as unknown as [number, number, number, number, number, number], pixels, part === "hat");
      const [x, y, rz] = place[part];
      m.position.set(x, y, 0);
      m.rotation.z = rz;
      g.add(m);
    }
    c.root.add(g);
    c.render();
    return () => {
      c.root.remove(g);
      g.traverse((o) => { const m = o as THREE.Mesh; m.geometry?.dispose?.(); (m.material as THREE.Material | undefined)?.dispose?.(); });
    };
  }, [pixels, slim, outer, voxels]);

  useEffect(() => {
    const c = ctx.current;
    if (!c) return;
    (c.tex.image.data as Uint8Array).set(pixels);
    c.tex.needsUpdate = true;
    c.render();
  }, [pixels]);

  // cape: a separate object so repainting it does not rebuild the player
  useEffect(() => {
    const c = ctx.current;
    if (!c || !cape) return;
    const tex = new THREE.CanvasTexture(cape);
    tex.magFilter = THREE.NearestFilter; tex.minFilter = THREE.NearestFilter; tex.colorSpace = THREE.SRGBColorSpace;
    const obj = capeMesh(tex);
    c.root.add(obj);
    c.render();
    return () => {
      c.root.remove(obj);
      obj.traverse((o) => { const m = o as THREE.Mesh; m.geometry?.dispose?.(); (m.material as THREE.Material | undefined)?.dispose?.(); });
      tex.dispose();
    };
  }, [cape, slim, outer]);

  return <div ref={host} className="preview3d skin-preview" role="img" aria-label={label} />;
}
