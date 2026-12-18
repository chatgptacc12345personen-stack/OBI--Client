// The one simple row for the moving pattern of a sky: which one, its color and how strong it is. Everything
// finer (second pattern, density, speed, second color) is said in the chat; what a sky already has there stays.
import { Play } from "lucide-react";
import { PATTERN_LABEL, PATTERNS, RETIRED_PATTERNS, SkyLayer } from "./skyPattern";

type T = (de: string, en: string) => string;
const FIRST: SkyLayer = { type: "web", color: "#1a4dff", color2: "#bcd8ff", scale: 1, speed: 1, strength: 1 };

/** The second color follows the first: the same one, much lighter. */
export const lighter = (hex: string) => "#" + [1, 3, 5].map((i) => { const v = parseInt(hex.slice(i, i + 2), 16); return Math.round(v + (255 - v) * 0.65).toString(16).padStart(2, "0"); }).join("");

export default function SkyPatterns({ t, layers, onChange, onMotion }: { t: T; layers: SkyLayer[]; onChange: (l: SkyLayer[]) => void; onMotion: () => void }) {
  const de = t("de", "en") === "de", l = layers[0];
  const put = (c: Partial<SkyLayer>) => onChange([{ ...(l ?? FIRST), ...c }, ...layers.slice(1)]);
  return (
    <div className="sky-patterns sky-pattern" role="group" aria-label={t("Bewegtes Muster", "Moving pattern")}>
      <label className="tool-pick">
        <span>{t("Bewegtes Muster", "Moving pattern")}</span>
        <select value={l?.type ?? ""} onChange={(e) => (e.target.value ? put({ type: e.target.value as SkyLayer["type"] }) : onChange([]))}>
          <option value="">{t("Keins", "None")}</option>
          {PATTERNS.filter((p) => p === l?.type || !RETIRED_PATTERNS.includes(p)).map((p) => <option key={p} value={p}>{PATTERN_LABEL[p][de ? 0 : 1]}</option>)}
        </select>
      </label>
      {l && <>
        <label className="sky-pattern-colors">
          <span>{t("Farbe", "Color")}</span>
          <input type="color" value={l.color} onChange={(e) => put({ color: e.target.value, color2: lighter(e.target.value) })} />
        </label>
        <label className="sky-pattern-slider">
          <span>{t("Stärke", "Strength")}</span>
          <input type="range" min={0.15} max={1.5} step={0.05} value={l.strength} onChange={(e) => put({ strength: Number(e.target.value) })} />
        </label>
        {layers.some((x) => x.speed > 0) && <button type="button" className="quiet-button" onClick={onMotion}><Play size={14} />{t("Bewegung zeigen", "Show motion")}</button>}
      </>}
    </div>
  );
}