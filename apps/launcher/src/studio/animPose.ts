// Swing and inspect animations of the tool kit, the same math as the game mod (ToolSwing.java,
// InspectAnim.java, AnimKeys.java): the Studio preview plays exactly what you will see in game.
// A pose is an offset in camera space (blocks), turns of arm and item around x/y/z (degrees) and a
// spin of the item alone in the fingers. tests/animPose.test.ts compares this file with the Java twin.

export interface AnimKey { at: number; x: number; y: number; z: number; rx: number; ry: number; rz: number; spin: number }
export type Pose = [x: number, y: number, z: number, rx: number, ry: number, rz: number, spin: number];
export const REST: Pose = [0, 0, 0, 0, 0, 0, 0];
export const MAX_KEYS = 8;

const clamp = (v: number, lo: number, hi: number) => Math.min(hi, Math.max(lo, v));
const smooth = (t: number) => { t = clamp(t, 0, 1); return t * t * (3 - 2 * t); };
const f32 = Math.fround;

const LIMITS: Record<keyof AnimKey, [number, number]> = {
  at: [0.02, 0.98], x: [-0.6, 0.6], y: [-0.6, 0.6], z: [-0.8, 0.6], rx: [-180, 180], ry: [-180, 180], rz: [-180, 180], spin: [-1080, 1080],
};
const FIELDS = Object.keys(LIMITS) as (keyof AnimKey)[];

/** AI keys → clamped keys sorted by time (null when unusable). Same rules as anim_keys in cosmetics.rs. */
export function normalizeKeys(raw: unknown): AnimKey[] | null {
  if (!Array.isArray(raw)) return null;
  const out: AnimKey[] = [];
  for (const k of raw.slice(0, MAX_KEYS)) {
    if (!k || typeof k !== "object") return null;
    const o = k as Record<string, unknown>;
    const key = {} as AnimKey;
    for (const f of FIELDS) {
      const v = o[f];
      if (typeof v !== "number" || !Number.isFinite(v)) return null;
      key[f] = clamp(v, LIMITS[f][0], LIMITS[f][1]);
    }
    out.push(key);
  }
  if (!out.length) return null;
  out.sort((a, b) => a.at - b.at);
  return out.filter((k, i) => i === 0 || Math.abs(k.at - out[i - 1].at) >= 0.01);
}

const r3 = (v: number) => { const x = Math.round(v * 1000) / 1000; return Object.is(x, -0) ? 0 : x; };
/** Keys → the mod's text form, framed by rest; the last spin is rounded to whole turns. */
export function keysText(keys: AnimKey[]): string {
  const end = Math.round(keys[keys.length - 1].spin / 360) * 360;
  const rows = ["0,0,0,0,0,0,0,0", ...keys.map((k) => FIELDS.map((f) => r3(k[f])).join(",")), `1,0,0,0,0,0,0,${end || 0}`];
  return "keys:" + rows.join("|");
}

/** Parsed "keys:" track (rows of at + 7 pose values), null if not valid (AnimKeys.parse). */
export function parseTrack(text: string): number[][] | null {
  if (!text.startsWith("keys:") || text.length > 600) return null;
  const rows = text.slice(5).split("|");
  if (rows.length < 2 || rows.length > 10) return null;
  let last = -1;
  const keys: number[][] = [];
  for (const r of rows) {
    const v = r.split(",");
    if (v.length !== 8) return null;
    const k = v.map((x) => f32(Number(x)));
    if (k.some((x) => !Number.isFinite(x)) || v.some((x) => x.trim() === "")) return null;
    if (k[0] <= last || k[0] < 0 || k[0] > 1) return null;
    last = k[0];
    keys.push(k);
  }
  if (keys[0][0] !== 0 || keys[keys.length - 1][0] !== 1) return null;
  return keys;
}

export function trackPose(keys: number[][], t: number): Pose {
  t = clamp(t, 0, 1);
  let i = 1;
  while (i < keys.length - 1 && t > keys[i][0]) i++;
  const a = keys[i - 1], b = keys[i], k = smooth((t - a[0]) / (b[0] - a[0]));
  return Array.from({ length: 7 }, (_, j) => a[j + 1] + (b[j + 1] - a[j + 1]) * k) as Pose;
}

const track = (text: string, t: number) => { const k = parseTrack(text); return k ? trackPose(k, t) : null; };

export const CLEAVE = "keys:0,0,0,0,0,0,0,0|0.2,0.04,0.1,0.02,26,-14,10,0|0.58,-0.24,-0.15,-0.11,-56,22,-30,0|0.72,-0.21,-0.13,-0.09,-50,19,-27,0|1,0,0,0,0,0,0,0";
export const SCOOP = "keys:0,0,0,0,0,0,0,0|0.3,-0.02,-0.14,-0.3,-38,0,0,0|0.55,-0.04,0.06,-0.22,28,-10,-12,0|0.75,-0.02,0.04,-0.08,12,-6,-6,0|1,0,0,0,0,0,0,0";
export const SMASH = "keys:0,0,0,0,0,0,0,0|0.26,0.02,0.15,0.05,40,0,-6,0|0.56,-0.06,-0.24,-0.13,-72,0,-12,0|0.64,-0.06,-0.2,-0.12,-62,0,-10,0|0.7,-0.06,-0.23,-0.13,-68,0,-11,0|1,0,0,0,0,0,0,0";

/** ToolSwing.pose: pose at swing progress p, null = vanilla swing. */
export function swingPose(style: string | null, p: number): Pose | null {
  if (!style) return null;
  p = clamp(p, 0, 1);
  if (style.startsWith("keys:")) return track(style, p);
  const env = Math.sin(Math.PI * p);
  switch (style) {
    case "stab": { const k = p < 0.35 ? smooth(p / 0.35) : 1 - smooth((p - 0.35) / 0.65); return [-0.1 * k, 0.04 * k, -0.42 * k, -14 * k, 6 * k, 0, 0]; }
    case "hook": { const a = smooth(p); return [-0.3 * env, -0.04 * env, -0.12 * env, -10 * env, 28 * env, -75 * env + 20 * a * env, 0]; }
    case "flip": { const spin = 360 * smooth(Math.min(1, p / 0.8)); return [-0.22 * env, 0.06 * env, -0.18 * env, 0, 22 * env, -18 * env, spin]; }
    case "slash": { const sweep = -45 + 110 * smooth(p); return [-0.34 * env, 0.1 * env, -0.1 * env, -12 * env, sweep * env, -38 * env, 0]; }
    case "chop": {
      let rx: number, y: number;
      if (p < 0.22) { const t = smooth(p / 0.22); rx = 38 * t; y = 0.12 * t; }
      else if (p < 0.55) { const t = smooth((p - 0.22) / 0.33); rx = 38 - 118 * t; y = 0.12 - 0.34 * t; }
      else { const t = smooth((p - 0.55) / 0.45); rx = -80 * (1 - t); y = -0.22 * (1 - t); }
      return [-0.08 * env, y, -0.1 * env, rx, 0, -10 * env, 0];
    }
    case "cleave": return track(CLEAVE, p);
    case "scoop": return track(SCOOP, p);
    case "smash": return track(SMASH, p);
    case "thrust": { const k = p < 0.4 ? smooth(p / 0.4) : 1 - smooth((p - 0.4) / 0.6); return [-0.06 * k, 0.02 * k, -0.6 * k, -4 * k, 0, 0, 0]; }
    default: return null;
  }
}

const K = (at: number, ...p: Pose) => [at, ...p];
const SHOW = [K(0, ...REST), K(0.14, -0.1, 0.1, 0.04, -12, 18, 12, 0), K(0.34, -0.16, 0.13, 0.05, -8, 62, 18, 0), K(0.56, -0.16, 0.15, 0.05, -8, 62, 18, 360), K(0.76, -0.12, 0.11, 0.03, -4, -40, 10, 360), K(1, 0, 0, 0, 0, 0, 0, 360)];
const FINGERSPIN = [K(0, ...REST), K(0.1, -0.2, 0.2, 0.02, -14, 30, 10, -20), K(0.5, -0.22, 0.24, 0.02, -16, 36, 14, 720), K(0.62, -0.2, 0.21, 0.04, -10, 62, 18, 720), K(0.82, -0.18, 0.2, 0.04, -12, 40, 14, 360), K(1, 0, 0, 0, 0, 0, 0, 360)];
const FLIP = [K(0, ...REST), K(0.18, -0.1, 0.04, 0.02, 10, 25, 6, 0), K(0.45, -0.21, 0.27, 0.02, -14, 36, 12, -200), K(0.62, -0.2, 0.21, 0.03, -10, 40, 10, -360), K(0.82, -0.19, 0.19, 0.04, -8, 62, 16, -360), K(1, 0, 0, 0, 0, 0, 0, -360)];
const SPIN = [K(0, ...REST), K(0.2, -0.12, 0.1, 0.02, -10, 20, 8, 0), K(0.75, -0.12, 0.1, 0.02, -10, 20, 8, 360), K(1, 0, 0, 0, 0, 0, 0, 360)];

/** InspectAnim.pose: pose at inspect progress t; unknown styles show the item. */
/** Built-in inspect tracks (twins of InspectAnim.TOSS/HEFT/EDGE). */
export const TOSS = "keys:0,0,0,0,0,0,0,0|0.08,-0.04,-0.06,0.02,16,8,4,0|0.2,-0.14,0.3,0,-20,22,8,-360|0.34,-0.18,0.42,0,-24,28,10,-720|0.48,-0.18,0.18,0.02,-12,30,10,-1080|0.54,-0.17,0.1,0.04,6,32,12,-1080|0.6,-0.17,0.14,0.03,-4,32,12,-1080|0.74,-0.2,0.16,0.05,-10,68,18,-1080|0.86,-0.18,0.15,0.05,-8,-36,12,-1080|1,0,0,0,0,0,0,-1080";
export const HEFT = "keys:0,0,0,0,0,0,0,0|0.16,-0.1,0.08,0.06,-34,22,18,0|0.3,-0.12,0.1,0.06,-40,26,22,0|0.5,-0.18,0.06,0.02,-10,80,14,0|0.62,-0.18,0.07,0.02,-12,86,14,0|0.8,-0.1,0.04,0.02,6,-24,6,360|1,0,0,0,0,0,0,360";
export const EDGE = "keys:0,0,0,0,0,0,0,0|0.08,-0.03,-0.04,0.02,8,0,0,0|0.2,-0.14,0.1,0.02,-8,34,32,0|0.38,-0.2,0.12,-0.04,-10,72,42,0|0.52,-0.22,0.13,-0.06,-12,76,44,0|0.66,-0.16,0.12,0,-6,-32,24,0|0.8,-0.12,0.1,0.02,-4,-38,20,0|0.9,-0.04,0.02,0.01,2,-6,4,0|1,0,0,0,0,0,0,0";
/** Raise: blade held upright in front, turned to show both sides. Twirl: two fast spins with the arm turned out, caught with a dip. */
export const RAISE = "keys:0,0,0,0,0,0,0,0|0.08,-0.04,-0.04,0.02,10,0,4,0|0.2,-0.16,0.2,0.02,-38,12,-8,0|0.34,-0.18,0.22,0,-44,62,-10,0|0.48,-0.18,0.22,0,-44,62,-10,0|0.62,-0.18,0.22,0,-40,-52,-6,0|0.72,-0.18,0.22,0,-40,-52,-6,0|0.86,-0.14,0.14,0.02,-24,10,0,-360|0.93,-0.04,0.02,0.01,-6,2,0,-360|1,0,0,0,0,0,0,-360";
export const TWIRL = "keys:0,0,0,0,0,0,0,0|0.08,-0.06,-0.03,0.02,12,10,6,0|0.2,-0.16,0.12,0.02,-20,40,30,-180|0.34,-0.18,0.16,0.02,-24,50,36,-540|0.46,-0.18,0.16,0.02,-24,50,36,-900|0.54,-0.16,0.06,0.04,4,30,14,-1080|0.6,-0.16,0.09,0.03,-6,32,14,-1080|0.76,-0.14,0.1,0.03,-10,58,16,-1080|1,0,0,0,0,0,0,-1080";

export function inspectPose(style: string, t: number): Pose {
  if (style.startsWith("keys:")) { const own = track(style, t); if (own) return own; style = "show"; }
  const builtIn = ({ toss: TOSS, heft: HEFT, edge: EDGE, raise: RAISE, twirl: TWIRL } as Record<string, string>)[style];
  if (builtIn) return track(builtIn, t)!;
  const keys = ({ flip: FLIP, spin: SPIN, fingerspin: FINGERSPIN } as Record<string, number[][]>)[style] ?? SHOW;
  return trackPose(keys, t);
}

/** Inspect length at speed 1 (InspectAnim.BASE_MS) and a vanilla swing (6 ticks). */
export const INSPECT_MS = 2400;
export const SWING_MS = 300;

/** Style the game plays for this design (tool_swing_of / tool_inspect_of in cosmetics.rs). */
export function swingStyleOf(s: { model: string; swing: string; swingKeys?: AnimKey[] }): string | null {
  if (s.swing === "vanilla") return null;
  if (s.swing === "custom" && s.swingKeys?.length) return keysText(s.swingKeys);
  if (["stab", "slash", "hook", "flip", "chop", "thrust", "cleave", "scoop", "smash"].includes(s.swing)) return s.swing;
  const m = s.model;
  if (m === "knife" || m === "dagger") return "stab";
  if (m === "karambit") return "hook";
  if (m === "butterfly") return "flip";
  if (m === "katana" || m === "sword" || m === "machete") return "slash";
  if (["classic", "warpick", "crystal"].includes(m)) return "chop";
  if (["bearded", "double", "tomahawk"].includes(m)) return "cleave";
  if (["spade", "trench"].includes(m)) return "scoop";
  if (["flanged", "morningstar", "hammer"].includes(m)) return "smash";
  if (["leaf", "winged", "trident"].includes(m)) return "thrust";
  return null;
}
export function inspectStyleOf(s: { model: string; inspect: string; inspectKeys?: AnimKey[] }): string {
  if (s.inspect === "custom" && s.inspectKeys?.length) return keysText(s.inspectKeys);
  if (["fingerspin", "flip", "spin", "show", "toss", "heft", "edge", "raise", "twirl", "none"].includes(s.inspect)) return s.inspect;
  return inspectDefault(s.model);
}
/** Inspect that fits a model (tool_inspect_of in cosmetics.rs). */
export function inspectDefault(m: string): string {
  if (m === "karambit") return "fingerspin";
  if (m === "butterfly") return "flip";
  if (["knife", "dagger", "katana", "bearded", "double", "tomahawk"].includes(m)) return "toss";
  if (["sword", "machete"].includes(m)) return "edge";
  if (["classic", "warpick", "crystal", "spade", "trench", "flanged", "morningstar", "hammer"].includes(m)) return "heft";
  return "show";
}
