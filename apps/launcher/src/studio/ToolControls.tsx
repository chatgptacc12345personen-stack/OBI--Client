// Direct controls of the tool kit: slot, base model, paint, shine, glow, motion, hand and which
// vanilla items the design replaces. Everything here can also be said in the chat.
import { COLOR_NAMES, COLORS, ColorName } from "./colors";
import {
  DETAILS, EDGES, FINISHES, FINISH_LABEL, INSPECTS, SWINGS, WEARS, GLOWS, HAND_LABEL, HAND_STYLES, HANDLES, IDLES, itemLabel, MODEL_LABEL, POSES, shownModels, SHINES, SIZES, SKINS, Slot, SLOT_ITEMS,
  SLOT_LABEL, SLOTS, TOOL_COLOR_SLOTS, ToolColorSlot, ToolSpec, withModel,
} from "./toolSpec";

type T = (de: string, en: string) => string;
const L = (m: Record<string, [string, string]>, k: string, de: boolean) => (m[k] ? m[k][de ? 0 : 1] : k);

const SHINE_L: Record<string, [string, string]> = { matte: ["Matt", "Matte"], satin: ["Seidenmatt", "Satin"], polished: ["Poliert", "Polished"], mirror: ["Spiegel", "Mirror"] };
const HANDLE_L: Record<string, [string, string]> = { rubber: ["Gummi", "Rubber"], wrap: ["Umwickelt", "Wrapped"], wood: ["Holz", "Wood"], metal: ["Metall", "Metal"], carbon: ["Carbon", "Carbon"], bone: ["Knochen", "Bone"] };
const GLOW_L: Record<string, [string, string]> = { none: ["Aus", "Off"], soft: ["Leicht", "Soft"], strong: ["Stark", "Strong"] };
const POSE_L: Record<string, [string, string]> = { normal: ["Normal", "Normal"], flipped: ["Rückwärts", "Reverse"] };
const IDLE_L: Record<string, [string, string]> = { none: ["Keine", "None"], breathe: ["Schweben", "Float"], pulse: ["Leuchten pulsiert", "Pulsing glow"] };
const SIZE_L: Record<string, [string, string]> = { small: ["Klein", "Small"], normal: ["Normal", "Normal"], large: ["Groß", "Large"] };
const SKIN_L: Record<string, [string, string]> = { light: ["Hell", "Light"], medium: ["Mittel", "Medium"], tan: ["Gebräunt", "Tan"], dark: ["Dunkel", "Dark"] };
const EDGE_L: Record<string, [string, string]> = { plain: ["Glatt", "Plain"], serrated: ["Mit Sägezahn", "Serrated"] };
const WEAR_L: Record<string, [string, string]> = { new: ["Neu", "New"], used: ["Gebraucht", "Used"], battle: ["Kampfspuren", "Battle-worn"] };
const DETAIL_L: Record<string, [string, string]> = { none: ["Keine", "None"], fuller: ["Hohlkehle", "Fuller"], engraved: ["Gravur", "Engraved"], runes: ["Runen", "Runes"] };
const SWING_L: Record<string, [string, string]> = {
  auto: ["Passend zum Modell", "Fits the model"], stab: ["Zustechen", "Stab"], slash: ["Schlitzen", "Slash"], hook: ["Haken (Karambit)", "Hook (karambit)"],
  flip: ["Dreh-Schnitt", "Spin cut"], chop: ["Hacken", "Chop"], cleave: ["Schräg spalten (Axt)", "Cleave (axe)"], scoop: ["Schaufeln", "Scoop"], smash: ["Schmettern (Streitkolben)", "Smash (mace)"],
  thrust: ["Stoß", "Thrust"], custom: ["Eigene KI-Animation", "Own AI animation"], vanilla: ["Minecraft normal", "Vanilla"],
};
const INSPECT_L: Record<string, [string, string]> = {
  auto: ["Passend zum Modell", "Fits the model"], fingerspin: ["Fingerspin (Karambit)", "Finger spin (karambit)"], flip: ["Hochwerfen & fangen", "Toss & catch"], toss: ["Hochwerfen mit Doppel-Flip", "Toss with double flip"], edge: ["Klinge entlang schauen", "Look along the edge"], heft: ["Schulter & Kopf zeigen", "Shoulder & show the head"], raise: ["Hochhalten und beide Seiten zeigen", "Raise and show both sides"], twirl: ["Schnell wirbeln (Rückhand)", "Fast twirl (reverse grip)"],
  spin: ["Einmal drehen", "One spin"], show: ["Hochheben & zeigen", "Lift & show"], custom: ["Eigene KI-Animation", "Own AI animation"], none: ["Aus", "Off"],
};
const COLOR_SLOT_L: Record<ToolColorSlot, [string, string]> = {
  main: ["Hauptfarbe", "Main"], second: ["Zweite Farbe", "Second"], handle: ["Griff", "Handle"], accent: ["Beschläge", "Fittings"],
  glow: ["Leuchtfarbe", "Glow"], glove: ["Handschuh", "Glove"], cuff: ["Ärmel", "Sleeve"],
};

export function SlotRow({ spec, onChange, t }: { spec: ToolSpec; onChange: (s: ToolSpec) => void; t: T }) {
  const de = t("de", "en") === "de";
  return (
    <>
      <div className="material-row model-row" role="group" aria-label={t("Grundmodell", "Base model")}>
        {shownModels(spec.slot).map((m) => (
          <button key={m} className={spec.model === m ? "chosen" : ""} aria-pressed={spec.model === m} onClick={() => spec.model !== m && onChange(withModel(spec, spec.slot, m as ToolSpec["model"]))}>
            {L(MODEL_LABEL, m, de)}
          </button>
        ))}
      </div>
    </>
  );
}

function Pick<K extends string>({ label, value, options, names, de, onPick }: { label: string; value: K; options: readonly K[]; names: Record<string, [string, string]>; de: boolean; onPick: (v: K) => void }) {
  return (
    <label className="tool-pick">
      <span>{label}</span>
      <select value={value} onChange={(e) => onPick(e.target.value as K)}>
        {options.map((o) => <option key={o} value={o}>{L(names, o, de)}</option>)}
      </select>
    </label>
  );
}

const COLOR_DE: Record<string, string> = {
  red: "Rot", crimson: "Dunkelrot", orange: "Orange", gold: "Gold", yellow: "Gelb", lime: "Hellgrün", green: "Grün", emerald: "Smaragd", teal: "Türkis", cyan: "Cyan",
  sky: "Hellblau", blue: "Blau", navy: "Dunkelblau", purple: "Lila", violet: "Violett", pink: "Rosa", magenta: "Magenta", white: "Weiß", silver: "Silber", gray: "Grau",
  black: "Schwarz", brown: "Braun", bronze: "Bronze", copper: "Kupfer",
};

export function ToolPanel({ spec, onChange, t }: { spec: ToolSpec; onChange: (s: ToolSpec) => void; t: T }) {
  const de = t("de", "en") === "de";
  const set = <K extends keyof ToolSpec>(k: K, v: ToolSpec[K]) => onChange({ ...spec, [k]: v });
  const setColor = (p: ToolColorSlot, v: string) => {
    const colors = { ...spec.colors };
    if (v === "default") delete colors[p]; else colors[p] = v as ColorName;
    onChange({ ...spec, colors });
  };
  return (
    <div className="tool-panel" aria-label={t("Baukasten", "Builder")}>
      <Pick label={t("Lackierung", "Finish")} value={spec.finish} options={FINISHES} names={FINISH_LABEL} de={de} onPick={(v) => set("finish", v)} />
      <Pick label={t("Leuchten", "Glow")} value={spec.glow} options={GLOWS} names={GLOW_L} de={de} onPick={(v) => set("glow", v)} />
      <Pick label={t("Schlag-Animation", "Swing")} value={spec.swing} options={SWINGS.filter((o) => o !== "custom" || !!spec.swingKeys)} names={SWING_L} de={de} onPick={(v) => set("swing", v)} />
      <Pick label={t("Inspect-Animation", "Inspect")} value={spec.inspect} options={INSPECTS.filter((o) => o !== "custom" || !!spec.inspectKeys)} names={INSPECT_L} de={de} onPick={(v) => set("inspect", v)} />
      <details className="tool-more">
        <summary>{t("Mehr Einstellungen (Form, Farben, Details)", "More settings (shape, colors, details)")}</summary>
        <div className="tool-panel">
      <Pick label={t("Glanz", "Shine")} value={spec.shine} options={SHINES} names={SHINE_L} de={de} onPick={(v) => set("shine", v)} />
      <Pick label={t("Animation", "Motion")} value={spec.idle} options={IDLES} names={IDLE_L} de={de} onPick={(v) => set("idle", v)} />
      <Pick label={t("Griff", "Handle")} value={spec.handle} options={HANDLES} names={HANDLE_L} de={de} onPick={(v) => set("handle", v)} />
      <Pick label={t("Größe", "Size")} value={spec.size} options={SIZES} names={SIZE_L} de={de} onPick={(v) => set("size", v)} />
      <Pick label={t("Haltung", "Grip")} value={spec.pose} options={POSES} names={POSE_L} de={de} onPick={(v) => set("pose", v)} />
      {spec.slot === "blade" || spec.model === "machete" ? <Pick label={t("Schneide", "Edge")} value={spec.edge} options={EDGES} names={EDGE_L} de={de} onPick={(v) => set("edge", v)} /> : null}
      <Pick label={t("Abnutzung", "Wear")} value={spec.wear} options={WEARS} names={WEAR_L} de={de} onPick={(v) => set("wear", v)} />
      <Pick label={t("Details", "Details")} value={spec.detail} options={DETAILS} names={DETAIL_L} de={de} onPick={(v) => set("detail", v)} />
      <Pick label={t("Hand", "Hand")} value={spec.hand === "off" ? "off" : "glove"} options={HAND_STYLES.filter((h) => h === "glove" || h === "off")} names={HAND_LABEL} de={de} onPick={(v) => set("hand", v)} />
      {TOOL_COLOR_SLOTS.filter((p) => (p !== "glow" || spec.glow !== "none") && p !== "glove" && p !== "cuff").map((p) => (
        <label key={p} className="tool-pick tool-color">
          <span><i style={{ background: spec.colors[p] ? (spec.colors[p]!.startsWith("#") ? spec.colors[p] : COLORS[spec.colors[p] as ColorName]) : "transparent" }} />{L(COLOR_SLOT_L, p, de)}</span>
          <select value={spec.colors[p] ?? "default"} onChange={(e) => setColor(p, e.target.value)}>
            <option value="default">{t("Standard", "Default")}</option>
            {spec.colors[p]?.startsWith("#") && <option value={spec.colors[p]}>{t("KI-Farbe", "AI color")} {spec.colors[p]}</option>}
            {COLOR_NAMES.map((c) => <option key={c} value={c}>{de ? COLOR_DE[c] : c}</option>)}
          </select>
        </label>
      ))}
        </div>
      </details>
    </div>
  );
}

/** Which vanilla items of this slot get the design (tiers). */
export function TargetRow({ slot, targets, onChange, t }: { slot: Slot; targets: string[]; onChange: (v: string[]) => void; t: T }) {
  const de = t("de", "en") === "de";
  const items = SLOT_ITEMS[slot];
  if (items.length < 2) return null;
  const all = items.every((i) => targets.includes(i));
  return (
    <div className="material-row target-row" role="group" aria-label={t("Gilt im Spiel für", "Used in game for")}>
      <small>{t("Im Spiel für:", "In game for:")}</small>
      <button className={all ? "chosen" : ""} aria-pressed={all} onClick={() => onChange(all ? [items[items.length - 1]] : items.slice())}>{t("Alle", "All")}</button>
      {items.map((i) => {
        const on = targets.includes(i);
        return (
          <button key={i} className={on && !all ? "chosen" : ""} aria-pressed={on} onClick={() => onChange(on ? (targets.length > 1 ? targets.filter((x) => x !== i) : targets) : [...targets.filter((x) => items.includes(x)), i])}>
            {itemLabel(i, de)}
          </button>
        );
      })}
    </div>
  );
}
