// OBI tool kit: the "Bauplan" for held items. Every slot (knives & swords, pickaxe, axe, …) has a
// few own base models; the AI (or the user) picks one and varies paint, shine, glow and motion.
// A fake first-person hand holds the model. toolMesh.ts / handMesh.ts turn this into smooth 3D.
// Purely visual and client-side: only the look of the held item changes, never what it does.
import { COLOR_NAMES, ColorName, findColors } from "./colors";
import { starts } from "./swordSpec";
import { FreeModel, normalizeFree } from "./freeModel";
import { AnimKey, normalizeKeys } from "./animPose";

export const SLOTS = ["blade", "pickaxe", "axe", "shovel", "mace", "spear", "bow"] as const;
export type Slot = (typeof SLOTS)[number];

export const MODELS = {
  blade: ["knife", "karambit", "butterfly", "katana", "sword", "dagger", "machete"],
  pickaxe: ["classic", "warpick", "crystal"],
  axe: ["bearded", "double", "tomahawk"],
  shovel: ["spade", "trench"],
  mace: ["flanged", "morningstar", "hammer"],
  spear: ["leaf", "winged", "trident"],
  bow: ["recurve", "longbow", "compound"],
} as const satisfies Record<Slot, readonly string[]>;
export type Model = (typeof MODELS)[Slot][number];
/** The classic longsword was taken out of the Studio (user wish 2026-12-06): saved designs still load, but it is no longer offered. */
export const RETIRED_MODELS: readonly string[] = ["sword"];
export const shownModels = (slot: Slot) => (MODELS[slot] as readonly string[]).filter((m) => !RETIRED_MODELS.includes(m));
export const ALL_MODELS = SLOTS.flatMap((s) => MODELS[s].map((m) => m as string));
export const slotOfModel = (m: string): Slot | null => SLOTS.find((s) => (MODELS[s] as readonly string[]).includes(m)) ?? null;

export const SIZES = ["small", "normal", "large"] as const;
export const FINISHES = ["solid", "fade", "gradient", "rainbow", "damascus", "marble", "tiger", "carbon", "camo", "galaxy", "stonewash", "lines"] as const;
export const SHINES = ["matte", "satin", "polished", "mirror"] as const;
export const HANDLES = ["rubber", "wrap", "wood", "metal", "carbon", "bone"] as const;
export const GLOWS = ["none", "soft", "strong"] as const;
export const POSES = ["normal", "flipped"] as const;
export const IDLES = ["none", "breathe", "pulse"] as const;
export const HAND_STYLES = ["glove", "fingerless", "tactical", "armored", "bare", "off"] as const;
export const SKINS = ["light", "medium", "tan", "dark"] as const;
/** Cutting edge: plain or serrated (saw teeth near the grip). Only blades and the machete show it. */
export const EDGES = ["plain", "serrated"] as const;
/** Used look: new, used (fine scratches, worn edge) or battle (deep scratches, nicks, darker). */
export const WEARS = ["new", "used", "battle"] as const;
/** Extra detail on the blade/head: a fuller groove, engraved ornaments or runes (glow with the glow). */
export const DETAILS = ["none", "fuller", "engraved", "runes"] as const;
/** In-game swing animation; auto = the one that fits the model. vanilla = the normal Minecraft swing. */
export const SWINGS = ["auto", "stab", "slash", "hook", "flip", "chop", "cleave", "scoop", "smash", "thrust", "custom", "vanilla"] as const;
/** In-game inspect animation (inspect key); auto = the one that fits the model. */
export const INSPECTS = ["auto", "fingerspin", "flip", "toss", "spin", "edge", "heft", "raise", "twirl", "show", "custom", "none"] as const;
export const TOOL_COLOR_SLOTS = ["main", "second", "handle", "accent", "glow", "glove", "cuff"] as const;
export type ToolColorSlot = (typeof TOOL_COLOR_SLOTS)[number];
export type Finish = (typeof FINISHES)[number];
export type ToolColor = ColorName | `#${string}`;
const HEX = /^#[0-9a-f]{6}$/i;
export const isToolColor = (v: unknown): v is ToolColor => COLOR_NAMES.includes(v as ColorName) || (typeof v === "string" && HEX.test(v));

export interface ToolSpec {
  kind: "tool";
  v: 1;
  name: string;
  slot: Slot;
  model: Model;
  size: (typeof SIZES)[number];
  finish: Finish;
  shine: (typeof SHINES)[number];
  handle: (typeof HANDLES)[number];
  glow: (typeof GLOWS)[number];
  pose: (typeof POSES)[number];
  idle: (typeof IDLES)[number];
  hand: (typeof HAND_STYLES)[number];
  skin: (typeof SKINS)[number];
  edge: (typeof EDGES)[number];
  wear: (typeof WEARS)[number];
  detail: (typeof DETAILS)[number];
  swing: (typeof SWINGS)[number];
  inspect: (typeof INSPECTS)[number];
  /** named color or an exact "#rrggbb" from the AI */
  colors: Partial<Record<ToolColorSlot, ToolColor>>;
  /** own animation tracks of the AI (swing / inspect "custom"); see animPose.ts */
  swingKeys?: AnimKey[];
  inspectKeys?: AnimKey[];
  /** AI-built own shape ("Banane als Schwert"); replaces the base model's geometry, the base model only decides how it is held. */
  free?: FreeModel;
}

/** Vanilla items each slot can replace (1.21.11). The UI picks which ones; "all" = every tier. */
const TIERS = ["wooden", "stone", "copper", "iron", "golden", "diamond", "netherite"] as const;
export const SLOT_ITEMS: Record<Slot, string[]> = {
  blade: TIERS.map((t) => `${t}_sword`),
  pickaxe: TIERS.map((t) => `${t}_pickaxe`),
  axe: TIERS.map((t) => `${t}_axe`),
  shovel: TIERS.map((t) => `${t}_shovel`),
  mace: ["mace"],
  spear: TIERS.map((t) => `${t}_spear`),
  bow: ["bow"],
};
export const ALL_ITEMS = SLOTS.flatMap((s) => SLOT_ITEMS[s]);
export const slotOfItem = (item: string): Slot | null => SLOTS.find((s) => SLOT_ITEMS[s].includes(item)) ?? null;
export const TIER_LABEL: Record<string, [string, string]> = {
  wooden: ["Holz", "Wood"], stone: ["Stein", "Stone"], copper: ["Kupfer", "Copper"], iron: ["Eisen", "Iron"],
  golden: ["Gold", "Gold"], diamond: ["Diamant", "Diamond"], netherite: ["Netherit", "Netherite"],
};
export const itemLabel = (item: string, de: boolean) => {
  const tier = item.split("_")[0];
  return TIER_LABEL[tier] ? TIER_LABEL[tier][de ? 0 : 1] : item === "mace" ? (de ? "Streitkolben" : "Mace") : item === "bow" ? (de ? "Bogen" : "Bow") : item;
};

export const SLOT_LABEL: Record<Slot, [string, string]> = {
  blade: ["Messer & Schwerter", "Knives & swords"], pickaxe: ["Spitzhacke", "Pickaxe"], axe: ["Axt", "Axe"], shovel: ["Schaufel", "Shovel"],
  mace: ["Streitkolben", "Mace"], spear: ["Speer", "Spear"], bow: ["Bogen", "Bow"],
};
export const MODEL_LABEL: Record<string, [string, string]> = {
  knife: ["Messer", "Knife"], karambit: ["Karambit", "Karambit"], butterfly: ["Butterfly", "Butterfly"], katana: ["Katana", "Katana"],
  sword: ["Schwert", "Sword"], dagger: ["Dolch", "Dagger"], machete: ["Machete", "Machete"],
  classic: ["Klassisch", "Classic"], warpick: ["Kriegspicke", "War pick"], crystal: ["Kristall-Doppelpicke", "Crystal double pick"],
  bearded: ["Bartaxt", "Bearded axe"], double: ["Doppelaxt", "Double axe"], tomahawk: ["Tomahawk", "Tomahawk"],
  spade: ["Spaten", "Spade"], trench: ["Grabenspaten", "Trench spade"],
  flanged: ["Flanschkolben", "Flanged mace"], morningstar: ["Morgenstern", "Morning star"], hammer: ["Kriegshammer", "War hammer"],
  leaf: ["Blattspeer", "Leaf spear"], winged: ["Flügelspeer", "Winged spear"], trident: ["Dreizack", "Trident"],
  recurve: ["Recurvebogen", "Recurve bow"], longbow: ["Langbogen", "Longbow"], compound: ["Compoundbogen", "Compound bow"],
};
export const FINISH_LABEL: Record<Finish, [string, string]> = {
  solid: ["einfarbig", "solid"], fade: ["Fade", "fade"], gradient: ["Farbverlauf", "gradient"], rainbow: ["Regenbogen-Anodisiert", "rainbow anodized"],
  damascus: ["Damast", "damascus"], marble: ["Marmor", "marble"], tiger: ["Tigerstreifen", "tiger stripes"], carbon: ["Carbon", "carbon"],
  camo: ["Tarnmuster", "camo"], galaxy: ["Galaxie", "galaxy"], stonewash: ["Stonewash", "stonewash"], lines: ["Neon-Linien", "neon lines"],
};
// Every style except "off" now shows the normal Minecraft arm with your own skin; the old glove values
// stay valid (saved designs, AI answers) and just mean "hand on".
export const HAND_LABEL: Record<ToolSpec["hand"], [string, string]> = {
  glove: ["Minecraft-Hand (dein Skin)", "Minecraft hand (your skin)"], fingerless: ["Minecraft-Hand", "Minecraft hand"], tactical: ["Minecraft-Hand", "Minecraft hand"],
  armored: ["Minecraft-Hand", "Minecraft hand"], bare: ["Minecraft-Hand", "Minecraft hand"], off: ["ohne Hand", "no hand"],
};

/** Each base model's own starting look. */
const MODEL_BASE: Record<string, Partial<ToolSpec>> = {
  knife: { handle: "rubber", finish: "solid", shine: "satin", detail: "fuller" },
  karambit: { handle: "rubber", finish: "fade", pose: "flipped", shine: "polished", colors: { main: "magenta", second: "sky" } },
  butterfly: { handle: "metal", finish: "solid", shine: "polished" },
  katana: { handle: "wrap", finish: "lines", shine: "mirror", colors: { handle: "black" } },
  sword: { handle: "wrap", finish: "solid", shine: "polished", detail: "fuller" },
  dagger: { handle: "metal", finish: "damascus", shine: "satin" },
  machete: { handle: "rubber", finish: "stonewash", shine: "matte" },
  classic: { handle: "wood", finish: "solid", shine: "satin" },
  warpick: { handle: "wrap", finish: "solid", shine: "satin" },
  crystal: { handle: "metal", finish: "galaxy", shine: "mirror", glow: "soft", colors: { main: "violet", second: "cyan", glow: "violet" } },
  bearded: { handle: "wood", finish: "damascus", shine: "satin" },
  double: { handle: "wrap", finish: "solid", shine: "polished" },
  tomahawk: { handle: "wood", finish: "stonewash", shine: "matte" },
  spade: { handle: "wood", finish: "solid", shine: "satin" },
  trench: { handle: "rubber", finish: "camo", shine: "matte" },
  flanged: { handle: "wrap", finish: "solid", shine: "polished" },
  morningstar: { handle: "wood", finish: "solid", shine: "satin" },
  hammer: { handle: "metal", finish: "carbon", shine: "satin" },
  leaf: { handle: "wood", finish: "solid", shine: "polished" },
  winged: { handle: "wrap", finish: "lines", shine: "polished" },
  trident: { handle: "metal", finish: "gradient", shine: "mirror", colors: { main: "teal", second: "cyan" } },
  recurve: { handle: "wood", finish: "solid", shine: "satin" },
  longbow: { handle: "wrap", finish: "solid", shine: "matte" },
  compound: { handle: "carbon", finish: "carbon", shine: "satin" },
};

export const defaultTool = (slot: Slot = "blade", model?: Model): ToolSpec => {
  const m = (model && (MODELS[slot] as readonly string[]).includes(model) ? model : MODELS[slot][0]) as Model;
  const base = MODEL_BASE[m] ?? {};
  return {
    kind: "tool", v: 1, name: "", slot, model: m, size: "normal", finish: "solid", shine: "satin", handle: "rubber",
    glow: "none", pose: "normal", idle: "none", hand: "glove", skin: "medium", edge: "plain", wear: "new", detail: "none", swing: "auto", inspect: "auto", ...base, colors: { ...(base.colors ?? {}) },
  };
};

const pick = <T extends readonly string[]>(list: T, v: unknown, d: T[number]): T[number] =>
  (list as readonly unknown[]).includes(v) ? (v as T[number]) : d;

/** Anything (AI output, saved file) → a safe spec. Unknown values keep the base value. */
export function normalizeTool(raw: unknown, base: ToolSpec = defaultTool()): ToolSpec {
  const o = (raw && typeof raw === "object" ? raw : {}) as Record<string, unknown>;
  const slot = pick(SLOTS, o.slot, base.slot);
  const models = MODELS[slot] as readonly string[];
  const model = (models.includes(o.model as string) ? o.model : models.includes(base.model) ? base.model : models[0]) as Model;
  const c = (o.colors && typeof o.colors === "object" ? o.colors : {}) as Record<string, unknown>;
  const colors: ToolSpec["colors"] = {};
  for (const p of TOOL_COLOR_SLOTS) {
    const v = p in c ? c[p] : base.colors[p];
    if (isToolColor(v)) colors[p] = (v.startsWith("#") ? v.toLowerCase() : v) as ToolColor;
  }
  return {
    kind: "tool", v: 1,
    name: typeof o.name === "string" ? o.name.trim().slice(0, 40) : base.name,
    slot, model,
    size: pick(SIZES, o.size, base.size),
    finish: pick(FINISHES, o.finish, base.finish),
    shine: pick(SHINES, o.shine, base.shine),
    handle: pick(HANDLES, o.handle, base.handle),
    glow: pick(GLOWS, o.glow, base.glow),
    pose: pick(POSES, o.pose, base.pose),
    idle: pick(IDLES, o.idle, base.idle),
    hand: pick(HAND_STYLES, o.hand, base.hand),
    skin: pick(SKINS, o.skin, base.skin),
    edge: pick(EDGES, o.edge, base.edge ?? "plain"),
    wear: pick(WEARS, o.wear, base.wear ?? "new"),
    detail: pick(DETAILS, o.detail, base.detail ?? "none"),
    swing: pick(SWINGS, o.swing, base.swing ?? "auto"),
    inspect: pick(INSPECTS, o.inspect, base.inspect ?? "auto"),
    colors,
    ...(() => { const k = normalizeKeys("swingKeys" in o ? o.swingKeys : base.swingKeys); return k ? { swingKeys: k } : {}; })(),
    ...(() => { const k = normalizeKeys("inspectKeys" in o ? o.inspectKeys : base.inspectKeys); return k ? { inspectKeys: k } : {}; })(),
    ...(() => { const f = "free" in o ? normalizeFree(o.free) : base.free; return f ? { free: f } : {}; })(),
  };
}

/** Switching the base model keeps paint, hand and name, but takes the model's handle and pose. */
export function withModel(s: ToolSpec, slot: Slot, model?: Model): ToolSpec {
  const d = defaultTool(slot, model);
  const { free: _free, ...rest } = s;
  return { ...rest, slot, model: d.model, handle: d.handle, pose: d.pose, detail: d.detail, swing: "auto", inspect: "auto" };
}

// ---------- Rule-based reading: works without the AI and overrides a wrong AI guess ----------
const has = (t: string, ...ws: string[]) => ws.some((w) => t.includes(w));

const MODEL_WORDS: [Slot, Model, string[]][] = [
  ["blade", "karambit", ["karambit", "kerambit", "karam", "karasm", "kerampit", "claw knife", "krallenmesser", "kralle"]],
  ["blade", "butterfly", ["butterfly", "butterfli", "balisong", "bali", "schmetterling", "flipper"]],
  ["blade", "katana", ["katana", "samurai", "ninja"]],
  ["blade", "machete", ["machete", "buschmesser", "dschungel"]],
  ["blade", "dagger", ["dolch", "dagger", "stilett"]],
  ["blade", "knife", ["messer", "knife", "bowie", "taktisch", "tactical", "kampfmesser", "jagdmesser"]],
  ["pickaxe", "warpick", ["kriegspick", "war pick", "warpick", "rabenschnabel"]],
  ["pickaxe", "crystal", ["kristallpick", "doppelpick", "crystal pick", "double pick"]],
  ["pickaxe", "classic", ["spitzhacke", "pickaxe", "picke", "pick ", "spitzhacken"]],
  ["axe", "double", ["doppelaxt", "double axe", "zweischneidig", "labrys"]],
  ["axe", "tomahawk", ["tomahawk", "beil", "hatchet", "wurfaxt"]],
  ["axe", "bearded", ["bartaxt", "wikingeraxt", "viking axe", "axt", " axe", "axe "]],
  ["shovel", "trench", ["grabenspaten", "trench", "klappspaten", "militär", "military"]],
  ["shovel", "spade", ["schaufel", "shovel", "spaten", "spade"]],
  ["mace", "morningstar", ["morgenstern", "morning star", "morningstar", "stachelkugel"]],
  ["mace", "hammer", ["kriegshammer", "war hammer", "warhammer", "hammer", "thor"]],
  ["mace", "flanged", ["streitkolben", "mace", "keule", "kolben"]],
  ["spear", "trident", ["dreizack", "trident", "poseidon", "gabel"]],
  ["spear", "winged", ["flügelspeer", "winged spear", "lanze", "lance"]],
  ["spear", "leaf", ["speer", "spear", "spieß"]],
  ["bow", "compound", ["compound", "sportbogen", "rollen"]],
  ["bow", "longbow", ["langbogen", "longbow", "robin hood", "englisch"]],
  ["bow", "recurve", ["bogen", " bow", "bow ", "recurve", "pfeil"]],
];

export function modelFromText(text: string): { slot: Slot; model: Model } | null {
  const t = " " + text.toLowerCase() + " ";
  for (const [slot, model, ws] of MODEL_WORDS) if (has(t, ...ws)) return { slot, model };
  return null;
}

const SLOT_WORDS: [ToolColorSlot, string[]][] = [
  ["glove", ["handschuh", "glove", "hand ", "hände", "finger"]],
  ["cuff", ["ärmel", "sleeve", "manschette", "cuff", "bündchen"]],
  ["handle", ["griff", "handle", "stiel", "schaft", "heft", "grip", "holz"]],
  ["accent", ["akzent", "accent", "ring", "parier", "guard", "knauf", "edelstein", "gem", "beschlag", "nieten"]],
  ["glow", ["leucht", "glow", "glüh", "neon", "licht"]],
  ["second", ["spitze", "tip", "zweite", "second", "verlauf zu", "übergang", "unten"]],
  ["main", ["klinge", "blade", "kopf", "head", "blatt", "farbe", "messer", "schwert", "axt", "spitzhacke"]],
];

export type ToolRequest = Partial<Omit<ToolSpec, "colors">> & { colors?: ToolSpec["colors"] };

/** Only explicit words. Themes ("Feuer") are left to the AI and to toolThemeLook(). */
export function readToolRequest(text: string, current?: ToolSpec): ToolRequest {
  const t = " " + text.toLowerCase() + " ";
  const out: ToolRequest = {};
  const m = modelFromText(text);
  if (m) { out.slot = m.slot; out.model = m.model; }
  if (has(t, "fade")) out.finish = "fade";
  else if (has(t, "regenbogen", "rainbow", "anodis", "schillernd", "irisier", "öl-optik", "oil slick", "chroma")) out.finish = "rainbow";
  else if (has(t, "verlauf", "gradient", "übergang")) out.finish = "gradient";
  else if (has(t, "damast", "damascus")) out.finish = "damascus";
  else if (has(t, "marmor", "marble")) out.finish = "marble";
  else if (has(t, "tiger", "zebra")) out.finish = "tiger";
  else if (has(t, "carbon", "kohlefaser", "karbon")) out.finish = "carbon";
  else if (has(t, "camo", "tarn", "military", "militär")) out.finish = "camo";
  else if (has(t, "galax", "weltall", "space", "kosmos", "sterne", "nebula")) out.finish = "galaxy";
  else if (has(t, "stonewash", "used", "abgenutzt", "verwittert", "rostig")) out.finish = "stonewash";
  else if (has(t, "linien", "lines", "streifen", "stripes", "circuit", "schaltkreis")) out.finish = "lines";
  else if (has(t, "einfarbig", "uni ", "solid", "schlicht", "clean")) out.finish = "solid";
  if (has(t, "chrom", "spiegel", "mirror")) out.shine = "mirror";
  else if (has(t, "matt", "matte", "stumpf")) out.shine = "matte";
  else if (has(t, "glänz", "glanz", "shiny", "poliert", "polished", "shining", "glossy")) out.shine = "polished";
  if (has(t, "nicht leucht", "kein leucht", "ohne leucht", "no glow", "kein glow", "ohne glow")) out.glow = "none";
  else if (has(t, "stark leucht", "hell leucht", "mehr leucht", "more glow", "strong glow", "krass leucht")) out.glow = "strong";
  else if (has(t, "leucht", "glow", "glüh", "neon")) out.glow = "soft";
  if (has(t, "pulsier", "pulse", "puls", "atmend leucht")) { out.idle = "pulse"; if (!out.glow) out.glow = "soft"; }
  else if (has(t, "schweb", "atmen", "breath", "wackel", "sway", "bewegt sich")) out.idle = "breathe";
  else if (has(t, "keine animation", "ohne animation", "no animation", "still")) out.idle = "none";
  if (has(t, "rückwärts", "reverse", "umgedreht", "verkehrt", "flipped", "andersrum")) out.pose = "flipped";
  else if (has(t, "normal halten", "vorwärts", "forward grip")) out.pose = "normal";
  if (has(t, "ohne hand", "keine hand", "no hand", "hand aus")) out.hand = "off";
  else if (has(t, "fingerlos", "fingerless", "ohne finger")) out.hand = "fingerless";
  else if (has(t, "panzer", "gauntlet", "rüstung", "armor", "armour", "ritterhand")) out.hand = "armored";
  else if (has(t, "taktisch", "tactical", "einsatz", "army")) out.hand = "tactical";
  else if (has(t, "bloße hand", "nackte hand", "bare hand", "ohne handschuh", "no glove", "echte hand")) out.hand = "bare";
  else if (has(t, "handschuh", "glove")) out.hand = "glove";
  if (has(t, "dunkle haut", "dark skin")) out.skin = "dark";
  else if (has(t, "helle haut", "light skin")) out.skin = "light";
  else if (has(t, "gebräunt", "tan skin")) out.skin = "tan";
  if (has(t, "holzgriff", "wooden handle", "griff aus holz", "holz")) out.handle = "wood";
  else if (has(t, "gummi", "rubber")) out.handle = "rubber";
  else if (has(t, "umwickelt", "wrap", "kordel", "paracord", "band")) out.handle = "wrap";
  else if (has(t, "metallgriff", "metal handle", "griff aus metall", "stahlgriff")) out.handle = "metal";
  else if (has(t, "knochen", "bone")) out.handle = "bone";
  if (has(t, "größer", "riesig", "huge", "bigger", "groß", "large", "lang ")) out.size = "large";
  else if (has(t, "kleiner", "smaller", "klein", "small", "mini", "kurz")) out.size = "small";
  if (has(t, "glatte schneide", "plain edge", "ohne zähne", "ohne zacken", "ohne sägezahn")) out.edge = "plain";
  else if (has(t, "gezahnt", "sägezahn", "saegezahn", "serrated", "wellenschliff", "zacken", "säge", "saw ")) out.edge = "serrated";
  if (has(t, "kampfspuren", "battle", "kriegsnarben", "stark zerkratzt", "kaputt gekämpft", "macken", "scharten")) out.wear = "battle";
  else if (has(t, "fabrikneu", "nagelneu", "wie neu", "brand new", "keine kratzer", "no scratches", "factory new", " neu ")) out.wear = "new";
  else if (has(t, "gebraucht", "kratzer", "scratch", "benutzt", "used look", "abgenutzt", "worn")) out.wear = "used";
  if (has(t, "keine details", "ohne gravur", "keine gravur", "no details", "no engraving")) out.detail = "none";
  else if (has(t, "rune", "zauber", "magisch", "magic", "arcane")) out.detail = "runes";
  else if (has(t, "gravur", "graviert", "engrav", "ornament", "verziert", "filigran")) out.detail = "engraved";
  else if (has(t, "hohlkehle", "blutrinne", "fuller", "blood groove", "rille")) out.detail = "fuller";
  if (has(t, "normaler swing", "vanilla swing", "minecraft swing", "normal schlagen", "standard swing")) out.swing = "vanilla";
  else if (has(t, "zustechen", "stechen", " stich", " stab ", "stab swing")) out.swing = "stab";
  else if (has(t, "haken swing", "hook", "reißen", "reissen", "aufreißen")) out.swing = "hook";
  else if (has(t, "dreh beim schlag", "drehend schlagen", "spin swing", "flip swing", "dreht sich beim schlagen")) out.swing = "flip";
  else if (has(t, "schlitzen", "slash", "hieb", "schwung", "aufschlitzen")) out.swing = "slash";
  else if (has(t, " hacken", "chop", "schmettern", "draufhauen", "smash")) out.swing = "chop";
  else if (has(t, "thrust", "stoßen", "stossen", "stoß ", "lanzenstoß")) out.swing = "thrust";
  if (has(t, "kein inspect", "ohne inspect", "no inspect", "inspect aus")) out.inspect = "none";
  else if (has(t, "finger drehen", "fingerspin", "finger spin", "um den finger", "am finger", "mit dem finger", "fingertrick")) out.inspect = "fingerspin";
  else if (has(t, "hochwerfen", "toss", "werfen und fangen", "flip trick", "inspect flip")) out.inspect = "flip";
  else if (has(t, "hochhalten", "hoch halten", "aufrecht zeigen", "raise inspect", "hold up")) out.inspect = "raise";
  else if (has(t, "wirbeln", "wirbel", "twirl", "dreifach drehen", "schnell drehen")) out.inspect = "twirl";
  else if (has(t, "inspect spin", "rundum drehen", "einmal drehen", "dreht sich einmal")) out.inspect = "spin";
  else if (has(t, "anschauen", "show off", "präsentier", "zeigen lassen")) out.inspect = "show";

  const found = findColors(text);
  if (found.length) {
    const colors: ToolSpec["colors"] = {};
    const slotAt: { p: ToolColorSlot; at: number }[] = [];
    for (const [p, ws] of SLOT_WORDS)
      for (const w of ws) {
        let i = t.indexOf(w);
        while (i >= 0) { slotAt.push({ p, at: i - 1 }); i = t.indexOf(w, i + 1); }
      }
    // "rot zu blau" / "von rot nach blau": a two-color fade
    const fadePair = /(\S+)\s+(zu|nach|to|und|and|->|bis)\s+(\S+)/.exec(text.toLowerCase());
    for (const c of found) {
      const after = slotAt.filter((x) => x.at >= c.end && x.at - c.end <= 12).sort((a, b) => a.at - b.at)[0];
      const before = slotAt.filter((x) => x.at < c.at && c.at - x.at <= 18).sort((a, b) => b.at - a.at)[0];
      let p: ToolColorSlot = after?.p ?? before?.p ?? "main";
      if (p === "main" && colors.main && !colors.second) p = "second";
      if (!colors[p]) colors[p] = c.name;
    }
    if (fadePair && colors.main && colors.second && !out.finish && (current?.finish ?? "solid") === "solid") out.finish = "fade";
    if (colors.glow && !out.glow) out.glow = "soft";
    out.colors = colors;
  }
  return out;
}

export function applyToolRequest(spec: ToolSpec, req: ToolRequest): ToolSpec {
  const { colors, ...rest } = req;
  let s = spec;
  if (rest.slot && rest.model && (rest.slot !== spec.slot || rest.model !== spec.model)) s = withModel(s, rest.slot, rest.model);
  return normalizeTool({ ...s, ...rest, slot: s.slot, model: s.model, colors: { ...s.colors, ...(colors ?? {}) } }, s);
}

// ---------- Themes: what a vague word means for paint, shine and glow ----------
type Look = Partial<Omit<ToolSpec, "kind" | "v" | "slot" | "model" | "colors">> & { colors?: ToolSpec["colors"] };
export const TOOL_THEMES: { words: string[]; look: Look }[] = [
  { words: ["feuer", "fire", "flamm", "inferno", "brenn", "🔥", "phönix", "phoenix"], look: { finish: "fade", shine: "polished", glow: "soft", colors: { main: "orange", second: "red", glow: "orange", accent: "black" } } },
  { words: ["lava", "magma", "vulkan"], look: { finish: "marble", shine: "satin", glow: "strong", idle: "pulse", colors: { main: "black", second: "orange", glow: "orange" } } },
  { words: ["eis", "ice", "frost", "schnee", "winter", "❄"], look: { finish: "fade", shine: "mirror", glow: "soft", colors: { main: "white", second: "sky", glow: "sky", handle: "white" } } },
  { words: ["blitz", "lightning", "thunder", "donner", "⚡"], look: { finish: "lines", shine: "polished", glow: "strong", colors: { main: "navy", second: "yellow", glow: "yellow" } } },
  { words: ["gift", "poison", "toxic", "säure", "acid", "radioaktiv"], look: { finish: "marble", shine: "satin", glow: "soft", colors: { main: "black", second: "lime", glow: "lime" } } },
  { words: ["ozean", "meer", "ocean", "wasser", "water", "welle", "🌊"], look: { finish: "gradient", shine: "mirror", colors: { main: "navy", second: "cyan", accent: "teal" } } },
  { words: ["vampir", "vampire", "blut", "blood", "🩸"], look: { finish: "tiger", shine: "polished", wear: "used", colors: { main: "black", second: "crimson", handle: "black", accent: "crimson" } } },
  { words: ["sonne", "sun", "solar", "☀"], look: { finish: "fade", shine: "mirror", glow: "soft", colors: { main: "gold", second: "orange", glow: "yellow" } } },
  { words: ["schatten", "shadow", "dunkel", "dark", "finster", "ninja", "stealth"], look: { finish: "solid", shine: "matte", glow: "none", colors: { main: "black", handle: "black", accent: "gray", glove: "black" } } },
  { words: ["void", "leere", "abyss", "ender"], look: { finish: "galaxy", shine: "polished", glow: "soft", detail: "runes", colors: { main: "black", second: "purple", glow: "violet" } } },
  { words: ["wald", "forest", "natur", "nature", "elf"], look: { finish: "camo", shine: "satin", colors: { main: "green", second: "brown", handle: "brown" } } },
  { words: ["könig", "king", "royal", "kaiser", "👑", "luxus", "luxury"], look: { finish: "damascus", shine: "mirror", detail: "engraved", colors: { main: "gold", accent: "crimson", handle: "black" } } },
  { words: ["geist", "ghost", "spirit", "seele"], look: { finish: "fade", shine: "polished", glow: "soft", idle: "breathe", colors: { main: "white", second: "sky", glow: "sky" } } },
  { words: ["kristall", "crystal", "amethyst", "glas"], look: { finish: "marble", shine: "mirror", glow: "soft", colors: { main: "violet", second: "pink", glow: "violet" } } },
  { words: ["drache", "dragon", "🐉"], look: { finish: "tiger", shine: "polished", glow: "soft", detail: "engraved", colors: { main: "crimson", second: "gold", glow: "orange" } } },
  { words: ["dämon", "demon", "teufel", "hölle", "hell", "nether", "😈"], look: { finish: "marble", shine: "satin", glow: "strong", detail: "runes", colors: { main: "black", second: "red", glow: "red" } } },
  { words: ["engel", "angel", "heilig", "holy", "divine"], look: { finish: "fade", shine: "mirror", glow: "soft", detail: "engraved", colors: { main: "white", second: "gold", glow: "gold" } } },
  { words: ["cyber", "neon", "futur", "sci-fi", "scifi", "robot", "tech", "laser"], look: { finish: "lines", shine: "polished", glow: "strong", colors: { main: "black", second: "cyan", glow: "magenta", accent: "cyan" } } },
  { words: ["galax", "weltall", "space", "kosmos", "cosmic", "planet"], look: { finish: "galaxy", shine: "polished", glow: "soft", colors: { main: "navy", second: "violet", glow: "pink" } } },
  { words: ["regenbogen", "rainbow", "bunt", "colorful", "chroma", "öl", "oil"], look: { finish: "rainbow", shine: "mirror", colors: {} } },
  { words: ["gold", "golden"], look: { finish: "solid", shine: "mirror", colors: { main: "gold", accent: "gold" } } },
  { words: ["army", "militär", "military", "soldat", "camo"], look: { finish: "camo", shine: "matte", wear: "used", edge: "serrated", colors: { main: "green", second: "brown", glove: "black" } } },
  { words: ["sakura", "kirsch", "süß", "cute", "kawaii", "pink"], look: { finish: "gradient", shine: "polished", colors: { main: "pink", second: "white", handle: "white" } } },
  { words: ["halloween", "kürbis", "pumpkin", "spooky", "🎃"], look: { finish: "tiger", shine: "satin", glow: "soft", colors: { main: "black", second: "orange", glow: "orange" } } },
  { words: ["rost", "rust", "alt ", "old ", "kaputt", "verfallen"], look: { finish: "stonewash", shine: "matte", wear: "battle", colors: { main: "brown", second: "copper" } } },
  { words: ["minimal", "schlicht", "simple", "clean", "elegant"], look: { finish: "solid", shine: "satin", glow: "none", colors: { handle: "black" } } },
];

export function toolThemeLook(text: string): Look | null {
  const t = " " + text.toLowerCase() + " ";
  const hit = TOOL_THEMES.find(({ words }) => words.some((w) => (/^[a-zäöüß]/.test(w) ? starts(t, w) : t.includes(w))));
  return hit ? hit.look : null;
}
export function applyToolLook(spec: ToolSpec, look: Look): ToolSpec {
  const { colors, ...rest } = look;
  return normalizeTool({ ...spec, ...rest, colors: { ...(colors ?? {}) } }, spec);
}
