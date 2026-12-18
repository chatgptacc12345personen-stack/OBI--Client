// OBI sword kit v2: the "Bauplan" the local AI fills in. Everything is a word from a fixed list;
// swordMesh.ts turns it into a smooth 3D model (no voxels), the same model for preview and game.
import { COLOR_NAMES, ColorName, findColors } from "./colors";

export const ITEMS = ["wood", "stone", "iron", "gold", "diamond", "netherite"] as const;
export const BLADES = ["classic", "long", "broad", "katana", "sabre", "scimitar", "rapier", "cleaver", "serrated", "leaf", "flame", "falchion", "dagger", "karambit"] as const;
export const LENGTHS = ["short", "normal", "long", "huge"] as const;
export const WIDTHS = ["thin", "normal", "wide"] as const;
export const BLADE_MATERIALS = ["steel", "darksteel", "gold", "copper", "diamond", "crystal", "obsidian", "netherite", "bone", "wood", "stone", "ice", "lava", "energy"] as const;
export const HILT_MATERIALS = ["steel", "darksteel", "gold", "copper", "wood", "bone", "obsidian", "netherite", "diamond"] as const;
export const GUARDS = ["none", "cross", "curved", "wings", "disc", "crescent", "spiked", "ornate"] as const;
export const GRIPS = ["leather", "cord", "wood", "metal", "bone"] as const;
export const POMMELS = ["none", "round", "gem", "spike", "ring", "disc", "claw"] as const;
export const ENGRAVINGS = ["none", "runes", "flames", "stripes", "damascus", "cracks", "circuit", "frost", "waves"] as const;
export const GLOWS = ["none", "soft", "strong"] as const;
export const COLOR_SLOTS = ["blade", "edge", "guard", "grip", "gem", "glow"] as const;

export type Item = (typeof ITEMS)[number];
export type Blade = (typeof BLADES)[number];
export type BladeMaterial = (typeof BLADE_MATERIALS)[number];
export type HiltMaterial = (typeof HILT_MATERIALS)[number];
export type ColorSlot = (typeof COLOR_SLOTS)[number];

export interface SwordSpec {
  kind: "sword";
  v: 2;
  name: string;
  item: Item; // which vanilla sword it replaces (chosen in the UI, not by the AI)
  blade: Blade;
  length: (typeof LENGTHS)[number];
  width: (typeof WIDTHS)[number];
  bladeMaterial: BladeMaterial;
  hiltMaterial: HiltMaterial;
  guard: (typeof GUARDS)[number];
  grip: (typeof GRIPS)[number];
  pommel: (typeof POMMELS)[number];
  engraving: (typeof ENGRAVINGS)[number];
  glow: (typeof GLOWS)[number];
  colors: Partial<Record<ColorSlot, ColorName>>;
}

/** The vanilla look of each sword, as a starting point. */
const ITEM_BASE: Record<Item, Pick<SwordSpec, "bladeMaterial" | "hiltMaterial" | "grip" | "guard" | "pommel">> = {
  wood: { bladeMaterial: "wood", hiltMaterial: "wood", grip: "wood", guard: "cross", pommel: "round" },
  stone: { bladeMaterial: "stone", hiltMaterial: "wood", grip: "leather", guard: "cross", pommel: "round" },
  iron: { bladeMaterial: "steel", hiltMaterial: "steel", grip: "leather", guard: "cross", pommel: "round" },
  gold: { bladeMaterial: "gold", hiltMaterial: "gold", grip: "leather", guard: "curved", pommel: "round" },
  diamond: { bladeMaterial: "diamond", hiltMaterial: "steel", grip: "leather", guard: "cross", pommel: "gem" },
  netherite: { bladeMaterial: "netherite", hiltMaterial: "netherite", grip: "cord", guard: "spiked", pommel: "spike" },
};
export const ITEM_LABEL: Record<Item, [string, string]> = {
  wood: ["Holz", "Wooden"], stone: ["Stein", "Stone"], iron: ["Eisen", "Iron"],
  gold: ["Gold", "Golden"], diamond: ["Diamant", "Diamond"], netherite: ["Netherit", "Netherite"],
};

export const defaultSword = (item: Item = "diamond"): SwordSpec => ({
  kind: "sword", v: 2, name: "", item, blade: "classic", length: "normal", width: "normal",
  ...ITEM_BASE[item], engraving: "none", glow: "none", colors: {},
});

const pick = <T extends readonly string[]>(list: T, v: unknown, d: T[number]): T[number] =>
  (list as readonly unknown[]).includes(v) ? (v as T[number]) : d;

/** Old (v1, voxel) designs saved with 0.0.6 → v2. */
function fromV1(o: Record<string, unknown>): Record<string, unknown> {
  const item = pick(ITEMS, o.material, "diamond");
  const blade = ({ curved: "sabre", katana: "katana", broad: "broad", serrated: "serrated", rapier: "rapier", cleaver: "cleaver" } as Record<string, Blade>)[String(o.blade)] ?? "classic";
  const len = typeof o.length === "number" ? o.length : 16;
  const wid = typeof o.width === "number" ? o.width : 3;
  const c = (o.colors ?? {}) as Record<string, unknown>;
  return {
    ...defaultSword(item), name: o.name, blade,
    length: len <= 12 ? "short" : len >= 21 ? "huge" : len >= 19 ? "long" : "normal",
    width: wid <= 2 ? "thin" : wid >= 4 ? "wide" : "normal",
    guard: ({ none: "none", cross: "cross", wide: "cross", round: "disc", wings: "wings" } as Record<string, string>)[String(o.guard)] ?? "cross",
    pommel: ({ none: "none", round: "round", gem: "gem", spike: "spike" } as Record<string, string>)[String(o.pommel)] ?? "round",
    engraving: ({ runes: "runes", flames: "flames", stripes: "stripes", gradient: "waves" } as Record<string, string>)[String(o.pattern)] ?? "none",
    glow: o.finish === "neon" ? "soft" : "none",
    colors: { blade: c.blade, edge: c.edge, guard: c.guard, grip: c.handle, gem: c.accent },
  };
}

/** Anything (AI output, saved file, old design) → a safe spec. Unknown values keep the base value. */
export function normalizeSword(raw: unknown, base: SwordSpec = defaultSword()): SwordSpec {
  let o = (raw && typeof raw === "object" ? raw : {}) as Record<string, unknown>;
  if (o.v !== 2 && ("material" in o || "finish" in o || typeof o.length === "number")) o = fromV1(o);
  const c = (o.colors && typeof o.colors === "object" ? o.colors : {}) as Record<string, unknown>;
  const colors: SwordSpec["colors"] = {};
  for (const p of COLOR_SLOTS) {
    const v = p in c ? c[p] : base.colors[p];
    if (COLOR_NAMES.includes(v as ColorName)) colors[p] = v as ColorName;
  }
  return {
    kind: "sword", v: 2,
    name: typeof o.name === "string" ? o.name.trim().slice(0, 40) : base.name,
    item: pick(ITEMS, o.item, base.item),
    blade: pick(BLADES, o.blade, base.blade),
    length: pick(LENGTHS, o.length, base.length),
    width: pick(WIDTHS, o.width, base.width),
    bladeMaterial: pick(BLADE_MATERIALS, o.bladeMaterial, base.bladeMaterial),
    hiltMaterial: pick(HILT_MATERIALS, o.hiltMaterial, base.hiltMaterial),
    guard: pick(GUARDS, o.guard, base.guard),
    grip: pick(GRIPS, o.grip, base.grip),
    pommel: pick(POMMELS, o.pommel, base.pommel),
    engraving: pick(ENGRAVINGS, o.engraving, base.engraving),
    glow: pick(GLOWS, o.glow, base.glow),
    colors,
  };
}

/** Switching the sword type in the UI resets the look to that sword's vanilla style, keeps the shape. */
export function withItem(s: SwordSpec, item: Item): SwordSpec {
  return { ...s, item, ...ITEM_BASE[item] };
}

// ---------- Rule-based reading of a request: works without the AI and overrides a wrong AI guess ----------
const has = (t: string, ...ws: string[]) => ws.some((w) => t.includes(w));
/** Word must start at a word boundary: "stein" matches "Steinschwert" but not "Edelstein". */
export const starts = (t: string, ...ws: string[]) => ws.some((w) => new RegExp("(^|[^a-zäöüß])" + w).test(t));

const SLOT_WORDS: [ColorSlot, string[]][] = [
  ["grip", ["griff", "handle", "hilt", "heft", "grip", "stiel", "schaft"]],
  ["guard", ["parier", "guard", "querstange", "stichblatt"]],
  ["edge", ["schneide", "kante", "rand", "edge"]],
  ["gem", ["edelstein", "juwel", "gem", "knauf", "pommel", "stein im"]],
  ["glow", ["leucht", "glow", "glüh", "neon", "licht"]],
  ["blade", ["klinge", "blade", "schwert", "sword", "stahl"]],
];

export type SwordRequest = Partial<Omit<SwordSpec, "colors">> & { colors?: SwordSpec["colors"] };

/** Only explicit words. Themes ("Feuer") are left to the AI and to themeLook(). */
export function readSwordRequest(text: string): SwordRequest {
  const t = " " + text.toLowerCase() + " ";
  const out: SwordRequest = {};
  if (has(t, "katana", "samurai")) out.blade = "katana";
  else if (has(t, "rapier", "degen", "florett")) out.blade = "rapier";
  else if (has(t, "scimitar", "krummschwert")) out.blade = "scimitar";
  else if (has(t, "säbel", "saebel", "sabre", "saber", "gebogen", "curved")) out.blade = "sabre";
  else if (has(t, "gezackt", "zacken", "säge", "serrated", "sawtooth")) out.blade = "serrated";
  else if (has(t, "hackmesser", "cleaver", "metzger")) out.blade = "cleaver";
  else if (has(t, "flamberg", "wellenklinge", "gewellt", "wavy")) out.blade = "flame";
  else if (has(t, "blatt", "leaf")) out.blade = "leaf";
  else if (has(t, "falchion", "falchon")) out.blade = "falchion";
  else if (has(t, "karambit", "kerambit", "karam", "karasm", "kerampit", "claw knife", "krallenmesser")) out.blade = "karambit";
  else if (has(t, "dolch", "dagger", "messer", "knife")) out.blade = "dagger";
  else if (has(t, "zweihänder", "claymore", "breitschwert", "broadsword", "greatsword")) out.blade = "broad";
  else if (has(t, "langschwert", "longsword")) out.blade = "long";
  if (has(t, "sehr lang", "extra lang", "riesig", "huge", "very long", "gigantisch", "mega lang")) out.length = "huge";
  else if (has(t, "länger", "longer", " lang ", " lange ", " langes ", " long ")) out.length = "long";
  else if (has(t, "kürzer", "shorter", " kurz", " short")) out.length = "short";
  if (has(t, "dünn", "schmal", "thin", "slim")) out.width = "thin";
  else if (has(t, "breiter", "dicker", "wider", "thick", " breit", " wide")) out.width = "wide";
  if (has(t, "ohne parier", "no guard", "ohne guard", "keine parier")) out.guard = "none";
  else if (has(t, "flügel", "wings", "winged")) out.guard = "wings";
  else if (has(t, "stichblatt", "tsuba", "runde parier")) out.guard = "disc";
  else if (has(t, "stachel", "spikes", "spiked")) out.guard = "spiked";
  if (has(t, "ohne knauf", "no pommel")) out.pommel = "none";
  else if (has(t, "edelstein", "juwel", " gem", "kristall im knauf")) out.pommel = "gem";
  else if (has(t, "totenkopf", "kralle", "claw", "skull")) out.pommel = "claw";
  if (has(t, "nicht leucht", "kein leucht", "ohne leucht", "no glow", "kein glow", "ohne glow")) out.glow = "none";
  else if (has(t, "stark leucht", "hell leucht", "mehr leucht", "more glow", "strong glow", "krass leucht")) out.glow = "strong";
  else if (has(t, "leucht", "glow", "glüh", "neon")) out.glow = "soft";
  if (has(t, "runen", "rune")) out.engraving = "runes";
  else if (has(t, "damast", "damascus")) out.engraving = "damascus";
  else if (has(t, "flammenmuster", "flammen-muster", "flame pattern")) out.engraving = "flames";
  else if (has(t, "streifen", "stripe")) out.engraving = "stripes";
  else if (has(t, "risse", "cracks", "gerissen")) out.engraving = "cracks";
  else if (has(t, "schaltkreis", "circuit", "platine")) out.engraving = "circuit";
  else if (has(t, "ohne muster", "kein muster", "no pattern", "ohne gravur")) out.engraving = "none";
  if (starts(t, "holzschwert", "holz")) out.bladeMaterial = "wood";
  else if (starts(t, "steinschwert")) out.bladeMaterial = "stone";
  else if (starts(t, "obsidian")) out.bladeMaterial = "obsidian";
  else if (starts(t, "kristall", "crystal", "glas", "glass", "amethyst")) out.bladeMaterial = "crystal";
  else if (starts(t, "knochen", "bone", "skelett", "skeleton")) out.bladeMaterial = "bone";
  else if (starts(t, "netherit", "netherite")) out.bladeMaterial = "netherite";
  else if (starts(t, "diamant", "diamond")) out.bladeMaterial = "diamond";
  else if (starts(t, "kupfer", "copper")) out.bladeMaterial = "copper";
  else if (has(t, "lichtschwert", "laserschwert", "energieklinge", "energy blade", "plasma")) out.bladeMaterial = "energy";
  else if (has(t, "goldschwert", "goldenes schwert", "golden sword", "gold sword", "aus gold")) out.bladeMaterial = "gold";

  // Colors: attach each color word to the nearest part word ("rote Klinge", "Griff in Gold").
  const found = findColors(text);
  if (found.length) {
    const colors: SwordSpec["colors"] = {};
    const slotAt: { p: ColorSlot; at: number }[] = [];
    for (const [p, ws] of SLOT_WORDS)
      for (const w of ws) {
        let i = t.indexOf(w);
        while (i >= 0) { slotAt.push({ p, at: i - 1 }); i = t.indexOf(w, i + 1); }
      }
    for (const c of found) {
      const after = slotAt.filter((x) => x.at >= c.end && x.at - c.end <= 12).sort((a, b) => a.at - b.at)[0];
      const before = slotAt.filter((x) => x.at < c.at && c.at - x.at <= 18).sort((a, b) => b.at - a.at)[0];
      const p = after?.p ?? before?.p ?? "blade";
      if (!colors[p]) colors[p] = c.name;
    }
    // "Goldenes Schwert" is a gold blade, not a yellow-tinted steel blade.
    if (colors.blade === "gold" && !out.bladeMaterial) { out.bladeMaterial = "gold"; delete colors.blade; }
    // "gold leuchtende Klinge": the blade itself takes the glow color too
    if (colors.glow && !colors.blade && has(t, "klinge", "blade") && (out.glow ?? "soft") !== "none") colors.blade = colors.glow;
    out.colors = colors;
  }
  return out;
}

/** Applies explicit words on top of a spec (fallback without AI, and grounding of the AI answer). */
export function applyRequest(spec: SwordSpec, req: SwordRequest): SwordSpec {
  const { colors, ...rest } = req;
  return normalizeSword({ ...spec, ...rest, colors: { ...spec.colors, ...(colors ?? {}) } }, spec);
}

// ---------- Themes: what a vague word means. Used when the AI is off, and as a safety net. ----------
type Look = Partial<Omit<SwordSpec, "kind" | "v" | "item" | "colors">> & { colors?: SwordSpec["colors"] };
export const THEMES: { words: string[]; look: Look }[] = [
  { words: ["feuer", "fire", "flamm", "inferno", "brenn", "🔥", "phönix", "phoenix"], look: { blade: "flame", bladeMaterial: "steel", engraving: "flames", glow: "soft", guard: "curved", colors: { blade: "orange", edge: "red", glow: "orange", gem: "red" } } },
  { words: ["lava", "magma", "vulkan", "volcano"], look: { blade: "broad", bladeMaterial: "lava", hiltMaterial: "obsidian", engraving: "cracks", glow: "strong", guard: "spiked", colors: { glow: "orange", gem: "orange" } } },
  { words: ["eis", "ice", "frost", "schnee", "snow", "winter", "gefroren", "frozen", "❄"], look: { blade: "long", bladeMaterial: "ice", hiltMaterial: "steel", engraving: "frost", glow: "soft", guard: "crescent", pommel: "gem", colors: { glow: "sky", gem: "sky", grip: "white" } } },
  { words: ["blitz", "lightning", "thunder", "donner", "gewitter", "storm", "⚡"], look: { blade: "serrated", bladeMaterial: "steel", engraving: "cracks", glow: "strong", guard: "wings", colors: { blade: "silver", edge: "yellow", glow: "yellow", gem: "yellow" } } },
  { words: ["gift", "poison", "toxic", "säure", "acid", "zombie", "radioaktiv"], look: { blade: "serrated", bladeMaterial: "darksteel", engraving: "cracks", glow: "soft", guard: "spiked", colors: { edge: "lime", glow: "lime", gem: "green" } } },
  { words: ["ozean", "meer", "ocean", "sea", "wasser", "water", "welle", "wave", "poseidon", "🌊"], look: { blade: "leaf", bladeMaterial: "steel", engraving: "waves", glow: "soft", guard: "crescent", pommel: "gem", colors: { blade: "teal", edge: "cyan", glow: "cyan", gem: "blue" } } },
  { words: ["vampir", "vampire", "blut", "blood", "dracula", "🩸"], look: { blade: "sabre", bladeMaterial: "darksteel", engraving: "runes", glow: "soft", guard: "ornate", pommel: "gem", colors: { edge: "crimson", glow: "red", gem: "crimson", grip: "black" } } },
  { words: ["sonne", "sun", "solar", "sonnen", "☀"], look: { blade: "flame", bladeMaterial: "gold", hiltMaterial: "gold", engraving: "runes", glow: "soft", guard: "wings", pommel: "gem", colors: { glow: "yellow", gem: "orange" } } },
  { words: ["schatten", "shadow", "dunkel", "dark", "finster", "ninja"], look: { blade: "katana", bladeMaterial: "darksteel", hiltMaterial: "darksteel", grip: "cord", guard: "disc", engraving: "none", glow: "none", colors: { grip: "black" } } },
  { words: ["void", "leere", "nichts", "abyss", "abgrund", "ender", "end "], look: { blade: "leaf", bladeMaterial: "obsidian", hiltMaterial: "obsidian", engraving: "runes", glow: "soft", guard: "crescent", pommel: "gem", colors: { glow: "purple", gem: "violet" } } },
  { words: ["wald", "forest", "natur", "nature", "elf", "elfen", "elven", "druid", "blatt"], look: { blade: "leaf", bladeMaterial: "steel", hiltMaterial: "wood", grip: "cord", engraving: "waves", glow: "soft", guard: "curved", pommel: "gem", colors: { edge: "emerald", glow: "lime", gem: "emerald", grip: "brown" } } },
  { words: ["könig", "koenig", "king", "queen", "königin", "royal", "kaiser", "emperor", "edel", "👑"], look: { blade: "long", bladeMaterial: "steel", hiltMaterial: "gold", grip: "metal", engraving: "runes", glow: "none", guard: "ornate", pommel: "gem", colors: { gem: "crimson", grip: "crimson" } } },
  { words: ["geist", "ghost", "spirit", "seele", "soul", "spuk"], look: { blade: "long", bladeMaterial: "crystal", hiltMaterial: "steel", engraving: "none", glow: "soft", guard: "crescent", colors: { blade: "white", glow: "sky", gem: "white" } } },
  { words: ["kristall", "crystal", "amethyst", "glas"], look: { blade: "leaf", bladeMaterial: "crystal", hiltMaterial: "steel", engraving: "none", glow: "soft", guard: "wings", pommel: "gem", colors: { blade: "violet", glow: "violet", gem: "purple" } } },
  { words: ["drache", "dragon", "drachen", "🐉"], look: { blade: "broad", bladeMaterial: "darksteel", hiltMaterial: "gold", engraving: "flames", glow: "soft", guard: "wings", pommel: "claw", colors: { edge: "red", glow: "orange", gem: "red" } } },
  { words: ["dämon", "daemon", "demon", "teufel", "devil", "hölle", "hell", "nether", "😈"], look: { blade: "serrated", bladeMaterial: "netherite", hiltMaterial: "netherite", engraving: "cracks", glow: "strong", guard: "spiked", pommel: "claw", colors: { glow: "red", gem: "crimson" } } },
  { words: ["engel", "angel", "heilig", "holy", "himmlisch", "divine", "paladin", "licht"], look: { blade: "long", bladeMaterial: "steel", hiltMaterial: "gold", grip: "metal", engraving: "runes", glow: "soft", guard: "wings", pommel: "gem", colors: { blade: "white", glow: "gold", gem: "sky", grip: "white" } } },
  { words: ["samurai", "japan", "japanisch", "katana", "ronin", "sakura", "kirsch"], look: { blade: "katana", bladeMaterial: "steel", hiltMaterial: "darksteel", grip: "cord", guard: "disc", pommel: "none", engraving: "waves", glow: "none", colors: { grip: "crimson" } } },
  { words: ["pirat", "pirate", "freibeuter", "seeräuber"], look: { blade: "sabre", bladeMaterial: "steel", hiltMaterial: "gold", grip: "leather", guard: "ornate", pommel: "round", engraving: "none", glow: "none", colors: { grip: "brown" } } },
  { words: ["wikinger", "viking", "barbar", "barbarian", "nord", "krieger", "warrior"], look: { blade: "broad", bladeMaterial: "steel", hiltMaterial: "bone", grip: "leather", guard: "cross", pommel: "disc", engraving: "runes", glow: "none", colors: { grip: "brown" } } },
  { words: ["ritter", "knight", "mittelalter", "medieval", "kreuzritter"], look: { blade: "long", bladeMaterial: "steel", hiltMaterial: "steel", grip: "leather", guard: "cross", pommel: "disc", engraving: "none", glow: "none", colors: {} } },
  { words: ["cyber", "neon", "futur", "future", "sci-fi", "scifi", "robot", "tech", "laser", "lichtschwert"], look: { blade: "cleaver", bladeMaterial: "energy", hiltMaterial: "darksteel", grip: "metal", engraving: "circuit", glow: "strong", guard: "none", pommel: "disc", colors: { blade: "cyan", glow: "magenta", gem: "magenta" } } },
  { words: ["galax", "weltall", "space", "kosmos", "cosmic", "sterne", "stars", "universum", "planet"], look: { blade: "leaf", bladeMaterial: "obsidian", hiltMaterial: "steel", engraving: "runes", glow: "soft", guard: "crescent", pommel: "gem", colors: { blade: "navy", glow: "violet", gem: "pink" } } },
  { words: ["mond", "moon", "lunar", "nacht", "night", "🌙"], look: { blade: "sabre", bladeMaterial: "steel", hiltMaterial: "steel", engraving: "runes", glow: "soft", guard: "crescent", pommel: "gem", colors: { blade: "silver", glow: "sky", gem: "navy" } } },
  { words: ["smaragd", "emerald"], look: { bladeMaterial: "crystal", hiltMaterial: "gold", guard: "ornate", pommel: "gem", glow: "soft", colors: { blade: "emerald", gem: "emerald", glow: "emerald" } } },
  { words: ["rubin", "ruby"], look: { bladeMaterial: "crystal", hiltMaterial: "gold", guard: "ornate", pommel: "gem", glow: "soft", colors: { blade: "red", gem: "red", glow: "red" } } },
  { words: ["saphir", "sapphire"], look: { bladeMaterial: "crystal", hiltMaterial: "steel", guard: "ornate", pommel: "gem", glow: "soft", colors: { blade: "blue", gem: "blue", glow: "sky" } } },
  { words: ["rost", "rust", "alt ", "old ", "kaputt", "broken", "verfallen"], look: { blade: "classic", bladeMaterial: "copper", hiltMaterial: "wood", grip: "cord", engraving: "cracks", glow: "none", guard: "cross", colors: { blade: "brown" } } },
  { words: ["knochen", "bone", "skelett", "skeleton", "tod", "death", "reaper", "💀", "☠"], look: { blade: "serrated", bladeMaterial: "bone", hiltMaterial: "bone", grip: "cord", engraving: "cracks", glow: "soft", guard: "spiked", pommel: "claw", colors: { glow: "cyan", grip: "black" } } },
  { words: ["süß", "suess", "cute", "kawaii", "niedlich", "candy", "süßigkeit", "rosa", "pink", "einhorn", "unicorn"], look: { blade: "leaf", bladeMaterial: "crystal", hiltMaterial: "gold", grip: "cord", engraving: "stripes", glow: "soft", guard: "wings", pommel: "gem", colors: { blade: "pink", glow: "pink", gem: "violet", grip: "white" } } },
  { words: ["steampunk", "zahnrad", "dampf", "kupfer"], look: { blade: "falchion", bladeMaterial: "copper", hiltMaterial: "copper", grip: "leather", engraving: "circuit", glow: "none", guard: "disc", pommel: "ring", colors: {} } },
  { words: ["wüste", "desert", "sand", "pharao", "pharaoh", "ägypt", "arab"], look: { blade: "scimitar", bladeMaterial: "steel", hiltMaterial: "gold", grip: "cord", engraving: "waves", glow: "none", guard: "crescent", pommel: "gem", colors: { gem: "teal", grip: "orange" } } },
  { words: ["halloween", "kürbis", "pumpkin", "gruselig", "spooky", "horror", "🎃"], look: { blade: "serrated", bladeMaterial: "darksteel", hiltMaterial: "bone", engraving: "flames", glow: "soft", guard: "spiked", pommel: "claw", colors: { edge: "orange", glow: "orange", gem: "orange" } } },
  { words: ["weihnacht", "christmas", "xmas", "zuckerstange", "candy cane", "🎄"], look: { blade: "classic", bladeMaterial: "steel", hiltMaterial: "gold", engraving: "stripes", glow: "soft", guard: "curved", pommel: "gem", colors: { blade: "white", edge: "red", glow: "red", gem: "green", grip: "green" } } },
  { words: ["deep dark", "sculk", "warden", "tiefe dunkel"], look: { blade: "leaf", bladeMaterial: "obsidian", hiltMaterial: "darksteel", engraving: "circuit", glow: "strong", guard: "spiked", pommel: "claw", colors: { blade: "navy", glow: "cyan", gem: "teal" } } },
  { words: ["creeper", "explosion", "tnt", "boom"], look: { blade: "broad", bladeMaterial: "stone", hiltMaterial: "darksteel", engraving: "cracks", glow: "soft", guard: "cross", colors: { blade: "green", glow: "lime" } } },
  { words: ["wind", "luft", "air", "sturm", "himmel", "sky", "wolke", "cloud"], look: { blade: "leaf", bladeMaterial: "steel", hiltMaterial: "steel", engraving: "waves", glow: "soft", guard: "wings", pommel: "gem", colors: { blade: "white", glow: "sky", gem: "sky" } } },
  { words: ["erde", "earth", "stein", "fels", "rock", "berg", "golem"], look: { blade: "broad", bladeMaterial: "stone", hiltMaterial: "wood", grip: "cord", engraving: "cracks", glow: "none", guard: "cross", colors: { edge: "gray" } } },
  { words: ["hexe", "witch", "zauber", "magie", "magic", "magier", "wizard", "mystisch", "mystic", "arcane"], look: { blade: "flame", bladeMaterial: "steel", hiltMaterial: "gold", engraving: "runes", glow: "soft", guard: "crescent", pommel: "gem", colors: { blade: "purple", glow: "violet", gem: "magenta" } } },
  { words: ["regenbogen", "rainbow", "bunt", "colorful", "farbenfroh", "lgbt", "pride"], look: { blade: "leaf", bladeMaterial: "crystal", hiltMaterial: "gold", engraving: "stripes", glow: "soft", guard: "wings", pommel: "gem", colors: { blade: "violet", edge: "cyan", glow: "pink", gem: "yellow" } } },
  { words: ["karambit", "kerambit", "karam", "karasm", "krallenmesser"], look: { blade: "karambit", length: "short", bladeMaterial: "steel", hiltMaterial: "darksteel", grip: "cord", guard: "none", pommel: "ring", engraving: "none", glow: "none", colors: {} } },
  { words: ["minimal", "schlicht", "einfach", "simple", "clean", "elegant"], look: { blade: "long", bladeMaterial: "steel", hiltMaterial: "steel", grip: "leather", engraving: "none", glow: "none", guard: "cross", pommel: "disc", colors: { grip: "black" } } },
];

export function themeLook(text: string): Look | null {
  const t = " " + text.toLowerCase() + " ";
  const hit = THEMES.find(({ words }) => words.some((w) => (/^[a-zäöüß]/.test(w) ? starts(t, w) : t.includes(w))));
  return hit ? hit.look : null;
}
export function applyLook(spec: SwordSpec, look: Look): SwordSpec {
  const { colors, ...rest } = look;
  return normalizeSword({ ...spec, ...rest, colors: { ...(colors ?? {}) } }, spec);
}

export const swordItemId = (m: Item) => `minecraft:${m === "wood" ? "wooden" : m === "gold" ? "golden" : m}_sword`;
export const itemName = (m: Item) => `${m === "wood" ? "wooden" : m === "gold" ? "golden" : m}_sword`;
