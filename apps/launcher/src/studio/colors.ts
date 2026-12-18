// Named colors the local AI may pick from. The model never writes hex itself:
// a fixed list is far more reliable for a 2B model, and the hex values stay ours.
export const COLORS = {
  red: "#d23a3a",
  crimson: "#8e1b2c",
  orange: "#ef7d2d",
  gold: "#f2c33d",
  yellow: "#f6e04b",
  lime: "#9be04a",
  green: "#3fae4f",
  emerald: "#1fbf7a",
  teal: "#1f9e95",
  cyan: "#4fe3e0",
  sky: "#7cc6f5",
  blue: "#3466d9",
  navy: "#1f2d6b",
  purple: "#7a3fd1",
  violet: "#b07cf0",
  pink: "#f07cbf",
  magenta: "#d93cb8",
  white: "#f2f2f2",
  silver: "#c4c8cf",
  gray: "#7d8087",
  black: "#1c1b1f",
  brown: "#6e4a2a",
  bronze: "#b07a3a",
  copper: "#d0794f",
} as const;
export type ColorName = keyof typeof COLORS;
export const COLOR_NAMES = Object.keys(COLORS) as ColorName[];

// German + English words → color name. Longer phrases first so "dunkelblau" beats "blau".
export const COLOR_WORDS: [string, ColorName][] = [
  ["dunkelrot", "crimson"], ["weinrot", "crimson"], ["bordeaux", "crimson"], ["blutrot", "crimson"], ["crimson", "crimson"],
  ["dunkelblau", "navy"], ["marineblau", "navy"], ["navy", "navy"],
  ["hellblau", "sky"], ["himmelblau", "sky"], ["eisblau", "sky"], ["light blue", "sky"],
  ["dunkelgrün", "green"], ["hellgrün", "lime"], ["smaragd", "emerald"], ["emerald", "emerald"],
  ["türkis", "teal"], ["turquoise", "teal"], ["teal", "teal"], ["cyan", "cyan"], ["aqua", "cyan"],
  ["violett", "violet"], ["violet", "violet"], ["lila", "purple"], ["purpur", "purple"], ["purple", "purple"],
  ["magenta", "magenta"], ["rosa", "pink"], ["pink", "pink"],
  ["orange", "orange"], ["golden", "gold"], ["gold", "gold"], ["gelb", "yellow"], ["yellow", "yellow"],
  ["lime", "lime"], ["grün", "green"], ["gruen", "green"], ["green", "green"],
  ["blau", "blue"], ["blue", "blue"], ["rot", "red"], ["red", "red"],
  ["weiß", "white"], ["weiss", "white"], ["white", "white"],
  ["silbern", "silver"], ["silber", "silver"], ["silver", "silver"], ["chrom", "silver"],
  ["grau", "gray"], ["gray", "gray"], ["grey", "gray"],
  ["schwarz", "black"], ["black", "black"], ["obsidian", "black"],
  ["braun", "brown"], ["brown", "brown"], ["holz", "brown"],
  ["bronze", "bronze"], ["kupfer", "copper"], ["copper", "copper"],
];

/** Finds color words with their position, e.g. "rote klinge" → [{name:"red", at:0}]. */
export function findColors(text: string): { name: ColorName; at: number; end: number }[] {
  const t = text.toLowerCase();
  const hits: { name: ColorName; at: number; end: number }[] = [];
  const taken = new Array(t.length).fill(false);
  for (const [w, name] of COLOR_WORDS) {
    let i = t.indexOf(w);
    while (i >= 0) {
      const before = i === 0 ? " " : t[i - 1];
      // word must start at a boundary ("rot" in "brot" or "karotte" does not count)
      const okStart = !/[a-zäöüß]/.test(before) || /(dunkel|hell|blut|wein|marine|himmel|eis)$/.test(t.slice(0, i));
      const after = t.slice(i + w.length, i + w.length + 3);
      const okEnd = !/^[a-zäöüß]/.test(after) || /^(e|en|er|es|em|lich|n)\b/.test(after) || /^(e |en |er |es |em )/.test(after + " ");
      if (okStart && okEnd && !taken.slice(i, i + w.length).some(Boolean)) {
        hits.push({ name, at: i, end: i + w.length });
        for (let k = i; k < i + w.length; k++) taken[k] = true;
      }
      i = t.indexOf(w, i + 1);
    }
  }
  // "lila statt grün" / "purple instead of green": the color after "statt" is the old one
  return hits.filter((h) => !/(statt|anstatt|anstelle von|instead of|not)\s+$/.test(t.slice(Math.max(0, h.at - 14), h.at))).sort((a, b) => a.at - b.at);
}

export const hex = (c: ColorName | string | undefined, fallback: string) =>
  c && c in COLORS ? COLORS[c as ColorName] : /^#[0-9a-f]{6}$/i.test(c ?? "") ? (c as string) : fallback;

export function shade(h: string, f: number) {
  const n = parseInt(h.slice(1), 16);
  const ch = (s: number) => Math.max(0, Math.min(255, Math.round(((n >> s) & 255) * f)));
  return "#" + [16, 8, 0].map((s) => ch(s).toString(16).padStart(2, "0")).join("");
}
export function mix(a: string, b: string, t: number) {
  const pa = parseInt(a.slice(1), 16), pb = parseInt(b.slice(1), 16);
  const ch = (s: number) => Math.round(((pa >> s) & 255) * (1 - t) + ((pb >> s) & 255) * t);
  return "#" + [16, 8, 0].map((s) => ch(s).toString(16).padStart(2, "0")).join("");
}
