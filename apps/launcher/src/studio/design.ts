// Glue between the chat, the AI and the generators. The AI's answer is the design (its "reply" is
// what the chat says); summary() describes the result in plain words underneath.
import { applyLook, applyRequest, COLOR_SLOTS, defaultSword, ITEM_LABEL, normalizeSword, readSwordRequest, SwordSpec, themeLook } from "./swordSpec";
import { applySkyRequest, defaultSky, normalizeSky, readSkyRequest, SkySpec, Mood } from "./sky";
import { PATTERN_LABEL } from "./skyPattern";
import { COLORS, ColorName } from "./colors";
import { fixTypos } from "./typos";
import {
  ALL_MODELS, applyToolLook, applyToolRequest, defaultTool, FINISH_LABEL, HAND_LABEL, MODEL_LABEL, MODELS, normalizeTool, readToolRequest, RETIRED_MODELS,
  slotOfModel, TOOL_COLOR_SLOTS, ToolSpec, toolThemeLook, withModel,
} from "./toolSpec";
import { freeSummary } from "./freeModel";
export { fixTypos };

export type Spec = SwordSpec | SkySpec | ToolSpec;
export type Kind = Spec["kind"];

const COLOR_DE: Record<ColorName, string> = {
  red: "rot", crimson: "dunkelrot", orange: "orange", gold: "gold", yellow: "gelb", lime: "hellgrün", green: "grün",
  emerald: "smaragdgrün", teal: "türkis", cyan: "cyan", sky: "hellblau", blue: "blau", navy: "dunkelblau",
  purple: "lila", violet: "violett", pink: "rosa", magenta: "magenta", white: "weiß", silver: "silber", gray: "grau",
  black: "schwarz", brown: "braun", bronze: "bronze", copper: "kupfer",
};
const cn = (c: ColorName | `#${string}`, de: boolean) => { const n = c.startsWith("#") ? nearest(c) : (c as ColorName); return de ? COLOR_DE[n] : n; };
/** Exact AI color → the closest color name for the chat text. */
function nearest(hex: string): ColorName {
  const rgb = (h: string) => [1, 3, 5].map((i) => parseInt(h.slice(i, i + 2), 16));
  const [r, g, b] = rgb(hex);
  let best: ColorName = "white", d = Infinity;
  for (const [n, h] of Object.entries(COLORS) as [ColorName, string][]) { const [R, G, B] = rgb(h); const e = 2 * (r - R) ** 2 + 4 * (g - G) ** 2 + 3 * (b - B) ** 2; if (e < d) { d = e; best = n; } }
  return best;
}

/** Spec → the exact JSON shape the AI was trained on ("default" for unset colors). */
export function forAi(s: Spec) {
  if (s.kind === "tool") {
    return {
      model: s.model, size: s.size, finish: s.finish, shine: s.shine, handle: s.handle, glow: s.glow, pose: s.pose, idle: s.idle, hand: s.hand, skin: s.skin,
      edge: s.edge, wear: s.wear, detail: s.detail, swing: s.swing, inspect: s.inspect, swingKeys: s.swingKeys ?? null, inspectKeys: s.inspectKeys ?? null,
      colors: Object.fromEntries(TOOL_COLOR_SLOTS.map((p) => [p, s.colors[p] ?? "default"])), name: s.name, free: s.free ?? null,
    };
  }
  if (s.kind === "sword") {
    return {
      blade: s.blade, length: s.length, width: s.width, bladeMaterial: s.bladeMaterial, hiltMaterial: s.hiltMaterial, guard: s.guard,
      grip: s.grip, pommel: s.pommel, engraving: s.engraving, glow: s.glow,
      colors: Object.fromEntries(COLOR_SLOTS.map((p) => [p, s.colors[p] ?? "default"])), name: s.name,
    };
  }
  return { mood: s.mood, tint: s.tint ?? "default", horizon: s.horizon ?? "default", aurora: s.aurora, auroraColors: s.auroraColors, stars: s.stars, milkyway: s.milkyway, sun: s.sun, moon: s.moon, clouds: s.clouds, planets: s.planets, nebula: s.nebula, meteors: s.meteors ?? "few", palette: s.palette ?? null, auroraRgb: s.auroraRgb ?? null, auroraFlow: s.auroraFlow ?? "up", objects: s.objects ?? null, layers: s.layers ?? null,
    ...(s.figure ? { figure: { size: s.figure.size, copies: s.figure.copies } } : {}), ...(s.photo ? { panorama: s.photo.name || "own picture" } : {}), name: s.name };
}

const SWORD_EDIT = /(länger|kürzer|dünner|breiter|dicker|mehr |weniger|kein|ohne|noch |ändern|ändere|andere|wechsel|statt|lieber|mach (es|ihn|das)|griff|parier|knauf|schneide|leucht|glow|farbe)/i;

const SKY_EDIT = /(mehr |weniger|kein|ohne|noch |statt|lieber|dazu|zusätzlich|auch |plus )/i;

/** AI answer + the user's words → new spec. Explicit words in the request always win over the model. */
const TOOL_EDIT = /(größer|kleiner|mehr |weniger|kein|ohne|noch |ändern|ändere|andere|wechsel|statt|lieber|mach (es|ihn|das)|griff|handschuh|hand |leucht|glow|farbe|glanz|matt|halten|animation|swing|inspect|kratzer|gravur|rune|schneide|zahn)/i;

function mergeTool(current: ToolSpec, aiRaw: unknown | null, text: string): ToolSpec {
  let s: ToolSpec;
  if (aiRaw) {
    // the AI's answer is the design: it may switch tool, colors, shape and animations freely
    const o = aiRaw as Record<string, unknown>;
    const c = ((o.colors ?? {}) as Record<string, string>);
    const aiModel = typeof o.model === "string" && ALL_MODELS.includes(o.model) && (!RETIRED_MODELS.includes(o.model) || o.model === current.model) ? o.model : current.model;
    // the user's own words win: "Butterfly Regenbogen" after a karambit must become a butterfly, even if the AI clung to the old one
    const req = readToolRequest(text, current);
    const model = req.model && req.model !== current.model && aiModel === current.model ? req.model : aiModel;
    const slot = slotOfModel(model) ?? current.slot;
    const base = model !== current.model ? withModel(current, slot, model as ToolSpec["model"]) : current;
    s = normalizeTool({ ...o, slot, model: base.model }, base);
    s = { ...s, colors: Object.fromEntries(Object.entries(s.colors).filter(([p]) => c[p] !== "default")) };
    // a finish the user named (rainbow, fade, damascus …) also wins over a stale answer
    if (req.finish && s.finish !== req.finish) s = applyToolRequest(s, { finish: req.finish });
    if (s.swing !== "custom") { const { swingKeys: _k, ...r } = s; s = r; }
    if (s.inspect !== "custom") { const { inspectKeys: _k, ...r } = s; s = r; }
  } else {
    // only for tests and old saved chats: the launcher no longer builds designs from keywords
    const req = readToolRequest(text, current);
    const look = toolThemeLook(text);
    const newModel = !!req.model && req.model !== current.model;
    if (look && (newModel || !TOOL_EDIT.test(text))) s = applyToolLook({ ...defaultTool(current.slot, current.model), hand: current.hand, skin: current.skin, name: current.name, swing: current.swing, inspect: current.inspect }, look);
    else s = current;
    s = applyToolRequest(s, req);
  }
  if (!s.name) s = { ...s, name: current.name };
  return s;
}

export function merge(current: Spec, aiRaw: unknown | null, typed: string): { spec: Spec; changed: boolean } {
  const text = fixTypos(typed);
  if (current.kind === "tool") {
    const s = mergeTool(current, aiRaw, text);
    return { spec: s, changed: JSON.stringify(s) !== JSON.stringify(current) };
  }
  if (current.kind === "sword") {
    const req = readSwordRequest(text);
    let s: SwordSpec;
    if (aiRaw) {
      const c = ((aiRaw as { colors?: Record<string, string> }).colors ?? {}) as Record<string, string>;
      s = normalizeSword({ ...(aiRaw as object), item: current.item, v: 2 }, current);
      // "default" from the AI means: the material's own color
      s = { ...s, colors: Object.fromEntries(Object.entries(s.colors).filter(([p]) => c[p] !== "default")) };
    } else {
      // without AI: a theme word gives a whole look, small edits keep the rest
      // a new blade type ("mach mir ein Karambit …") is a new sword even if the sentence also names parts
      const look = themeLook(text);
      const newBlade = !!req.blade && req.blade !== current.blade;
      s = look && (newBlade || !SWORD_EDIT.test(text)) ? applyLook(defaultSword(current.item), look) : current;
    }
    s = applyRequest(s, req);
    if (!s.name) s = { ...s, name: current.name };
    return { spec: s, changed: JSON.stringify(s) !== JSON.stringify(current) };
  }
  const req = readSkyRequest(text);
  // without AI: a new mood word starts a fresh sky, small edits keep the rest
  // with an AI answer, the answer is the sky; the word rules only run without AI (tests, old chats)
  if (aiRaw) return { spec: normalizeSky(aiRaw, current), changed: true };
  let s = req.mood && !SKY_EDIT.test(text) ? { ...defaultSky(), name: current.name } : current;
  s = applySkyRequest(s, req);
  return { spec: s, changed: JSON.stringify(s) !== JSON.stringify(current) };
}

const L = <T extends string>(m: Record<T, [string, string]>, k: T, de: boolean) => m[k][de ? 0 : 1];
const BLADE: Record<SwordSpec["blade"], [string, string]> = {
  classic: ["klassische Klinge", "classic blade"], long: ["Langschwert-Klinge", "longsword blade"], broad: ["breite Klinge", "broad blade"],
  katana: ["Katana", "katana"], sabre: ["Säbel", "sabre"], scimitar: ["Krummschwert", "scimitar"], rapier: ["Rapier", "rapier"],
  cleaver: ["Hackmesser-Klinge", "cleaver blade"], serrated: ["gezackte Klinge", "serrated blade"], leaf: ["Blattklinge", "leaf blade"],
  flame: ["gewellte Klinge", "wavy blade"], falchion: ["Falchion", "falchion"], dagger: ["Dolch", "dagger"], karambit: ["Karambit (Krallenmesser)", "karambit"],
};
const MAT: Record<SwordSpec["bladeMaterial"], [string, string]> = {
  steel: ["Stahl", "steel"], darksteel: ["dunklem Stahl", "dark steel"], gold: ["Gold", "gold"], copper: ["Kupfer", "copper"], diamond: ["Diamant", "diamond"],
  crystal: ["Kristall", "crystal"], obsidian: ["Obsidian", "obsidian"], netherite: ["Netherit", "netherite"], bone: ["Knochen", "bone"], wood: ["Holz", "wood"],
  stone: ["Stein", "stone"], ice: ["Eis", "ice"], lava: ["Lava", "lava"], energy: ["Energie", "energy"],
};
const GUARD: Record<SwordSpec["guard"], [string, string]> = {
  none: ["ohne Parierstange", "no guard"], cross: ["Kreuz-Parierstange", "cross guard"], curved: ["geschwungene Parierstange", "curved guard"],
  wings: ["Flügel-Parierstange", "winged guard"], disc: ["Stichblatt", "disc guard"], crescent: ["Halbmond-Parierstange", "crescent guard"],
  spiked: ["Stachel-Parierstange", "spiked guard"], ornate: ["verzierte Parierstange", "ornate guard"],
};
const ENGR: Record<SwordSpec["engraving"], [string, string]> = {
  none: ["", ""], runes: ["Runen", "runes"], flames: ["Flammen-Gravur", "flame engraving"], stripes: ["Streifen", "stripes"], damascus: ["Damast-Muster", "damascus pattern"],
  cracks: ["Risse", "cracks"], circuit: ["Schaltkreise", "circuits"], frost: ["Frost-Muster", "frost pattern"], waves: ["Wellen", "waves"],
};
const POMMEL: Record<SwordSpec["pommel"], [string, string]> = {
  none: ["", ""], round: ["", ""], gem: ["Edelstein im Knauf", "gem pommel"], spike: ["Stachel-Knauf", "spike pommel"], ring: ["Ring-Knauf", "ring pommel"], disc: ["Scheiben-Knauf", "disc pommel"], claw: ["Kralle mit Edelstein", "claw with gem"],
};
const SLOT: Record<string, [string, string]> = { blade: ["Klinge", "blade"], edge: ["Schneide", "edge"], guard: ["Parierstange", "guard"], grip: ["Griff", "grip"], gem: ["Edelstein", "gem"], glow: ["Leuchten", "glow"] };
const MOOD: Record<Mood, [string, string]> = {
  clear_day: ["klarer Tag", "clear day"], golden_hour: ["goldene Stunde", "golden hour"], sunset: ["Sonnenuntergang", "sunset"], twilight: ["Dämmerung", "twilight"],
  starry_night: ["Sternennacht", "starry night"], deep_space: ["Weltall", "deep space"], storm: ["Sturm", "storm"], pastel_dream: ["Pastell-Traum", "pastel dream"],
  alien: ["fremder Planet", "alien world"], desert_haze: ["Wüstendunst", "desert haze"], arctic: ["Arktis", "arctic"], toxic: ["giftig", "toxic"],
  inferno: ["Inferno", "inferno"], void: ["Leere", "void"], ocean: ["Ozean", "ocean"], sakura: ["Kirschblüte", "cherry blossom"],
  dawn: ["Morgenrot", "dawn"], cosmic: ["kosmische Nacht", "cosmic night"], blood_moon: ["Blutmond", "blood moon"], mint: ["Minze", "mint"],
  candy: ["Zuckerwatte", "candy"], noir: ["Schwarz-Weiß", "noir"], emerald_dusk: ["Smaragd-Nacht", "emerald dusk"], royal: ["Königlich (Lila-Gold)", "royal"],
};

const SHINE_L: Record<ToolSpec["shine"], [string, string]> = { matte: ["matt", "matte"], satin: ["seidenmatt", "satin"], polished: ["poliert", "polished"], mirror: ["Spiegelglanz", "mirror shine"] };
const HANDLE_L: Record<ToolSpec["handle"], [string, string]> = { rubber: ["Gummigriff", "rubber grip"], wrap: ["umwickelter Griff", "wrapped grip"], wood: ["Holzgriff", "wooden grip"], metal: ["Metallgriff", "metal grip"], carbon: ["Carbongriff", "carbon grip"], bone: ["Knochengriff", "bone grip"] };

export function summary(s: Spec, de: boolean): string {
  const t = (a: string, b: string) => (de ? a : b);
  if (s.kind === "tool") {
    if (s.free) return t("Eigenes 3D-Modell", "Own 3D model") + ` (${freeSummary(s.free, de)}, ${t("gehalten wie", "held like")} ${L(MODEL_LABEL, s.model, de)}).`;
    const parts = [L(MODEL_LABEL, s.model, de) + (s.size !== "normal" ? ` (${t(s.size === "small" ? "klein" : "groß", s.size)})` : "")];
    const cols = [s.colors.main, s.colors.second].filter(Boolean).map((c) => cn(c!, de));
    parts.push(L(FINISH_LABEL, s.finish, de) + (cols.length ? " " + cols.join(t(" → ", " → ")) : ""));
    parts.push(L(SHINE_L, s.shine, de));
    parts.push(L(HANDLE_L, s.handle, de) + (s.colors.handle ? " " + cn(s.colors.handle, de) : ""));
    if (s.glow !== "none") parts.push((s.glow === "strong" ? t("stark leuchtend", "strong glow") : t("leuchtet", "glowing")) + (s.colors.glow ? " " + cn(s.colors.glow, de) : ""));
    if (s.idle === "breathe") parts.push(t("schwebt leicht", "gently floats"));
    if (s.idle === "pulse") parts.push(t("Leuchten pulsiert", "pulsing glow"));
    if (s.pose === "flipped") parts.push(t("rückwärts gehalten", "reverse grip"));
    if (s.edge === "serrated") parts.push(t("mit Sägezahn", "serrated"));
    if (s.detail !== "none") parts.push({ fuller: t("Hohlkehle", "fuller"), engraved: t("graviert", "engraved"), runes: t("Runen", "runes") }[s.detail]);
    if (s.wear !== "new") parts.push(s.wear === "battle" ? t("Kampfspuren", "battle-worn") : t("gebraucht", "used"));
    if (s.swing !== "auto") parts.push(t("Schlag: ", "swing: ") + ({ stab: t("zustechen", "stab"), slash: t("schlitzen", "slash"), hook: t("Haken", "hook"), flip: t("Dreh-Schnitt", "spin cut"), chop: t("hacken", "chop"), cleave: t("schräg spalten", "cleave"), scoop: t("schaufeln", "scoop"), smash: t("schmettern", "smash"), thrust: t("Stoß", "thrust"), custom: t("eigene Animation", "own animation"), vanilla: "Minecraft" } as Record<string, string>)[s.swing]);
    if (s.inspect !== "auto") parts.push("Inspect: " + ({ fingerspin: "Fingerspin", flip: t("hochwerfen", "toss"), toss: t("Doppel-Flip", "double flip"), edge: t("Klinge zeigen", "show the edge"), heft: t("Schulter", "shoulder"), raise: t("hochhalten", "raise"), twirl: t("wirbeln", "twirl"), spin: t("drehen", "spin"), show: t("zeigen", "show"), custom: t("eigene Animation", "own animation"), none: t("aus", "off") } as Record<string, string>)[s.inspect]);
    parts.push(s.hand === "off" ? t("ohne Arm", "no arm") : t("Minecraft-Arm", "Minecraft arm"));
    return parts.join(", ") + ".";
  }
  if (s.kind === "sword") {
    const len = s.length === "normal" ? "" : t({ short: "kurz", long: "lang", huge: "riesig" }[s.length]!, s.length);
    const parts = [`${L(BLADE, s.blade, de)}${len ? ` (${len})` : ""} ${t("aus", "in")} ${L(MAT, s.bladeMaterial, de)}`];
    parts.push(L(GUARD, s.guard, de));
    for (const p of COLOR_SLOTS) if (s.colors[p]) parts.push(`${SLOT[p][de ? 0 : 1]} ${cn(s.colors[p]!, de)}`);
    if (s.engraving !== "none") parts.push(L(ENGR, s.engraving, de));
    if (s.glow !== "none") parts.push(s.glow === "strong" ? t("stark leuchtend", "strong glow") : t("leuchtet", "glowing"));
    const pm = L(POMMEL, s.pommel, de);
    if (pm) parts.push(pm);
    return parts.join(", ") + ".";
  }
  const p: string[] = [s.photo ? t(`aus Foto „${s.photo.name}“`, `from photo "${s.photo.name}"`) : s.palette ? t("eigener Farbverlauf", "own gradient") : L(MOOD, s.mood, de)];
  if (s.tint && !s.photo) p.push(t(`eingefärbt ${cn(s.tint, de)}`, `tinted ${s.tint}`));
  if (s.horizon && !s.photo) p.push(t(`Horizont ${cn(s.horizon, de)}`, `horizon ${s.horizon}`));
  const ac = (s.auroraRgb ? s.auroraRgb.map(nearest) : s.auroraColors).map((c) => cn(c, de));
  const across = s.auroraFlow === "across" ? t(" (von links nach rechts)", " (left to right)") : "";
  if (s.aurora !== "none") p.push(t(`Polarlichter ${ac[0]} → ${ac[1]}`, `aurora ${ac[0]} → ${ac[1]}`) + across);
  p.push(s.stars === "many" ? t("viele Sterne", "many stars") : s.stars === "none" ? t("keine Sterne", "no stars") : t("ein paar Sterne", "a few stars"));
  if (s.milkyway) p.push(t("Milchstraße", "milky way"));
  if (!s.sun) p.push(t("ohne Sonne", "no sun"));
  if (!s.moon) p.push(t("ohne Mond", "no moon"));
  if (!s.clouds) p.push(t("ohne Wolken", "no clouds"));
  if (s.figure) p.push(t("Figur aus deinem Bild", "figure from your picture"));
  for (const l of s.layers ?? []) p.push(PATTERN_LABEL[l.type][de ? 0 : 1]);
  if (s.planets) p.push(t("Planeten", "planets"));
  if (s.nebula) p.push(t(`Gasnebel ${ac[0]}/${ac[1]}`, `nebulae ${ac[0]}/${ac[1]}`));
  const OBJ: Record<string, [string, string]> = { black_hole: ["Schwarzes Loch", "black hole"], galaxy: ["Galaxie", "galaxy"], comet: ["Komet", "comet"], star: ["heller Stern", "bright star"] };
  for (const o of s.objects ?? []) p.push(OBJ[o.type][de ? 0 : 1]);
  return p.join(", ") + ".";
}

export const fresh = (kind: Kind): Spec => (kind === "sword" ? defaultSword() : kind === "tool" ? defaultTool() : defaultSky());
export const normalizeAny = (kind: Kind, raw: unknown): Spec => (kind === "sword" ? normalizeSword(raw) : kind === "tool" ? normalizeTool(raw) : normalizeSky(raw));
export { MODELS };
export const newId = () => "d" + Date.now().toString(36) + Math.random().toString(36).slice(2, 6);
export { ITEM_LABEL };
