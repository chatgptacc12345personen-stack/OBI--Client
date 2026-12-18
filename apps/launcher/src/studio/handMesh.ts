// The fake first-person hand: a smooth gloved (or bare) right hand closed around the handle, with
// wrist, cuff and a sleeve that runs out of the screen. Built in the frame from firstPerson.ts so the
// forearm comes from the lower right of the view like the vanilla arm. Same size for every tool.
import { Builder, MeshPart, V3, add, lerp, mergeParts, mul, sweep } from "./meshKit";
import type { HandFrame } from "./firstPerson";
import type { ToolSpec } from "./toolSpec";

export const FINGER_R = 0.0125;
export const FINGER_GAP = 0.026;

export function buildHand(f: HandFrame, gripR: number, style: ToolSpec["hand"], sleeve = 1.15): MeshPart[] {
  if (style === "off") return [];
  const P = (a: number, y: number, b: number): V3 => add(add(add(f.grip, mul(f.arm, a)), mul(f.up, y)), mul(f.back, b));
  const glovePart = style === "bare" ? "skin" : "hand";
  const glove = new Builder(glovePart), cuff = new Builder("cuff"), skin = new Builder("skin");
  const r = Math.max(0.016, gripR);
  const tip = (t: number, rr: number, from = 0.9) => (t > from ? rr * Math.sqrt(Math.max(0.02, 1 - ((t - from) / (1 - from)) ** 2)) : rr);

  // four fingers: index on top, each an arc around the handle from the knuckle over the front to the palm
  const fingers: { y: number; s: number; end: number }[] = [
    { y: 1.5, s: 1.0, end: 300 }, { y: 0.5, s: 1.05, end: 305 }, { y: -0.5, s: 0.98, end: 305 }, { y: -1.5, s: 0.84, end: 300 },
  ];
  for (const fg of fingers) {
    const fr = FINGER_R * fg.s, R = r + fr * 0.92, y = fg.y * FINGER_GAP;
    const arc = (a0: number, a1: number, n: number): V3[] =>
      Array.from({ length: n }, (_, i) => { const a = ((lerp(a0, a1, i / (n - 1))) * Math.PI) / 180; return P(Math.cos(a) * R, y, Math.sin(a) * R); });
    if (style === "fingerless") {
      sweep(glove, [P(0.03, y, R + 0.004), ...arc(78, 170, 10)], (t) => [fr * (1 + 0.04 * (1 - t)), fr], 10, f.back);
      sweep(skin, arc(160, fg.end, 12), (t) => { const rr = tip(t, fr * 0.97); return [rr, rr]; }, 10, f.back);
    } else {
      sweep(glove, [P(0.03, y, R + 0.004), ...arc(78, fg.end, 20)], (t) => { const rr = tip(t, fr * (1 + 0.05 * (1 - t))); return [rr, rr]; }, 10, f.back);
    }
    if (style === "tactical" || style === "armored") {
      // knuckle pads / plates over the first joints
      const k = style === "armored" ? 1.35 : 1.0;
      sweep(cuff, arc(96, 150, 6).map((p) => add(p, mul(f.back, 0.004))), (t) => { const rr = tip(t, fr * 0.75 * k, 0.75) * (t < 0.15 ? 0.6 + t * 2.6 : 1); return [rr, rr * 0.7]; }, 8, f.back);
    }
  }

  // hand body (metacarpals): from just behind the handle to the wrist
  const bLo = -(r + 0.004), bHi = r + FINGER_R * 1.7, bc = (bLo + bHi) / 2, bh = (bHi - bLo) / 2;
  const a0 = r * 0.35, a1 = 0.105;
  const body = Array.from({ length: 12 }, (_, i) => P(lerp(a0, a1, i / 11), 0.1 * FINGER_GAP, bc));
  sweep(glove, body, (t) => { const end = t < 0.12 ? Math.sqrt(1 - ((0.12 - t) / 0.12) ** 2) : 1; return [2.15 * FINGER_GAP * (0.55 + 0.45 * end) * (1 - 0.12 * t), bh * (0.6 + 0.4 * end)]; }, 16, f.back);

  // thumb: from the ball of the thumb on the palm side over the index and middle finger
  const thumbPath = [P(0.07, 1.6 * FINGER_GAP, bLo + 0.006), P(0.045, 1.95 * FINGER_GAP, -(r + 0.006)), P(0.016, 1.75 * FINGER_GAP, -(r + FINGER_R + 0.006)), P(-0.008, 1.2 * FINGER_GAP, -(r + FINGER_R * 1.5 + 0.004)), P(-0.026, 0.75 * FINGER_GAP, -(r + FINGER_R * 1.1))];
  const thumbN = 18, thumb: V3[] = [];
  for (let i = 0; i < thumbN; i++) {
    const t = (i / (thumbN - 1)) * (thumbPath.length - 1), k = Math.min(thumbPath.length - 2, Math.floor(t)), u = t - k;
    // Catmull-Rom through the control points for a soft bend
    const p0 = thumbPath[Math.max(0, k - 1)], p1 = thumbPath[k], p2 = thumbPath[k + 1], p3 = thumbPath[Math.min(thumbPath.length - 1, k + 2)];
    const cr = (i0: number) => 0.5 * (2 * p1[i0] + (-p0[i0] + p2[i0]) * u + (2 * p0[i0] - 5 * p1[i0] + 4 * p2[i0] - p3[i0]) * u * u + (-p0[i0] + 3 * p1[i0] - 3 * p2[i0] + p3[i0]) * u * u * u);
    thumb.push([cr(0), cr(1), cr(2)]);
  }
  const thumbSkin = style === "fingerless";
  sweep(thumbSkin ? skin : glove, thumb, (t) => { const rr = tip(t, 0.0148 * (1.15 - 0.25 * t)); return [rr, rr * 0.92]; }, 10, f.arm);
  if (thumbSkin) sweep(glove, thumb.slice(0, 9), (t) => [0.0158 * (1.15 - 0.12 * t), 0.0158 * (1.06 - 0.12 * t)], 10, f.arm);

  // wrist, cuff and sleeve: follow the real forearm direction (it may lean along the handle)
  const wristStart = P(a1 - 0.01, 0.1 * FINGER_GAP, bc);
  const along = (d: number) => add(wristStart, mul(f.armTilt, d));
  sweep(glove, Array.from({ length: 6 }, (_, i) => along(lerp(0, 0.07, i / 5))), (t) => [2.0 * FINGER_GAP * lerp(0.92, 0.78, t), bh * lerp(0.95, 0.85, t)], 16, f.back);
  if (style !== "bare") sweep(cuff, Array.from({ length: 5 }, (_, i) => along(lerp(0.06, 0.13, i / 4))), (t) => [2.0 * FINGER_GAP * (0.86 + 0.04 * Math.sin(t * Math.PI)), bh * (0.98 + 0.04 * Math.sin(t * Math.PI))], 16, f.back);
  sweep(cuff, Array.from({ length: 8 }, (_, i) => along(lerp(0.12, Math.max(0.2, sleeve), i / 7))), (t) => [2.0 * FINGER_GAP * lerp(0.9, 1.15, t), bh * lerp(1.05, 1.35, t)], 16, f.back);
  return mergeParts([glove.done(), cuff.done(), skin.done()]);
}
