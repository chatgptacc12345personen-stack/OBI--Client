import React from "react";
import { Check, Pipette } from "lucide-react";
import { scenes } from "./scenes";
import { themes, uiStyles } from "./themes";

/** Settings: how OBI itself looks. World, style and color in one place, each one row of choices. */
export default function Appearance({ b, t, theme, onTheme }) {
  const de = t("de", "en") === "de";
  const accent = b.config.settings.accent.toUpperCase();
  const style = b.config.settings.uiStyle || "obsidian";
  const own = !themes.some((x) => x.accent === accent);
  return (
    <section className="glass settings-panel look-panel">
      <h2>{t("Aussehen", "Appearance")}</h2>
      <div className="look-row">
        <h3>{t("Welt", "World")}<small>{t("Der Hintergrund auf Home und im Spielmenü", "The background on Home and in the game menu")}</small></h3>
        <div className="look-worlds" role="radiogroup" aria-label={t("Welt", "World")}>
          {scenes.map((s, i) => (
            <button key={s.name} role="radio" aria-checked={theme === i} className={theme === i ? "picked" : ""} style={{ "--swatch": s.accent }} onClick={() => onTheme(i)}>
              <img src={s.image} alt="" />
              <span>{s.name}{theme === i && <Check size={13} />}</span>
            </button>
          ))}
        </div>
      </div>
      <div className="look-row">
        <h3>{t("Stil", "Style")}<small>{t("Formen und Flächen, auch in den Menüs im Spiel", "Shapes and surfaces, also in the menus in game")}</small></h3>
        <div className="look-styles" role="radiogroup" aria-label={t("Stil", "Style")}>
          {uiStyles.map((s) => {
            const m = s.mini, on = s.id === style;
            return (
              <button key={s.id} role="radio" aria-checked={on} className={on ? "picked" : ""} title={s.about[de ? 0 : 1]} onClick={() => b.setting("uiStyle", s.id)}>
                <span className="ui-mini" aria-hidden="true" style={{ "--m-void": m.void, "--m-rail": m.rail, "--m-surface": m.surface, "--m-seam": m.seam, "--m-text": m.text, "--m-r": m.r, "--m-play-r": m.play, "--m-bw": m.bw, "--m-shadow": m.shadow }}>
                  <span className="ui-mini-rail"><i /><i /><i /></span>
                  <span className="ui-mini-main"><span className="ui-mini-play" /></span>
                </span>
                <span>{s.name[de ? 0 : 1]}{on && <Check size={13} />}</span>
              </button>
            );
          })}
        </div>
      </div>
      <div className="look-row">
        <h3>{t("Farbe", "Color")}<small>{t("Für Knöpfe und Markierungen, auch im Spiel", "For buttons and highlights, also in game")}</small></h3>
        <div className="look-colors" role="radiogroup" aria-label={t("Farbe", "Color")}>
          {themes.map((x) => (
            <button key={x.name} role="radio" aria-checked={x.accent === accent} aria-label={x.name} title={x.name} style={{ "--swatch": x.accent }} onClick={() => b.setting("accent", x.accent)} />
          ))}
          <label className={"look-own" + (own ? " picked" : "")} style={own ? { "--swatch": accent } : undefined} title={t("Eigene Farbe", "Own color")}>
            <Pipette size={14} />
            <span>{t("Eigene Farbe", "Own color")}</span>
            <input type="color" aria-label={t("Eigene Akzentfarbe", "Custom accent color")} value={accent.toLowerCase()} onChange={(e) => b.setting("accent", e.target.value.toUpperCase())} />
          </label>
        </div>
      </div>
    </section>
  );
}
