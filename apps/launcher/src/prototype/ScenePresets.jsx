import React from "react";
import { Check, Play } from "lucide-react";
import { scenes } from "./scenes";
export default function ScenePresets({ theme, onTheme, t }) {
  return (
    <>
      <div className="scene-preset-grid">
        {scenes.map((scene, i) => (
          <button
            key={scene.name}
            className={"scene-preset glass " + (theme === i ? "picked" : "")}
            style={{ "--scene-accent": scene.accent }}
            onClick={() => onTheme(i)}
          >
            <div className="scene-preset-art">
              <img src={scene.image} alt={scene.name + " Minecraft"} />
              <div className="preset-client-mini">
                <aside>
                  <b>O</b>
                  <i />
                  <i />
                </aside>
                <section>
                  <small>OBI</small>
                  <span />
                  <div>PLAY ▸</div>
                </section>
              </div>
            </div>
            <div className="tile-caption">
              <h3>
                {scene.name}
                {theme === i ? <Check size={15} /> : <Play size={13} />}
              </h3>
              <p>
                {i === 0
                  ? t("Violettes End · Standard", "Violet End · Default")
                  : i === 1
                    ? t(
                        "Sandstein & warmes Abendlicht",
                        "Sandstone & warm evening light",
                      )
                    : i === 2
                      ? t("Bergsee & sanftes Rosé", "Alpine lake & soft rose")
                      : i === 3
                        ? t(
                            "Waldsee & goldene Ruhe",
                            "Forest lake & golden calm",
                          )
                        : i === 4
                          ? t(
                              "Türkis & Unterwasserlicht",
                              "Turquoise & underwater light",
                            )
                          : t(
                              "Silber, Violett & tiefe Schatten",
                              "Silver, violet & deep shadows",
                            )}
              </p>
              <div
                className="preset-gradient"
                style={{
                  background: `linear-gradient(90deg,#0d0e17,${scene.accent})`,
                }}
              />
            </div>
          </button>
        ))}
      </div>
      <p className="area-note">
        {t(
          "Preset anklicken, um die Landschaft auf Home anzusehen.",
          "Select a preset to preview the landscape on Home.",
        )}
      </p>
    </>
  );
}
