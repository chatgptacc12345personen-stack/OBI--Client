// OBI visual effects: crosshair, block outline, swing animation, cape, enchantment glint,
// jump circles, step tiles, inspect animation, wings and crown.
// Purely cosmetic and client-side (only you see them). No effect on gameplay, hit boxes or timing
// on the server. One settings object; the launcher writes it to config/obi-cosmetics/visuals.json.
import { COLORS, ColorName, findColors } from "./colors";
import { AnimKey, keysText, normalizeKeys } from "./animPose";

export const CROSSHAIRS = ["vanilla", "cross", "dot", "circle", "ring", "cross_dot", "t_cross", "brackets", "pixel", "none"] as const;
/** Own pixel crosshair: PIXEL_N × PIXEL_N cells, "." = empty, "1"–"4" = palette color. */
export const PIXEL_N = 15;
/** Own cape art on the outside of the cape: CAPE_W × CAPE_H cells, "." = keep the background. */
export const CAPE_W = 10, CAPE_H = 16;
export const SWINGS = ["vanilla", "smooth", "slow", "punch"] as const;
export const CAPES = ["gradient", "stars", "waves", "split"] as const;
export const INSPECTS = ["karambit", "flip", "spin", "toss", "edge", "heft", "raise", "twirl", "custom"] as const;
export const WINGS = ["feather", "crystal"] as const;
export const CROWNS = ["crown", "halo"] as const;
/** Inspect key: one letter. Default G (not used by vanilla Minecraft). */
export const INSPECT_KEYS = ["G", "H", "J", "K", "N", "V", "Z", "Y"] as const;

export const OUTLINE_STYLES = ["solid", "gradient", "heartbeat", "flicker"] as const;

/** Outline color and brightness over time, the same math as OutlineFx.java in the mod. */
export function outlineLook(style: string, color: string, color2: string, ms: number): { color: string; alpha: number } {
  const rgb = (h: string) => [1, 3, 5].map((i) => parseInt(h.slice(i, i + 2), 16));
  let c = color;
  if (style === "gradient") {
    const t = 0.5 - 0.5 * Math.cos(((ms % 3000) / 3000) * Math.PI * 2), a = rgb(color), b = rgb(color2);
    c = "#" + a.map((v, i) => Math.round(v + (b[i] - v) * t).toString(16).padStart(2, "0")).join("");
  }
  let alpha = 1;
  if (style === "heartbeat") {
    const t = (ms % 1400) / 1400;
    const bump = (k: number) => { const d = Math.abs(t - k) / 0.08; return d >= 1 ? 0 : 1 - d * d * (3 - 2 * d); };
    alpha = 0.45 + 0.55 * Math.max(bump(0.06), 0.7 * bump(0.26));
  } else if (style === "flicker") {
    const s = ms / 1000;
    alpha = 0.72 + 0.28 * (0.5 * Math.sin(s * 7.3) + 0.3 * Math.sin(s * 13.1 + 1.7) + 0.2 * Math.sin(s * 23.9 + 0.4));
  }
  return { color: c, alpha };
}

export interface Visuals {
  v: 1;
  crosshair: { style: (typeof CROSSHAIRS)[number]; color: ColorName; size: number; gap: number; thickness: number; outline: boolean; exact?: boolean; smooth?: boolean; pixels?: string[]; palette?: string[] };
  /** style: solid, gradient (color → color2 and back), heartbeat (double beat), flicker (like a torch) */
  outline: { on: boolean; color: ColorName; width: number; pulse: boolean; rainbow: boolean; style: (typeof OUTLINE_STYLES)[number]; color2: ColorName };
  swing: { style: (typeof SWINGS)[number]; speed: number; scale: number; x: number; y: number; noEquipDip: boolean };
  cape: { on: boolean; style: (typeof CAPES)[number]; a: ColorName; b: ColorName; art?: string[]; palette?: string[] };
  glint: { on: boolean; color: ColorName; speed: number; strength: number };
  jump: { on: boolean; color: ColorName; rainbow: boolean; size: number; double: boolean };
  steps: { on: boolean; color: ColorName; rainbow: boolean; fade: number };
  /** custom = own track (keys), made by the AI or from a dropped video */
  inspect: { on: boolean; style: (typeof INSPECTS)[number]; key: (typeof INSPECT_KEYS)[number]; speed: number; keys?: AnimKey[] };
  wings: { on: boolean; style: (typeof WINGS)[number]; a: ColorName; b: ColorName; size: number };
  crown: { on: boolean; style: (typeof CROWNS)[number]; color: ColorName; gem: ColorName };
  /** best weapon from the hotbar hangs on your back while you hold something else (third person, only you) */
  back: { on: boolean };
  /** OBI look for the title screen and menus in game (gradient background, flat buttons); scene: your world lives behind the main menu */
  menu: { on: boolean; scene: boolean };
}

export const defaultVisuals = (): Visuals => ({
  v: 1,
  crosshair: { style: "vanilla", color: "white", size: 5, gap: 2, thickness: 1, outline: true },
  outline: { on: false, color: "violet", width: 3, pulse: false, rainbow: false, style: "solid", color2: "cyan" },
  swing: { style: "vanilla", speed: 1, scale: 1, x: 0, y: 0, noEquipDip: false },
  cape: { on: false, style: "gradient", a: "violet", b: "navy" },
  glint: { on: false, color: "violet", speed: 0.5, strength: 0.75 },
  jump: { on: false, color: "violet", rainbow: false, size: 1, double: false },
  steps: { on: false, color: "cyan", rainbow: false, fade: 1.2 },
  inspect: { on: false, style: "karambit", key: "G", speed: 1 },
  wings: { on: false, style: "feather", a: "white", b: "sky", size: 1 },
  crown: { on: false, style: "crown", color: "gold", gem: "red" },
  back: { on: false },
  menu: { on: true, scene: true },
});

const clamp = (v: unknown, lo: number, hi: number, d: number) => (typeof v === "number" && Number.isFinite(v) ? Math.min(hi, Math.max(lo, v)) : d);
const one = <T extends readonly string[]>(l: T, v: unknown, d: T[number]) => ((l as readonly unknown[]).includes(v) ? (v as T[number]) : d);
const col = (v: unknown, d: ColorName) => (typeof v === "string" && v in COLORS ? (v as ColorName) : d);
const bool = (v: unknown, d: boolean) => (typeof v === "boolean" ? v : d);
const obj = (v: unknown) => (v && typeof v === "object" ? (v as Record<string, unknown>) : {});

const HEX = /^#[0-9a-f]{6}$/;
/** Pixel rows: exactly h rows of w cells, only "." and "1"–"4"; anything else → undefined. */
export function pixelRows(v: unknown, w: number, h: number): string[] | undefined {
  if (!Array.isArray(v) || v.length !== h) return undefined;
  const rows = v.map((r) => (typeof r === "string" ? r.padEnd(w, ".").slice(0, w).replace(/[^.1-4]/g, ".") : null));
  return rows.every((r) => r !== null) && rows.some((r) => /[1-4]/.test(r!)) ? (rows as string[]) : undefined;
}
export function palette4(v: unknown, first: string): string[] {
  const a = Array.isArray(v) ? v.map((c) => (typeof c === "string" ? c.toLowerCase() : "")) : [];
  const d = [first, "#ffffff", "#111111", "#ff3b5c"];
  return d.map((x, i) => (HEX.test(a[i] ?? "") ? a[i] : x));
}

function inspectOf(i: Record<string, unknown>, d: Visuals): Visuals["inspect"] {
  const keys = normalizeKeys(i.keys);
  let style = one(INSPECTS, i.style, d.inspect.style);
  if (style === "custom" && !keys) style = d.inspect.style;
  const out: Visuals["inspect"] = { on: bool(i.on, false), style, key: one(INSPECT_KEYS, i.key, d.inspect.key), speed: clamp(i.speed, 0.5, 2, 1) };
  if (style === "custom" && keys) out.keys = keys;
  return out;
}

export function normalizeVisuals(raw: unknown): Visuals {
  const d = defaultVisuals(), o = obj(raw);
  const c = obj(o.crosshair), l = obj(o.outline), s = obj(o.swing), k = obj(o.cape), g = obj(o.glint);
  const j = obj(o.jump), st = obj(o.steps), i = obj(o.inspect), w = obj(o.wings), cr = obj(o.crown);
  return {
    v: 1,
    crosshair: (() => {
      // exact: size, gap and thickness in real screen pixels (finer, e.g. a 1-pixel dot); otherwise in GUI pixels
      const exact = bool(c.exact, false);
      const base = { style: one(CROSSHAIRS, c.style, d.crosshair.style), color: col(c.color, d.crosshair.color), size: clamp(c.size, exact ? 1 : 2, exact ? 40 : 12, 5), gap: clamp(c.gap, 0, exact ? 30 : 8, 2), thickness: clamp(c.thickness, 1, exact ? 8 : 3, 1), outline: bool(c.outline, true), ...(exact ? { exact: true } : {}), ...(bool(c.smooth, false) ? { smooth: true } : {}) };
      const px = pixelRows(c.pixels, PIXEL_N, PIXEL_N);
      if (!px) return base.style === "pixel" ? { ...base, style: "cross" as const } : base;
      return { ...base, pixels: px, palette: palette4(c.palette, COLORS[base.color]) };
    })(),
    outline: { on: bool(l.on, false), color: col(l.color, d.outline.color), width: clamp(l.width, 1, 6, 3), pulse: bool(l.pulse, false), rainbow: bool(l.rainbow, false), style: one(OUTLINE_STYLES, l.style, "solid"), color2: col(l.color2, d.outline.color2) },
    swing: { style: one(SWINGS, s.style, d.swing.style), speed: clamp(s.speed, 0.4, 2, 1), scale: clamp(s.scale, 0.5, 1.5, 1), x: clamp(s.x, -0.5, 0.5, 0), y: clamp(s.y, -0.5, 0.5, 0), noEquipDip: bool(s.noEquipDip, false) },
    cape: (() => {
      const base = { on: bool(k.on, false), style: one(CAPES, k.style, d.cape.style), a: col(k.a, d.cape.a), b: col(k.b, d.cape.b) };
      const art = pixelRows(k.art, CAPE_W, CAPE_H);
      return art ? { ...base, art, palette: palette4(k.palette, COLORS[base.a]) } : base;
    })(),
    glint: { on: bool(g.on, false), color: col(g.color, d.glint.color), speed: clamp(g.speed, 0, 1, 0.5), strength: clamp(g.strength, 0, 1, 0.75) },
    jump: { on: bool(j.on, false), color: col(j.color, d.jump.color), rainbow: bool(j.rainbow, false), size: clamp(j.size, 0.5, 2, 1), double: bool(j.double, false) },
    steps: { on: bool(st.on, false), color: col(st.color, d.steps.color), rainbow: bool(st.rainbow, false), fade: clamp(st.fade, 0.5, 3, 1.2) },
    inspect: inspectOf(i, d),
    wings: { on: bool(w.on, false), style: one(WINGS, w.style, d.wings.style), a: col(w.a, d.wings.a), b: col(w.b, d.wings.b), size: clamp(w.size, 0.6, 1.4, 1) },
    crown: { on: bool(cr.on, false), style: one(CROWNS, cr.style, d.crown.style), color: col(cr.color, d.crown.color), gem: col(cr.gem, d.crown.gem) },
    back: { on: bool(obj(o.back).on, false) },
    menu: { on: bool(obj(o.menu).on, true), scene: bool(obj(o.menu).scene, true) },
  };
}

/** The exact JSON the OBI Cosmetics mod reads (colors as hex). */
export function visualsForGame(v: Visuals) {
  const h = (c: ColorName) => COLORS[c].slice(1);
  return {
    version: 1,
    crosshair: { ...v.crosshair, color: h(v.crosshair.color), ...(v.crosshair.pixels ? { pixels: v.crosshair.pixels, palette: v.crosshair.palette!.map((x) => x.slice(1)) } : {}) },
    outline: { ...v.outline, color: h(v.outline.color), color2: h(v.outline.color2) },
    swing: v.swing,
    cape: { on: v.cape.on },
    glint: { on: v.glint.on, speed: v.glint.speed, strength: v.glint.strength },
    jump: { ...v.jump, color: h(v.jump.color) },
    steps: { ...v.steps, color: h(v.steps.color) },
    inspect: { on: v.inspect.on, key: v.inspect.key, speed: v.inspect.speed, style: v.inspect.style === "custom" && v.inspect.keys ? keysText(v.inspect.keys) : v.inspect.style },
    wings: { ...v.wings, a: h(v.wings.a), b: h(v.wings.b) },
    crown: { ...v.crown, color: h(v.crown.color), gem: h(v.crown.gem) },
    back: v.back,
    menu: v.menu,
  };
}

// ---------- chat: "fadenkreuz pink punkt", "block umrandung lila pulsierend", "umhang sterne blau",
// "sprungkreise lila doppelt", "schritt kacheln regenbogen", "karambit inspect", "flügel kristall", "krone gold" ----------
const has = (t: string, ...w: string[]) => w.some((x) => t.includes(x));

export function applyVisualsRequest(cur: Visuals, text: string): Visuals {
  const t = " " + text.toLowerCase() + " ";
  const colors = findColors(text).map((c) => c.name);
  const v = normalizeVisuals(JSON.parse(JSON.stringify(cur)));
  const generic = has(t, " aus ", " aus.", "ausschalten", " weg", " normal", "vanilla", " off ", "standard");
  const offFor = (...w: string[]) => generic || has(t, ...w.flatMap((x) => ["ohne " + x, "kein " + x, "keine " + x, "keinen " + x]));
  if (has(t, "fadenkreuz", "crosshair", "zielkreuz", "fadenkeuz")) {
    const c = v.crosshair;
    if (has(t, "ganz weg", "komplett weg", "unsichtbar", "kein fadenkreuz", "keinen fadenkreuz", "no crosshair", "hide crosshair")) c.style = "none";
    else if (offFor("fadenkreuz", "crosshair")) c.style = "vanilla";
    else if (has(t, "klammer", "bracket")) c.style = "brackets";
    else if (has(t, "kreis mit punkt", "ring mit punkt", "circle with dot", "circle dot")) c.style = "circle";
    else if (has(t, "kreis", "ring", "circle")) c.style = "ring";
    else if (has(t, "kreuz mit punkt", "kreuz und punkt", "cross dot", "mit punkt")) c.style = "cross_dot";
    else if (has(t, "punkt", "dot", "mini")) c.style = "dot";
    else if (c.style === "vanilla" || has(t, "kreuz", "plus", "cross")) c.style = "cross";
    if (colors[0]) c.color = colors[0];
    // smooth: no square pixels (round circle, soft edges); a round shape is smooth unless pixels are asked for
    if (has(t, "pixel", "pixelig", "kantig", "retro")) c.smooth = false;
    else if (has(t, "glatt", "rund", "smooth", "weich", "nicht aus pixel", "ohne pixel", "vollständig", "vollstaendig", "sauber", "clean") || c.style === "ring" || c.style === "circle") c.smooth = true;
    // tiny / exact: real screen pixels, a minimal dot is 1-2 pixels
    const tiny = has(t, "minimal", "winzig", "tiny", "mini", "ganz klein", "1 pixel", "ein pixel", "einem pixel");
    if (tiny || has(t, "exakt", "genau", "präzise", "praezise", "exact", "precise")) {
      if (!c.exact) { c.exact = true; c.size = Math.min(40, c.size * 2); c.gap = c.gap * 2; c.thickness = c.thickness * 2; }
      if (tiny && c.style === "dot") c.thickness = has(t, "1 pixel", "ein pixel", "einem pixel") ? 1 : 2;
    }
    const [sMin, sMax, tMax] = c.exact ? [1, 40, 8] : [2, 12, 3];
    if (has(t, "größer", "groesser", "groß", "bigger", "big")) c.size = Math.min(sMax, c.size + 2);
    if (!tiny && has(t, "kleiner", "klein", "smaller", "small")) c.size = Math.max(sMin, c.size - 2);
    if (has(t, "dicker", "dick", "thicker")) c.thickness = Math.min(tMax, c.thickness + 1);
    if (has(t, "dünner", "dünn", "thinner")) c.thickness = Math.max(1, c.thickness - 1);
    if (has(t, "ohne rand", "kein rand", "no outline")) c.outline = false;
    else if (has(t, "mit rand", "outline")) c.outline = true;
  }
  if (has(t, "umrandung", "block outline", "outline", "blockrand", "block rand", "block overlay", "auswahl")) {
    const o = v.outline;
    o.on = !offFor("umrandung", "outline", "rand");
    if (colors[0]) o.color = colors[0];
    if (has(t, "regenbogen", "rainbow", "bunt")) o.rainbow = true;
    if (has(t, "puls", "blink", "pulse")) o.pulse = true;
    if (has(t, "dicker", "dick", "thick")) o.width = Math.min(6, o.width + 1);
    if (has(t, "dünner", "dünn", "thin")) o.width = Math.max(1, o.width - 1);
  }
  const inspectWords = has(t, "inspect", "inspizier", "karambit");
  if (has(t, "schlag", "swing", "schwing", "hand") || (has(t, "animation") && !inspectWords)) {
    const s = v.swing;
    if (offFor("animation", "schlag", "swing")) s.style = "vanilla";
    else if (has(t, "langsam", "slow")) { s.style = "slow"; s.speed = 0.6; }
    else if (has(t, "punch", "boxen", "stoß", "stoss")) s.style = "punch";
    else if (has(t, "smooth", "sanft", "weich", "flüssig")) s.style = "smooth";
    else if (s.style === "vanilla") s.style = "smooth";
    if (has(t, "schneller", "fast", "schnell")) s.speed = Math.min(2, s.speed + 0.3);
    if (has(t, "kleiner", "smaller")) s.scale = Math.max(0.5, s.scale - 0.15);
    if (has(t, "größer", "groesser", "bigger")) s.scale = Math.min(1.5, s.scale + 0.15);
    if (has(t, "ohne wackeln", "kein wackeln", "no equip", "nicht runter", "kein dip", "ohne dip")) s.noEquipDip = true;
  }
  if (has(t, "umhang", "cape", "kape", "mantel")) {
    const k = v.cape;
    k.on = !offFor("umhang", "cape", "mantel");
    if (has(t, "stern", "star", "galax", "weltall")) k.style = "stars";
    else if (has(t, "welle", "wave")) k.style = "waves";
    else if (has(t, "geteilt", "zweifarbig", "split", "hälfte")) k.style = "split";
    else if (has(t, "verlauf", "gradient")) k.style = "gradient";
    if (colors[0]) { k.a = colors[0]; k.b = colors[1] ?? k.b; }
  }
  if (has(t, "glanz", "glint", "verzauber", "enchant", "schimmer")) {
    const g = v.glint;
    g.on = !offFor("glanz", "glint", "schimmer");
    if (colors[0]) g.color = colors[0];
    if (has(t, "schneller", "fast", "schnell")) g.speed = Math.min(1, g.speed + 0.25);
    if (has(t, "langsamer", "langsam", "slow")) g.speed = Math.max(0, g.speed - 0.25);
    if (has(t, "stärker", "staerker", "heller", "stronger")) g.strength = Math.min(1, g.strength + 0.25);
    if (has(t, "schwächer", "dezent", "weaker")) g.strength = Math.max(0.1, g.strength - 0.25);
  }
  if (has(t, "sprung", "jump", "springen", "hüpf")) {
    const j = v.jump;
    j.on = !offFor("sprung", "sprungkreis", "sprungkreise", "jump");
    if (colors[0]) { j.color = colors[0]; j.rainbow = false; }
    if (has(t, "regenbogen", "rainbow", "bunt")) j.rainbow = true;
    if (has(t, "doppel", "zwei", "double")) j.double = true;
    if (has(t, "größer", "groesser", "groß", "bigger", "big")) j.size = Math.min(2, j.size + 0.3);
    if (has(t, "kleiner", "klein", "smaller", "small")) j.size = Math.max(0.5, j.size - 0.3);
  }
  if (has(t, "schritt", "step", "fußspur", "fussspur", "spur", "kachel", "tile", "laufen")) {
    const s = v.steps;
    s.on = !offFor("schritt", "schritte", "spur", "kacheln", "steps");
    if (colors[0]) { s.color = colors[0]; s.rainbow = false; }
    if (has(t, "regenbogen", "rainbow", "bunt")) s.rainbow = true;
    if (has(t, "länger", "laenger", "longer")) s.fade = Math.min(3, s.fade + 0.5);
    if (has(t, "kürzer", "kuerzer", "shorter")) s.fade = Math.max(0.5, s.fade - 0.5);
  }
  if (has(t, "inspect", "inspizier", "karambit", "anschauen", "ansehen", "untersuch")) {
    const i = v.inspect;
    i.on = !offFor("inspect", "inspizieren", "animation");
    if (has(t, "karambit")) i.style = "karambit";
    else if (has(t, "flip", "werfen", "hochwerfen", "toss")) i.style = "flip";
    else if (has(t, "dreh", "spin", "kreisel")) i.style = "spin";
    const key = t.match(/taste ([a-z])\b|key ([a-z])\b/);
    const k = key ? (key[1] ?? key[2]).toUpperCase() : "";
    if ((INSPECT_KEYS as readonly string[]).includes(k)) i.key = k as (typeof INSPECT_KEYS)[number];
    if (has(t, "schneller", "fast", "schnell")) i.speed = Math.min(2, i.speed + 0.25);
    if (has(t, "langsamer", "langsam", "slow")) i.speed = Math.max(0.5, i.speed - 0.25);
  }
  if (has(t, "flügel", "fluegel", "flugel", "wing", "engel")) {
    const w = v.wings;
    w.on = !offFor("flügel", "fluegel", "wings");
    if (has(t, "kristall", "crystal", " eis", "splitter")) w.style = "crystal";
    else if (has(t, "feder", "feather", "engel")) w.style = "feather";
    if (colors[0]) { w.a = colors[0]; w.b = colors[1] ?? w.b; }
    if (has(t, "größer", "groesser", "groß", "bigger", "big")) w.size = Math.min(1.4, w.size + 0.2);
    if (has(t, "kleiner", "klein", "smaller", "small")) w.size = Math.max(0.6, w.size - 0.2);
  }
  if (has(t, "krone", "crown", "heiligenschein", "halo", "ring über")) {
    const c = v.crown;
    c.on = !offFor("krone", "crown", "heiligenschein", "halo");
    if (has(t, "heiligenschein", "halo", "ring")) c.style = "halo";
    else if (has(t, "krone", "crown")) c.style = "crown";
    if (colors[0]) c.color = colors[0];
    if (colors[1]) c.gem = colors[1];
  }
  if (has(t, "rücken", "ruecken", "on my back", "on the back", "back weapon")) v.back.on = !offFor("rücken", "back");
  return v;
}

export function visualsSummary(v: Visuals, de: boolean): string {
  const t = (a: string, b: string) => (de ? a : b);
  const p: string[] = [];
  const CH: Record<string, [string, string]> = { vanilla: ["Standard", "default"], cross: ["Kreuz", "cross"], dot: ["Punkt", "dot"], circle: ["Kreis mit Punkt", "circle with dot"], ring: ["Kreis", "circle"], none: ["keins", "none"], cross_dot: ["Kreuz mit Punkt", "cross with dot"], t_cross: ["T-Form", "T shape"], brackets: ["Klammern", "brackets"], pixel: ["eigenes Pixel-Motiv", "own pixel art"] };
  p.push(t("Fadenkreuz: ", "Crosshair: ") + CH[v.crosshair.style][de ? 0 : 1]);
  if (v.outline.on) p.push(t("Block-Umrandung", "block outline") + (v.outline.rainbow ? t(" Regenbogen", " rainbow") : ""));
  if (v.swing.style !== "vanilla") p.push(t("Schlag: ", "swing: ") + ({ smooth: t("sanft", "smooth"), slow: t("langsam", "slow"), punch: t("Punch", "punch") } as Record<string, string>)[v.swing.style]);
  if (v.cape.on) p.push(t("Umhang", "cape"));
  if (v.glint.on) p.push(t("eigener Glanz", "custom glint"));
  if (v.jump.on) p.push(t("Sprung-Kreise", "jump circles"));
  if (v.steps.on) p.push(t("Schritt-Kacheln", "step tiles"));
  if (v.inspect.on) p.push(t("Inspect (Taste ", "inspect (key ") + v.inspect.key + ")");
  if (v.wings.on) p.push(v.wings.style === "crystal" ? t("Kristall-Flügel", "crystal wings") : t("Feder-Flügel", "feather wings"));
  if (v.crown.on) p.push(v.crown.style === "halo" ? t("Heiligenschein", "halo") : t("Krone", "crown"));
  if (v.back.on) p.push(t("Waffe auf dem Rücken", "weapon on the back"));
  return p.join(", ") + ".";
}

// ---------- textures (original, procedurally drawn) ----------
async function toPng(c: HTMLCanvasElement): Promise<Uint8Array> {
  const blob: Blob = await new Promise((res, rej) => c.toBlob((b) => (b ? res(b) : rej(new Error("png"))), "image/png"));
  return new Uint8Array(await blob.arrayBuffer());
}
const rgb = (c: ColorName) => COLORS[c];

/** 64x32 cape texture in Minecraft's cape layout (front 1..11 x 1..17, back 12..22 x 1..17). */
export function drawCape(k: Visuals["cape"], scale = 1): HTMLCanvasElement {
  const c = document.createElement("canvas");
  c.width = 64 * scale; c.height = 32 * scale;
  const x = c.getContext("2d")!;
  x.scale(scale, scale);
  x.imageSmoothingEnabled = false;
  const paint = (px: number, py: number, w: number, h: number) => {
    const g = x.createLinearGradient(0, py, 0, py + h);
    g.addColorStop(0, rgb(k.a)); g.addColorStop(1, rgb(k.b));
    x.fillStyle = g;
    if (k.style === "split") {
      x.fillStyle = rgb(k.a); x.fillRect(px, py, w / 2, h);
      x.fillStyle = rgb(k.b); x.fillRect(px + w / 2, py, w - w / 2, h);
      return;
    }
    x.fillRect(px, py, w, h);
    if (k.style === "stars") {
      let s = 7;
      const r = () => ((s = (s * 16807) % 2147483647) / 2147483647);
      for (let i = 0; i < 14; i++) {
        const sx = px + Math.floor(r() * w), sy = py + Math.floor(r() * h);
        if (sx >= 3 && sx <= 8 && sy >= 5 && sy <= 10) continue; // keep the logo clear
        x.fillStyle = i % 4 ? "rgba(255,255,255,0.85)" : "#ffffff"; x.fillRect(sx, sy, 1, 1);
      }
    } else if (k.style === "waves") {
      x.fillStyle = "rgba(255,255,255,0.22)";
      for (let yy = 0; yy < h; yy++) for (let xx = 0; xx < w; xx++) if (Math.sin(xx * 0.9 + yy * 0.55) > 0.82) x.fillRect(px + xx, py + yy, 1, 1);
    }
  };
  // whole sheet in the dark color first (edges and top/bottom), then front and back faces
  x.fillStyle = rgb(k.b); x.fillRect(0, 0, 22, 17);
  paint(1, 1, 10, 16); // outside (what others would see on your back)
  x.fillStyle = rgb(k.b); x.fillRect(12, 1, 10, 16); // inside
  if (k.art && k.palette) {
    // own pixel art (AI or drawn by hand) on the outside; "." keeps the background
    k.art.forEach((row, yy) => [...row].forEach((ch, xx) => { if (ch !== ".") { x.fillStyle = k.palette![+ch - 1]; x.fillRect(1 + xx, 1 + yy, 1, 1); } }));
    return c;
  }
  // a small original mark: a faceted "O" (OBI)
  x.fillStyle = "rgba(255,255,255,0.75)";
  for (const [a, b] of [[5, 6], [6, 6], [4, 7], [7, 7], [4, 8], [7, 8], [5, 9], [6, 9]]) x.fillRect(a, b, 1, 1);
  return c;
}

/** Tileable glint texture: soft diagonal streaks in one color (own drawing, not Mojang's). */
export function drawGlint(g: Visuals["glint"]): HTMLCanvasElement {
  const c = document.createElement("canvas");
  c.width = c.height = 64;
  const x = c.getContext("2d")!;
  const img = x.createImageData(64, 64);
  const n = parseInt(rgb(g.color).slice(1), 16), R = (n >> 16) & 255, G = (n >> 8) & 255, B = n & 255;
  for (let y = 0; y < 64; y++)
    for (let i = 0; i < 64; i++) {
      const u = (i + y) / 64, w = (i - y + 64) / 64;
      const v = 0.5 + 0.3 * Math.sin(u * Math.PI * 2 * 2) + 0.2 * Math.sin(w * Math.PI * 2 * 3 + 1.3);
      const k = Math.pow(Math.max(0, Math.min(1, v)), 2.2); // streaks, not a flat tint
      const o = (y * 64 + i) * 4;
      img.data[o] = R * k; img.data[o + 1] = G * k; img.data[o + 2] = B * k; img.data[o + 3] = 255;
    }
  x.putImageData(img, 0, 0);
  return c;
}

export async function visualsFiles(v: Visuals): Promise<{ cape?: Uint8Array; glint?: Uint8Array }> {
  return {
    cape: v.cape.on ? await toPng(drawCape(v.cape)) : undefined,
    glint: v.glint.on ? await toPng(drawGlint(v.glint)) : undefined,
  };
}

/** Share a crosshair as a short text code ("OBI-X1-…"), like the codes of aim trainers. Only the look, checked on import. */
const CODE_PREFIX = "OBI-X1-";
export function crosshairCode(c: Visuals["crosshair"]): string {
  const bytes = new TextEncoder().encode(JSON.stringify(c));
  let bin = "";
  bytes.forEach((b) => { bin += String.fromCharCode(b); });
  return CODE_PREFIX + btoa(bin).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}
export function parseCrosshairCode(code: string): Visuals["crosshair"] | null {
  const s = code.trim();
  if (!s.startsWith(CODE_PREFIX) || s.length > 2000) return null;
  try {
    const bin = atob(s.slice(CODE_PREFIX.length).replace(/-/g, "+").replace(/_/g, "/"));
    const raw = JSON.parse(new TextDecoder().decode(Uint8Array.from(bin, (ch) => ch.charCodeAt(0))));
    if (!raw || typeof raw !== "object") return null;
    return normalizeVisuals({ crosshair: raw }).crosshair;
  } catch {
    return null;
  }
}
