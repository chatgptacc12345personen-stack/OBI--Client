// Your skin inside the OBI world film: after the camera has come to rest, your player does something that
// fits the place (fishes and climbs up to the oasis hut, lies down on a bed, sits by the lava, ...).
// Rendered once before a game start with the skin you wear: one sprite sheet (rows of poses, seen from the
// angle and in the light of that scene) plus a timeline that says where in the picture each part plays.
// The mod (ObiScene.java) plays the timeline on top of the film. Positions are pixels of the 1280x720 film.
import * as THREE from "three";
import { looksSlim, player, skinPixels, type Parts } from "./titleArt";

export const CELL = 256;
/** World units (1 block = 16) the cell shows from top to bottom; the player is 32 tall. */
const VIEW = 56;
/** Where the anchor (the ground under the player) sits in a cell, from the top. */
export const ANCHOR_Y = 0.84;
const FILM_W = 1280, FILM_H = 720;

export type Anim = "walk" | "climb" | "stand" | "sit" | "sitIdle" | "lie" | "lieIdle" | "cast" | "wait" | "reel" | "stow" | "swim" | "craft";
const LOOPS: Anim[] = ["walk", "climb", "stand", "sitIdle", "lieIdle", "wait", "swim", "craft"];
const ROD: Anim[] = ["cast", "wait", "reel", "stow"];

/** One step of the scene: an animation from one spot to another (pixels of the film) in dur ms. */
export interface Step {
  anim: Anim;
  /** where the player faces, degrees: 0 = towards the camera, 90 = to the right, 180 = away, -90 = to the left */
  yaw: number;
  dur: number;
  from: [number, number];
  to?: [number, number];
  /** player height (2 blocks) in film pixels at from / to */
  size: number | [number, number];
  frames?: number;
  frameMs?: number;
  /** draw the scene's foreground over the player (he is behind something) */
  behind?: boolean;
  shadow?: boolean;
  /** fade in (ms) at the start, e.g. coming out of a teleport */
  fadeIn?: number;
  fadeOut?: number;
  /** extras drawn by the mod: purple teleport sparks, fishing line to the bobber (film pixels), lava light flicker */
  fx?: "teleport" | "bobber" | "flicker" | "underwater";
  bobber?: [number, number];
}

export interface Light { sky: string; ground: string; hemi: number; key: string; keyI: number; keyDir: [number, number, number]; rim: string; rimI: number; rimDir: [number, number, number] }
export interface WorldScene {
  /** camera looks down by this many degrees at the player (matches the film's camera) */
  pitch: number;
  light: Light;
  /** canvas filter that makes the player look like he was filmed with the scene (softness, colour) */
  grade: string;
  /** colour multiplied over the player (scene tint), and its strength 0..1 */
  tint: [string, number];
  /** shadow on the ground: offset in player heights (x, y) and darkness */
  shadow: [number, number, number];
  /** milliseconds after the camera has stopped before he appears */
  delay: number;
  steps: Step[];
  /** areas of the still picture that stand in front of him (polygons in film pixels) */
  front?: [number, number][][];
  /** the player follows the stand-in of the recording frame by frame (tracks/<world>.json), then stands facing standYaw */
  tracked?: boolean;
  standYaw?: number;
}

/** Where the green stand-in player was in every film frame (scripts/green-films.mjs): [x, y, height, dir, phase]. */
interface Track { world: string; fps: number; rest: number; track: ([number, number, number, number, number] | null)[] }
const TRACKS: Record<string, Track> = Object.fromEntries(
  Object.values(import.meta.glob("./tracks/*.json", { eager: true, import: "default" }) as Record<string, Track>).map((t) => [t.world, t]),
);
/** When the camera of each world film has come to rest and the player stands (ms). */
export const REST_MS: Record<string, number> = Object.fromEntries(Object.values(TRACKS).map((t) => [t.world, Math.round((t.rest * 1000) / t.fps)]));

// the recordings are plain Minecraft light: bright from above, sides a little darker
const PLAIN: Light = { sky: "#ffffff", ground: "#9a9a9a", hemi: 1.9, key: "#ffffff", keyI: 1.1, keyDir: [-1.5, 5, 2.5], rim: "#ffffff", rimI: 0.35, rimDir: [3, 2, -4] };
const tracked = (pitch: number, standYaw: number, light: Partial<Light> = {}, tint: [string, number] = ["#ffffff", 0], grade = "blur(0.35px)"): WorldScene =>
  ({ pitch, light: { ...PLAIN, ...light }, grade, tint, shadow: [0, 0, 0], delay: 0, steps: [], tracked: true, standYaw });

/** Every world: your player walks the path of the stand-in from the recording and stands at its end. */
export const SCENES: Record<string, WorldScene> = {
  Dunes: tracked(28, -25),
  Alpine: tracked(26, -20, { sky: "#eef2ff" }),
  "Golden Hour": tracked(14, 0, { key: "#fff1dc" }, ["#ffe9c8", 0.08]),
  Ocean: tracked(40, 15, { sky: "#bfe6f2", hemi: 1.5 }, ["#a9dbe8", 0.18], "blur(0.5px)"),
  Obsidian: tracked(10, 20, { hemi: 1.2, key: "#ffb070", keyI: 1.6, keyDir: [5, 2, 1] }, ["#ffd2a8", 0.12]),
  Amethyst: tracked(24, 0, { sky: "#f0dcff", hemi: 1.6 }, ["#e6ccff", 0.14]),
};

const ease = (x: number) => { x = Math.min(1, Math.max(0, x)); return x < 0.5 ? 2 * x * x : 1 - Math.pow(-2 * x + 2, 2) / 2; };

/** Fishing rod in the right hand (child of the arm), tip marker for the line. */
function rod(): { g: THREE.Group; tip: THREE.Object3D } {
  const g = new THREE.Group();
  const wood = new THREE.MeshLambertMaterial({ color: 0x6b4a2b });
  const stick = new THREE.Mesh(new THREE.BoxGeometry(0.9, 0.9, 20), wood);
  stick.position.set(0, 0, 9);
  const reel = new THREE.Mesh(new THREE.BoxGeometry(1.6, 1.6, 1.6), new THREE.MeshLambertMaterial({ color: 0x9a9a9a }));
  reel.position.set(0, -0.8, 2);
  g.add(stick, reel);
  const tip = new THREE.Object3D(); tip.position.set(0, 0, 19); g.add(tip);
  // held in the fist at the end of the arm, sticking out forward (across the arm)
  g.position.set(0, -10.5, 0.5); g.rotation.x = 0.15;
  return { g, tip };
}

/** Pose for animation a at k (0..1 through the row) in the player's own frame (+Z = forward). */
function pose(a: Anim, k: number, p: Parts, root: THREE.Group, rodG: THREE.Group) {
  for (const key of Object.keys(p) as (keyof Parts)[]) p[key].rotation.set(0, 0, 0);
  root.position.set(0, 0, 0); root.rotation.set(0, 0, 0);
  rodG.visible = ROD.includes(a);
  rodG.scale.setScalar(1);
  const ph = k * Math.PI * 2, s = Math.sin(ph), c = Math.cos(ph);
  const sitPose = (e: number) => {
    p.rleg.rotation.set(-1.45 * e, 0.08 * e, 0); p.lleg.rotation.set(-1.45 * e, -0.08 * e, 0);
    root.position.set(0, 4 * e, -4 * e);
    p.rarm.rotation.x = -0.45 * e; p.larm.rotation.x = -0.45 * e;
  };
  switch (a) {
    case "walk":
    case "climb": {
      const sw = a === "climb" ? 0.85 : 0.7;
      p.rleg.rotation.x = sw * s; p.lleg.rotation.x = -sw * s;
      p.rarm.rotation.x = -0.6 * s; p.larm.rotation.x = 0.6 * s;
      root.position.y = a === "climb" ? Math.abs(s) * 2.2 : Math.abs(c) * 0.8;
      p.head.rotation.x = a === "climb" ? 0.15 : 0;
      break;
    }
    case "stand":
      p.rarm.rotation.z = 0.04 + 0.03 * s; p.larm.rotation.z = -0.04 - 0.03 * s;
      p.head.rotation.y = 0.35 * Math.sin(ph);
      break;
    case "sit": {
      const e = ease(k);
      sitPose(e);
      root.position.y += Math.sin(Math.PI * k) * 1.5; // a little hop onto the seat
      break;
    }
    case "sitIdle":
      sitPose(1);
      p.rleg.rotation.x += 0.12 * s; p.lleg.rotation.x -= 0.12 * s; // legs dangle
      p.head.rotation.y = 0.45 * Math.sin(ph * 0.5); p.head.rotation.x = 0.05 * c;
      break;
    case "lie":
    case "lieIdle": {
      const e = a === "lie" ? ease(k) : 1;
      // sits on the bed edge, then lies back with the head towards the pillow
      const up = Math.min(1, e * 2), back = Math.max(0, e * 2 - 1);
      p.rleg.rotation.x = -1.45 * up * (1 - back); p.lleg.rotation.x = -1.45 * up * (1 - back);
      root.position.set(0, 9 * up + 2 * back, 16 * back);
      root.rotation.x = -Math.PI / 2 * back;
      if (a === "lieIdle") { p.head.rotation.y = 0.25 * Math.sin(ph); p.rarm.rotation.z = 0.05 * s; }
      break;
    }
    case "cast": {
      // rod back over the shoulder, then a quick swing forward
      const back = Math.min(1, k / 0.45), fwd = Math.max(0, (k - 0.45) / 0.55);
      p.rarm.rotation.x = -0.9 - 1.9 * ease(back) + 2.0 * ease(fwd);
      p.body.rotation.y = -0.15 * ease(back) + 0.15 * ease(fwd);
      break;
    }
    case "wait":
      p.rarm.rotation.x = -0.8 + 0.04 * s;
      p.head.rotation.x = 0.12; p.larm.rotation.x = 0.05 * s;
      break;
    case "reel": {
      const e = ease(k);
      p.rarm.rotation.x = -0.8 - 1.4 * e;
      p.larm.rotation.x = -0.5 * Math.sin(Math.PI * k);
      p.body.rotation.x = -0.08 * e;
      break;
    }
    case "stow": {
      const e = ease(k);
      p.rarm.rotation.x = -2.2 * (1 - e);
      rodG.scale.setScalar(Math.max(0.001, 1 - ease((k - 0.4) / 0.6)));
      break;
    }
    case "swim":
      root.rotation.set(Math.PI / 2 - 0.15, 0, 0); root.position.y = 14;
      p.rarm.rotation.x = -ph; p.larm.rotation.x = -ph - Math.PI;
      p.rleg.rotation.x = 0.35 * s; p.lleg.rotation.x = -0.35 * s;
      p.head.rotation.x = -0.9;
      break;
    case "craft":
      p.rarm.rotation.x = -1.0 + 0.25 * Math.max(0, s); p.larm.rotation.x = -0.95 + 0.2 * Math.max(0, -s);
      p.head.rotation.x = 0.35;
      break;
  }
}

interface Row { anim: Anim; yaw: number; frames: number }
export interface SceneActor {
  png: Uint8Array;
  meta: Record<string, unknown>;
  /** the part of the still picture that stands in front of him (PNG, film size) or null */
  front: Uint8Array | null;
}

function load(src: string): Promise<HTMLImageElement> {
  return new Promise((ok, bad) => { const i = new Image(); i.onload = () => ok(i); i.onerror = bad; i.src = src; });
}
const toPng = async (c: HTMLCanvasElement) => {
  const b = await new Promise<Blob | null>((ok) => c.toBlob(ok, "image/png"));
  if (!b) throw new Error("png");
  return new Uint8Array(await b.arrayBuffer());
};

/** Renders the sprite sheet and the timeline for your skin in this world (null: world without a scene). */
export async function makeSceneActor(world: string, skin: string, slim: boolean | null, still: string | null, restMs: number): Promise<SceneActor | null> {
  const sc = SCENES[world];
  if (!sc) return null;
  const img = await load(skin);
  const px = skinPixels(img);
  const tex = new THREE.DataTexture(px, 64, 64, THREE.RGBAFormat);
  tex.magFilter = THREE.NearestFilter; tex.minFilter = THREE.NearestFilter; tex.colorSpace = THREE.SRGBColorSpace; tex.flipY = true; tex.needsUpdate = true;

  // rows: every different (animation, direction) once
  const rows: Row[] = [];
  const rowOf = (s: Step) => {
    const frames = s.frames ?? (LOOPS.includes(s.anim) ? 8 : 10);
    let i = rows.findIndex((r) => r.anim === s.anim && r.yaw === s.yaw && r.frames === frames);
    if (i < 0) { rows.push({ anim: s.anim, yaw: s.yaw, frames }); i = rows.length - 1; }
    return i;
  };
  // tracked worlds: walking in 8 directions (rows 0..7), then standing (row 8), then the end step
  const tr = sc.tracked ? TRACKS[world] : undefined;
  if (sc.tracked && !tr) return null;
  let steps0 = sc.steps;
  if (tr) {
    for (let d = 0; d < 8; d++) rows.push({ anim: "walk", yaw: d * 45, frames: 8 });
    const last = [...tr.track].reverse().find((p) => p);
    if (!last) return null;
    steps0 = [{ anim: "stand", yaw: sc.standYaw ?? 0, dur: 0, frames: 8, frameMs: 180, from: [last[0], last[1]], size: last[2] }];
  }
  const stepRows = steps0.map(rowOf);
  const cols = Math.max(...rows.map((r) => r.frames));

  const r = new THREE.WebGLRenderer({ antialias: true, alpha: true, preserveDrawingBuffer: true });
  r.setPixelRatio(1); r.setSize(CELL * 2, CELL * 2, false); r.outputColorSpace = THREE.SRGBColorSpace; r.setClearColor(0x000000, 0);
  const scene = new THREE.Scene();
  const L = sc.light;
  scene.add(new THREE.HemisphereLight(new THREE.Color(L.sky), new THREE.Color(L.ground), L.hemi));
  const key = new THREE.DirectionalLight(new THREE.Color(L.key), L.keyI); key.position.set(...L.keyDir); scene.add(key);
  const rim = new THREE.DirectionalLight(new THREE.Color(L.rim), L.rimI); rim.position.set(...L.rimDir); scene.add(rim);

  const { root, p } = player(tex, slim ?? looksSlim(px));
  const { g: rodG, tip } = rod();
  p.rarm.add(rodG);
  const turn = new THREE.Group(); turn.add(root); scene.add(turn);
  const h = VIEW / 2;
  const cam = new THREE.OrthographicCamera(-h, h, h, -h, 1, 800);
  const pitch = (sc.pitch * Math.PI) / 180;
  // look at the anchor from above at the scene's angle, then shift the view so the anchor sits at ANCHOR_Y
  cam.position.set(0, Math.sin(pitch) * 300, Math.cos(pitch) * 300); cam.lookAt(0, 0, 0);
  const shift = (1 - 2 * ANCHOR_Y) * h; // anchor below the centre
  cam.position.addScaledVector(new THREE.Vector3(0, 1, 0).applyQuaternion(cam.quaternion), -shift);
  cam.updateMatrixWorld(); cam.updateProjectionMatrix();

  const sheet = document.createElement("canvas"); sheet.width = cols * CELL; sheet.height = rows.length * CELL;
  const sx = sheet.getContext("2d")!;
  const tips: ([number, number] | null)[][] = [];
  for (let ri = 0; ri < rows.length; ri++) {
    const row = rows[ri];
    turn.rotation.y = (row.yaw * Math.PI) / 180;
    const rt: ([number, number] | null)[] = [];
    for (let f = 0; f < row.frames; f++) {
      const k = LOOPS.includes(row.anim) ? f / row.frames : row.frames > 1 ? f / (row.frames - 1) : 1;
      pose(row.anim, k, p, root, rodG);
      scene.updateMatrixWorld(true);
      r.render(scene, cam);
      sx.save();
      sx.filter = sc.grade;
      sx.drawImage(r.domElement, f * CELL, ri * CELL, CELL, CELL);
      sx.restore();
      if (rodG.visible && rodG.scale.x > 0.2) {
        const v = tip.getWorldPosition(new THREE.Vector3()).project(cam);
        rt.push([+((v.x + 1) / 2).toFixed(4), +((1 - v.y) / 2).toFixed(4)]);
      } else rt.push(null);
    }
    tips.push(rt);
  }
  // the scene's colour over the player (only where he is)
  sx.save(); sx.globalCompositeOperation = "source-atop"; sx.globalAlpha = sc.tint[1]; sx.fillStyle = sc.tint[0]; sx.fillRect(0, 0, sheet.width, sheet.height); sx.restore();
  r.dispose(); tex.dispose();

  let front: Uint8Array | null = null;
  if (sc.front?.length && still) {
    const bg = await load(still);
    const c = document.createElement("canvas"); c.width = FILM_W; c.height = FILM_H;
    const x = c.getContext("2d")!;
    x.beginPath();
    for (const poly of sc.front) { poly.forEach(([a, b], i) => (i ? x.lineTo(a, b) : x.moveTo(a, b))); x.closePath(); }
    x.clip(); x.drawImage(bg, 0, 0, FILM_W, FILM_H);
    front = await toPng(c);
  }

  let t = tr ? Math.round((tr.track.length * 1000) / tr.fps) : restMs + sc.delay;
  const steps = steps0.map((s, i) => {
    const row = rows[stepRows[i]];
    const size = typeof s.size === "number" ? [s.size, s.size] : s.size;
    const loop = LOOPS.includes(s.anim);
    const frameMs = s.frameMs ?? (loop ? (s.anim === "climb" ? 130 : 110) : Math.max(30, Math.round(s.dur / row.frames)));
    const out = {
      row: stepRows[i], frames: row.frames, frameMs, loop, start: Math.round(t), dur: s.dur,
      from: s.from, to: s.to ?? s.from, size, shadow: !!s.shadow, behind: !!s.behind,
      fadeIn: s.fadeIn ?? 0, fadeOut: s.fadeOut ?? 0, fx: s.fx ?? "", bobber: s.bobber ?? null,
    };
    t += s.dur;
    return out;
  });
  return {
    png: await toPng(sheet),
    front,
    meta: {
      kind: "scene", world, cell: CELL, view: VIEW, anchor: ANCHOR_Y, film: [FILM_W, FILM_H], shadow: sc.shadow, steps, tips,
      // per film frame: x, y, height, sprite row, sprite frame (-1: standing, by time)
      track: tr ? { fps: tr.fps, pts: tr.track.map((p) => (p ? [p[0], p[1], p[2], p[3] >= 0 ? p[3] : stepRows[0], p[3] >= 0 ? Math.floor(p[4] * 8) % 8 : -1] : null)) } : null,
    },
  };
}
