// Where a held model sits in Minecraft's first-person view, so the fake hand can be posed for it.
// Mirrors what the game does for a held item (1.21.11, right hand, at rest):
//   view = equipOffset · display(base model) · translate(-0.5) · item-space vertex
// The values below are copied from the vanilla base models we use as "base" for each slot
// (item/handheld, item/handheld_mace, item/spear_in_hand, item/bow).
import { V3, cross, norm, sub } from "./meshKit";
import type { Slot } from "./toolSpec";

type M4 = number[]; // column-major 4×4, like three.js / JOML
const ident = (): M4 => [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1];
function mul(a: M4, b: M4): M4 {
  const o = new Array(16).fill(0);
  for (let c = 0; c < 4; c++) for (let r = 0; r < 4; r++) for (let k = 0; k < 4; k++) o[c * 4 + r] += a[k * 4 + r] * b[c * 4 + k];
  return o;
}
const T = (x: number, y: number, z: number): M4 => [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, x, y, z, 1];
const S = (x: number, y: number, z: number): M4 => [x, 0, 0, 0, 0, y, 0, 0, 0, 0, z, 0, 0, 0, 0, 1];
const R = (axis: 0 | 1 | 2, deg: number): M4 => {
  const a = (deg * Math.PI) / 180, c = Math.cos(a), s = Math.sin(a), m = ident();
  const [i, j] = axis === 0 ? [1, 2] : axis === 1 ? [2, 0] : [0, 1];
  m[i * 4 + i] = c; m[j * 4 + j] = c; m[i * 4 + j] = s; m[j * 4 + i] = -s;
  return m;
};
export const apply = (m: M4, p: V3): V3 => [m[0] * p[0] + m[4] * p[1] + m[8] * p[2] + m[12], m[1] * p[0] + m[5] * p[1] + m[9] * p[2] + m[13], m[2] * p[0] + m[6] * p[1] + m[10] * p[2] + m[14]];
function invert(m: M4): M4 {
  // affine inverse: [R t]⁻¹ = [R⁻¹ −R⁻¹t], R⁻¹ by cofactors (R may contain scale)
  const a = m[0], b = m[4], c = m[8], d = m[1], e = m[5], f = m[9], g = m[2], h = m[6], i = m[10];
  const A = e * i - f * h, B = -(d * i - f * g), C = d * h - e * g;
  const det = a * A + b * B + c * C;
  const inv = [A, -(b * i - c * h), b * f - c * e, B, a * i - c * g, -(a * f - c * d), C, -(a * h - b * g), a * e - b * d].map((x) => x / det);
  const o = ident();
  o[0] = inv[0]; o[4] = inv[1]; o[8] = inv[2]; o[1] = inv[3]; o[5] = inv[4]; o[9] = inv[5]; o[2] = inv[6]; o[6] = inv[7]; o[10] = inv[8];
  const t = [m[12], m[13], m[14]];
  o[12] = -(o[0] * t[0] + o[4] * t[1] + o[8] * t[2]);
  o[13] = -(o[1] * t[0] + o[5] * t[1] + o[9] * t[2]);
  o[14] = -(o[2] * t[0] + o[6] * t[1] + o[10] * t[2]);
  return o;
}

interface Display { rotation: V3; translation: V3; scale: V3 }
/** firstperson_righthand of each base model (vanilla 1.21.11). */
export const FIRST_PERSON: Record<"handheld" | "mace" | "spear" | "bow", Display> = {
  handheld: { rotation: [0, -90, 25], translation: [1.13, 3.2, 1.13], scale: [0.68, 0.68, 0.68] },
  mace: { rotation: [0, -90, 25], translation: [0, 3, 0.8], scale: [0.9, 0.9, 0.9] },
  spear: { rotation: [-20, 90, -35], translation: [3.13, 2.0, 0.13], scale: [1.36, 1.36, 0.68] },
  bow: { rotation: [0, -90, 25], translation: [1.13, 3.2, 1.13], scale: [0.68, 0.68, 0.68] },
};

/** How the upright model is laid into the 0..1 item space of each slot (like the vanilla sprites). */
export interface Placement {
  display: keyof typeof FIRST_PERSON;
  angle: number; // rotation about z: −45° = tip to the top right, +45° = tip to the top left (spears)
  anchor: [number, number]; // where the grip centre lands in item space
}
export const PLACEMENT: Record<Slot, Placement> = {
  blade: { display: "handheld", angle: -45, anchor: [0.42, 0.42] },
  // tools are held a bit up the handle, so the fake hand stays in view
  pickaxe: { display: "handheld", angle: -45, anchor: [0.22, 0.52] },
  axe: { display: "handheld", angle: -45, anchor: [0.22, 0.52] },
  shovel: { display: "handheld", angle: -45, anchor: [0.22, 0.52] },
  mace: { display: "mace", angle: -45, anchor: [0.25, 0.5] },
  spear: { display: "spear", angle: 45, anchor: [0.6, 0.55] },
  bow: { display: "bow", angle: -45, anchor: [0.38, 0.62] },
};

/** Short blades are shown bigger than vanilla (knife-game style view models); the hand grows along. */
export const MODEL_SCALE: Record<string, number> = { knife: 1.5, karambit: 1.6, butterfly: 1.5, dagger: 1.45, machete: 1.25, katana: 1.05, sword: 1.05 };

/** Each blade sits a bit differently in the fist: long blades stand up more, the butterfly and the
 * dagger lean further over. Degrees added to the slot angle. */
export const MODEL_TILT: Record<string, number> = { katana: 14, sword: 4, machete: 3, butterfly: 4, dagger: -4 };

/** upright model space (grip at `grip`) → item space 0..1 */
export function uprightToItem(slot: Slot, grip: V3, model = ""): M4 {
  const p = PLACEMENT[slot], k = MODEL_SCALE[model] ?? 1;
  return mul(T(p.anchor[0], p.anchor[1], 0.5), mul(R(2, p.angle + (MODEL_TILT[model] ?? 0)), mul(S(k, k, k), T(-grip[0], -grip[1], -grip[2]))));
}
/** item space → view space in first person (camera at 0, looking down −z), right hand, at rest */
export function itemToView(slot: Slot): M4 {
  const d = FIRST_PERSON[PLACEMENT[slot].display];
  const disp = mul(T(d.translation[0] / 16, d.translation[1] / 16, d.translation[2] / 16), mul(mul(R(0, d.rotation[0]), mul(R(1, d.rotation[1]), R(2, d.rotation[2]))), S(...d.scale)));
  return mul(T(0.56, -0.52, -0.72), mul(disp, T(-0.5, -0.5, -0.5)));
}

/** Where the player's forearm comes from in the view: lower right, just in front of the camera. */
export const ARM_POINT: V3 = [0.78, -1.05, -0.3];

export interface HandFrame {
  grip: V3; // fist centre (upright space)
  up: V3; // along the handle, toward the index finger
  arm: V3; // toward the elbow (in the plane across the handle)
  armTilt: V3; // real forearm direction (may lean along the handle)
  back: V3; // back of the hand
  camera: V3; // the player's eye, in upright space (for the "in hand" preview)
}

export function handFrame(slot: Slot, grip: V3, model = ""): HandFrame {
  const toView = mul(itemToView(slot), uprightToItem(slot, grip, model));
  const inv = invert(toView);
  const camera = apply(inv, [0, 0, 0]);
  const armPt = apply(inv, ARM_POINT);
  const up: V3 = [0, 1, 0];
  const d = sub(armPt, grip);
  const armTilt = norm([d[0], d[1] * 0.5, d[2]]);
  const arm = norm([d[0], 0, d[2]]);
  // right hand: back of the hand = pointing direction × thumb direction
  const back = norm(cross([-arm[0], -arm[1], -arm[2]], up));
  return { grip, up, arm, armTilt, back, camera };
}

/** upright model space → first-person view space (exact, also for non-uniform display scales). */
export const uprightToView = (slot: Slot, grip: V3, model = ""): number[] => mul(itemToView(slot), uprightToItem(slot, grip, model));

/** The player's camera in upright model space: eye position, looking direction and up. */
export function viewBasis(slot: Slot, grip: V3, model = "") {
  const inv = invert(mul(itemToView(slot), uprightToItem(slot, grip, model)));
  const eye = apply(inv, [0, 0, 0]);
  const ahead = sub(apply(inv, [0, 0, -1]), eye), up = sub(apply(inv, [0, 1, 0]), eye);
  return { eye, forward: norm(ahead), up: norm(up), unit: Math.hypot(...ahead) };
}

export const _test = { mul, invert, T, R, S };
