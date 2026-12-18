// Training data for the design AI's tool kit (weapons & tools with the fake hand).
// Writes chat-format JSONL in exactly the format the launcher sends (src-tauri/src/ai.rs design()):
//   system = ai/design/system.txt + ai/design/tool-rules.txt
//   user   = "CURRENT: <forAi(spec)>\nREQUEST: <text>"
//   assistant = the complete new design as JSON (same field order as ai/design/tool.schema.json)
// Labels come from a target design that is chosen first; the request text is then written to fit
// it (German and English, short, sloppy, slang, typos, emojis), so the model learns to turn vague
// words into a complete, good-looking design. Training itself runs on the user's PC (LoRA).
//
//   npx tsx ai-lab/tool-design/gen_tool_data.ts [outDir] [count]
import { mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { join } from "node:path";
import { COLOR_NAMES, ColorName } from "../../apps/launcher/src/studio/colors";
import { forAi } from "../../apps/launcher/src/studio/design";
import {
  defaultTool, DETAILS, FINISHES, INSPECTS, MODELS, normalizeTool, SLOTS, Slot, SWINGS, ToolSpec, TOOL_THEMES, WEARS, withModel,
} from "../../apps/launcher/src/studio/toolSpec";

const ROOT = join(import.meta.dirname, "..", "..");
const SYSTEM = readFileSync(join(ROOT, "apps/launcher/src-tauri/ai/design/system.txt"), "utf8").trim();
const RULES = readFileSync(join(ROOT, "apps/launcher/src-tauri/ai/design/tool-rules.txt"), "utf8").trim();
const out = process.argv[2] ?? join(ROOT, "ai-lab/tool-design/out");
const COUNT = Number(process.argv[3] ?? 6000);

// ---------- deterministic random ----------
let seed = 20261205;
const rnd = () => ((seed = (seed * 1664525 + 1013904223) >>> 0) / 2 ** 32);
const pick = <T,>(a: readonly T[]): T => a[Math.floor(rnd() * a.length)];
const chance = (p: number) => rnd() < p;

// ---------- words ----------
const DE_COLOR: Record<ColorName, string[]> = {
  red: ["rot", "rote", "knallrot"], crimson: ["dunkelrot", "blutrot", "weinrot"], orange: ["orange", "orangene"], gold: ["gold", "goldene", "golden"],
  yellow: ["gelb", "gelbe"], lime: ["hellgrün", "neongrün", "limette"], green: ["grün", "grüne"], emerald: ["smaragd", "smaragdgrün"],
  teal: ["türkis", "petrol"], cyan: ["cyan", "aqua"], sky: ["hellblau", "eisblau", "babyblau"], blue: ["blau", "blaue"], navy: ["dunkelblau", "marineblau"],
  purple: ["lila", "purpur"], violet: ["violett", "flieder"], pink: ["pink", "rosa"], magenta: ["magenta", "neonpink"], white: ["weiß", "weiss", "weiße"],
  silver: ["silber", "chrom", "silberne"], gray: ["grau", "graue"], black: ["schwarz", "schwarze"], brown: ["braun", "braune"], bronze: ["bronze"], copper: ["kupfer", "kupferfarben"],
};
const EN_COLOR = (c: ColorName) => (c === "sky" ? pick(["light blue", "baby blue"]) : c === "navy" ? "navy" : c === "crimson" ? pick(["crimson", "blood red"]) : c);
const MODEL_WORDS: Record<string, [string[], string[]]> = {
  knife: [["messer", "kampfmesser", "taktisches messer", "bowie", "jagdmesser"], ["knife", "combat knife", "bowie", "hunting knife"]],
  karambit: [["karambit", "kerambit", "karambit messer", "krallenmesser", "karambi"], ["karambit", "claw knife", "kerambit"]],
  butterfly: [["butterfly", "butterfly messer", "balisong", "butterflie", "bali"], ["butterfly knife", "balisong", "butterfly"]],
  katana: [["katana", "samurai schwert", "katanna"], ["katana", "samurai sword"]],
  sword: [["schwert", "langschwert", "ritterschwert", "schwerd"], ["sword", "longsword", "knight sword"]],
  dagger: [["dolch", "stilett", "dolchmesser"], ["dagger", "stiletto"]],
  machete: [["machete", "buschmesser", "machette"], ["machete"]],
  classic: [["spitzhacke", "picke", "spitzhake", "pickaxe"], ["pickaxe", "pick"]],
  warpick: [["kriegspicke", "kriegs pickaxe", "rabenschnabel"], ["war pick", "warpick"]],
  crystal: [["kristall pickaxe", "doppelpicke", "kristallpicke"], ["crystal pickaxe", "double pick"]],
  bearded: [["axt", "wikingeraxt", "bartaxt", "axe"], ["axe", "viking axe", "bearded axe"]],
  double: [["doppelaxt", "zweischneidige axt"], ["double axe", "double bit axe"]],
  tomahawk: [["tomahawk", "beil", "wurfbeil"], ["tomahawk", "hatchet"]],
  spade: [["schaufel", "spaten", "shovel"], ["shovel", "spade"]],
  trench: [["klappspaten", "grabenspaten", "militär schaufel"], ["trench shovel", "military shovel"]],
  flanged: [["streitkolben", "mace", "keule"], ["mace", "flanged mace"]],
  morningstar: [["morgenstern", "stachelkeule", "stachel mace"], ["morning star", "spiked mace"]],
  hammer: [["kriegshammer", "hammer", "thor hammer"], ["war hammer", "hammer"]],
  leaf: [["speer", "spear", "spieß"], ["spear"]],
  winged: [["flügelspeer", "lanze"], ["winged spear", "lance"]],
  trident: [["dreizack", "trident", "poseidon gabel"], ["trident"]],
  recurve: [["bogen", "recurve bogen", "pfeilbogen"], ["bow", "recurve bow"]],
  longbow: [["langbogen", "robin hood bogen"], ["longbow"]],
  compound: [["compoundbogen", "sportbogen", "compound"], ["compound bow"]],
};
const FINISH_WORDS: Record<string, [string[], string[]]> = {
  solid: [["einfarbig", "uni", "schlicht", "clean"], ["solid", "plain", "clean"]],
  fade: [["fade", "verlauf", "fade style", "faded"], ["fade", "faded"]],
  gradient: [["farbverlauf", "gradient", "übergang"], ["gradient"]],
  rainbow: [["regenbogen", "anodisiert", "öl optik", "schillernd", "chroma"], ["rainbow", "anodized", "oil slick", "chroma"]],
  damascus: [["damast", "damaststahl", "damascus"], ["damascus", "damascus steel"]],
  marble: [["marmor", "marmoriert", "marble"], ["marble", "marbled"]],
  tiger: [["tigerstreifen", "tiger", "tiger muster"], ["tiger stripes", "tiger"]],
  carbon: [["carbon", "kohlefaser", "karbon"], ["carbon", "carbon fiber"]],
  camo: [["camo", "tarnmuster", "tarnfarbe"], ["camo", "camouflage"]],
  galaxy: [["galaxy", "galaxie", "weltall muster", "sterne drauf"], ["galaxy", "space pattern", "stars"]],
  stonewash: [["stonewash", "abgenutzt", "used look", "verwittert"], ["stonewash", "worn", "battle worn"]],
  lines: [["neon linien", "linien", "streifen", "circuit"], ["neon lines", "lines", "circuit lines"]],
};
const SHINE_WORDS: Record<string, [string[], string[]]> = {
  matte: [["matt", "ganz matt", "ohne glanz"], ["matte", "no shine"]], satin: [["seidenmatt", "leicht glänzend"], ["satin"]],
  polished: [["glänzend", "poliert", "shiny"], ["shiny", "polished", "glossy"]], mirror: [["spiegelglanz", "chrom glanz", "wie ein spiegel"], ["mirror", "chrome shine"]],
};
// the first-person arm is always the normal Minecraft arm with the player skin: only on or off
const HAND_STYLES = ["glove", "off"] as const;
const HAND_WORDS: Record<string, [string[], string[]]> = {
  glove: [["mit hand", "mit arm", "hand wieder an", "arm zeigen"], ["with hand", "show the arm", "hand on"]],
  off: [["ohne hand", "keine hand", "ohne arm"], ["no hand", "hide the hand", "no arm"]],
};
const EDGE_WORDS: Record<string, [string[], string[]]> = {
  serrated: [["gezahnt", "mit sägezahn", "sägezahn klinge", "wellenschliff", "mit zacken"], ["serrated", "saw teeth", "serrated edge"]],
  plain: [["glatte schneide", "ohne sägezahn", "ohne zacken"], ["plain edge", "no serration"]],
};
const WEAR_WORDS: Record<string, [string[], string[]]> = {
  new: [["fabrikneu", "wie neu", "nagelneu", "keine kratzer"], ["factory new", "brand new", "no scratches"]],
  used: [["gebraucht", "mit kratzern", "leicht abgenutzt", "benutzt"], ["used", "scratched", "slightly worn"]],
  battle: [["kampfspuren", "stark zerkratzt", "mit scharten", "kriegsnarben", "kaputt gekämpft"], ["battle worn", "battle scarred", "heavily scratched"]],
};
const DETAIL_WORDS: Record<string, [string[], string[]]> = {
  none: [["keine details", "ohne gravur"], ["no details", "no engraving"]],
  fuller: [["hohlkehle", "blutrinne", "mit rille"], ["fuller", "blood groove"]],
  engraved: [["graviert", "mit gravur", "verziert", "ornamente", "filigran"], ["engraved", "ornaments", "filigree"]],
  runes: [["runen", "magische runen", "zauber zeichen", "mit runen drauf"], ["runes", "magic runes", "arcane runes"]],
};
const SWING_WORDS: Record<string, [string[], string[]]> = {
  stab: [["zustechen", "beim schlagen stechen", "stich animation"], ["stab swing", "stabbing swing"]],
  slash: [["schlitzen", "schwung animation", "aufschlitzen", "hieb animation"], ["slash swing", "slashing"]],
  hook: [["haken swing", "reißen beim schlagen", "aufreißen"], ["hook swing", "ripping swing"]],
  flip: [["dreh beim schlagen", "spin swing", "dreht sich beim schlagen"], ["spin swing", "spinning cut"]],
  chop: [["hacken animation", "draufhauen", "schmettern"], ["chop swing", "smash swing"]],
  thrust: [["stoß animation", "lanzenstoß", "nach vorne stoßen"], ["thrust swing", "lunge"]],
  vanilla: [["normaler swing", "minecraft swing", "standard swing"], ["vanilla swing", "normal minecraft swing"]],
};
const INSPECT_WORDS: Record<string, [string[], string[]]> = {
  fingerspin: [["mit dem finger drehen", "fingerspin", "um den finger drehen", "am finger drehen"], ["finger spin", "spin it on my finger"]],
  flip: [["hochwerfen und fangen", "inspect flip", "werfen und fangen"], ["toss and catch", "flip inspect"]],
  spin: [["einmal drehen beim inspect", "inspect spin", "rundum drehen"], ["inspect spin", "spin once"]],
  show: [["anschauen animation", "präsentieren", "show off"], ["show off inspect", "lift and show"]],
  none: [["kein inspect", "inspect aus", "ohne inspect"], ["no inspect", "inspect off"]],
};
const SLANG_DE = ["", "", "", "bitte", "mach mal", "ich will", "gib mir", "bau mir", "hätte gern", "yo", "bro", "digga", "so ein", "krasses", "richtig fettes", "ultra"];
const SLANG_EN = ["", "", "", "pls", "make me", "i want", "give me", "build", "yo", "bro", "a sick", "an insane"];
const EMOJI = ["", "", "", "", "🔥", "💀", "😈", "❄", "⚡", "✨", "👑", "🌊"];

function typo(w: string) {
  if (w.length < 5 || !chance(0.18)) return w;
  const i = 1 + Math.floor(rnd() * (w.length - 2));
  const k = Math.floor(rnd() * 3);
  if (k === 0) return w.slice(0, i) + w.slice(i + 1);
  if (k === 1) return w.slice(0, i) + w[i + 1] + w[i] + w.slice(i + 2);
  return w.slice(0, i) + w[i] + w.slice(i);
}
const sloppy = (t: string, de: boolean) => {
  let s = t.split(" ").map(typo).join(" ");
  if (de && chance(0.25)) s = s.replace(/ä/g, "ae").replace(/ö/g, "oe").replace(/ü/g, "ue").replace(/ß/g, "ss");
  if (chance(0.15)) s = s.toUpperCase();
  return s.replace(/\s+/g, " ").trim();
};
const W = (m: Record<string, [string[], string[]]>, k: string, de: boolean) => pick(m[k][de ? 0 : 1]);
const color = (c: ColorName, de: boolean) => (de ? pick(DE_COLOR[c]) : EN_COLOR(c));

// ---------- names ----------
const NAME_A = { de: ["Nacht", "Frost", "Glut", "Schatten", "Sturm", "Neon", "Blut", "Stern", "Gift", "Kristall", "Donner", "Asche", "Licht", "Void", "Drachen"], en: ["Night", "Frost", "Ember", "Shadow", "Storm", "Neon", "Blood", "Star", "Venom", "Crystal", "Thunder", "Ash", "Light", "Void", "Dragon"] };
const NAME_B = { de: ["kralle", "biss", "zahn", "klinge", "splitter", "fang", "flamme", "dorn", "schwinge", "hauer"], en: ["claw", "bite", "fang", "edge", "shard", "strike", "flame", "thorn", "wing", "breaker"] };
const name = (de: boolean) => { const a = pick(de ? NAME_A.de : NAME_A.en), b = pick(de ? NAME_B.de : NAME_B.en); return (de ? a + b : a + " " + b[0].toUpperCase() + b.slice(1)).slice(0, 24); };

// ---------- vague theme words beyond the keyword list (the AI's real job) ----------
const THEME_TALK: { de: string[]; en: string[]; theme: string }[] = [
  { de: ["feuer", "brennend", "heiß wie lava", "flammen style", "🔥🔥"], en: ["fire", "burning", "on fire", "flames"], theme: "feuer" },
  { de: ["eiskalt", "frostig", "aus eis", "winter vibes", "❄"], en: ["ice cold", "frosty", "frozen", "winter vibes"], theme: "eis" },
  { de: ["giftig", "toxisch", "radioaktiv", "säure grün"], en: ["toxic", "poison", "radioactive", "acid"], theme: "gift" },
  { de: ["höllisch", "teuflisch", "aus der hölle", "dämonisch", "😈"], en: ["demonic", "from hell", "evil", "😈"], theme: "dämon" },
  { de: ["royal", "wie ein könig", "luxus", "edel", "👑"], en: ["royal", "kingly", "luxury", "👑"], theme: "könig" },
  { de: ["weltall", "kosmisch", "wie die galaxie", "sterne"], en: ["cosmic", "space", "galaxy vibes"], theme: "galax" },
  { de: ["ninja", "stealth", "unauffällig dunkel", "komplett schwarz"], en: ["stealth", "ninja", "all black"], theme: "schatten" },
  { de: ["cyber", "futuristisch", "neon tech", "sci fi"], en: ["cyber", "futuristic", "sci fi", "neon tech"], theme: "cyber" },
  { de: ["ozean", "wie das meer", "wasser style", "🌊"], en: ["ocean", "sea", "water style"], theme: "ozean" },
  { de: ["blitz", "gewitter", "donner", "⚡"], en: ["lightning", "thunder", "storm"], theme: "blitz" },
  { de: ["vampir", "blutig", "dracula"], en: ["vampire", "bloody", "dracula"], theme: "vampir" },
  { de: ["engel", "heilig", "himmlisch"], en: ["angel", "holy", "divine"], theme: "engel" },
  { de: ["geist", "geisterhaft", "spuk"], en: ["ghost", "ghostly", "spooky ghost"], theme: "geist" },
  { de: ["drache", "drachen style", "🐉"], en: ["dragon", "dragon style"], theme: "drache" },
  { de: ["army", "militär", "soldaten style"], en: ["army", "military", "soldier"], theme: "army" },
  { de: ["süß", "cute", "kawaii", "sakura"], en: ["cute", "kawaii", "sakura"], theme: "süß" },
  { de: ["regenbogen", "bunt", "alle farben"], en: ["rainbow", "colorful", "all colors"], theme: "regenbogen" },
  { de: ["rostig", "alt und kaputt", "verrostet"], en: ["rusty", "old and broken"], theme: "rost" },
  { de: ["halloween", "gruselig", "kürbis 🎃"], en: ["halloween", "spooky", "pumpkin"], theme: "halloween" },
  { de: ["lava", "magma", "vulkan"], en: ["lava", "magma", "volcano"], theme: "lava" },
];
const themeLook = (key: string) => TOOL_THEMES.find((t) => t.words.some((w) => w === key || w.startsWith(key)))!.look;

function randomSpec(slot?: Slot): ToolSpec {
  const s = slot ?? pick(SLOTS);
  const m = pick(MODELS[s]);
  const base = defaultTool(s, m);
  const colors: ToolSpec["colors"] = {};
  if (chance(0.8)) colors.main = pick(COLOR_NAMES);
  if (chance(0.5)) colors.second = pick(COLOR_NAMES);
  if (chance(0.35)) colors.handle = pick(COLOR_NAMES);
  if (chance(0.25)) colors.glove = pick(["black", "white", "gray", "red", "navy", "brown", "green"] as ColorName[]);
  const blade = s === "blade";
  return normalizeTool({
    ...base, finish: pick(FINISHES), shine: pick(["matte", "satin", "polished", "mirror"]), glow: pick(["none", "none", "soft", "strong"]), hand: chance(0.88) ? "glove" : "off",
    edge: blade && chance(0.25) ? "serrated" : "plain", wear: chance(0.65) ? "new" : pick(WEARS), detail: chance(0.5) ? base.detail : pick(DETAILS),
    swing: chance(0.75) ? "auto" : pick(SWINGS), inspect: chance(0.75) ? "auto" : pick(INSPECTS), colors, name: name(chance(0.7)),
  }, base);
}

type Example = { current: ToolSpec; text: string; target: ToolSpec };

/** A fresh design from a mix of model words, finish, colors, shine, glow, hand and theme talk. */
function freshExample(): Example {
  const de = chance(0.72);
  const current = randomSpec();
  // usually stay in the current slot; sometimes name another tool
  const otherTool = chance(0.35);
  const slot = otherTool ? pick(SLOTS) : current.slot;
  const model = otherTool ? pick(MODELS[slot]) : chance(0.5) ? current.model : pick(MODELS[slot]);
  let target = withModel(defaultTool(slot, model), slot, model);
  target = { ...target, hand: current.hand, skin: current.skin };
  // animations are settings of the weapon: a new paint job on the same model keeps them
  if (model === current.model) target = { ...target, swing: current.swing, inspect: current.inspect };
  const words: string[] = [];
  const mentionModel = otherTool || model !== current.model || chance(0.4);
  if (mentionModel) words.push(W(MODEL_WORDS, model, de));
  const useTheme = chance(0.45);
  if (useTheme) {
    const th = pick(THEME_TALK);
    const look = themeLook(th.theme);
    const { colors, ...rest } = look;
    target = normalizeTool({ ...target, ...rest, colors: { ...(colors ?? {}) } }, target);
    words.push(pick(de ? th.de : th.en));
  }
  if (!useTheme || chance(0.4)) {
    const f = pick(FINISHES);
    target = { ...target, finish: f };
    const c1 = pick(COLOR_NAMES), c2 = pick(COLOR_NAMES.filter((c) => c !== c1));
    const two = f === "fade" || f === "gradient" || (f !== "solid" && chance(0.4));
    target = { ...target, colors: { ...target.colors, main: c1, ...(two ? { second: c2 } : {}) } };
    words.push(two ? (de ? `${W(FINISH_WORDS, f, de)} ${color(c1, de)} ${pick(["zu", "nach", "und"])} ${color(c2, de)}` : `${W(FINISH_WORDS, f, de)} ${color(c1, de)} ${pick(["to", "and"])} ${color(c2, de)}`) : `${color(c1, de)} ${W(FINISH_WORDS, f, de)}`);
  }
  if (chance(0.3)) { const sh = pick(["matte", "satin", "polished", "mirror"] as const); target = { ...target, shine: sh }; words.push(W(SHINE_WORDS, sh, de)); }
  if (chance(0.3)) { const g = pick(["soft", "strong"] as const); const gc = pick(COLOR_NAMES); target = { ...target, glow: g, colors: { ...target.colors, glow: gc } }; words.push(de ? `${g === "strong" ? "stark " : ""}leuchtend ${color(gc, de)}` : `${g === "strong" ? "strong " : ""}${EN_COLOR(gc)} glow`); }
  if (chance(0.15)) { const h = pick(HAND_STYLES); target = { ...target, hand: h }; words.push(W(HAND_WORDS, h, de)); }
  if (chance(0.12)) { const hc = pick(COLOR_NAMES); target = { ...target, colors: { ...target.colors, handle: hc } }; words.push(de ? `griff ${color(hc, de)}` : `${EN_COLOR(hc)} handle`); }
  if (chance(0.1)) { target = { ...target, idle: "breathe" }; words.push(de ? "soll leicht schweben" : "floating"); }
  if (chance(0.1)) { target = { ...target, idle: "pulse", glow: target.glow === "none" ? "soft" : target.glow }; words.push(de ? "pulsierend" : "pulsing"); }
  if (chance(0.08) && slot === "blade") { target = { ...target, pose: "flipped" }; words.push(de ? "rückwärts halten" : "reverse grip"); }
  if (chance(0.14) && slot === "blade") { target = { ...target, edge: "serrated" }; words.push(W(EDGE_WORDS, "serrated", de)); }
  if (chance(0.14)) { const w = pick(["used", "battle", "battle"] as const); target = { ...target, wear: w }; words.push(W(WEAR_WORDS, w, de)); }
  if (chance(0.14)) { const d = pick(["fuller", "engraved", "runes", "runes"] as const); target = { ...target, detail: d }; words.push(W(DETAIL_WORDS, d, de)); }
  if (chance(0.1)) { const sw = pick(["stab", "slash", "hook", "flip", "chop", "thrust", "vanilla"] as const); target = { ...target, swing: sw }; words.push(W(SWING_WORDS, sw, de)); }
  if (chance(0.1)) { const ins = model === "karambit" && chance(0.5) ? "fingerspin" : pick(["fingerspin", "flip", "spin", "show", "none"] as const); target = { ...target, inspect: ins }; words.push(W(INSPECT_WORDS, ins, de)); }
  if (!words.length) words.push(W(MODEL_WORDS, model, de));
  const lead = pick(de ? SLANG_DE : SLANG_EN);
  const text = sloppy([lead, ...words.sort(() => rnd() - 0.5), pick(EMOJI)].join(" "), de);
  target = { ...target, name: name(de) };
  return { current, text, target };
}

/** A small change that keeps everything else, including the name. */
function editExample(): Example {
  const de = chance(0.72);
  const current = randomSpec();
  let target = { ...current, colors: { ...current.colors } };
  const k = Math.floor(rnd() * 15);
  let text = "";
  const c = pick(COLOR_NAMES);
  switch (k) {
    case 0: target.colors.handle = c; text = de ? pick([`griff ${color(c, de)}`, `mach den griff ${color(c, de)}`, `${color(c, de)}er griff`]) : `${EN_COLOR(c)} handle`; break;
    case 1: target.colors.main = c; text = de ? pick([`klinge ${color(c, de)}`, `mach es ${color(c, de)}`, `lieber ${color(c, de)}`]) : pick([`make it ${EN_COLOR(c)}`, `${EN_COLOR(c)} blade`]); break;
    case 2: target.glow = current.glow === "none" ? "soft" : current.glow === "soft" ? "strong" : "strong"; text = de ? pick(["mehr leuchten", "soll leuchten", "heller leuchten"]) : pick(["more glow", "make it glow"]); break;
    case 3: target.glow = "none"; text = de ? pick(["kein leuchten", "ohne glow", "leuchten aus"]) : pick(["no glow", "turn off the glow"]); break;
    case 4: target.pose = current.pose === "flipped" ? "normal" : "flipped"; text = de ? (target.pose === "flipped" ? pick(["rückwärts halten", "andersrum halten", "reverse grip"]) : pick(["normal halten", "wieder normal rum"])) : target.pose === "flipped" ? "reverse grip" : "hold it normally"; break;
    case 5: { const h = pick(HAND_STYLES.filter((x) => x !== current.hand)); target.hand = h; text = W(HAND_WORDS, h, de); break; }
    case 6: target.colors.accent = c; text = de ? pick([`beschläge ${color(c, de)}`, `parierstange ${color(c, de)}`, `akzente ${color(c, de)}`]) : `${EN_COLOR(c)} accents`; break;
    case 7: { const sh = pick(["matte", "satin", "polished", "mirror"].filter((x) => x !== current.shine)) as ToolSpec["shine"]; target.shine = sh; text = W(SHINE_WORDS, sh, de); break; }
    case 8: target.size = current.size === "large" ? "normal" : "large"; text = de ? (target.size === "large" ? pick(["größer", "bisschen größer", "riesig"]) : "wieder normal groß") : target.size === "large" ? "bigger" : "normal size"; break;
    case 10: target.edge = current.edge === "serrated" ? "plain" : "serrated"; text = W(EDGE_WORDS, target.edge, de); break;
    case 11: { const w = pick(WEARS.filter((x) => x !== current.wear)); target.wear = w; text = W(WEAR_WORDS, w, de); break; }
    case 12: { const d = pick(DETAILS.filter((x) => x !== current.detail)); target.detail = d; text = W(DETAIL_WORDS, d, de); break; }
    case 13: { const sw = pick(SWINGS.filter((x) => x !== current.swing && x !== "auto")); target.swing = sw; text = W(SWING_WORDS, sw, de); break; }
    case 14: { const ins = pick(INSPECTS.filter((x) => x !== current.inspect && x !== "auto")); target.inspect = ins; text = W(INSPECT_WORDS, ins, de); break; }
    default: target.idle = current.idle === "breathe" ? "none" : "breathe"; text = de ? (target.idle === "breathe" ? pick(["soll schweben", "leicht bewegen"]) : "keine animation") : target.idle === "breathe" ? "make it float" : "no animation"; break;
  }
  return { current, text: sloppy(text, de), target: normalizeTool(target, current) };
}

/** "random", "überrasch mich": any good-looking design of the current slot. */
function surpriseExample(): Example {
  const de = chance(0.7);
  const current = randomSpec();
  const target = randomSpec(current.slot);
  return { current, text: sloppy(pick(de ? ["mach was", "überrasch mich", "random", "irgendwas cooles", "was geiles"] : ["surprise me", "random", "something cool"]), de), target: { ...target, hand: current.hand, skin: current.skin, swing: "auto", inspect: "auto" } };
}

function line(e: Example) {
  return JSON.stringify({
    messages: [
      { role: "system", content: `${SYSTEM}\n${RULES}` },
      { role: "user", content: `CURRENT: ${JSON.stringify(forAi(e.current))}\nREQUEST: ${e.text}` },
      { role: "assistant", content: JSON.stringify(forAi(e.target)) },
    ],
  });
}

mkdirSync(out, { recursive: true });
const make = (n: number) => Array.from({ length: n }, () => { const r = rnd(); return r < 0.6 ? freshExample() : r < 0.92 ? editExample() : surpriseExample(); });
const train = make(COUNT), evalSet = make(Math.max(100, Math.round(COUNT / 20)));
writeFileSync(join(out, "train.jsonl"), train.map(line).join("\n") + "\n");
writeFileSync(join(out, "eval.jsonl"), evalSet.map(line).join("\n") + "\n");
console.log(`wrote ${train.length} train / ${evalSet.length} eval examples to ${out}`);
