// Fixes the worst typos before the keyword layer reads a request ("schwazr" → "schwarz",
// "gelbennn" → "gelben", "lecuhten" → "leuchten"). Only words close to a known design word are
// touched; everything else is left exactly as typed.
import { COLOR_WORDS } from "./colors";

const KEYWORDS = [
  "klinge", "griff", "stiel", "schaft", "parierstange", "knauf", "schwert", "katana", "karambit", "messer", "dolch",
  "ritter", "säbel", "leuchten", "leuchtend", "leuchtende", "leuchtet", "glühend", "japanisches", "japanische",
  "samurai", "polarlicht", "polarlichter", "nordlicht", "nordlichter", "sternenhimmel", "sterne", "sternen", "himmel",
  "sonnenuntergang", "sonnenaufgang", "planeten", "planet", "hintergrund", "farbverlauf", "verlauf", "streifen",
  "lichtstreifen", "wolken", "galaxie", "weltall", "weltraum", "milchstraße", "drache", "drachen", "flammen",
  "kristall", "diamant", "netherit", "obsidian", "gravur", "runen", "dämmerung", "gewitter", "kirschblüte",
];
// real words that sit one letter away from a design word and must not be "fixed"
const KEEP = new Set([
  "sein", "mein", "dein", "kein", "bein", "frau", "hold", "bald", "gelt", "golf", "mund", "rand", "hand", "wand",
  "stein", "steine", "leicht", "licht", "richtig", "himmels", "sterns", "messen", "ritten", "sonnen", "farbe",
  "farben", "klingt", "klingen", "schaff", "schafft", "dinge", "dings", "stiele", "stil", "doch", "planen", "plane",
  "gras", "real", "deal", "heal", "team", "wavy", "holt", "hols", "brauen", "good", "cold", "bold", "told", "goal", "gods",
  "rost", "punk", "blur", "glue", "clue", "block", "blank", "write", "while", "like", "line", "time", "life", "kauf",
  "messe", "bitter", "rufen", "verkauf", "wollen", "spiel", "streiten", "sterben", "stern", "dach", "hell", "gelt",
]);
const VOCAB = [...new Set([...COLOR_WORDS.map(([w]) => w).filter((w) => w.length >= 4 && !w.includes(" ")), ...KEYWORDS])];

/** Damerau-Levenshtein distance (with swaps of two neighbours), stops early above `max`. */
function dist(a: string, b: string, max: number): number {
  if (Math.abs(a.length - b.length) > max) return max + 1;
  const d: number[][] = Array.from({ length: a.length + 1 }, (_, i) => [i, ...new Array(b.length).fill(0)]);
  for (let j = 0; j <= b.length; j++) d[0][j] = j;
  for (let i = 1; i <= a.length; i++) {
    let rowMin = Infinity;
    for (let j = 1; j <= b.length; j++) {
      const c = a[i - 1] === b[j - 1] ? 0 : 1;
      d[i][j] = Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + c);
      if (i > 1 && j > 1 && a[i - 1] === b[j - 2] && a[i - 2] === b[j - 1]) d[i][j] = Math.min(d[i][j], d[i - 2][j - 2] + 1);
      rowMin = Math.min(rowMin, d[i][j]);
    }
    if (rowMin > max) return max + 1;
  }
  return d[a.length][b.length];
}

// German endings a design word may carry ("gelben", "schwarzen", "leuchtende")
const ENDINGS = ["", "e", "en", "er", "es", "em", "n"];

const prefix = (a: string, b: string) => { let i = 0; while (i < a.length && a[i] === b[i]) i++; return i; };

function fixWord(w: string): string {
  if (w.length < 4 || KEEP.has(w)) return w;
  if (VOCAB.some((v) => w.includes(v))) return w;
  const max = w.length >= 8 ? 2 : 1;
  let best = "", bestD = max + 1;
  for (const v of VOCAB) {
    if (v.length < 4) continue;
    for (const e of ENDINGS) {
      const cand = v + e;
      const dd = dist(w, cand, max);
      if (dd < bestD || (dd === bestD && prefix(w, cand) > prefix(w, best))) { best = cand; bestD = dd; }
    }
  }
  return bestD <= max ? best : w;
}

export function fixTypos(text: string): string {
  // "gelbennn" → "gelben", "griffffff" → "griff"
  const squeezed = text.replace(/([a-zäöüß])\1{2,}/gi, "$1");
  return squeezed.replace(/[a-zäöüß]+/gi, (w) => {
    const low = w.toLowerCase();
    const f = fixWord(low);
    return f === low ? w : f;
  });
}
