// OBI skin builder. A skin is a base model (outfit) plus colors, pattern, emblem and finish.
// OBI code paints a real 64x64 Minecraft skin from it (pixel buffer, no DOM needed), so the AI and
// the keyword reader only pick from fixed lists. Client-side only: the OBI Cosmetics mod shows it
// on your own player; nobody else sees it unless you upload the PNG yourself on minecraft.net.
import { COLORS, ColorName, findColors } from "./colors";

export const SKIN_BASES = ["explorer", "hoodie", "knight", "ninja", "astronaut", "cyber", "mage"] as const;
export const SKIN_HAIR = ["short", "long", "buzz", "none"] as const;
export const SKIN_PATTERNS = ["none", "stripes", "checker", "camo", "gradient", "stars", "zigzag", "split"] as const;
export const SKIN_EMBLEMS = ["none", "star", "bolt", "heart", "diamond", "moon"] as const;
export const SKIN_FINISH = ["matte", "shine", "glow"] as const;
export const SKIN_TONES = { porcelain: "#f3d9c6", light: "#e6b993", tan: "#c99266", medium: "#a8714a", brown: "#7c4e31", dark: "#4f3121" } as const;
export type SkinTone = keyof typeof SKIN_TONES;
export const TONE_NAMES = Object.keys(SKIN_TONES) as SkinTone[];

export type Base = (typeof SKIN_BASES)[number];
export interface SkinSpec {
  v: 1;
  kind: "skin";
  name: string;
  base: Base;
  arms: "wide" | "slim";
  tone: SkinTone;
  hair: (typeof SKIN_HAIR)[number];
  pattern: (typeof SKIN_PATTERNS)[number];
  emblem: (typeof SKIN_EMBLEMS)[number];
  finish: (typeof SKIN_FINISH)[number];
  colors: { hair: ColorName; eyes: ColorName; top: ColorName; bottom: ColorName; shoes: ColorName; accent: ColorName };
  /** pixels the AI paints on top of the base look (faces, logos, armor details …) */
  paint?: SkinPaint;
  /** the whole 64x64 skin painted by hand in the pixel editor (base64 of RGBA); wins over everything above */
  pixels?: string;
}
const PIXELS_B64 = Math.ceil((64 * 64 * 4) / 3) * 4;
export const skinPixelsOk = (v: unknown): v is string => typeof v === "string" && v.length === PIXELS_B64 && /^[A-Za-z0-9+/]+=*$/.test(v);
export function pixelsToB64(px: Uint8ClampedArray): string {
  let s = "";
  for (let i = 0; i < px.length; i += 0x2000) s += String.fromCharCode(...px.subarray(i, i + 0x2000));
  return btoa(s);
}
export function b64ToPixels(b: string): Uint8ClampedArray {
  const s = atob(b), out = new Uint8ClampedArray(64 * 64 * 4);
  for (let i = 0; i < out.length; i++) out[i] = s.charCodeAt(i);
  return out;
}

/**
 * AI pixel layer: per face a list of rows, one char per pixel: "." keeps the base look, "0"-"9"/"a"-"f"
 * is a palette color. Left and right copies are mirrored, so the AI paints each limb and side once.
 */
export interface SkinPaint {
  palette: string[];
  head: { front: string[] | null; back: string[] | null; side: string[] | null; top: string[] | null };
  body: { front: string[] | null; back: string[] | null; side: string[] | null };
  arm: { front: string[] | null; back: string[] | null; side: string[] | null };
  leg: { front: string[] | null; back: string[] | null; side: string[] | null };
}
/** width × height of every paintable face */
export const PAINT_FACES = {
  head: { front: [8, 8], back: [8, 8], side: [8, 8], top: [8, 8] },
  body: { front: [8, 12], back: [8, 12], side: [4, 12] },
  arm: { front: [4, 12], back: [4, 12], side: [4, 12] },
  leg: { front: [4, 12], back: [4, 12], side: [4, 12] },
} as const;

function normalizePaint(raw: unknown): SkinPaint | undefined {
  if (!raw || typeof raw !== "object") return undefined;
  const o = raw as Record<string, unknown>;
  const palette = Array.isArray(o.palette) ? o.palette.filter((c): c is string => typeof c === "string" && /^#[0-9a-f]{6}$/i.test(c)).slice(0, 16).map((c) => c.toLowerCase()) : [];
  if (!palette.length) return undefined;
  const out = { palette } as SkinPaint;
  let any = false;
  for (const [part, faces] of Object.entries(PAINT_FACES) as [keyof typeof PAINT_FACES, Record<string, readonly [number, number]>][]) {
    const src = (o[part] && typeof o[part] === "object" ? o[part] : {}) as Record<string, unknown>;
    const dst: Record<string, string[] | null> = {};
    for (const [face, [w, h]] of Object.entries(faces)) {
      const rows = src[face];
      const ok = Array.isArray(rows) && rows.length === h && rows.every((r) => typeof r === "string" && r.length === w && /^[.0-9a-f]+$/i.test(r));
      dst[face] = ok ? (rows as string[]).map((r) => r.toLowerCase()) : null;
      if (ok) any = true;
    }
    (out as unknown as Record<string, unknown>)[part] = dst;
  }
  return any ? out : undefined;
}
export const COLOR_PARTS = ["top", "bottom", "accent", "shoes", "hair", "eyes"] as const;

/** Each base model comes with its own look; colors and details are changed on top of it. */
export const BASE_LOOK: Record<Base, Omit<SkinSpec, "v" | "kind" | "name" | "base" | "arms" | "tone">> = {
  explorer: { hair: "short", pattern: "none", emblem: "none", finish: "matte", colors: { hair: "brown", eyes: "blue", top: "teal", bottom: "navy", shoes: "gray", accent: "brown" } },
  hoodie: { hair: "short", pattern: "none", emblem: "star", finish: "matte", colors: { hair: "black", eyes: "brown", top: "violet", bottom: "black", shoes: "white", accent: "white" } },
  knight: { hair: "short", pattern: "none", emblem: "diamond", finish: "shine", colors: { hair: "brown", eyes: "blue", top: "silver", bottom: "gray", shoes: "gray", accent: "crimson" } },
  ninja: { hair: "none", pattern: "none", emblem: "none", finish: "matte", colors: { hair: "black", eyes: "gray", top: "black", bottom: "black", shoes: "black", accent: "red" } },
  astronaut: { hair: "short", pattern: "none", emblem: "star", finish: "shine", colors: { hair: "brown", eyes: "green", top: "white", bottom: "white", shoes: "gray", accent: "orange" } },
  cyber: { hair: "buzz", pattern: "none", emblem: "bolt", finish: "glow", colors: { hair: "white", eyes: "cyan", top: "black", bottom: "black", shoes: "black", accent: "cyan" } },
  mage: { hair: "long", pattern: "stars", emblem: "moon", finish: "matte", colors: { hair: "silver", eyes: "violet", top: "purple", bottom: "purple", shoes: "brown", accent: "gold" } },
};

/**
 * Ready-made looks ("Vorlagen"). All of them are OBI's own: combinations of the base models above,
 * painted by paintSkin(). No downloaded skins, no characters of games, films, streamers or other clients,
 * so there is no license to worry about (see docs/skin-presets.md).
 */
export const SKIN_PRESETS: { id: string; name: [string, string]; spec: Omit<SkinSpec, "v" | "kind"> }[] = [
  { id: "neon-runner", name: ["Neon-Runner", "Neon runner"], spec: { name: "Neon-Runner", base: "cyber", arms: "slim", tone: "tan", hair: "buzz", pattern: "zigzag", emblem: "bolt", finish: "glow", colors: { hair: "magenta", eyes: "cyan", top: "black", bottom: "navy", shoes: "white", accent: "magenta" } } },
  { id: "shadow-blade", name: ["Schattenklinge", "Shadow blade"], spec: { name: "Schattenklinge", base: "ninja", arms: "wide", tone: "light", hair: "none", pattern: "gradient", emblem: "moon", finish: "matte", colors: { hair: "black", eyes: "red", top: "black", bottom: "black", shoes: "black", accent: "crimson" } } },
  { id: "frost-mage", name: ["Frostmagier", "Frost mage"], spec: { name: "Frostmagier", base: "mage", arms: "wide", tone: "porcelain", hair: "long", pattern: "stars", emblem: "diamond", finish: "shine", colors: { hair: "white", eyes: "cyan", top: "sky", bottom: "navy", shoes: "white", accent: "cyan" } } },
  { id: "lava-knight", name: ["Lavaritter", "Lava knight"], spec: { name: "Lavaritter", base: "knight", arms: "wide", tone: "medium", hair: "short", pattern: "gradient", emblem: "diamond", finish: "glow", colors: { hair: "black", eyes: "orange", top: "black", bottom: "crimson", shoes: "black", accent: "orange" } } },
  { id: "galaxy-pilot", name: ["Galaxie-Pilot", "Galaxy pilot"], spec: { name: "Galaxie-Pilot", base: "astronaut", arms: "wide", tone: "brown", hair: "short", pattern: "stars", emblem: "star", finish: "shine", colors: { hair: "black", eyes: "violet", top: "navy", bottom: "purple", shoes: "white", accent: "violet" } } },
  { id: "toxic-hacker", name: ["Gift-Hacker", "Toxic hacker"], spec: { name: "Gift-Hacker", base: "hoodie", arms: "wide", tone: "light", hair: "short", pattern: "checker", emblem: "bolt", finish: "glow", colors: { hair: "lime", eyes: "lime", top: "black", bottom: "gray", shoes: "black", accent: "lime" } } },
  { id: "royal-guard", name: ["Königswache", "Royal guard"], spec: { name: "Königswache", base: "knight", arms: "wide", tone: "dark", hair: "short", pattern: "split", emblem: "heart", finish: "shine", colors: { hair: "black", eyes: "brown", top: "gold", bottom: "purple", shoes: "black", accent: "gold" } } },
  { id: "sakura", name: ["Kirschblüte", "Cherry blossom"], spec: { name: "Kirschblüte", base: "mage", arms: "slim", tone: "light", hair: "long", pattern: "stars", emblem: "heart", finish: "matte", colors: { hair: "pink", eyes: "brown", top: "pink", bottom: "white", shoes: "pink", accent: "white" } } },
  { id: "street-camo", name: ["Street-Tarnung", "Street camo"], spec: { name: "Street-Tarnung", base: "hoodie", arms: "wide", tone: "tan", hair: "buzz", pattern: "camo", emblem: "none", finish: "matte", colors: { hair: "brown", eyes: "green", top: "green", bottom: "black", shoes: "white", accent: "orange" } } },
  { id: "ocean-ninja", name: ["Ozean-Ninja", "Ocean ninja"], spec: { name: "Ozean-Ninja", base: "ninja", arms: "slim", tone: "medium", hair: "none", pattern: "stripes", emblem: "none", finish: "shine", colors: { hair: "black", eyes: "cyan", top: "navy", bottom: "teal", shoes: "navy", accent: "cyan" } } },
  { id: "desert-explorer", name: ["Wüstenläufer", "Desert walker"], spec: { name: "Wüstenläufer", base: "explorer", arms: "wide", tone: "brown", hair: "short", pattern: "none", emblem: "star", finish: "matte", colors: { hair: "black", eyes: "brown", top: "gold", bottom: "brown", shoes: "brown", accent: "orange" } } },
  { id: "midnight-gold", name: ["Mitternacht-Gold", "Midnight gold"], spec: { name: "Mitternacht", base: "cyber", arms: "wide", tone: "dark", hair: "short", pattern: "split", emblem: "diamond", finish: "shine", colors: { hair: "black", eyes: "gold", top: "black", bottom: "black", shoes: "gold", accent: "gold" } } },
];

export const defaultSkin = (base: Base = "explorer"): SkinSpec => ({
  v: 1, kind: "skin", name: "", base, arms: "wide", tone: "light",
  ...JSON.parse(JSON.stringify(BASE_LOOK[base])),
});

const one = <T extends readonly string[]>(l: T, v: unknown, d: T[number]) => ((l as readonly unknown[]).includes(v) ? (v as T[number]) : d);
const col = (v: unknown, d: ColorName) => (typeof v === "string" && v in COLORS ? (v as ColorName) : d);
const obj = (v: unknown) => (v && typeof v === "object" ? (v as Record<string, unknown>) : {});

export function normalizeSkin(raw: unknown, fallback: SkinSpec = defaultSkin()): SkinSpec {
  const o = obj(raw), c = obj(o.colors), base = one(SKIN_BASES, o.base, fallback.base);
  const f = fallback.base === base ? fallback : { ...defaultSkin(base), arms: fallback.arms, tone: fallback.tone };
  return {
    v: 1, kind: "skin",
    name: typeof o.name === "string" ? o.name.trim().slice(0, 24) : f.name,
    base,
    arms: o.arms === "slim" || o.arms === "wide" ? o.arms : f.arms,
    tone: one(TONE_NAMES as unknown as readonly SkinTone[], o.tone, f.tone),
    hair: one(SKIN_HAIR, o.hair, f.hair),
    pattern: one(SKIN_PATTERNS, o.pattern, f.pattern),
    emblem: one(SKIN_EMBLEMS, o.emblem, f.emblem),
    finish: one(SKIN_FINISH, o.finish, f.finish),
    colors: {
      hair: col(c.hair, f.colors.hair), eyes: col(c.eyes, f.colors.eyes), top: col(c.top, f.colors.top),
      bottom: col(c.bottom, f.colors.bottom), shoes: col(c.shoes, f.colors.shoes), accent: col(c.accent, f.colors.accent),
    },
    ...(() => { const p = "paint" in o ? normalizePaint(o.paint) : f.paint; return p ? { paint: p } : {}; })(),
    // own pixels only come with the skin itself, never from a fallback (a new look replaces them)
    ...(skinPixelsOk(o.pixels) ? { pixels: o.pixels } : {}),
  };
}

/** The JSON shape the AI fills (skin.schema.json). */
export function skinForAi(s: SkinSpec) {
  return { base: s.base, arms: s.arms, tone: s.tone, hair: s.hair, pattern: s.pattern, emblem: s.emblem, finish: s.finish, colors: s.colors, name: s.name, paint: s.paint ?? null };
}

// ------------------------------------------------------------------ painting
type RGBA = [number, number, number, number];
const hex = (h: string): RGBA => [parseInt(h.slice(1, 3), 16), parseInt(h.slice(3, 5), 16), parseInt(h.slice(5, 7), 16), 255];
const mix = (a: RGBA, b: RGBA, t: number): RGBA => [a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t, 255];
const shade = (c: RGBA, k: number): RGBA => (k >= 1 ? mix(c, [255, 255, 255, 255], Math.min(1, k - 1)) : mix(c, [0, 0, 0, 255], 1 - k));
const lum = (c: RGBA) => (0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]) / 255;
const CLEAR: RGBA = [0, 0, 0, 0];

type Face = "top" | "bottom" | "right" | "front" | "left" | "back";
const FACE_LIGHT: Record<Face, number> = { top: 1.1, bottom: 0.78, right: 0.9, front: 1, left: 0.9, back: 0.86 };
type Part = "head" | "hat" | "body" | "jacket" | "rarm" | "rsleeve" | "larm" | "lsleeve" | "rleg" | "rpants" | "lleg" | "lpants";
/** Paints one pixel of a part. x,y are local to the face; w,h its size. Returns null = leave as is. */
type Painter = (part: Part, face: Face, x: number, y: number, w: number, h: number) => RGBA | null;

/** Minecraft skin layout: box at (u,v) with size w×h×d. */
function boxFaces(u: number, v: number, w: number, h: number, d: number): [Face, number, number, number, number][] {
  return [
    ["top", u + d, v, w, d],
    ["bottom", u + d + w, v, w, d],
    ["right", u, v + d, d, h],
    ["front", u + d, v + d, w, h],
    ["left", u + d + w, v + d, d, h],
    ["back", u + 2 * d + w, v + d, w, h],
  ];
}
export function skinLayout(slim: boolean): [Part, number, number, number, number, number][] {
  const a = slim ? 3 : 4;
  return [
    ["head", 0, 0, 8, 8, 8], ["hat", 32, 0, 8, 8, 8],
    ["body", 16, 16, 8, 12, 4], ["jacket", 16, 32, 8, 12, 4],
    ["rarm", 40, 16, a, 12, 4], ["rsleeve", 40, 32, a, 12, 4],
    ["larm", 32, 48, a, 12, 4], ["lsleeve", 48, 48, a, 12, 4],
    ["rleg", 0, 16, 4, 12, 4], ["rpants", 0, 32, 4, 12, 4],
    ["lleg", 16, 48, 4, 12, 4], ["lpants", 0, 48, 4, 12, 4],
  ];
}

const hash = (x: number, y: number, s: number) => {
  let h = (x * 374761393 + y * 668265263 + s * 2147483647) | 0;
  h = Math.imul(h ^ (h >>> 13), 1274126177);
  return ((h ^ (h >>> 16)) >>> 0) / 4294967295;
};

// 5x5 emblems (original pixel icons)
const EMBLEM: Record<Exclude<SkinSpec["emblem"], "none">, string[]> = {
  star: ["..#..", ".###.", "#####", ".#.#.", "#...#"],
  bolt: ["..##.", ".##..", "####.", "..##.", ".##.."],
  heart: [".#.#.", "#####", "#####", ".###.", "..#.."],
  diamond: ["..#..", ".###.", "#####", ".###.", "..#.."],
  moon: [".###.", "##...", "#....", "##...", ".###."],
};

function patternAt(p: SkinSpec["pattern"], x: number, y: number, h: number, a: RGBA, b: RGBA, seed: number): RGBA {
  switch (p) {
    case "stripes": return y % 3 === 0 ? b : a;
    case "checker": return (Math.floor(x / 2) + Math.floor(y / 2)) % 2 ? b : a;
    case "camo": {
      const n = hash(Math.floor(x / 2), Math.floor(y / 2), seed);
      return n > 0.66 ? b : n > 0.4 ? mix(a, b, 0.45) : a;
    }
    case "gradient": return mix(a, b, Math.min(1, y / Math.max(1, h - 1)));
    case "stars": return hash(x, y, seed) > 0.93 ? shade(b, 1.3) : a;
    case "zigzag": return (y + Math.abs((x % 4) - 2)) % 4 === 0 ? b : a;
    case "split": return x < 4 ? a : b; // fronts are 8 wide; sides keep it simple
    default: return a;
  }
}

/** Paints the skin into a 64×64 RGBA buffer (row-major). */
export function paintSkin(s: SkinSpec): Uint8ClampedArray {
  if (skinPixelsOk(s.pixels)) return b64ToPixels(s.pixels);
  const px = new Uint8ClampedArray(64 * 64 * 4);
  const slim = s.arms === "slim";
  const C = Object.fromEntries(Object.entries(s.colors).map(([k, v]) => [k, hex(COLORS[v])])) as Record<keyof SkinSpec["colors"], RGBA>;
  const skin = hex(SKIN_TONES[s.tone]);
  const top = C.top, bottom = C.bottom, acc = C.accent, shoes = C.shoes, hair = C.hair;
  const metal = s.base === "knight";
  const bright = s.finish === "glow" ? shade(acc, 1.35) : acc;
  const lines = s.finish === "glow" ? shade(acc, 1.5) : acc;
  const second = s.pattern === "none" ? top : s.colors.accent === s.colors.top ? shade(top, 0.7) : acc;
  const cloth = (x: number, y: number, h: number, seed: number, a = top) => patternAt(s.pattern, x, y, h, a, second, seed);
  const hairOn = s.hair !== "none" && s.base !== "ninja";

  const painter: Painter = (part, face, x, y, w, h) => {
    const sideOfArm = part === "rarm" || part === "larm";
    const leg = part === "rleg" || part === "lleg";
    switch (part) {
      case "head": {
        if (face === "top") return hairOn ? hair : s.base === "ninja" ? top : skin;
        if (face === "bottom") return shade(skin, 0.85);
        // hair: top rows all around, longer at the back/sides for long hair
        const hairRows = s.hair === "long" ? (face === "back" ? 8 : face === "front" ? 1 : 6) : s.hair === "buzz" ? 1 : s.hair === "short" ? (face === "front" ? 2 : face === "back" ? 4 : 3) : 0;
        if (hairOn && y < hairRows) return face === "front" && s.hair === "short" && y === 1 && x > 1 && x < 6 ? skin : hair;
        if (hairOn && s.hair === "long" && face === "front" && (x === 0 || x === 7) && y < 6) return hair;
        if (face === "front") {
          if (y === 4 && (x === 1 || x === 6)) return [245, 245, 245, 255];
          if (y === 4 && (x === 2 || x === 5)) return C.eyes;
          if (y === 3 && x >= 1 && x <= 2 && hairOn) return shade(hair, 0.9);
          if (y === 3 && x >= 5 && x <= 6 && hairOn) return shade(hair, 0.9);
          if (y === 6 && (x === 3 || x === 4)) return shade(skin, 0.78);
          if (y === 5 && (x === 3 || x === 4)) return shade(skin, 0.92);
        }
        return skin;
      }
      case "hat": {
        switch (s.base) {
          case "hoodie": // hood around the head, face open
            if (face === "front") return y === 0 || x === 0 || x === 7 ? top : null;
            if (face === "bottom") return null;
            return cloth(x, y, h, 7);
          case "knight": // helmet with a visor slit
            if (face === "bottom") return null;
            if (face === "front" && y === 4 && x >= 1 && x <= 6) return [16, 16, 20, 255];
            if (face === "front" && y === 6 && (x === 2 || x === 5)) return [16, 16, 20, 255];
            if (face === "front" && x >= 3 && x <= 4 && y >= 2) return shade(top, 1.18); // nose guard
            if (face === "top" && (x === 3 || x === 4)) return acc;
            return shade(top, y % 4 === 0 ? 1.12 : 1);
          case "ninja": // mask with an eye band
            if (face === "bottom") return null;
            if (face === "front" && (y === 3 || y === 4) && x >= 1 && x <= 6) return null;
            if (face === "back" && y === 2 && (x === 3 || x === 4)) return acc;
            return y === 2 && face !== "top" ? acc : top;
          case "astronaut": // helmet with a tinted visor
            if (face === "bottom") return null;
            if (face === "front" && y >= 2 && y <= 6 && x >= 1 && x <= 6) {
              const v = mix([10, 14, 34, 255], [70, 96, 150, 255], (x + (6 - y)) / 12);
              return x + y === 5 || (x + y === 6 && x < 4) ? [235, 240, 255, 230] : [v[0], v[1], v[2], 235];
            }
            return face === "top" || y === 0 || y === 7 || x === 0 || x === 7 ? shade(top, 0.92) : top;
          case "cyber": // light visor across the eyes
            if (face === "front" && y === 4) return [lines[0], lines[1], lines[2], 235];
            if ((face === "left" || face === "right") && y === 4 && x > 3) return lines;
            return null;
          case "mage": // pointed hood look: rim only
            if (face === "top") return hairOn ? null : top;
            if (face === "front") return y === 0 ? acc : x === 0 || x === 7 ? top : null;
            if (face === "bottom") return null;
            return y === 0 ? acc : top;
          default:
            return null;
        }
      }
      case "body": {
        if (face === "top" || face === "bottom") return top;
        let c = cloth(x, y, h, 1);
        if (s.base === "explorer" && y === 10) c = acc; // belt
        if (s.base === "explorer" && y === 10 && face === "front" && (x === 3 || x === 4)) c = shade(acc, 1.3);
        if (s.base === "hoodie") {
          if (face === "front" && y >= 8 && y <= 10 && x >= 1 && x <= 6) c = shade(c, 0.82); // pocket
          if (face === "front" && y <= 2 && (x === 2 || x === 5)) c = y === 2 ? acc : shade(acc, 0.85); // hood strings
          if (y === 11) c = shade(c, 0.85);
        }
        if (metal) {
          c = shade(top, y % 4 === 0 ? 1.15 : x % 4 === 0 ? 0.88 : 1);
          if (y === 9 || y === 10) c = acc;
        }
        if (s.base === "ninja" && y === 9) c = acc; // sash
        if (s.base === "ninja" && face === "front" && y < 9 && Math.abs(x - y * 0.6 - 1) < 0.6) c = shade(top, 1.25);
        if (s.base === "astronaut") {
          if (face === "front" && y >= 3 && y <= 5 && x >= 2 && x <= 5) c = y === 4 && x % 2 === 0 ? acc : [40, 44, 52, 255];
          if (y === 8) c = acc;
        }
        if (s.base === "cyber" && (face === "front" || face === "back")) {
          if ((x === 1 && y > 1) || (x === 6 && y < 10) || (y === 6 && x > 0 && x < 7)) c = lines;
        }
        if (s.base === "mage") {
          if (face === "front" && (x === 3 || x === 4)) c = acc;
          if (y === 6) c = shade(acc, 0.9);
        }
        const ey = s.base === "hoodie" ? 3 : 2; // first emblem row
        if (s.emblem !== "none" && face === "front" && x >= 2 && x <= 6 && y >= ey && y < ey + 5 && s.base !== "astronaut") {
          if (EMBLEM[s.emblem][y - ey][x - 2] === "#") c = s.base === "cyber" ? lines : Math.abs(lum(c) - lum(bright)) < 0.18 ? shade(bright, lum(c) > 0.5 ? 0.55 : 1.45) : bright;
        }
        return c;
      }
      case "rarm":
      case "larm": {
        const sleeve = s.base === "explorer" ? 4 : 12;
        const handY = 10; // last two rows = hand
        if (face === "top") return sleeve > 0 ? top : skin;
        const glove = s.base === "knight" || s.base === "astronaut" || s.base === "ninja" || s.base === "cyber";
        if (face === "bottom") return glove ? (metal ? top : shade(top, 0.8)) : skin;
        if (y >= handY) return glove ? (metal ? shade(top, 0.9) : s.base === "astronaut" ? shade(top, 0.85) : shade(top, 0.8)) : skin;
        if (y < sleeve) {
          let c = cloth(x, y, h, 3);
          if (s.base === "explorer" && y === sleeve - 1) c = shade(c, 0.85);
          if (s.base === "hoodie" && y === 9) c = shade(top, 0.8);
          if (metal) c = shade(top, y % 4 === 0 ? 1.15 : 0.98);
          if (s.base === "ninja" && y >= 6) c = (x + y) % 3 === 0 ? shade(top, lum(top) < 0.3 ? 2.6 : 0.7) : shade(top, lum(top) < 0.3 ? 1.6 : 0.9); // wraps
          if (s.base === "astronaut" && y === 5) c = acc;
          if (s.base === "cyber" && x === Math.floor(w / 2) && face !== "back") c = lines;
          if (s.base === "mage" && y >= 8) c = acc;
          return c;
        }
        return sideOfArm ? skin : skin;
      }
      case "rleg":
      case "lleg": {
        const robe = s.base === "mage";
        if (face === "top") return robe ? top : bottom;
        if (face === "bottom") return shoes;
        if (!robe && y >= 9) return y === 9 ? shade(shoes, 1.12) : shoes;
        let c = robe ? cloth(x, y + 12, 24, 1) : s.pattern === "camo" || s.pattern === "checker" ? cloth(x, y, h, 5, bottom) : bottom;
        if (robe && y >= 10) c = acc;
        if (robe && face === "front" && x === (part === "rleg" ? 3 : 0)) c = acc;
        if (metal) c = shade(bottom, y % 4 === 0 ? 1.15 : 1);
        if (s.base === "astronaut" && y === 4) c = acc;
        if (s.base === "cyber" && x === 1 && face !== "back") c = lines;
        if (s.base === "explorer" && face === "front" && y === 4 && x === (part === "rleg" ? 0 : 3)) c = shade(bottom, 0.8);
        if (leg && s.base === "ninja" && y >= 7) c = (x + y) % 3 === 0 ? shade(bottom, lum(bottom) < 0.3 ? 2.6 : 0.7) : shade(bottom, lum(bottom) < 0.3 ? 1.6 : 0.9);
        return c;
      }
      // second layer: armor plates, shoulder pads, hood strings
      case "rsleeve":
      case "lsleeve":
        if (metal && y <= 2 && face !== "bottom") return shade(top, y === 2 ? 0.85 : 1.15);
        if (s.base === "astronaut" && y <= 1 && face !== "bottom") return acc;
        return null;
      case "jacket":
        if (metal && face === "front" && y >= 1 && y <= 7 && x >= 1 && x <= 6) return x === 1 || x === 6 || y === 1 ? shade(top, 1.2) : null;
        if (s.base === "mage" && (face === "front" || face === "back") && y >= 11) return acc;
        return null;
      case "rpants":
      case "lpants":
        if (metal && y <= 4 && y >= 1 && face === "front") return shade(top, 1.15);
        return null;
    }
    return null;
  };

  for (const [part, u, v, w, h, d] of skinLayout(slim)) {
    const outer = part === "hat" || part === "jacket" || part.endsWith("sleeve") || part.endsWith("pants");
    const seed = u * 7 + v;
    for (const [face, fx, fy, fw, fh] of boxFaces(u, v, w, h, d)) {
      for (let y = 0; y < fh; y++) {
        for (let x = 0; x < fw; x++) {
          let c = painter(part, face, x, y, fw, fh);
          if (!c) c = outer ? CLEAR : skin;
          if (c[3] > 0) {
            // light per face + a soft top-to-bottom falloff + tiny cloth noise
            let k = FACE_LIGHT[face] * (1.04 - 0.08 * (y / Math.max(1, fh - 1)));
            k *= 0.97 + 0.06 * hash(fx + x, fy + y, seed);
            if (s.finish === "shine" && c !== skin && (x + y) % 7 === 0 && face !== "bottom") k *= 1.18;
            const a = c[3];
            c = shade(c, k);
            c = [c[0], c[1], c[2], a];
          }
          const i = ((fy + y) * 64 + fx + x) * 4;
          px[i] = c[0];
          px[i + 1] = c[1];
          px[i + 2] = c[2];
          px[i + 3] = c[3];
        }
      }
    }
  }
  if (s.paint) applyPaint(px, s.paint, slim);
  return px;
}

/** Where every paint face lands in the 64×64 skin: [x, y, w, h, mirror]. */
function paintTargets(slim: boolean): [part: keyof SkinPaint, face: string, x: number, y: number, w: number, h: number, mirror: boolean][] {
  const aw = slim ? 3 : 4;
  return [
    ["head", "top", 8, 0, 8, 8, false], ["head", "front", 8, 8, 8, 8, false], ["head", "back", 24, 8, 8, 8, false],
    ["head", "side", 0, 8, 8, 8, false], ["head", "side", 16, 8, 8, 8, true],
    ["body", "front", 20, 20, 8, 12, false], ["body", "back", 32, 20, 8, 12, false], ["body", "side", 16, 20, 4, 12, false], ["body", "side", 28, 20, 4, 12, true],
    // right arm (outer side = its right face), then the mirrored left arm
    ["arm", "front", 44, 20, aw, 12, false], ["arm", "back", 44 + aw + 4, 20, aw, 12, false], ["arm", "side", 40, 20, 4, 12, false],
    ["arm", "front", 36, 52, aw, 12, true], ["arm", "back", 36 + aw + 4, 52, aw, 12, true], ["arm", "side", 36 + aw, 52, 4, 12, true],
    ["leg", "front", 4, 20, 4, 12, false], ["leg", "back", 12, 20, 4, 12, false], ["leg", "side", 0, 20, 4, 12, false],
    ["leg", "front", 20, 52, 4, 12, true], ["leg", "back", 28, 52, 4, 12, true], ["leg", "side", 24, 52, 4, 12, true],
  ];
}

function applyPaint(px: Uint8ClampedArray, p: SkinPaint, slim: boolean) {
  const pal = p.palette.map(hex);
  for (const [part, face, fx, fy, w, h, mirror] of paintTargets(slim)) {
    const rows = (p[part] as Record<string, string[] | null>)[face];
    if (!rows) continue;
    const srcW = rows[0].length;
    for (let y = 0; y < h; y++) {
      for (let x = 0; x < w; x++) {
        // slim arms are 3 wide: sample the 4-wide painting
        let sx = srcW === w ? x : Math.min(srcW - 1, Math.floor((x * srcW) / w));
        if (mirror) sx = srcW - 1 - sx;
        const ch = rows[y][sx];
        if (ch === ".") continue;
        const c = pal[parseInt(ch, 16)];
        if (!c) continue;
        const i = ((fy + y) * 64 + fx + x) * 4;
        px[i] = c[0]; px[i + 1] = c[1]; px[i + 2] = c[2]; px[i + 3] = 255;
      }
    }
  }
}

// ------------------------------------------------------------------ chat ("ritter rot gold", "hoodie schwarz mit stern")
const has = (t: string, ...w: string[]) => w.some((x) => t.includes(x));
const BASE_WORDS: [Base, string[]][] = [
  ["knight", ["ritter", "rüstung", "ruestung", "knight", "armor", "armour", "paladin", "krieger"]],
  ["ninja", ["ninja", "assassin", "schatten", "shadow", "samurai"]],
  ["astronaut", ["astronaut", "weltraum", "space", "raumanzug", "kosmonaut", "nasa"]],
  ["cyber", ["cyber", "neon", "roboter", "robot", "tech", "futur", "hacker"]],
  ["mage", ["magier", "zauberer", "hexe", "mage", "wizard", "robe", "druide"]],
  ["hoodie", ["hoodie", "kapuze", "pulli", "pullover", "streetwear", "chill"]],
  ["explorer", ["abenteurer", "explorer", "normal", "standard", "klassisch", "classic", "t-shirt", "tshirt"]],
];
/** Theme words give a whole look (base + colors) when no base is named. */
const THEMES: [string[], Partial<SkinSpec> & { colors?: Partial<SkinSpec["colors"]> }][] = [
  [["feuer", "fire", "flamme", "lava", "inferno"], { base: "cyber", pattern: "gradient", finish: "glow", colors: { top: "crimson", bottom: "black", accent: "orange", eyes: "orange", hair: "red", shoes: "black" } }],
  [["eis", "ice", "frost", "schnee", "winter"], { base: "knight", pattern: "none", finish: "shine", colors: { top: "sky", bottom: "white", accent: "cyan", eyes: "cyan", hair: "white", shoes: "silver" } }],
  [["böse", "boese", "dunkel", "evil", "dark", "dämon", "daemon"], { base: "ninja", pattern: "none", finish: "glow", colors: { top: "black", bottom: "black", accent: "crimson", eyes: "red", hair: "black", shoes: "black" } }],
  [["natur", "wald", "forest", "nature", "jäger", "jaeger"], { base: "explorer", pattern: "camo", finish: "matte", colors: { top: "green", bottom: "brown", accent: "emerald", eyes: "green", hair: "brown", shoes: "brown" } }],
  [["könig", "koenig", "king", "royal", "prinz", "gold"], { base: "knight", emblem: "diamond", finish: "shine", colors: { top: "gold", bottom: "crimson", accent: "crimson", eyes: "blue", hair: "gold", shoes: "brown" } }],
  [["meer", "ocean", "ozean", "wasser", "pirat"], { base: "explorer", pattern: "stripes", colors: { top: "white", bottom: "navy", accent: "blue", eyes: "teal", hair: "brown", shoes: "brown" } }],
  [["galaxie", "galaxy", "sterne", "nacht", "night"], { base: "mage", pattern: "stars", colors: { top: "navy", bottom: "navy", accent: "violet", eyes: "violet", hair: "silver", shoes: "black" } }],
];
const TONE_WORDS: [SkinTone, string[]][] = [
  ["porcelain", ["sehr hell", "porzellan", "blass", "pale"]],
  ["dark", ["sehr dunkel", "dunkle haut", "dark skin"]],
  ["brown", ["braune haut", "brown skin"]],
  ["medium", ["mittlere haut", "medium skin"]],
  ["tan", ["gebräunt", "gebraeunt", "tan"]],
  ["light", ["helle haut", "light skin"]],
];
const PATTERN_WORDS: [SkinSpec["pattern"], string[]][] = [
  ["stripes", ["streifen", "gestreift", "stripe"]], ["checker", ["kariert", "karo", "schach", "checker"]],
  ["camo", ["camo", "tarn", "military"]], ["gradient", ["verlauf", "gradient", "fade"]],
  ["stars", ["sterne", "stars", "sternen"]], ["zigzag", ["zickzack", "zigzag", "zacken"]], ["split", ["zweifarbig", "geteilt", "split", "hälfte"]],
  ["none", ["einfarbig", "ohne muster", "kein muster", "plain"]],
];
const EMBLEM_WORDS: [SkinSpec["emblem"], string[]][] = [
  ["star", ["stern ", "stern-", "mit stern", "star"]], ["bolt", ["blitz", "bolt", "lightning"]], ["heart", ["herz", "heart"]],
  ["diamond", ["diamant", "diamond", "raute"]], ["moon", ["mond", "moon"]], ["none", ["ohne logo", "kein logo", "ohne zeichen", "no logo"]],
];
const PART_WORDS: [keyof SkinSpec["colors"], string[]][] = [
  ["hair", ["haare", "haar", "hair", "frisur"]], ["eyes", ["augen", "auge", "eyes", "eye"]],
  ["bottom", ["hose", "pants", "beine", "legs"]], ["shoes", ["schuhe", "stiefel", "shoes", "boots"]],
  ["accent", ["akzent", "details", "gürtel", "guertel", "rand", "accent", "trim", "visier", "visor"]],
  ["top", ["oberteil", "shirt", "jacke", "pulli", "anzug", "rüstung", "robe", "top", "jacket", "suit"]],
];

/** Text → new skin. A theme or a base starts a fresh look; part words ("haare blau") change only that part. */
export function applySkinRequest(cur: SkinSpec, text: string, themes = true): SkinSpec {
  const t = " " + text.toLowerCase() + " ";
  let s = normalizeSkin(JSON.parse(JSON.stringify(cur)), cur);
  const base = BASE_WORDS.find(([, w]) => has(t, ...w))?.[0];
  const theme = themes ? THEMES.find(([w]) => has(t, ...w))?.[1] : undefined;
  if (base && base !== cur.base) s = { ...defaultSkin(base), name: cur.name, arms: cur.arms, tone: cur.tone };
  if (theme) {
    const b = base ?? theme.base ?? s.base;
    s = { ...defaultSkin(b), name: cur.name, arms: cur.arms, tone: cur.tone };
    if (theme.pattern) s.pattern = theme.pattern;
    if (theme.emblem) s.emblem = theme.emblem;
    if (theme.finish) s.finish = theme.finish;
    s.colors = { ...s.colors, ...theme.colors };
  }
  if (has(t, "schmal", "slim", "alex", "dünne arme")) s.arms = "slim";
  if (has(t, "breit", "wide", "steve", "breite arme")) s.arms = "wide";
  const tone = TONE_WORDS.find(([, w]) => has(t, ...w))?.[0];
  if (tone) s.tone = tone;
  if (has(t, "lange haare", "long hair", "langhaar")) s.hair = "long";
  else if (has(t, "kurze haare", "short hair", "kurzhaar")) s.hair = "short";
  else if (has(t, "glatze", "keine haare", "bald", "ohne haare")) s.hair = "none";
  else if (has(t, "buzz", "kurzgeschoren", "rasiert")) s.hair = "buzz";
  const pattern = PATTERN_WORDS.find(([, w]) => has(t, ...w))?.[0];
  if (pattern) s.pattern = pattern;
  const emblem = EMBLEM_WORDS.find(([, w]) => has(t, ...w))?.[0];
  if (emblem) s.emblem = emblem;
  if (has(t, "leucht", "glow", "neon")) s.finish = "glow";
  else if (has(t, "glänz", "glaenz", "shiny", "shine", "metall", "chrom")) s.finish = "shine";
  else if (has(t, "matt", "matte")) s.finish = "matte";
  // colors: "haare blau" → that part; free colors → top, then accent
  const found = findColors(text);
  const free: ColorName[] = [];
  const low = text.toLowerCase();
  const partOf = (word: string | undefined) => (word ? PART_WORDS.find(([, w]) => w.some((x) => word.startsWith(x)))?.[0] : undefined);
  for (const c of found) {
    // the word right after the color ("blaue haare") wins, then the word right before ("haare blau")
    const next = low.slice(c.end).match(/^[a-zäöüß]*[\s,:-]+([a-zäöüß-]+)/)?.[1];
    const prev = low.slice(0, c.at).match(/([a-zäöüß-]+)[\s,:-]+(?:in\s+|ist\s+|sind\s+)?$/)?.[1];
    const part = partOf(next) ?? partOf(prev);
    if (part) s.colors[part] = c.name;
    else free.push(c.name);
  }
  if (free[0]) s.colors.top = free[0];
  if (free[1]) s.colors.accent = free[1];
  if (free[2]) s.colors.bottom = free[2];
  if (free[0] && !free[2] && (s.base === "ninja" || s.base === "mage" || s.base === "astronaut")) s.colors.bottom = free[0];
  return normalizeSkin(s, s);
}

export const SKIN_LABEL: Record<string, [string, string]> = {
  short: ["Kurz", "Short"], long: ["Lang", "Long"], buzz: ["Sehr kurz", "Buzz"],
  none: ["Keins", "None"], stripes: ["Streifen", "Stripes"], checker: ["Karo", "Checker"], camo: ["Tarn", "Camo"], gradient: ["Verlauf", "Gradient"],
  stars: ["Sterne", "Stars"], zigzag: ["Zickzack", "Zigzag"], split: ["Zweifarbig", "Split"],
  star: ["Stern", "Star"], bolt: ["Blitz", "Bolt"], heart: ["Herz", "Heart"], diamond: ["Diamant", "Diamond"], moon: ["Mond", "Moon"],
  matte: ["Matt", "Matte"], shine: ["Glanz", "Shine"], glow: ["Leuchtlinien", "Glow lines"],
  top: ["Oberteil", "Top"], bottom: ["Hose", "Pants"], accent: ["Akzent", "Accent"], shoes: ["Schuhe", "Shoes"], hair: ["Haare", "Hair"], eyes: ["Augen", "Eyes"],
  porcelain: ["Sehr hell", "Very light"], light: ["Hell", "Light"], tan: ["Gebräunt", "Tan"], medium: ["Mittel", "Medium"], brown: ["Braun", "Brown"], dark: ["Dunkel", "Dark"],
};

const BASE_LABEL: Record<Base, [string, string]> = {
  explorer: ["Abenteurer", "Explorer"], hoodie: ["Hoodie", "Hoodie"], knight: ["Ritter", "Knight"], ninja: ["Ninja", "Ninja"],
  astronaut: ["Astronaut", "Astronaut"], cyber: ["Cyber", "Cyber"], mage: ["Magier", "Mage"],
};
export const baseLabel = (b: Base, de: boolean) => BASE_LABEL[b][de ? 0 : 1];

export function skinSummary(s: SkinSpec, de: boolean): string {
  const t = (a: string, b: string) => (de ? a : b);
  const p = [baseLabel(s.base, de), s.arms === "slim" ? t("schmale Arme", "slim arms") : t("breite Arme", "wide arms")];
  const l = (k: string) => SKIN_LABEL[k][de ? 0 : 1];
  if (s.pattern !== "none") p.push(t("Muster: ", "pattern: ") + l(s.pattern));
  if (s.emblem !== "none") p.push(t("Zeichen: ", "emblem: ") + l(s.emblem));
  if (s.finish !== "matte") p.push(s.finish === "glow" ? t("leuchtende Linien", "glowing lines") : t("Glanz", "shine"));
  return p.join(", ") + ".";
}

/** "Überrasch mich": a random but matching look (accent differs from the main color). */
export function randomSkin(cur: SkinSpec, rnd: () => number = Math.random): SkinSpec {
  const pick = <T,>(l: readonly T[]) => l[Math.floor(rnd() * l.length)];
  const base = pick(SKIN_BASES);
  const nice: ColorName[] = ["red", "crimson", "orange", "gold", "lime", "green", "emerald", "teal", "cyan", "sky", "blue", "navy", "purple", "violet", "pink", "magenta", "white", "black", "silver"];
  const top = pick(nice);
  let accent = pick(nice);
  while (accent === top) accent = pick(nice);
  const s = defaultSkin(base);
  return normalizeSkin({
    ...s, name: "", arms: cur.arms, tone: cur.tone, pattern: rnd() < 0.5 ? "none" : pick(SKIN_PATTERNS), emblem: pick(SKIN_EMBLEMS),
    colors: { ...s.colors, top, accent, bottom: rnd() < 0.5 ? top : pick(["black", "navy", "gray", "brown", "white"] as ColorName[]), eyes: pick(nice) },
  }, s);
}

/** Encodes the painted pixels as PNG bytes (browser canvas). */
export async function skinPng(px: Uint8ClampedArray): Promise<Uint8Array> {
  const c = document.createElement("canvas");
  c.width = 64;
  c.height = 64;
  c.getContext("2d")!.putImageData(new ImageData(new Uint8ClampedArray(px), 64, 64), 0, 0);
  const blob = await new Promise<Blob>((ok, err) => c.toBlob((b) => (b ? ok(b) : err(Error("png"))), "image/png"));
  return new Uint8Array(await blob.arrayBuffer());
}
