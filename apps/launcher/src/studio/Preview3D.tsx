// Rotatable 3D preview for Studio designs: smooth swords with real materials (reflections from a
// studio environment), imported 3D files, and the sky with the same geometry the game mod draws.
// Renders only on change or drag (no idle loop: the launcher runs next to the game).
import { useEffect, useRef } from "react";
import * as THREE from "three";
import { RoomEnvironment } from "three/examples/jsm/environments/RoomEnvironment.js";
import type { SwordSpec } from "./swordSpec";
import { buildSwordMesh } from "./swordMesh";
import { lookOf, paintBlade, Surface } from "./swordLook";
import { auroraHex, SkySpec, skyForGame, skyObjs, skyPalette } from "./sky";
import { COLORS } from "./colors";
import type { ToolSpec } from "./toolSpec";
import { toolGroup } from "./toolPreview";
import { INSPECT_MS, inspectPose, inspectStyleOf, Pose, SWING_MS, swingPose, swingStyleOf } from "./animPose";
import {
  auroraMesh, daylight, figureMesh, milkyDustMesh, objectsMesh, milkyWayMesh, starFieldMesh, MOON_HALF, nebulaMesh, photoDomeMesh, planetsMesh, SKY_R, skyAngle, SkyMesh, starToWorld,
  SUN_HALF, vanillaStarBrightness, worldToStarMatrix,
} from "./skyMath";
import { figurePixels, photoPixels } from "./skyPhoto";
import { PATTERN_FRAG, PATTERN_VERT, PATTERNS } from "./skyPattern";

export interface CustomModel { name: string; pos: number[]; nrm: number[]; uv: number[]; idx: number[]; texture: string } // texture: PNG data URL
/** One-shot animation in the first-person view: n counts up for each new play. */
export type PlayAnim = { what: "swing" | "inspect"; n: number; slow: boolean };
type Props = { spec: SwordSpec | SkySpec | ToolSpec; custom?: CustomModel | null; label?: string; view?: "free" | "hand"; pull?: number; skinKey?: number; time?: number; play?: PlayAnim | null; motion?: number };
type Cam = { toView: number[]; held?: THREE.Group; spinAt?: number[]; spinAxis?: number[] };

const PIVOT = new THREE.Vector3(0.56, -0.52, -0.72);
const DEG = Math.PI / 180;
/** The mod's pose transform in camera space (HeldItemRendererMixin): offset, then turns around the item's spot. */
function poseMatrix(p: Pose): THREE.Matrix4 {
  const m = new THREE.Matrix4().makeTranslation(p[0] + PIVOT.x, p[1] + PIVOT.y, p[2] + PIVOT.z);
  m.multiply(new THREE.Matrix4().makeRotationY(p[4] * DEG));
  m.multiply(new THREE.Matrix4().makeRotationX(p[3] * DEG));
  m.multiply(new THREE.Matrix4().makeRotationZ(p[5] * DEG));
  return m.multiply(new THREE.Matrix4().makeTranslation(-PIVOT.x, -PIVOT.y, -PIVOT.z));
}

export default function Preview3D({ spec, custom, label, view = "free", pull = 0, skinKey = 0, time = 6000, play = null, motion = 0 }: Props) {
  const host = useRef<HTMLDivElement>(null);
  const ctx = useRef<{
    renderer: THREE.WebGLRenderer; scene: THREE.Scene; camera: THREE.PerspectiveCamera; env: THREE.Texture;
    root: THREE.Group; yaw: number; pitch: number; zoom: number; mode: string; figure: string; render: () => void; cam: Cam | null; pose: Pose | null;
  } | null>(null);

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
    renderer.toneMapping = THREE.ACESFilmicToneMapping;
    renderer.toneMappingExposure = 1.05;
    el.appendChild(renderer.domElement);
    const scene = new THREE.Scene();
    const pmrem = new THREE.PMREMGenerator(renderer);
    const env = pmrem.fromScene(new RoomEnvironment(), 0.03).texture;
    pmrem.dispose();
    const camera = new THREE.PerspectiveCamera(32, 1, 0.05, 500);
    const root = new THREE.Group();
    scene.add(root);
    const c = { renderer, scene, camera, env, root, yaw: 0.5, pitch: 0.12, zoom: 1, mode: "", figure: "", render: () => {}, cam: null as Cam | null, pose: null as Pose | null };
    c.render = () => {
      const w = el.clientWidth || 300, h = el.clientHeight || 300;
      renderer.setSize(w, h, false);
      camera.aspect = w / h;
      if (c.mode === "hand" && c.cam) {
        // exactly the player's eye: Minecraft draws the held item with a 70° view
        renderer.toneMapping = THREE.ACESFilmicToneMapping;
        // the model is placed exactly like the game places a held item; the camera is the eye
        root.matrixAutoUpdate = false;
        root.matrix.fromArray(c.cam.toView);
        const held = c.cam.held;
        if (held) {
          held.matrixAutoUpdate = false;
          held.matrix.identity();
        }
        if (c.pose) {
          root.matrix.premultiply(poseMatrix(c.pose));
          // spin: the item alone turns in the fingers around its ring or grip
          if (held && c.pose[6] && c.cam.spinAt && c.cam.spinAxis) {
            const at = new THREE.Vector3().fromArray(c.cam.spinAt), ax = new THREE.Vector3().fromArray(c.cam.spinAxis).normalize();
            held.matrix.makeTranslation(at.x, at.y, at.z).multiply(new THREE.Matrix4().makeRotationAxis(ax, c.pose[6] * DEG)).multiply(new THREE.Matrix4().makeTranslation(-at.x, -at.y, -at.z));
          }
        }
        root.matrixWorldNeedsUpdate = true;
        camera.fov = 70;
        camera.position.set(0, 0, 0);
        camera.up.set(0, 1, 0);
        camera.lookAt(0, 0, -1);
        // the held item sits in the lower right of a 16:9 game screen: show that part of it
        // show the lower right of a 16:9 game frame (1600×900 units), big enough that the whole held item fits
        let subW = 1600 * 0.8, subH = (subW * h) / w;
        if (subH < 900 * 1.2) { subH = 900 * 1.2; subW = (subH * w) / h; }
        camera.setViewOffset(1600, 900, 1600 - subW * 0.72, 900 - subH * 0.95, subW, subH);
      } else if (c.mode === "sky") {
        root.matrixAutoUpdate = true;
        renderer.toneMapping = THREE.NoToneMapping;
        camera.position.set(0, 0, 0);
        camera.fov = 70; // Minecraft's default field of view (vertical)
        camera.rotation.order = "YXZ";
        camera.rotation.set(Math.max(-0.35, Math.min(1.35, c.pitch + 0.3)), c.yaw, 0);
      } else {
        renderer.toneMapping = THREE.ACESFilmicToneMapping;
        camera.fov = 32;
        camera.up.set(0, 1, 0);
        root.matrixAutoUpdate = true;
        root.rotation.set(0, c.yaw, 0);
        const d = 3.2 / c.zoom;
        camera.position.set(0, Math.sin(c.pitch) * d, Math.cos(c.pitch) * d);
        camera.lookAt(0, 0, 0);
      }
      if (c.mode !== "hand") camera.clearViewOffset();
      camera.updateProjectionMatrix();
      renderer.render(scene, camera);
    };
    ctx.current = c;

    let drag: { x: number; y: number } | null = null;
    const down = (e: PointerEvent) => { drag = { x: e.clientX, y: e.clientY }; el.setPointerCapture(e.pointerId); };
    const move = (e: PointerEvent) => {
      if (!drag || c.mode === "hand") return;
      c.yaw += (e.clientX - drag.x) * 0.01 * (c.mode === "sky" ? -0.6 : 1);
      c.pitch = Math.max(-1.2, Math.min(1.2, c.pitch + (e.clientY - drag.y) * 0.006));
      drag = { x: e.clientX, y: e.clientY };
      c.render();
    };
    const up = () => (drag = null);
    const wheel = (e: WheelEvent) => {
      if (c.mode === "sky" || c.mode === "hand") return;
      e.preventDefault();
      c.zoom = Math.max(0.7, Math.min(3, c.zoom * (e.deltaY > 0 ? 0.9 : 1.1)));
      c.render();
    };
    el.addEventListener("pointerdown", down);
    el.addEventListener("pointermove", move);
    el.addEventListener("pointerup", up);
    el.addEventListener("pointercancel", up);
    el.addEventListener("wheel", wheel, { passive: false });
    const ro = new ResizeObserver(() => c.render());
    ro.observe(el);
    return () => {
      ro.disconnect();
      el.removeEventListener("pointerdown", down);
      el.removeEventListener("pointermove", move);
      el.removeEventListener("pointerup", up);
      el.removeEventListener("pointercancel", up);
      el.removeEventListener("wheel", wheel);
      clearRoot(root);
      env.dispose();
      renderer.dispose();
      renderer.domElement.remove();
      ctx.current = null;
    };
  }, []);

  const key = JSON.stringify(spec) + view + pull + "s" + skinKey + "t" + time + (custom ? custom.name + custom.idx.length + custom.pos.slice(0, 6).join(",") : "");
  useEffect(() => {
    const c = ctx.current;
    if (!c) return;
    clearRoot(c.root);
    c.scene.environment = null;
    if (spec.kind === "tool") {
      const t = toolGroup(spec, view, pull);
      if (view === "hand") {
        c.mode = "hand";
        c.cam = { toView: t.toView, held: t.held, spinAt: [...t.spin.at], spinAxis: [...t.spin.axis] };
        c.root.add(t.group);
      } else {
        if (c.mode !== "tool") { c.yaw = 0.5; c.pitch = 0.12; c.zoom = 1; }
        c.mode = "tool";
        // frame the tool (not the sleeve): centre and size from the tool parts
        let lo = Infinity, hi = -Infinity, cx = 0, n = 0;
        for (const p of t.tool) for (let i = 0; i < p.pos.length; i += 3) { lo = Math.min(lo, p.pos[i + 1]); hi = Math.max(hi, p.pos[i + 1]); cx += p.pos[i]; n++; }
        const inner = new THREE.Group();
        inner.add(t.group);
        inner.position.set(-cx / Math.max(1, n), -(lo + hi) / 2, 0);
        const tilt = new THREE.Group();
        tilt.add(inner);
        tilt.scale.setScalar(2.0 / Math.max(0.4, hi - lo));
        tilt.rotation.z = spec.slot === "spear" ? Math.PI / 4 : -Math.PI / 4;
        c.root.add(tilt);
      }
      c.scene.environment = c.env;
      const light = new THREE.DirectionalLight(0xffffff, 1.4);
      light.position.set(2, 3, 4);
      c.root.add(light);
      c.root.add(new THREE.AmbientLight(0xffffff, 0.2));
    } else if (spec.kind === "sword") {
      if (c.mode !== "sword") { c.yaw = 0.5; c.pitch = 0.12; c.zoom = 1; }
      c.mode = "sword";
      c.scene.environment = c.env;
      c.root.add(custom ? customMesh(custom, () => ctx.current?.render()) : swordModel(spec));
      const light = new THREE.DirectionalLight(0xffffff, 1.4);
      light.position.set(2, 3, 4);
      c.root.add(light);
      c.root.add(new THREE.AmbientLight(0xffffff, 0.15));
    } else {
      if (c.mode !== "sky") { c.yaw = 0; c.pitch = 0.1; }
      c.mode = "sky";
      // a new figure stands in the south: look at it once, afterwards the player turns freely
      const fig = spec.figure?.rgba ?? "";
      if (fig && fig !== c.figure) { c.yaw = Math.PI; c.pitch = 0.25; }
      c.figure = fig;
      c.root.add(skyMesh(spec, time));
    }
    c.render();
  }, [key]);

  // moving sky patterns: they move for a few seconds after a change (or "show motion"), then stand still,
  // because the launcher runs next to the game
  const moving = spec.kind === "sky" && !!spec.layers?.some((l) => l.speed > 0);
  useEffect(() => {
    if (!moving || matchMedia("(prefers-reduced-motion: reduce)").matches) return;
    const t0 = performance.now() - skyClock * 1000;
    const stop = performance.now() + 7000;
    let raf = 0;
    const step = (now: number) => {
      const c = ctx.current;
      if (!c || c.mode !== "sky") return;
      skyClock = Math.max(skyClock, (now - t0) / 1000);
      c.root.traverse((o) => { const u = ((o as THREE.Mesh).material as THREE.ShaderMaterial | undefined)?.uniforms; if (u?.pace) u.time.value = skyClock * u.pace.value; });
      c.render();
      if (now < stop) raf = requestAnimationFrame(step);
    };
    raf = requestAnimationFrame(step);
    return () => cancelAnimationFrame(raf);
  }, [key, moving, motion]);

  // play one swing or inspect exactly like the game; nothing runs between plays
  useEffect(() => {
    const c = ctx.current;
    if (!c || !play || spec.kind !== "tool" || c.mode !== "hand") return;
    const style = play.what === "swing" ? swingStyleOf(spec) : inspectStyleOf(spec);
    if (!style || style === "none") return;
    const length = (play.what === "swing" ? SWING_MS : INSPECT_MS) * (play.slow ? 4 : 1);
    const t0 = performance.now();
    let raf = 0;
    const step = (now: number) => {
      const k = Math.min(1, (now - t0) / length);
      c.pose = play.what === "swing" ? swingPose(style, k) : inspectPose(style, k);
      c.render();
      if (k < 1) raf = requestAnimationFrame(step);
      else { c.pose = null; c.render(); }
    };
    raf = requestAnimationFrame(step);
    return () => { cancelAnimationFrame(raf); c.pose = null; };
  }, [play?.n]);

  return (
    <div className="preview3d" ref={host} aria-label={label} role="img" title={label}>
      <span className="preview3d-hint">⟲</span>
    </div>
  );
}

function clearRoot(g: THREE.Group) {
  g.traverse((o) => {
    const m = o as THREE.Mesh;
    m.geometry?.dispose?.();
    const mat = m.material as THREE.Material | THREE.Material[] | undefined;
    (Array.isArray(mat) ? mat : mat ? [mat] : []).forEach((x) => {
      for (const v of Object.values(x)) if (v instanceof THREE.Texture) v.dispose();
      x.dispose();
    });
  });
  g.clear();
}

export function partGeometry(p: { pos: number[]; nrm: number[]; uv: number[]; idx: number[] }) {
  const g = new THREE.BufferGeometry();
  g.setAttribute("position", new THREE.Float32BufferAttribute(p.pos, 3));
  g.setAttribute("normal", new THREE.Float32BufferAttribute(p.nrm, 3));
  g.setAttribute("uv", new THREE.Float32BufferAttribute(p.uv, 2));
  g.setIndex(p.idx);
  return g;
}

function physical(s: Surface) {
  const m = new THREE.MeshPhysicalMaterial({
    color: new THREE.Color(s.color), metalness: s.metal, roughness: s.rough,
    clearcoat: s.clearcoat ?? 0, clearcoatRoughness: 0.05, envMapIntensity: 1.1, side: THREE.DoubleSide,
  });
  if (s.transmission) { m.transmission = s.transmission; m.thickness = 0.04; m.ior = 1.5; m.attenuationColor = new THREE.Color(s.color); m.attenuationDistance = 0.08; }
  return m;
}

function swordModel(spec: SwordSpec) {
  const mesh = buildSwordMesh(spec, "preview");
  const look = lookOf(spec);
  const { albedo, glow } = paintBlade(spec, look);
  const group = new THREE.Group();
  for (const p of mesh.parts) {
    let mat: THREE.MeshPhysicalMaterial;
    if (p.part === "blade") {
      mat = physical(look.blade);
      mat.color = new THREE.Color(0xffffff);
      const map = new THREE.CanvasTexture(albedo);
      map.colorSpace = THREE.SRGBColorSpace;
      map.anisotropy = 4;
      mat.map = map;
      if (look.glowLevel > 0) {
        const em = new THREE.CanvasTexture(glow);
        em.colorSpace = THREE.SRGBColorSpace;
        mat.emissiveMap = em;
        mat.emissive = new THREE.Color(0xffffff);
        mat.emissiveIntensity = look.glowLevel;
      }
    } else if (p.part === "gem") {
      mat = physical(look.gem);
      mat.emissive = new THREE.Color(look.gem.color);
      mat.emissiveIntensity = look.gem.emissive ?? 0;
    } else if (p.part === "grip") mat = physical(look.grip);
    else mat = physical(look.guard);
    group.add(new THREE.Mesh(partGeometry(p), mat));
  }
  fit(group, mesh.minY, mesh.maxY);
  return group;
}

function customMesh(m: CustomModel, onLoad: () => void) {
  const tex = new THREE.TextureLoader().load(m.texture, onLoad);
  tex.colorSpace = THREE.SRGBColorSpace;
  tex.flipY = false;
  const mat = new THREE.MeshStandardMaterial({ map: tex, metalness: 0.35, roughness: 0.45, side: THREE.DoubleSide });
  const group = new THREE.Group();
  group.add(new THREE.Mesh(partGeometry(m), mat));
  let lo = Infinity, hi = -Infinity;
  for (let i = 1; i < m.pos.length; i += 3) { lo = Math.min(lo, m.pos[i]); hi = Math.max(hi, m.pos[i]); }
  fit(group, lo, hi);
  return group;
}

/** Same pose as in the hand: 45° tilt, centred, fits the view. */
function fit(group: THREE.Group, minY: number, maxY: number) {
  const inner = new THREE.Group();
  while (group.children.length) inner.add(group.children[0]);
  const H = maxY - minY || 1;
  inner.position.y = -(minY + maxY) / 2;
  const tilt = new THREE.Group();
  tilt.add(inner);
  tilt.scale.setScalar(2.15 / H);
  tilt.rotation.z = -Math.PI / 4;
  group.add(tilt);
}

// ---------------- sky ----------------
// The sky is built from the same geometry as the game mod (skyMath.ts ↔ SkyMath.java) and lit for the
// chosen time of day exactly like in the game: dome brightness, when milky way/aurora show, star
// brightness, and vanilla's sun and moon (size, path east → overhead → west).
const SKY_VERT = `varying vec3 vDir; void main(){ vDir = normalize(position); gl_Position = projectionMatrix * modelViewMatrix * vec4(position,1.0); }`;
const DOME_FRAG = `
varying vec3 vDir;
uniform vec3 zen; uniform vec3 mid; uniform vec3 hor; uniform vec3 fogc; uniform float dim;
// same gradient as the game mod (SkyDome.java)
vec3 gradient(float e){
  if (e < 0.0) return mix(hor, fogc, smoothstep(0.0, 0.25, -e));
  vec3 c = mix(hor, mid, smoothstep(0.0, 0.28, e));
  c = mix(c, zen, pow(smoothstep(0.22, 1.0, e), 0.85));
  return c + hor * 0.10 * exp(-e * 18.0);
}
void main(){ vec3 c = gradient(normalize(vDir).y) * dim; gl_FragColor = vec4(c, 1.0);
  #include <colorspace_fragment>
}`;
// vanilla draws 1500 tiny stars that turn with the sky; same density here, brightness like the mod sets it
const STAR_FRAG = `
varying vec3 vDir;
uniform mat3 toStar; uniform float bright;
float hash(vec3 p){ p = fract(p*0.3183099+.1); p*=17.0; return fract(p.x*p.y*p.z*(p.x+p.y+p.z)); }
void main(){
  vec3 d = toStar * normalize(vDir);
  vec3 g = floor(d * 260.0);
  float s = step(1.0 - 0.0018, hash(g)) * (0.6 + 0.4 * hash(g + 7.0));
  gl_FragColor = vec4(vec3(s * bright), 1.0);
}`;
// vertex-colored meshes (aurora, planets, milky way, nebulae, photo dome): sRGB colors as in the game, alpha blended
const MESH_VERT = `attribute vec4 rgba; varying vec4 vc; void main(){ vc = rgba; gl_Position = projectionMatrix * modelViewMatrix * vec4(position,1.0); }`;
const MESH_FRAG = `varying vec4 vc; uniform vec4 modc; void main(){ gl_FragColor = vc * modc; }`;

/** Times of day the preview can show (Minecraft ticks). */
export const SKY_TIMES = { morning: 1000, noon: 6000, evening: 12000, night: 18000 } as const;
export type SkyTime = keyof typeof SKY_TIMES;

function meshObject(m: SkyMesh, mod: [number, number, number, number], order: number, rotate?: number, additive = false) {
  const g = new THREE.BufferGeometry();
  const pos = new Float32Array(m.pos);
  if (rotate !== undefined) for (let i = 0; i < pos.length; i += 3) { const w = starToWorld([pos[i], pos[i + 1], pos[i + 2]], rotate); pos.set(w, i); }
  g.setAttribute("position", new THREE.BufferAttribute(pos, 3));
  const c = new Uint8Array(m.a.length * 4);
  m.rgb.forEach((v, i) => { c[i * 4] = (v >> 16) & 255; c[i * 4 + 1] = (v >> 8) & 255; c[i * 4 + 2] = v & 255; c[i * 4 + 3] = Math.round(m.a[i] * 255); });
  g.setAttribute("rgba", new THREE.BufferAttribute(c, 4, true));
  const mat = new THREE.ShaderMaterial({
    vertexShader: MESH_VERT, fragmentShader: MESH_FRAG, uniforms: { modc: { value: new THREE.Vector4(...mod) } },
    transparent: true, depthWrite: false, depthTest: false, side: THREE.DoubleSide,
    blending: additive ? THREE.AdditiveBlending : THREE.NormalBlending,
  });
  const o = new THREE.Mesh(g, mat);
  o.renderOrder = order;
  o.frustumCulled = false;
  return o;
}

/** Own sun and moon pictures (not Mojang's), drawn like vanilla: additive square quads. */
function bodyTexture(kind: "sun" | "moon") {
  const c = document.createElement("canvas");
  c.width = c.height = 32;
  const x = c.getContext("2d")!;
  if (kind === "sun") {
    for (let r = 16; r > 0; r--) { const k = Math.pow(1 - r / 16, 2); x.fillStyle = `rgba(255,${230 + 20 * k | 0},${150 + 90 * k | 0},${0.22 * k})`; x.fillRect(16 - r, 16 - r, r * 2, r * 2); }
    x.fillStyle = "#fffbe8"; x.fillRect(9, 9, 14, 14);
  } else {
    x.fillStyle = "#d9dde6"; x.fillRect(10, 10, 12, 12);
    x.fillStyle = "#b4b9c6"; x.fillRect(12, 13, 3, 3); x.fillRect(17, 17, 3, 2); x.fillRect(18, 11, 2, 2);
  }
  const t = new THREE.CanvasTexture(c);
  t.colorSpace = THREE.SRGBColorSpace;
  return t;
}
function bodyQuad(kind: "sun" | "moon", angle: number, order: number) {
  const h = kind === "sun" ? SUN_HALF : MOON_HALF, y = kind === "sun" ? SKY_R : -SKY_R;
  const corners = [[-h, -h], [h, -h], [h, h], [-h, h]].map(([a, b]) => starToWorld([a, y, b], angle));
  const g = new THREE.BufferGeometry();
  g.setAttribute("position", new THREE.Float32BufferAttribute(corners.flat(), 3));
  g.setAttribute("uv", new THREE.Float32BufferAttribute([0, 0, 1, 0, 1, 1, 0, 1], 2));
  g.setIndex([0, 1, 2, 0, 2, 3]);
  const m = new THREE.Mesh(g, new THREE.MeshBasicMaterial({ map: bodyTexture(kind), transparent: true, blending: THREE.AdditiveBlending, depthWrite: false, depthTest: false, side: THREE.DoubleSide }));
  m.renderOrder = order;
  m.frustumCulled = false;
  return m;
}

/** Seconds the moving patterns have run so far (they go on where they stopped). */
let skyClock = 40;

function skyMesh(spec: SkySpec, timeOfDay: number) {
  const g = new THREE.Group();
  const p = skyPalette(spec), game = skyForGame(spec);
  const lin = (hex: string) => new THREE.Color(hex);
  const int = (hex: string) => parseInt(hex.slice(1), 16);
  const angle = skyAngle(timeOfDay);
  // the same factors as SkyDome.render() in the mod (clear weather)
  const day = p.dark ? 1 : daylight(timeOfDay);
  const dim = p.dark ? 1 : 0.08 + 0.92 * day;
  const night = p.dark ? 1 : clamp01((1 - day) * 1.4);
  const sphere = () => new THREE.SphereGeometry(SKY_R, 64, 40);

  if (spec.photo) {
    g.add(meshObject(photoDomeMesh(photoPixels(spec.photo), int(p.fog)), [dim, dim, dim, 1], 0));
  } else {
    const dome = new THREE.Mesh(sphere(), new THREE.ShaderMaterial({
      side: THREE.BackSide, depthWrite: false, vertexShader: SKY_VERT, fragmentShader: DOME_FRAG,
      uniforms: { zen: { value: lin(p.zenith) }, mid: { value: lin(p.mid) }, hor: { value: lin(p.horizon) }, fogc: { value: lin(p.fog) }, dim: { value: dim } },
    }));
    dome.renderOrder = 0;
    g.add(dome);
  }
  // the moving patterns: the same shader as in the game (sky_patterns.glsl), colors as they are (sRGB)
  (spec.layers ?? []).forEach((l, i) => {
    const raw = (hex: string) => new THREE.Vector3(...[1, 3, 5].map((k) => parseInt(hex.slice(k, k + 2), 16) / 255));
    const m = new THREE.Mesh(sphere(), new THREE.ShaderMaterial({
      side: THREE.BackSide, depthWrite: false, depthTest: false, transparent: true, vertexShader: PATTERN_VERT, fragmentShader: PATTERN_FRAG,
      uniforms: { kind: { value: PATTERNS.indexOf(l.type) }, time: { value: skyClock * l.speed }, pace: { value: l.speed }, dens: { value: l.scale }, strength: { value: l.strength }, colA: { value: raw(l.color) }, colB: { value: raw(l.color2) } },
    }));
    m.renderOrder = 0.2 + i * 0.1;
    g.add(m);
  });
  const [ha, hb] = auroraHex(spec), accentA = int(ha), accentB = int(hb);
  // light-emitting layers add up (additive, like the mod); the dust lane darkens
  if (spec.nebula && night > 0.01) g.add(meshObject(nebulaMesh(accentA, accentB), [1, 1, 1, night], 1, angle, true));
  if (spec.milkyway && night > 0.01) {
    g.add(meshObject(milkyWayMesh(), [1, 1, 1, night], 2, angle, true));
    g.add(meshObject(milkyDustMesh(), [1, 1, 1, night], 2.5, angle));
  }
  if ((spec.milkyway || game.stars >= 1) && night > 0.01) g.add(meshObject(starFieldMesh(), [1, 1, 1, night], 2.7, angle, true));
  if (spec.planets) g.add(meshObject(planetsMesh(), [1, 1, 1, p.dark ? 1 : 0.55 + 0.45 * night], 3));
  if (spec.figure) {
    const f = spec.figure, k = p.dark ? 1 : 0.55 + 0.45 * day, m = figureMesh(f.w, f.h, figurePixels(f), f.size);
    for (let i = 0; i < f.copies; i++) {
      const o = meshObject(m, [k, k, k, 1], 3.05);
      o.rotation.y = (-2 * Math.PI * i) / f.copies;
      g.add(o);
    }
  }
  if (spec.objects?.length) {
    // same layers and order as SkyDome in the mod: added light, the black hole's shadow, added light
    const L = objectsMesh(skyObjs(spec)), vis = p.dark ? 1 : 0.55 + 0.45 * night;
    g.add(meshObject(L.back, [1, 1, 1, vis], 3.1, undefined, true));
    g.add(meshObject(L.body, [1, 1, 1, vis], 3.2));
    g.add(meshObject(L.front, [1, 1, 1, vis], 3.3, undefined, true));
  }
  const auroraStrength = game.aurora * Math.max(night, p.dark ? 1 : 0);
  if (auroraStrength > 0.01) g.add(meshObject(auroraMesh(accentA, accentB, 0, spec.auroraFlow === "across"), [1, 1, 1, Math.min(1, auroraStrength)], 4, undefined, true));
  if (spec.sun) g.add(bodyQuad("sun", angle, 2.8));
  if (spec.moon) g.add(bodyQuad("moon", angle, 2.85));
  const vb = vanillaStarBrightness(angle), base = p.dark ? Math.max(vb, 0.5) : vb;
  const starB = game.stars <= 0 ? 0 : Math.min(1, base * (0.4 + 1.2 * game.stars));
  if (starB > 0.005) {
    const stars = new THREE.Mesh(new THREE.SphereGeometry(SKY_R * 0.99, 64, 40), new THREE.ShaderMaterial({
      side: THREE.BackSide, depthWrite: false, depthTest: false, transparent: true, blending: THREE.AdditiveBlending,
      vertexShader: SKY_VERT, fragmentShader: STAR_FRAG,
      uniforms: { toStar: { value: new THREE.Matrix3().fromArray(worldToStarMatrix(angle)).transpose() }, bright: { value: starB } },
    }));
    stars.renderOrder = 2.9; // like the mod: vanilla stars, sun and moon before planets, objects and aurora
    g.add(stars);
  }

  const ground = new THREE.Mesh(
    new THREE.CircleGeometry(90, 48),
    // transparent only so it is sorted with the sky layers by renderOrder and covers stars below the horizon
    new THREE.MeshBasicMaterial({ color: new THREE.Color(p.dark ? "#1d2a1a" : "#5f8f3a").lerp(lin(p.fog), 0.35).multiplyScalar(0.35 + 0.65 * dim), transparent: true, depthTest: false }),
  );
  ground.rotation.x = -Math.PI / 2;
  ground.position.y = -6;
  ground.renderOrder = 9;
  g.add(ground);
  if (spec.clouds) {
    // soft, flat cloud banks far away (a hint of Minecraft's cloud layer, not blocks in your face)
    const c = document.createElement("canvas");
    c.width = c.height = 128;
    const x = c.getContext("2d")!;
    let s = 11;
    const r = () => ((s = (s * 16807) % 2147483647) / 2147483647);
    for (let k = 0; k < 9; k++) {
      const cx = 30 + r() * 68, cy = 40 + r() * 48, rad = 18 + r() * 24;
      const gr = x.createRadialGradient(cx, cy, 0, cx, cy, rad);
      gr.addColorStop(0, "rgba(255,255,255,0.55)"); gr.addColorStop(1, "rgba(255,255,255,0)");
      x.fillStyle = gr; x.fillRect(0, 0, 128, 128);
    }
    const tex = new THREE.CanvasTexture(c);
    const cm = new THREE.MeshBasicMaterial({ map: tex, color: new THREE.Color("#ffffff").lerp(lin(p.horizon), 0.35).multiplyScalar(p.dark ? 0.28 : 0.25 + 0.75 * dim), transparent: true, opacity: p.dark ? 0.35 : 0.8, depthWrite: false, side: THREE.DoubleSide });
    for (let i = 0; i < 26; i++) {
      const w = 22 + r() * 30;
      const cloud = new THREE.Mesh(new THREE.PlaneGeometry(w, w * (0.45 + r() * 0.3)), cm);
      const a = r() * Math.PI * 2, dd = 45 + r() * 45;
      cloud.rotation.x = -Math.PI / 2;
      cloud.rotation.z = r() * Math.PI;
      cloud.position.set(Math.cos(a) * dd, 26 + r() * 4, Math.sin(a) * dd);
      cloud.renderOrder = 8;
      g.add(cloud);
    }
  }
  return g;
}
const clamp01 = (x: number) => Math.max(0, Math.min(1, x));
