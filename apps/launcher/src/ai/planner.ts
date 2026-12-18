// ONYX Studio planner gate (port of ONYX-AI-Lab/v2/contract.py).
// The local model only PROPOSES. Everything shown in the preview passes validate() + gate() here,
// and the user-facing message is generated deterministically (never the model's own text).
export const AREAS = ["Client Preset", "HUD", "Skin", "Sky", "Item", "Sound"] as const;
export type Area = (typeof AREAS)[number];
export const PALETTE_NAMES = ["Amethyst", "Rose Quartz", "Glacier", "Emerald", "Amber", "Graphite"] as const;
export type Status = "preview" | "clarify" | "unsupported";
export interface Changes { palette?: string; compact?: boolean; name?: string; description?: string }
export interface Proposal { status: Status; area: Area | "None"; changes: Changes; message: string }

const COLOR_WORDS: Record<string, string[]> = {
  Amethyst: ["amethyst", "lila", "violett", "violet", "purple", "purpur", "lilac"],
  "Rose Quartz": ["rose quartz", "rosa", "pink", "rose", "rosé"],
  Glacier: ["glacier", "blau", "blue", "eisblau", "ice"],
  Emerald: ["emerald", "smaragd", "grün", "gruen", "green", "mint"],
  Amber: ["amber", "bernstein", "gold", "golden", "orange", "gelb", "yellow"],
  Graphite: ["graphite", "graphit", "grau", "grey", "gray", "silber", "silver", "anthrazit"],
};
const OFF_PALETTE = ["rot", "red", "schwarz", "black", "weiß", "weiss", "white", "türkis", "turquoise", "teal", "cyan", "braun", "brown", "magenta", "crimson"];
const AREA_WORDS: Record<Area, string[]> = {
  "Client Preset": ["client preset", "preset"], HUD: ["hud"], Skin: ["skin"], Sky: ["sky", "himmel"], Item: ["item"], Sound: ["sound"],
};
const COMPACT_AREAS = new Set(["Client Preset", "HUD"]);
const words = (t: string) => " " + t.toLowerCase().replace(/[^a-zäöüßé0-9#]+/g, " ") + " ";

function close(a: string, b: string) {
  if (a === b) return true;
  if (b.length < 4 || Math.abs(a.length - b.length) > 1) return false;
  if (a.length === b.length) {
    const d = [...a].map((x, i) => (x !== b[i] ? i : -1)).filter((i) => i >= 0);
    return d.length === 1 || (d.length === 2 && d[1] === d[0] + 1 && a[d[0]] === b[d[1]] && a[d[1]] === b[d[0]]);
  }
  const [s, l] = a.length < b.length ? [a, b] : [b, a];
  for (let i = 0; i < l.length; i++) if (l.slice(0, i) + l.slice(i + 1) === s) return true;
  return false;
}
export function colorHits(text: string) {
  const w = words(text), toks = w.trim().split(" ");
  return new Set(Object.entries(COLOR_WORDS).filter(([, ks]) => ks.some((k) =>
    w.includes(` ${k} `) || (!k.includes(" ") && toks.some((t) => close(t, k) || (k.length >= 4 && t.includes(k)))))).map(([p]) => p));
}
export function mentionedAreas(text: string) {
  const w = words(text), raw = text.toLowerCase();
  return new Set(AREAS.filter((a) => AREA_WORDS[a].some((k) => w.includes(` ${k} `) || raw.includes(`${k}-`))));
}

export function validate(p: unknown): string[] {
  if (!p || typeof p !== "object") return ["no object"];
  const o = p as Record<string, unknown>;
  const keys = Object.keys(o).sort().join();
  if (keys !== "area,changes,message,status") return ["bad keys"];
  const errs: string[] = [];
  const { status: s, area: a, changes: c } = o as unknown as Proposal;
  if (!["preview", "clarify", "unsupported"].includes(s)) errs.push("status");
  if (![...AREAS, "None"].includes(a)) errs.push("area");
  if (!c || typeof c !== "object" || Array.isArray(c)) return [...errs, "changes"];
  if (Object.keys(c).some((k) => !["palette", "compact", "name", "description"].includes(k))) errs.push("unknown field");
  if ("palette" in c && !PALETTE_NAMES.includes(c.palette as never)) errs.push("palette");
  if ("compact" in c && (typeof c.compact !== "boolean" || !COMPACT_AREAS.has(a))) errs.push("compact not allowed");
  if ("name" in c && !(typeof c.name === "string" && c.name.trim().length >= 1 && c.name.trim().length <= 40)) errs.push("name");
  if ("description" in c && !(typeof c.description === "string" && c.description.length <= 600)) errs.push("description");
  if (s === "preview" && (!Object.keys(c).length || a === "None")) errs.push("empty preview");
  if (s !== "preview" && Object.keys(c).length) errs.push("changes on non-preview");
  return errs;
}

/** Contract + grounding. Never adds changes, only downgrades to clarify/unsupported. */
export function gate(raw: unknown, userText: string, areaCtx: Area): { proposal: Proposal; reasons: string[] } {
  const errs = validate(raw);
  if (errs.length) {
    const area = (raw as Proposal)?.area && [...AREAS, "None"].includes((raw as Proposal).area) ? (raw as Proposal).area : areaCtx;
    return { proposal: { status: errs.some((e) => e.includes("compact")) ? "unsupported" : "clarify", area, changes: {}, message: "" }, reasons: errs };
  }
  const p = raw as Proposal;
  if (p.status !== "preview") return { proposal: p, reasons: [] };
  const c = p.changes, w = words(userText), why: string[] = [];
  const areas = mentionedAreas(userText);
  if (areas.size >= 2) why.push("two areas named");
  if ((p.area !== areaCtx && !areas.has(p.area as Area)) || (areas.size && !areas.has(p.area as Area))) why.push("area not requested");
  if (c.name !== undefined && !userText.toLowerCase().includes(c.name.trim().toLowerCase())) why.push("name not in user text");
  if (c.palette !== undefined) {
    if (/#[0-9a-f]{6}/.test(w)) why.push("hex color");
    if (OFF_PALETTE.some((k) => w.includes(` ${k} `))) why.push("off-palette color");
    if (!colorHits(userText).has(c.palette)) why.push("palette not grounded");
  }
  return why.length ? { proposal: { ...p, status: "clarify", changes: {} }, reasons: why } : { proposal: p, reasons: [] };
}

/** Deterministic DE/EN text for the UI. */
export function describe(p: Proposal, reasons: string[], de: boolean): string {
  const t = (d: string, e: string) => (de ? d : e);
  if (p.status === "unsupported")
    return p.area === "None"
      ? t("Das geht im Studio nicht (z. B. Performance, Konto, Dateien oder Befehle).", "That isn't possible in Studio (e.g. performance, account, files or commands).")
      : t("Das kann Studio nicht: keine fertigen Dateien, keine Spielmechanik, kompakt nur für Client Preset und HUD.", "Studio can't do that: no finished files, no game mechanics, compact only for Client Preset and HUD.");
  if (p.status === "clarify") {
    if (reasons.some((r) => r.includes("color") || r.includes("palette")))
      return t("Welche Palette meinst du: Amethyst, Rose Quartz, Glacier, Emerald, Amber oder Graphite?", "Which palette: Amethyst, Rose Quartz, Glacier, Emerald, Amber or Graphite?");
    if (reasons.includes("two areas named")) return t("Ich ändere einen Bereich nach dem anderen. Welcher zuerst?", "I change one area at a time. Which one first?");
    return t("Was genau soll sich ändern: Farbe, Name, kompaktes Layout oder Konzepttext?", "What exactly should change: color, name, compact layout or concept text?");
  }
  const c = p.changes, parts: string[] = [];
  if (c.palette) parts.push(t(`Palette ${c.palette}`, `palette ${c.palette}`));
  if (c.compact !== undefined) parts.push(c.compact ? t("kompaktes Layout", "compact layout") : t("normales Layout", "normal layout"));
  if (c.name) parts.push(t(`Name „${c.name}“`, `name "${c.name}"`));
  if (c.description) parts.push(t("neuer Konzepttext", "new concept text"));
  return t(`Vorschlag für ${p.area}: `, `Proposal for ${p.area}: `) + parts.join(", ") + ".";
}
