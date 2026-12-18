// Tool + Minecraft arm in one place: builds the base model, poses it in the hand (normal or flipped)
// and fits the hand around the grip. Pure math (used by the preview, the export and the tests).
import { MeshPart, V3, add, mv, rotAxis, sub, xform } from "./meshKit";
import { buildToolMesh } from "./toolMesh";
import { buildMcArm } from "./mcArm";
import { HandFrame, handFrame } from "./firstPerson";
import type { ToolSpec } from "./toolSpec";

/** spin: point and axis (upright space, after the pose) the tool turns around in the fingers */
export interface Assembled { tool: MeshPart[]; hand: MeshPart[]; frame: HandFrame; grip: V3; spin: { at: V3; axis: V3 } }

export function assemble(spec: ToolSpec, opts: { pull?: number; sleeve?: number; slim?: boolean } = {}): Assembled {
  const m = buildToolMesh(spec, opts);
  const frame = handFrame(spec.slot, m.grip, spec.model);
  // "flipped" (reverse grip): the model turns in the hand's plane so the working end points down and
  // forward out of the fist; the karambit's ring then sits at the index finger.
  const angle = spec.model === "karambit" ? -2.2 : -2.6;
  const flip = spec.pose === "flipped" ? rotAxis(frame.back, angle) : null;
  const tool = flip ? m.parts.map((p) => xform(p, flip, [0, 0, 0], m.grip)) : m.parts;
  // spins turn the model in the plane of its flat side (z), around the ring or the grip
  const at0 = m.spinAt ?? m.grip, axis0: V3 = [0, 0, 1];
  const spin = flip ? { at: add(m.grip, mv(flip, sub(at0, m.grip))), axis: mv(flip, axis0) } : { at: at0, axis: axis0 };
  return { tool, hand: spec.hand === "off" ? [] : [buildMcArm(frame, !!opts.slim, opts.sleeve)], frame, grip: m.grip, spin };
}

/** Bow pull stages written for the game: idle + the three vanilla pulling models. */
export const BOW_PULLS = [0, 0.35, 0.7, 1] as const;
