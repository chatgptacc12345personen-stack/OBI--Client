// Title screen picture for the game: the chosen OBI world (Amethyst, Dunes, Alpine, Golden Hour, Ocean,
// Obsidian) as a cinematic background, plus your skin as a small moving scene that fits the world:
// on water you row in with a boat, under water you swim in, on land you walk in.
// Rendered once before a game start (no loop): the picture and a sprite sheet of the motion. The mod
// moves the sprite along its path behind the title screen buttons.
import * as THREE from "three";
import { box } from "./SkinPreview3D";
import { skinLayout } from "./skin";

const W = 1280, H = 720;
const FRAME = 256, FRAMES = 8;

export type ActorKind = "boat" | "swim" | "walk";
/** Where the scene plays in each world (fractions of the picture): start and end of the path, size, height of the anchor in the frame. */
const STAGE: Record<string, { kind: ActorKind; from: [number, number]; to: [number, number]; size: number }> = {
  Amethyst: { kind: "walk", from: [1.12, 0.9], to: [0.76, 0.9], size: 0.34 },
  Dunes: { kind: "boat", from: [1.18, 0.83], to: [0.74, 0.83], size: 0.3 },
  Alpine: { kind: "boat", from: [1.18, 0.88], to: [0.74, 0.88], size: 0.3 },
  "Golden Hour": { kind: "boat", from: [1.18, 0.84], to: [0.74, 0.84], size: 0.3 },
  Ocean: { kind: "swim", from: [1.18, 0.56], to: [0.74, 0.5], size: 0.32 },
  Obsidian: { kind: "walk", from: [1.12, 0.94], to: [0.78, 0.94], size: 0.34 },
};
/** Height of the anchor (waterline, feet, body centre) in the frame, from the top. Must match ObiTitle.java. */
export const ANCHOR: Record<ActorKind, number> = { boat: 0.72, swim: 0.55, walk: 0.92 };

function load(src: string): Promise<HTMLImageElement> {
  return new Promise((ok, bad) => { const i = new Image(); i.onload = () => ok(i); i.onerror = bad; i.src = src; });
}

/** 64×64 skin pixels; old 64×32 skins get their left arm and leg mirrored from the right side. */
export function skinPixels(img: HTMLImageElement): Uint8Array {
  const c = document.createElement("canvas"); c.width = 64; c.height = 64;
  const x = c.getContext("2d")!;
  x.drawImage(img, 0, 0);
  if (img.height === 32) { x.drawImage(img, 0, 16, 16, 16, 16, 48, 16, 16); x.drawImage(img, 40, 16, 16, 16, 32, 48, 16, 16); }
  return new Uint8Array(x.getImageData(0, 0, 64, 64).data.buffer);
}
/** Slim (3-pixel arms) skins leave the outer arm column empty. */
export const looksSlim = (px: Uint8Array) => px[(20 * 64 + 54) * 4 + 3] === 0 && px[(31 * 64 + 54) * 4 + 3] === 0;

export type Parts = Record<"head" | "body" | "rarm" | "larm" | "rleg" | "lleg", THREE.Group>;
/** A Minecraft player with joints (pivots) at shoulders, hips and neck; feet at y = 0. */
export function player(tex: THREE.Texture, slim: boolean): { root: THREE.Group; p: Parts } {
  const root = new THREE.Group();
  const inner = new THREE.MeshLambertMaterial({ map: tex });
  const outer = new THREE.MeshLambertMaterial({ map: tex, transparent: true, alphaTest: 0.05, side: THREE.DoubleSide });
  const a = slim ? 3 : 4;
  const joint: Record<keyof Parts, [number[], number[]]> = {
    head: [[0, 24, 0], [0, 4, 0]], body: [[0, 24, 0], [0, -6, 0]],
    rarm: [[-(4 + a / 2), 22, 0], [0, -4, 0]], larm: [[4 + a / 2, 22, 0], [0, -4, 0]],
    rleg: [[-2, 12, 0], [0, -6, 0]], lleg: [[2, 12, 0], [0, -6, 0]],
  };
  const of: Record<string, keyof Parts> = { hat: "head", jacket: "body", rsleeve: "rarm", lsleeve: "larm", rpants: "rleg", lpants: "lleg" };
  const p = {} as Parts;
  for (const [name, [pos]] of Object.entries(joint) as [keyof Parts, [number[], number[]]][]) {
    const g = new THREE.Group(); g.position.set(pos[0], pos[1], pos[2]); root.add(g); p[name] = g;
  }
  for (const [part, ...geo] of skinLayout(slim)) {
    const base = (of[part] ?? part) as keyof Parts, isOuter = base !== part;
    const m = box(geo as unknown as [number, number, number, number, number, number], isOuter ? (part === "hat" ? 0.5 : 0.25) : 0, isOuter ? outer : inner);
    const o = joint[base][1]; m.position.set(o[0], o[1], o[2]);
    p[base].add(m);
  }
  return { root, p };
}

function planks(a: string, b: string, seed: number): THREE.MeshLambertMaterial {
  const c = document.createElement("canvas"); c.width = 16; c.height = 16;
  const x = c.getContext("2d")!;
  let r = seed;
  const rnd = () => ((r = (r * 16807) % 2147483647) / 2147483647);
  for (let j = 0; j < 16; j++) for (let i = 0; i < 16; i++) { x.fillStyle = rnd() > 0.8 ? b : a; x.fillRect(i, j, 1, 1); }
  x.fillStyle = "rgba(0,0,0,0.25)";
  for (const j of [3, 7, 11, 15]) x.fillRect(0, j, 16, 1);
  const tex = new THREE.CanvasTexture(c); tex.magFilter = THREE.NearestFilter; tex.minFilter = THREE.NearestFilter; tex.colorSpace = THREE.SRGBColorSpace;
  tex.wrapS = tex.wrapT = THREE.RepeatWrapping;
  return new THREE.MeshLambertMaterial({ map: tex });
}
const block = (w: number, h: number, d: number, mat: THREE.Material, x: number, y: number, z: number) => {
  const m = new THREE.Mesh(new THREE.BoxGeometry(w, h, d), mat); m.position.set(x, y, z); return m;
};

/** Oak boat along X (bow at -X), floor at y = 0; and the two oars with their pivots. */
function boat(): { g: THREE.Group; oars: THREE.Group[] } {
  const g = new THREE.Group(), wood = planks("#8a6a3e", "#a07c4a", 11), dark = planks("#6b5030", "#7d5e38", 5);
  g.add(block(28, 3, 16, dark, 0, -1.5, 0));
  g.add(block(28, 6, 2, wood, 0, 2, 7), block(28, 6, 2, wood, 0, 2, -7));
  g.add(block(2, 6, 12, wood, -13, 2, 0), block(2, 6, 12, wood, 13, 2, 0));
  const oars: THREE.Group[] = [];
  for (const side of [1, -1]) {
    const pivot = new THREE.Group(); pivot.position.set(-2, 5, side * 8);
    const shaft = block(1, 1, 20, wood, 0, 0, side * 6); const blade = block(1, 5, 3, dark, 0, -1.5, side * 15.5);
    const arm = new THREE.Group(); arm.add(shaft, blade); pivot.add(arm); g.add(pivot); oars.push(arm);
  }
  return { g, oars };
}

/** Pose of frame i (0..FRAMES-1) for each kind; one full cycle per FRAMES frames. */
function pose(kind: ActorKind, p: Parts, oars: THREE.Group[], i: number, actor: THREE.Group) {
  const ph = (i / FRAMES) * Math.PI * 2, s = Math.sin(ph), c = Math.cos(ph);
  for (const k of Object.keys(p) as (keyof Parts)[]) p[k].rotation.set(0, 0, 0);
  if (kind === "boat") {
    // sitting, legs forward, pulling the oars: arms go back and forth, body leans with them
    p.rleg.rotation.set(-1.45, 0.12, 0); p.lleg.rotation.set(-1.45, -0.12, 0);
    p.body.rotation.x = 0.12 * s;
    p.rarm.rotation.set(-1.1 + 0.55 * s, 0, -0.25); p.larm.rotation.set(-1.1 + 0.55 * s, 0, 0.25);
    p.head.rotation.set(0.05, -0.25, 0);
    // oars sweep fore/aft (around Y) and dip into the water on the pull (around X)
    oars.forEach((o, k) => { const side = k === 0 ? 1 : -1; o.rotation.set(side * (0.2 + 0.25 * c), 0.55 * s, 0); });
  } else if (kind === "swim") {
    // crawl: body flat, arms circle in turns, legs flutter
    p.rarm.rotation.x = -ph; p.larm.rotation.x = -ph - Math.PI;
    p.rleg.rotation.x = 0.35 * s; p.lleg.rotation.x = -0.35 * s;
    p.head.rotation.x = -0.9; actor.rotation.z = 0.06 * s;
  } else {
    // walk
    p.rleg.rotation.x = 0.7 * s; p.lleg.rotation.x = -0.7 * s;
    p.rarm.rotation.x = -0.6 * s; p.larm.rotation.x = 0.6 * s;
    p.head.rotation.set(0, -0.2, 0); actor.position.y = Math.abs(c) * 0.8;
  }
}

/** Sprite sheet (FRAMES frames side by side) of your skin moving the way the world asks for. */
async function actorSheet(skin: string, slim: boolean | null, accent: string, kind: ActorKind): Promise<Uint8Array> {
  const img = await load(skin);
  const px = skinPixels(img);
  const tex = new THREE.DataTexture(px, 64, 64, THREE.RGBAFormat);
  tex.magFilter = THREE.NearestFilter; tex.minFilter = THREE.NearestFilter; tex.colorSpace = THREE.SRGBColorSpace; tex.flipY = true; tex.needsUpdate = true;
  const r = new THREE.WebGLRenderer({ antialias: true, alpha: true, preserveDrawingBuffer: true });
  r.setSize(FRAME, FRAME, false); r.outputColorSpace = THREE.SRGBColorSpace; r.setClearColor(0x000000, 0);
  const scene = new THREE.Scene();
  scene.add(new THREE.HemisphereLight(new THREE.Color(accent), 0x1a1424, 2.0));
  const key = new THREE.DirectionalLight(0xfff1dc, 1.9); key.position.set(-3, 4, 3); scene.add(key);
  const rim = new THREE.DirectionalLight(new THREE.Color(accent), 1.4); rim.position.set(4, 2, -4); scene.add(rim);

  const { root, p } = player(tex, slim ?? looksSlim(px));
  const all = new THREE.Group(), actor = new THREE.Group();
  actor.add(root); all.add(actor);
  let oars: THREE.Group[] = [];
  // anchor point in the model: waterline of the boat, body centre when swimming, feet when walking
  let anchor = new THREE.Vector3(0, 0, 0), view = 40;
  if (kind === "boat") {
    const b = boat(); all.add(b.g); oars = b.oars;
    root.rotation.y = Math.PI / 2; root.position.set(2, -12 + 1, 0); // seated on the boat floor, looking to the bow
    anchor = new THREE.Vector3(0, 0.5, 0); view = 44;
  } else if (kind === "swim") {
    root.rotation.set(Math.PI / 2 - 0.15, 0, 0); root.position.set(0, 0, 0);
    actor.rotation.y = -Math.PI / 2; anchor = new THREE.Vector3(0, 0, 18); view = 44;
  } else {
    root.rotation.y = Math.PI / 2; view = 40;
  }
  // facing left (bow / face towards -X), turned a little towards the camera
  all.rotation.y = -0.55;
  scene.add(all);
  const h = view / 2;
  const cam = new THREE.OrthographicCamera(-h, h, h, -h, 1, 500);
  cam.position.set(0, 40, 120); cam.lookAt(0, 0, 0); cam.updateMatrixWorld();
  // move the scene so the anchor lands in the middle, at ANCHOR[kind] from the top
  all.updateMatrixWorld(true);
  const ndc = actor.localToWorld(anchor.clone()).project(cam);
  const up = new THREE.Vector3(0, 1, 0).applyQuaternion(cam.quaternion), right = new THREE.Vector3(1, 0, 0).applyQuaternion(cam.quaternion);
  all.position.addScaledVector(up, (1 - 2 * ANCHOR[kind] - ndc.y) * h).addScaledVector(right, -ndc.x * h);

  const sheet = document.createElement("canvas"); sheet.width = FRAME * FRAMES; sheet.height = FRAME;
  const sx = sheet.getContext("2d")!;
  for (let i = 0; i < FRAMES; i++) {
    actor.position.y = 0; actor.rotation.z = 0;
    pose(kind, p, oars, i, actor);
    r.render(scene, cam);
    sx.drawImage(r.domElement, i * FRAME, 0);
  }
  r.dispose(); tex.dispose();
  const blob = await new Promise<Blob | null>((ok) => sheet.toBlob(ok, "image/png"));
  if (!blob) throw new Error("actor");
  return new Uint8Array(await blob.arrayBuffer());
}

export interface TitleArt { png: Uint8Array; actor: { png: Uint8Array; meta: Record<string, unknown> } | null }

/** PNG of the title picture plus the moving player (null without a skin). slim = null: read it from the skin. */
export async function makeTitleArt(sceneSrc: string, accent: string, skin: string | null, slim: boolean | null = null, world = ""): Promise<TitleArt> {
  const out = document.createElement("canvas"); out.width = W; out.height = H;
  const x = out.getContext("2d")!;
  const bg = await load(sceneSrc);
  const k = Math.max(W / bg.width, H / bg.height);
  x.drawImage(bg, (W - bg.width * k) / 2, (H - bg.height * k) / 2, bg.width * k, bg.height * k);
  // cinematic grade: darker edges, a calm panel on the left for the OBI buttons
  const v = x.createRadialGradient(W / 2, H / 2, H * 0.3, W / 2, H / 2, W * 0.75);
  v.addColorStop(0, "rgba(0,0,0,0)"); v.addColorStop(1, "rgba(0,0,0,0.5)");
  x.fillStyle = v; x.fillRect(0, 0, W, H);
  const band = x.createLinearGradient(0, 0, W * 0.5, 0);
  band.addColorStop(0, "rgba(8,6,14,0.55)"); band.addColorStop(1, "rgba(8,6,14,0)");
  x.fillStyle = band; x.fillRect(0, 0, W, H);
  const blob = await new Promise<Blob | null>((ok) => out.toBlob(ok, "image/png"));
  if (!blob) throw new Error("title art");
  const png = new Uint8Array(await blob.arrayBuffer());
  let actor: TitleArt["actor"] = null;
  if (skin) {
    const st = STAGE[world] ?? STAGE.Obsidian;
    try {
      actor = {
        png: await actorSheet(skin, slim, accent, st.kind),
        meta: { frames: FRAMES, frameMs: st.kind === "walk" ? 110 : 140, from: st.from, to: st.to, size: st.size, enterMs: st.kind === "walk" ? 4200 : 6000, kind: st.kind, reflect: st.kind === "boat" },
      };
    } catch { /* the world picture alone */ }
  }
  return { png, actor };
}
