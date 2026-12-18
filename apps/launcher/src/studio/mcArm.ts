// The normal Minecraft arm holding a tool in first person: a blocky 4×4 (slim 3×4) arm with the uvs
// of the right arm of a 64×64 skin, so the game draws it with the player's own skin. The fist sits on
// the grip (the handle runs through it), the arm goes toward the lower right like the vanilla arm.
// Hand end 1:1 in pixels; the upper arm rows are stretched toward the screen edge.
import { V3, add, cross, dot, mul, norm, sub } from "./meshKit";
import type { HandFrame } from "./firstPerson";
import type { MeshPart } from "./meshKit";

/** Size of one skin pixel in upright model space. */
export const ARM_PX = 0.044;

export function buildMcArm(f: HandFrame, slim: boolean, sleeve = 1.15): MeshPart {
  const w = slim ? 3 : 4, p = ARM_PX;
  const A = norm(f.armTilt); // toward the elbow
  const U = norm(sub(f.up, mul(A, dot(f.up, A)))); // along the handle (index finger side)
  let B = norm(cross(A, U)); // outer side of the arm
  if (dot(B, f.back) < 0) B = mul(B, -1);
  const P = (s: number, u: number, b: number): V3 => add(add(add(f.grip, mul(A, s)), mul(U, u)), mul(B, b));
  const hu = 2 * p, hb = (w * p) / 2;
  const pos: number[] = [], nrm: number[] = [], uv: number[] = [], idx: number[] = [];
  const quad = (c: V3[], n: V3, t: [number, number][]) => {
    const base = pos.length / 3;
    c.forEach((q, i) => { pos.push(...q); nrm.push(...n); uv.push(t[i][0] / 64, t[i][1] / 64); });
    idx.push(base, base + 1, base + 2, base, base + 2, base + 3);
  };
  // one segment along the arm: s0 (hand side) → s1, texture rows r0 (hand side) → r1
  const seg = (s0: number, s1: number, r0: number, r1: number) => {
    const fr = 44, ou = 40, inn = 44 + w, bk = 48 + w;
    // front (+U): spans b
    quad([P(s0, hu, -hb), P(s0, hu, hb), P(s1, hu, hb), P(s1, hu, -hb)], U, [[fr + w, r0], [fr, r0], [fr, r1], [fr + w, r1]]);
    // back (−U)
    quad([P(s0, -hu, hb), P(s0, -hu, -hb), P(s1, -hu, -hb), P(s1, -hu, hb)], mul(U, -1), [[bk + w, r0], [bk, r0], [bk, r1], [bk + w, r1]]);
    // outer (+B): spans u
    quad([P(s0, -hu, hb), P(s0, hu, hb), P(s1, hu, hb), P(s1, -hu, hb)], B, [[ou + 4, r0], [ou, r0], [ou, r1], [ou + 4, r1]]);
    // inner (−B)
    quad([P(s0, hu, -hb), P(s0, -hu, -hb), P(s1, -hu, -hb), P(s1, hu, -hb)], mul(B, -1), [[inn + 4, r0], [inn, r0], [inn, r1], [inn + 4, r1]]);
  };
  const s0 = -2 * p, mid = 6 * p, end = Math.max(mid + 0.02, sleeve);
  seg(s0, mid, 32, 24); // fist and wrist, 1:1
  seg(mid, end, 24, 20); // upper rows, stretched out of the view
  // fist end cap (bottom of the arm) and elbow cap (top)
  const bot = 44 + w, top = 44;
  quad([P(s0, -hu, -hb), P(s0, -hu, hb), P(s0, hu, hb), P(s0, hu, -hb)], mul(A, -1), [[bot, 20], [bot + w, 20], [bot + w, 16], [bot, 16]]);
  quad([P(end, hu, -hb), P(end, hu, hb), P(end, -hu, hb), P(end, -hu, -hb)], A, [[top, 16], [top + w, 16], [top + w, 20], [top, 20]]);
  return { part: "mcarm", pos, nrm, uv, idx };
}
