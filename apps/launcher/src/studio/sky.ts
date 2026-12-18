// OBI sky kit v2. The AI picks a mood (a hand-made, harmonious color gradient) and optionally a
// tint; skyPalette() turns that into four colors. Preview and game mod draw the same gradient.
import { COLOR_NAMES, COLORS, ColorName, findColors } from "./colors";
import { layersOk, SkyLayer } from "./skyPattern";
import { OBJECT_TYPES, PHOTO_H, PHOTO_W, SkyObj, SkyObjectType } from "./skyMath";

export const MOODS = ["clear_day", "golden_hour", "sunset", "twilight", "starry_night", "deep_space", "storm", "pastel_dream", "alien", "desert_haze", "arctic", "toxic", "inferno", "void", "ocean", "sakura",
  "dawn", "cosmic", "blood_moon", "mint", "candy", "noir", "emerald_dusk", "royal"] as const;
export const AURORAS = ["none", "soft", "strong"] as const;
export const STARS = ["none", "few", "many"] as const;
export type Mood = (typeof MOODS)[number];

export interface SkySpec {
  kind: "sky";
  v: 2;
  name: string;
  mood: Mood;
  tint?: ColorName; // recolors the whole gradient, keeps its brightness ("Himmel nur gelb")
  horizon?: ColorName; // separate horizon color ("oben blau, unten orange")
  aurora: (typeof AURORAS)[number];
  auroraColors: [ColorName, ColorName];
  stars: (typeof STARS)[number];
  milkyway: boolean;
  sun: boolean;
  moon: boolean;
  clouds: boolean;
  planets: boolean; // big shaded planets in the sky, one with a ring
  nebula: boolean; // colored gas clouds between the stars (accent colors = auroraColors)
  meteors?: (typeof METEORS)[number]; // shooting stars now and then at night (in game); missing = few
  photo?: SkyPhoto; // sky made from a photo (replaces the gradient; skyPhoto.ts)
  /** exact gradient chosen by the AI [zenith, mid sky, horizon, fog] (replaces the mood colors; used for "Foto nachbauen" and fine wishes) */
  palette?: [string, string, string, string];
  /** exact northern-light / nebula colors chosen by the AI (replace auroraColors) */
  auroraRgb?: [string, string];
  /** up = color A at the bottom → B at the top (default), across = A on the left → B on the right */
  auroraFlow?: "up" | "across";
  /** own objects the AI places: black hole, galaxy, comet, bright star (skyMath.objectsMesh) */
  objects?: SkyObjectSpec[];
  /** a figure cut out of the player's picture, standing in the sky (skyMath.figureMesh) */
  figure?: SkyFigure;
  /** moving patterns over the gradient, at most two (skyPattern.ts) */
  layers?: SkyLayer[];
}
/** rgba: w·h pixels as base64, row 0 = top; size: height in degrees; copies: 1 = in the south, 4 = in every direction. */
export interface SkyFigure { name: string; w: number; h: number; rgba: string; size: number; copies: number }
function figureOk(v: unknown): SkyFigure | undefined {
  const f = v as SkyFigure;
  if (!f || typeof f !== "object" || !Number.isInteger(f.w) || !Number.isInteger(f.h) || f.w < 4 || f.h < 4 || f.w > 200 || f.h > 200) return undefined;
  if (typeof f.rgba !== "string" || f.rgba.length !== Math.ceil((f.w * f.h * 4) / 3) * 4 || !/^[A-Za-z0-9+/]+=*$/.test(f.rgba)) return undefined;
  const num = (x: unknown, lo: number, hi: number, d: number) => (typeof x === "number" && Number.isFinite(x) ? Math.min(hi, Math.max(lo, x)) : d);
  return { name: typeof f.name === "string" ? f.name.slice(0, 60) : "", w: f.w, h: f.h, rgba: f.rgba, size: num(f.size, 20, 80, 60), copies: Math.round(num(f.copies, 1, 4, 1)) };
}
export interface SkyObjectSpec { type: SkyObjectType; az: number; el: number; size: number; color: string; color2: string; tilt: number }

function objectsOk(v: unknown): SkyObjectSpec[] | undefined {
  if (!Array.isArray(v)) return undefined;
  const num = (x: unknown, lo: number, hi: number, d: number) => (typeof x === "number" && Number.isFinite(x) ? Math.min(hi, Math.max(lo, x)) : d);
  const out: SkyObjectSpec[] = [];
  for (const raw of v.slice(0, 6)) {
    const o = (raw && typeof raw === "object" ? raw : {}) as Record<string, unknown>;
    if (!OBJECT_TYPES.includes(o.type as SkyObjectType)) continue;
    const hex = (x: unknown, d: string) => (typeof x === "string" && HEX.test(x.toLowerCase()) ? x.toLowerCase() : d);
    out.push({
      type: o.type as SkyObjectType, az: ((num(o.az, -720, 720, 0) % 360) + 360) % 360, el: num(o.el, 3, 88, 30), size: num(o.size, 1, 35, 8),
      color: hex(o.color, "#ffa040"), color2: hex(o.color2, "#7a2fd1"), tilt: num(o.tilt, -360, 360, 0),
    });
  }
  return out.length ? out : undefined;
}
/** Spec objects → mesh input (colors as numbers). */
export const skyObjs = (s: SkySpec): SkyObj[] => (s.objects ?? []).map((o) => ({ type: o.type, az: o.az, el: o.el, size: o.size, a: parseInt(o.color.slice(1), 16), b: parseInt(o.color2.slice(1), 16), tilt: o.tilt }));

/** A photo turned into a sky panorama: PHOTO_W × PHOTO_H RGB bytes (base64, row 0 = lowest), its colors. */
export interface SkyPhoto { name: string; rgb: string; palette: [string, string, string, string]; horizon: number }
const HEX = /^#[0-9a-f]{6}$/;
export const PHOTO_B64_LEN = Math.ceil((PHOTO_W * PHOTO_H * 3) / 3) * 4;
function photoOk(v: unknown): SkyPhoto | undefined {
  const p = v as SkyPhoto;
  if (!p || typeof p !== "object" || typeof p.rgb !== "string" || p.rgb.length !== PHOTO_B64_LEN || !/^[A-Za-z0-9+/]+=*$/.test(p.rgb)) return undefined;
  if (!Array.isArray(p.palette) || p.palette.length !== 4 || !p.palette.every((c) => HEX.test(c))) return undefined;
  return { name: typeof p.name === "string" ? p.name.slice(0, 60) : "", rgb: p.rgb, palette: [...p.palette] as SkyPhoto["palette"], horizon: typeof p.horizon === "number" ? Math.max(0, Math.min(0.7, p.horizon)) : 0 };
}

/** [zenith, mid sky, horizon, fog/ground] — chosen by hand so every mood looks good on its own. */
export const MOOD_COLORS: Record<Mood, [string, string, string, string]> = {
  clear_day: ["#2a66cf", "#5a98e6", "#bcdcf8", "#d6e9f8"],
  golden_hour: ["#35589e", "#8b9fc6", "#f5c486", "#f2d6ad"],
  sunset: ["#272c66", "#80488a", "#ee8448", "#f4ae78"],
  twilight: ["#121838", "#36316a", "#bc6888", "#dc9c78"],
  starry_night: ["#04060e", "#0a122d", "#1b2850", "#18213c"],
  deep_space: ["#020204", "#0a0617", "#1c1035", "#120b22"],
  storm: ["#283036", "#46505a", "#7a838b", "#6d757c"],
  pastel_dream: ["#97b5ee", "#c4b2ec", "#f4c3da", "#f9dfe8"],
  alien: ["#190e38", "#3a1d78", "#2ccfa4", "#1b8a78"],
  desert_haze: ["#6a8db6", "#b6b29c", "#ead09c", "#e6cc9a"],
  arctic: ["#6ba5d6", "#a6d0ec", "#e8f5fd", "#f2faff"],
  toxic: ["#1b2810", "#3c5818", "#a4d638", "#76a02a"],
  inferno: ["#180404", "#561107", "#de4711", "#b0320b"],
  void: ["#000000", "#05030a", "#120a1f", "#0a0612"],
  ocean: ["#0a3b69", "#1b6d9c", "#5cc0d6", "#7bd1de"],
  sakura: ["#6c8cd6", "#c6a4de", "#f5c0d4", "#fadbe6"],
  dawn: ["#2b3f7a", "#7d79b8", "#f4a98c", "#f7c9a8"],
  cosmic: ["#07041a", "#1d0f45", "#3f1f6e", "#1a0f33"],
  blood_moon: ["#120203", "#3a0709", "#8a1a14", "#4a0e0c"],
  mint: ["#3aa39a", "#7fd3c0", "#d6f5e6", "#e6f8ee"],
  candy: ["#6f7ff0", "#e48ad6", "#ffc1a8", "#ffd9c9"],
  noir: ["#0e0e10", "#2a2a2e", "#6a6a70", "#4a4a50"],
  emerald_dusk: ["#0b1f2a", "#145049", "#3fa37a", "#2c6b58"],
  royal: ["#140c3a", "#3b2a8a", "#c49a3a", "#a07c32"],
};
const DARK_MOODS: Mood[] = ["starry_night", "deep_space", "void", "twilight", "inferno", "cosmic", "blood_moon", "noir", "emerald_dusk", "royal"];

export const METEORS = ["none", "few", "many"] as const;

export const defaultSky = (): SkySpec => ({
  kind: "sky", v: 2, name: "", mood: "clear_day", aurora: "none", auroraColors: ["emerald", "teal"],
  stars: "few", milkyway: false, sun: true, moon: true, clouds: true, planets: false, nebula: false,
});

const col = (v: unknown): ColorName | undefined => (COLOR_NAMES.includes(v as ColorName) ? (v as ColorName) : undefined);
const one = <T extends readonly string[]>(l: T, v: unknown, d: T[number]) => ((l as readonly unknown[]).includes(v) ? (v as T[number]) : d);
const bool = (v: unknown, d: boolean) => (typeof v === "boolean" ? v : d);

/** Old (0.0.6) sky designs: top/horizon/fog colors → nearest mood + tint. */
function fromV1(o: Record<string, unknown>): Record<string, unknown> {
  const top = col(o.top), hz = col(o.horizon);
  const dark = top === "black" || top === "navy";
  return {
    ...o, mood: dark ? "starry_night" : hz === "orange" || hz === "pink" ? "sunset" : "clear_day",
    tint: top && top === hz && !dark ? top : undefined, horizon: !dark && hz && hz !== top ? hz : undefined,
    milkyway: o.stars === "many" && dark,
  };
}

export function normalizeSky(raw: unknown, base: SkySpec = defaultSky()): SkySpec {
  let o = (raw && typeof raw === "object" ? raw : {}) as Record<string, unknown>;
  if (o.v !== 2 && "top" in o && !("mood" in o)) o = fromV1(o);
  const ac = Array.isArray(o.auroraColors) ? o.auroraColors : base.auroraColors;
  const keep = (k: "tint" | "horizon") => (k in o ? (o[k] === "default" || o[k] == null ? undefined : col(o[k]) ?? base[k]) : base[k]);
  const s: SkySpec = {
    kind: "sky", v: 2,
    name: typeof o.name === "string" ? o.name.trim().slice(0, 40) : base.name,
    mood: one(MOODS, o.mood, base.mood),
    aurora: one(AURORAS, o.aurora, base.aurora),
    auroraColors: [col(ac[0]) ?? base.auroraColors[0], col(ac[1] ?? ac[0]) ?? base.auroraColors[1]],
    stars: one(STARS, o.stars, base.stars),
    milkyway: bool(o.milkyway, base.milkyway),
    sun: bool(o.sun, base.sun),
    moon: bool(o.moon, base.moon),
    clouds: bool(o.clouds, base.clouds),
    planets: bool(o.planets, base.planets ?? false),
    nebula: bool(o.nebula, base.nebula ?? false),
    meteors: one(METEORS, o.meteors, base.meteors ?? "few"),
  };
  const photo = "photo" in o ? (o.photo === null ? undefined : photoOk(o.photo) ?? base.photo) : base.photo;
  if (photo) s.photo = photo;
  const hexes = (v: unknown, n: number) => (Array.isArray(v) && v.length === n && v.every((c) => typeof c === "string" && HEX.test(c.toLowerCase())) ? v.map((c: string) => c.toLowerCase()) : undefined);
  const pal = "palette" in o ? (o.palette === null ? undefined : hexes(o.palette, 4) ?? base.palette) : base.palette;
  if (pal) s.palette = pal as SkySpec["palette"];
  const arg = "auroraRgb" in o ? (o.auroraRgb === null ? undefined : hexes(o.auroraRgb, 2) ?? base.auroraRgb) : base.auroraRgb;
  if (arg) s.auroraRgb = arg as SkySpec["auroraRgb"];
  const flow = "auroraFlow" in o && o.auroraFlow != null ? (o.auroraFlow === "across" ? "across" : undefined) : base.auroraFlow;
  if (flow === "across") s.auroraFlow = "across";
  const objs = "objects" in o ? (o.objects === null ? undefined : objectsOk(o.objects)) : base.objects;
  if (objs) s.objects = objs;
  const fig = "figure" in o ? (o.figure === null ? undefined : figureOk(o.figure) ?? base.figure) : base.figure;
  if (fig) s.figure = fig;
  const layers = "layers" in o ? (o.layers === null ? undefined : layersOk(o.layers)) : base.layers;
  if (layers) s.layers = layers;
  const t = keep("tint"), h = keep("horizon");
  if (t) s.tint = t;
  if (h) s.horizon = h;
  return s;
}

// ---------- colors ----------
function toHsl(hex: string): [number, number, number] {
  const n = parseInt(hex.slice(1), 16), r = ((n >> 16) & 255) / 255, g = ((n >> 8) & 255) / 255, b = (n & 255) / 255;
  const mx = Math.max(r, g, b), mn = Math.min(r, g, b), l = (mx + mn) / 2, d = mx - mn;
  if (!d) return [0, 0, l];
  const s = d / (1 - Math.abs(2 * l - 1));
  const h = mx === r ? ((g - b) / d + 6) % 6 : mx === g ? (b - r) / d + 2 : (r - g) / d + 4;
  return [h * 60, s, l];
}
function fromHsl(h: number, s: number, l: number): string {
  const c = (1 - Math.abs(2 * l - 1)) * s, x = c * (1 - Math.abs(((h / 60) % 2) - 1)), m = l - c / 2;
  const [r, g, b] = h < 60 ? [c, x, 0] : h < 120 ? [x, c, 0] : h < 180 ? [0, c, x] : h < 240 ? [0, x, c] : h < 300 ? [x, 0, c] : [c, 0, x];
  return "#" + [r, g, b].map((v) => Math.round(Math.max(0, Math.min(1, v + m)) * 255).toString(16).padStart(2, "0")).join("");
}
/** Gives `base` the hue (and most of the saturation) of `tint`, keeping much of base's brightness. */
export function recolor(base: string, tint: string, keepLight = 0.75): string {
  const [, bs, bl] = toHsl(base), [th, ts, tl] = toHsl(tint);
  if (ts < 0.08) return fromHsl(th, ts, bl * keepLight + tl * (1 - keepLight)); // white/gray/black tints
  return fromHsl(th, Math.min(1, ts * 0.85 + bs * 0.15), bl * keepLight + tl * (1 - keepLight));
}
export function mixHex(a: string, b: string, t: number) {
  const pa = parseInt(a.slice(1), 16), pb = parseInt(b.slice(1), 16);
  const ch = (s: number) => Math.round(((pa >> s) & 255) * (1 - t) + ((pb >> s) & 255) * t);
  return "#" + [16, 8, 0].map((s) => ch(s).toString(16).padStart(2, "0")).join("");
}

export interface SkyPalette { zenith: string; mid: string; horizon: string; fog: string; dark: boolean }

export function skyPalette(s: SkySpec): SkyPalette {
  let [zenith, mid, horizon, fog] = s.photo ? s.photo.palette : s.palette ?? MOOD_COLORS[s.mood];
  if (s.tint && !s.photo) {
    const t = COLORS[s.tint];
    zenith = recolor(zenith, t, 0.8); mid = recolor(mid, t, 0.6); horizon = recolor(horizon, t, 0.5); fog = recolor(fog, t, 0.55);
  }
  if (s.horizon && !s.photo) {
    const h = COLORS[s.horizon];
    horizon = mixHex(h, "#ffffff", 0.15); fog = mixHex(fog, h, 0.6);
    mid = mixHex(mid, horizon, 0.25);
  }
  const lum = (x: string) => { const n = parseInt(x.slice(1), 16); return (0.2126 * ((n >> 16) & 255) + 0.7152 * ((n >> 8) & 255) + 0.0722 * (n & 255)) / 255; };
  return { zenith, mid, horizon, fog, dark: s.photo || s.palette ? lum(zenith) < 0.12 : DARK_MOODS.includes(s.mood) || lum(zenith) < 0.1 };
}

/** The two accent colors of northern lights and nebulae as hex. */
export const auroraHex = (s: SkySpec): [string, string] => s.auroraRgb ?? [COLORS[s.auroraColors[0]], COLORS[s.auroraColors[1]]];

/** What the game mod reads (config/onyx-cosmetics/sky.json). */
export function skyForGame(s: SkySpec) {
  const p = skyPalette(s);
  const h = (x: string) => x.slice(1);
  return {
    version: 2, zenith: h(p.zenith), mid: h(p.mid), horizon: h(p.horizon), fog: h(p.fog), dark: p.dark,
    top: h(p.zenith), // v1 key, still read by the 0.0.6 mod
    aurora: s.aurora === "strong" ? 1.0 : s.aurora === "soft" ? 0.55 : 0,
    auroraA: h(auroraHex(s)[0]), auroraB: h(auroraHex(s)[1]), auroraAcross: s.auroraFlow === "across",
    stars: s.stars === "many" ? 1 : s.stars === "none" ? 0 : 0.5, milkyway: s.milkyway,
    sun: s.sun, moon: s.moon, clouds: s.clouds, planets: s.planets, nebula: s.nebula,
    meteors: s.meteors === "many" ? 1 : s.meteors === "none" ? 0 : 0.5,
    photo: s.photo ? { w: PHOTO_W, h: PHOTO_H, rgb: s.photo.rgb } : null,
    objects: (s.objects ?? []).map((o) => ({ ...o, color: h(o.color), color2: h(o.color2) })),
    figure: s.figure ? { w: s.figure.w, h: s.figure.h, rgba: s.figure.rgba, size: s.figure.size, copies: s.figure.copies } : null,
    layers: (s.layers ?? []).map((l) => ({ ...l, color: h(l.color), color2: h(l.color2) })),
  };
}


// ---------- rule-based reading (no AI) ----------
const has = (t: string, ...w: string[]) => w.some((x) => t.includes(x));
const MOOD_WORDS: [Mood, string[]][] = [
  ["blood_moon", ["blutmond", "blood moon", "blutrot"]],
  ["cosmic", ["gasnebel", "sternennebel", "nebula", "kosmisch", "cosmic"]],
  ["dawn", ["morgenrot", "morgendämmerung", "morgendaemmerung", "dawn", "frühmorgens"]],
  ["mint", ["mint", "minze"]],
  ["candy", ["bonbon", "candy", "zuckerwatte", "süßigkeit"]],
  ["noir", ["schwarzweiß", "schwarz-weiß", "schwarz weiß", "noir", "monochrom", "grau in grau"]],
  ["emerald_dusk", ["smaragdnacht", "grüne dämmerung", "emerald dusk", "grüne nacht"]],
  ["royal", ["königlich", "koeniglich", "royal", "lila gold", "lila und gold"]],
  ["sunset", ["sonnenuntergang", "sunset", "abendrot", "abendhimmel", "untergang"]],
  ["golden_hour", ["goldene stunde", "golden hour", "sonnenaufgang", "sunrise"]],
  ["twilight", ["dämmerung", "daemmerung", "twilight", "dusk"]],
  ["deep_space", ["weltall", "weltraum", "space", "galax", "kosmos", "universum"]],
  ["void", ["void", "leere", "komplett schwarz", "ganz schwarz"]],
  ["storm", ["sturm", "storm", "gewitter", "regen", "rain", "düster"]],
  ["pastel_dream", ["pastell", "pastel", "traum", "dream", "verträumt", "anime", "kawaii"]],
  ["alien", ["alien", "außerirdisch", "fremder planet"]],
  ["desert_haze", ["wüste", "desert", "sandig"]],
  ["arctic", ["arktis", "arctic", "schnee", "snow", "winter", "frost"]],
  ["toxic", ["giftig", "toxic", "radioaktiv", "säure", "acid"]],
  ["inferno", ["hölle", "hell ", "inferno", "nether", "lava", "apokalyp"]],
  ["ocean", ["ozean", "ocean", "unterwasser", "underwater", "karibik", "tropisch"]],
  ["sakura", ["sakura", "kirschblüte", "cherry blossom", "frühling"]],
  ["clear_day", ["klarer tag", "klarer himmel", "sonniger tag", "sonnig", "blauer himmel", "clear day", "clear sky", "sunny"]],
  ["starry_night", ["nachthimmel", "nacht", "night", "sternenhimmel", "mitternacht", "polarlicht", "nordlicht", "aurora"]],
];

/** Explicit things in the request (fallback without AI, and grounding of the AI answer). */
export function readSkyRequest(text: string): Partial<SkySpec> {
  const t = " " + text.toLowerCase() + " ";
  const out: Partial<SkySpec> = {};
  const colors = findColors(text).map((c) => c.name);
  let mood = MOOD_WORDS.find(([, ws]) => has(t, ...ws));
  // "sonnentuntergnsags…": sun + "unter" is still a sunset
  if (!mood && /sonn\S*unt/.test(t)) mood = MOOD_WORDS.find(([m]) => m === "sunset");
  if (mood) out.mood = mood[0];
  const planets = has(t, "planet") && !has(t, "ohne planet", "keine planet", "kein planet", "fremder planet");
  if (planets) {
    out.planets = true;
    if (!mood) { out.mood = "deep_space"; out.stars = "many"; out.milkyway = true; out.sun = false; out.clouds = false; }
  }
  if (has(t, "ohne planet", "keine planet", "kein planet", "no planet")) out.planets = false;
  if (has(t, "gasnebel", "sternennebel", "nebula", "galaxienebel", "kosmischer nebel") || out.mood === "cosmic") {
    out.nebula = true;
    if (!out.stars) out.stars = "many";
  }
  if (has(t, "ohne gasnebel", "keine gasnebel", "ohne nebula", "no nebula")) out.nebula = false;
  if (has(t, "keine sternschnuppe", "ohne sternschnuppe", "no shooting star", "no meteor", "ohne meteor", "keine meteor")) out.meteors = "none";
  else if (has(t, "viele sternschnuppe", "meteorschauer", "meteor shower", "sternschnuppenregen", "many shooting star", "mehr sternschnuppe")) out.meteors = "many";
  else if (has(t, "sternschnuppe", "shooting star", "meteor")) out.meteors = "few";
  // "schwarzer Hintergrund mit Lichtstreifen von gelb zu weiß": light streaks are drawn like an aurora
  const streaks = has(t, "streifen", "lichtstrahl", "lichtstreif", "lichtband", "strahlen", "light streak", "beams");
  const black = colors.includes("black") || has(t, "dunkel", "dark");
  const lit = colors.filter((c) => c !== "black");
  const auroraWord = has(t, "polarlicht", "nordlicht", "aurora", "northern light");
  const nebulaWord = has(t, "gasnebel", "sternennebel", "nebula", "galaxienebel", "kosmischer nebel");
  if (streaks && !auroraWord) {
    out.aurora = "strong"; out.sun = false; out.clouds = false;
    if (!mood) out.mood = black ? "void" : "starry_night";
    if (lit.length) out.auroraColors = [lit[0], lit[1] ?? lit[0]];
  } else if (auroraWord) {
    out.aurora = has(t, "leicht", "sanft", "soft", "wenig", "dezent") ? "soft" : "strong";
    if (!mood || mood[0] === "starry_night") out.mood = "starry_night";
    out.stars = "many"; out.sun = false;
  }
  if (has(t, "ohne polarlicht", "kein polarlicht", "keine polarlicht", "no aurora")) out.aurora = "none";
  // "von pink zu grün, von links nach rechts": the colors run along the curtains
  if (has(t, "links nach rechts", "rechts nach links", "left to right", "right to left", "seitlich", "quer")) out.auroraFlow = "across";
  else if (has(t, "unten nach oben", "oben nach unten", "bottom to top", "top to bottom")) out.auroraFlow = "up";
  if (has(t, "rechts nach links", "right to left") && colors.length >= 2) out.auroraColors = [colors[1], colors[0]];
  if (streaks && !auroraWord) {
    // colors already went to the streaks
  } else if (nebulaWord && !auroraWord && lit.length) {
    // "Gasnebel lila und türkis": the colors are the nebulae's
    out.auroraColors = [lit[0], lit[1] ?? lit[0]];
  } else if (colors.length && black && lit.length && has(t, "hintergrund", "background")) {
    // "schwarzer Hintergrund, Verlauf gelb": dark sky, the other color glows at the horizon
    if (!mood) out.mood = "void";
    out.horizon = lit[lit.length - 1];
  } else if (colors.length) {
    if (auroraWord) out.auroraColors = [colors[0], colors[1] ?? colors[0]];
    else if (has(t, "unten", "horizont", "horizon", "bottom") && colors.length >= 2) { out.tint = colors[0]; out.horizon = colors[1]; }
    else { out.tint = colors[0]; if (colors[1]) out.horizon = colors[1]; }
  }
  if (has(t, "keine sterne", "ohne sterne", "no stars")) out.stars = "none";
  else if (has(t, "wenig sterne", "ein paar sterne", "few stars")) out.stars = "few";
  else if (has(t, "viele sterne", "sternenhimmel", "sternen himmel", "sternen", "many stars", "galax", "milchstraße", "milky way", "coole sterne", "schöne sterne")) out.stars = "many";
  if (has(t, "milchstraße", "milchstrasse", "milky way", "galax")) out.milkyway = true;
  if (has(t, "ohne sonne", "keine sonne", "no sun")) out.sun = false;
  if (has(t, "ohne mond", "kein mond", "no moon")) out.moon = false;
  if (has(t, "ohne wolken", "keine wolken", "no clouds", "wolkenlos")) out.clouds = false;
  else if (has(t, "mit wolken", "wolken an", "with clouds")) out.clouds = true;
  return out;
}
// named colors from the words replace exact AI colors of the same thing; a new mood replaces an AI gradient
export const applySkyRequest = (s: SkySpec, r: Partial<SkySpec>) =>
  normalizeSky({ ...s, ...r, ...(r.auroraColors ? { auroraRgb: null } : {}), ...(r.mood && r.mood !== s.mood ? { palette: null } : {}) }, s);

/** Finished skies; each one has its own look (no two with the same main element and colors). Pictures: scripts/sky-thumbs.mjs. to start from (Himmel-Bereich). Built through normalizeSky so they stay valid. */
const preset = (id: string, de: string, en: string, o: Record<string, unknown>) => ({ id, de, en, spec: () => normalizeSky({ ...defaultSky(), sun: false, clouds: false, ...o, name: de }) });
const DARK = { mood: "void", stars: "few", meteors: "few" };
const L = (type: string, color: string, color2: string, scale = 1, speed = 1, strength = 1) => ({ type, color, color2, scale, speed, strength });
export const SKY_PRESETS = [
  preset("aurora", "Polarlicht", "Northern lights", { mood: "starry_night", aurora: "strong", auroraColors: ["emerald", "purple"], stars: "many", moon: true }),
  preset("milkyway", "Milchstraße", "Milky Way", { mood: "deep_space", milkyway: true, stars: "many", meteors: "few" }),
  preset("planets", "Planeten", "Planets", { mood: "twilight", planets: true, stars: "few", moon: true }),
  preset("silver", "Silberstrom", "Silver stream", { mood: "noir", aurora: "strong", auroraColors: ["white", "silver"], auroraFlow: "across", stars: "few" }),
  preset("sunset", "Abendrot", "Sunset", { mood: "sunset", sun: true, clouds: true, moon: false, stars: "none" }),
  preset("blackhole", "Schwarzloch", "Black hole", { mood: "void", stars: "many", objects: [{ type: "black_hole", az: 350, el: 32, size: 18, color: "#ffa040", color2: "#7a2fd1", tilt: 15 }, { type: "galaxy", az: 42, el: 45, size: 10, color: "#9fc4ff", color2: "#c46cff", tilt: -20 }] }),
  preset("meteors", "Meteore", "Meteors", { mood: "royal", stars: "many", meteors: "many", objects: [{ type: "comet", az: 5, el: 38, size: 6, color: "#bfe6ff", color2: "#5aa0ff", tilt: -30 }] }),
  preset("candy", "Zuckerwatte", "Cotton candy", { mood: "candy", palette: ["#6a4bd6", "#c86ad8", "#ffa9d0", "#f3b6e0"], clouds: true, stars: "few" }),
  preset("emeraldgalaxy", "Galaxie", "Galaxy", { mood: "emerald_dusk", stars: "many", milkyway: true, objects: [{ type: "galaxy", az: 350, el: 34, size: 16, color: "#7dffc0", color2: "#2a8cff", tilt: 25 }, { type: "star", az: 90, el: 60, size: 4, color: "#ffffff", color2: "#9fffe0", tilt: 0 }] }),
  // with moving patterns
  preset("energyweb", "Energienetz", "Energy net", { ...DARK, layers: [L("web", "#1a4dff", "#bcd8ff")] }),
  preset("lightstrands", "Lichtfäden", "Strands", { mood: "void", palette: ["#140a02", "#2a1604", "#5a2f08", "#2a1604"], stars: "none", meteors: "none", layers: [L("strands", "#ff8a10", "#ffe9a8")] }),
  preset("honeycomb", "Waben", "Honeycomb", { ...DARK, palette: ["#05030f", "#0d0722", "#1b0f3d", "#0d0722"], layers: [L("hex", "#7a2bff", "#22e6ff")] }),
  preset("synthwave", "Synthwave", "Synthwave", { mood: "cosmic", palette: ["#0a0420", "#2a0a4a", "#ff4f8a", "#3a0a3a"], stars: "many", meteors: "few", layers: [L("grid", "#ff2fd6", "#ff8a4c", 1, 0.8)] }),
  preset("thunder", "Gewitter", "Thunder", { ...DARK, palette: ["#0a0e1c", "#161d33", "#2c3654", "#1a2236"], stars: "none", layers: [L("lightning", "#5a7bff", "#ffffff"), L("smoke", "#2b3552", "#4a5678", 1, 0.8, 0.6)] }),
  preset("whirl", "Wirbel", "Magic whirl", { mood: "cosmic", palette: ["#0b0320", "#1a0840", "#341260", "#1a0840"], stars: "many", layers: [L("vortex", "#6a2bff", "#ff9ad0")] }),
  preset("ink", "Tinte", "Ink in water", { ...DARK, palette: ["#030b12", "#05161f", "#0a2a33", "#05161f"], layers: [L("smoke", "#17b3a6", "#e04fd0")] }),
  preset("signs", "Zeichen", "Digital rain", { ...DARK, palette: ["#000300", "#010a03", "#03180a", "#010a03"], stars: "none", meteors: "none", layers: [L("rain", "#12c24a", "#d8ffd8")] }),
  preset("crystalcave", "Kristallhöhle", "Crystal cave", { ...DARK, palette: ["#06101c", "#0b2036", "#173a56", "#0b2036"], stars: "none", layers: [L("crystal", "#3fb8ff", "#f0f8ff", 1, 0.8)] }),
  preset("emberstorm", "Funken", "Ember storm", { mood: "inferno", palette: ["#0a0302", "#2a0a05", "#7a1f08", "#3a0f05"], stars: "none", meteors: "none", layers: [L("embers", "#ff4a10", "#ffd070"), L("smoke", "#3a0f08", "#8a2a10", 1, 0.8, 0.7)] }),
  preset("lightspeed", "Lichttunnel", "Light tunnel", { ...DARK, layers: [L("warp", "#5a8cff", "#ffffff")] }),
  preset("silkdawn", "Seide", "Silk morning", { mood: "pastel_dream", stars: "none", moon: false, sun: true, layers: [L("silk", "#ff9ac4", "#fff0c8", 0.8, 0.8, 0.7)] }),
  preset("mandala", "Mandala", "Mandala", { ...DARK, palette: ["#0a0410", "#1a0a24", "#321238", "#1a0a24"], layers: [L("mandala", "#ffb020", "#ff3d7a")] }),
] as const;
