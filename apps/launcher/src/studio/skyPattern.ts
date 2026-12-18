// Moving patterns of the OBI sky (energy net, strands of light, honeycomb …). They are drawn by one shader
// that the game and this preview share: assets/obi/shaders/include/sky_patterns.glsl in the mod.
import GLSL from "../../../../mods/onyx-cosmetics/src/main/resources/assets/obi/shaders/include/sky_patterns.glsl?raw";

/** Order = the numbers in the shader and SkyConfig.PATTERNS in the mod. */
export const PATTERNS = ["web", "strands", "cells", "hex", "grid", "silk", "lightning", "vortex", "smoke", "rain", "bokeh", "crystal", "ripples", "mandala", "circuit", "embers", "beams", "warp"] as const;
/** Too close to another pattern (cells = web, ripples = circuit): no longer offered, saved skies keep them. */
export const RETIRED_PATTERNS: readonly string[] = ["cells", "ripples"];
export type PatternType = (typeof PATTERNS)[number];
export const PATTERN_LABEL: Record<PatternType, [string, string]> = {
  web: ["Energienetz", "Energy net"], strands: ["Lichtfäden", "Strands of light"], cells: ["Neon-Zellen", "Neon cells"], hex: ["Waben", "Honeycomb"], grid: ["Neon-Gitter", "Neon grid"],
  silk: ["Seide", "Silk"], lightning: ["Blitze", "Lightning"], vortex: ["Wirbel", "Vortex"], smoke: ["Rauch", "Smoke"], rain: ["Zeichenregen", "Digital rain"], bokeh: ["Lichtpunkte", "Bokeh"],
  crystal: ["Kristall", "Crystal"], ripples: ["Wellenringe", "Ripples"], mandala: ["Mandala", "Mandala"], circuit: ["Schaltkreis", "Circuit"], embers: ["Funkenflug", "Embers"], beams: ["Lichtsäulen", "Light pillars"], warp: ["Lichttunnel", "Light tunnel"],
};
/** scale: density (1 = normal), speed: 0 stands still, strength: how bright. At most MAX_LAYERS on top of each other. */
export interface SkyLayer { type: PatternType; color: string; color2: string; scale: number; speed: number; strength: number }
export const MAX_LAYERS = 2;
const HEX = /^#[0-9a-f]{6}$/;

export function layersOk(v: unknown): SkyLayer[] | undefined {
  if (!Array.isArray(v)) return undefined;
  const num = (x: unknown, lo: number, hi: number, d: number) => (typeof x === "number" && Number.isFinite(x) ? Math.round(Math.min(hi, Math.max(lo, x)) * 100) / 100 : d);
  const out: SkyLayer[] = [];
  for (const raw of v) {
    const o = (raw && typeof raw === "object" ? raw : {}) as Record<string, unknown>;
    if (out.length >= MAX_LAYERS || !PATTERNS.includes(o.type as PatternType)) continue;
    const hex = (x: unknown, d: string) => (typeof x === "string" && HEX.test(x.toLowerCase()) ? x.toLowerCase() : d);
    const color = hex(o.color, "#2f6bff");
    out.push({ type: o.type as PatternType, color, color2: hex(o.color2, "#ffffff"), scale: num(o.scale, 0.4, 3, 1), speed: num(o.speed, 0, 3, 1), strength: num(o.strength, 0.15, 1.5, 1) });
  }
  return out.length ? out : undefined;
}

export const PATTERN_VERT = `varying vec3 vDir; void main(){ vDir = position; gl_Position = projectionMatrix * modelViewMatrix * vec4(position,1.0); }`;
export const PATTERN_FRAG = `varying vec3 vDir;
uniform int kind; uniform float time, dens, strength; uniform vec3 colA, colB;
${GLSL}
void main(){ gl_FragColor = sky_pattern_rgba(kind, normalize(vDir), time, dens, colA, colB, strength); }`;
