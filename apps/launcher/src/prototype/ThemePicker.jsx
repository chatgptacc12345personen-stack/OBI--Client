import React from "react";
import { Check, Pipette } from "lucide-react";
import { themes, uiStyles } from "./themes";

export default function ThemePicker({ b, t }) {
  const accent = b.config.settings.accent.toUpperCase();
  const preset = themes.find((x) => x.accent === accent);
  return (
    <div className="theme-picker">
      <div className="theme-head">
        <span>{t("Farbschema", "Color theme")}</span>
        <span className="theme-name">{preset ? preset.name : t("Eigene Farbe", "Custom color")}</span>
      </div>
      <div className="theme-swatches" role="radiogroup" aria-label={t("Farbschema", "Color theme")}>
        {themes.map((x) => (
          <button
            key={x.name}
            role="radio"
            aria-checked={x.accent === accent}
            aria-label={x.name}
            title={x.name}
            style={{ "--swatch": x.accent }}
            onClick={() => b.setting("accent", x.accent)}
          >
            {x.accent === accent && <Check size={14} strokeWidth={3} />}
          </button>
        ))}
        <label
          className={"custom-swatch" + (!preset ? " is-active" : "")}
          title={t("Eigene Farbe wählen", "Pick a custom color")}
          style={!preset ? { "--swatch": accent } : undefined}
        >
          <Pipette size={14} />
          <input
            type="color"
            aria-label={t("Eigene Akzentfarbe", "Custom accent color")}
            value={accent.toLowerCase()}
            onChange={(e) => b.setting("accent", e.target.value.toUpperCase())}
          />
        </label>
      </div>
    </div>
  );
}

/** Designs page: every color theme as a card with a small preview of the play button. */
export function ColorDesigns({ b, t }) {
  const accent = b.config.settings.accent.toUpperCase();
  return (
    <div className="color-designs" role="radiogroup" aria-label={t("Farbschema", "Color theme")}>
      {themes.map((x) => {
        const on = x.accent === accent;
        return (
          <button
            key={x.name}
            role="radio"
            aria-checked={on}
            className={"color-design glass" + (on ? " picked" : "")}
            style={{ "--swatch": x.accent }}
            onClick={() => b.setting("accent", x.accent)}
          >
            <span className="color-design-art" aria-hidden="true">
              <span className="color-design-button">
                <i />
                {t("Spielen", "Play")}
              </span>
            </span>
            <span className="color-design-name">
              {x.name}
              {on && <Check size={15} />}
            </span>
          </button>
        );
      })}
    </div>
  );
}

/** Designs → Oberfläche: whole launcher styles (shape, surfaces, type), separate from the accent. */
export function UiStyles({ b, t }) {
  const current = b.config.settings.uiStyle || "obsidian";
  const de = t("de", "en") === "de";
  return (
    <div className="ui-styles" role="radiogroup" aria-label={t("Oberflächen-Stil", "Interface style")}>
      {uiStyles.map((s) => {
        const on = s.id === current;
        const m = s.mini;
        return (
          <button
            key={s.id}
            role="radio"
            aria-checked={on}
            className={"ui-style glass" + (on ? " picked" : "")}
            onClick={() => b.setting("uiStyle", s.id)}
          >
            <span
              className="ui-mini"
              aria-hidden="true"
              style={{
                "--m-void": m.void,
                "--m-rail": m.rail,
                "--m-surface": m.surface,
                "--m-seam": m.seam,
                "--m-text": m.text,
                "--m-r": m.r,
                "--m-play-r": m.play,
                "--m-bw": m.bw,
                "--m-shadow": m.shadow,
              }}
            >
              <span className="ui-mini-rail">
                <i />
                <i />
                <i />
                <i />
              </span>
              <span className="ui-mini-main">
                <span className="ui-mini-panel">
                  <span />
                </span>
                <span className="ui-mini-play" />
              </span>
            </span>
            <span className="ui-style-name">
              {s.name[de ? 0 : 1]}
              {on && <Check size={15} />}
            </span>
            <p>{s.about[de ? 0 : 1]}</p>
          </button>
        );
      })}
    </div>
  );
}
