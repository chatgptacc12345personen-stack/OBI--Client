import React, { useState } from "react";
import Studio from "./Studio.jsx";
import ModLibrary from "./ModLibrary.jsx";
import Community from "./Community.jsx";
import { Profiles, SettingsPanel } from "./NativeAreas";
import ScenePresets from "./ScenePresets.jsx";
import { ColorDesigns, UiStyles } from "./ThemePicker";
const ItemDesigns = React.lazy(() => import("../studio/ItemDesigns"));
const SkinEditor = React.lazy(() => import("../studio/SkinEditor"));
export default function Areas({ bridge, theme, onTheme, page, t }) {
  const [category, setCategory] = useState("Presets");
  const subtitles = {
    Profile: t("Dein Spiel. Deine Zusammenstellung.", "Your game. Your setup."),
    Mods: t(
      "Mods, Ressourcenpakete, Shader und Modpacks von Modrinth, passend zu deinem Profil.",
      "Mods, resource packs, shaders and modpacks from Modrinth, matched to your profile.",
    ),
    Designs: t(
      "Gib deiner Welt deinen eigenen Stil.",
      "Give your world your own style.",
    ),
    Items: t(
      "Gib Kristallen, Totems, Blöcken und Waffen deinen eigenen Look.",
      "Give crystals, totems, blocks and weapons your own look.",
    ),
    "AI Studio": t(
      "Von deiner Idee zum nächsten Entwurf.",
      "From your idea to your next design.",
    ),
    Community: t(
      "Deine Freunde und der Chat mit anderen OBI-Spielern.",
      "Your friends and the chat with other OBI players.",
    ),
    Einstellungen: t(
      "So fühlt sich OBI für dich richtig an.",
      "Make OBI feel right for you.",
    ),
  };
  return (
    <section className="area">
      <header className="area-heading">
        <h1>
          {page === "Einstellungen"
            ? t("Einstellungen", "Settings")
            : page === "Profile"
              ? t("Profile", "Profiles")
              : page}
        </h1>
        <p>{subtitles[page]}</p>

      </header>
      {page === "Profile" && (
        <Profiles b={bridge} t={t}/>
      )}
      <div hidden={page !== "Mods"}>
        <ModLibrary b={bridge} t={t} />
      </div>
      {page === "Designs" && (
        <>
          <div className="tabs" role="tablist" aria-label="Designs">
            {["Presets", "Oberfläche", "Farben", "Skins"].map((c) => (
              <button
                role="tab"
                aria-selected={category === c}
                className={category === c ? "chosen" : ""}
                key={c}
                onClick={() => setCategory(c)}
              >
                {c === "Farben" ? t("Farben", "Colors") : c === "Oberfläche" ? t("Oberfläche", "Interface") : c}
              </button>
            ))}
          </div>
          {category === "Farben" ? (
            <ColorDesigns b={bridge} t={t} />
          ) : category === "Oberfläche" ? (
            <UiStyles b={bridge} t={t} />
          ) : category === "Skins" ? (
            <React.Suspense fallback={<p className="area-note">{t("Editor lädt …", "Loading editor …")}</p>}>
              <SkinEditor t={t} aiEnabled={bridge?.config?.settings?.aiEnabled !== false} />
            </React.Suspense>
          ) : (
            <ScenePresets theme={theme} onTheme={onTheme} t={t} />
          )}
          <p className="area-note">
            {category === "Oberfläche"
              ? t(
                  "Der Stil gilt für den Launcher und für Minecraft: Startbildschirm, Escape-Menü und OBI-Menü sehen beim nächsten Spielstart genauso aus. Farbe und Welt bleiben, wie du sie gewählt hast.",
                  "The style applies to the launcher and to Minecraft: the start screen, escape menu and OBI menu look the same from the next game start. Your color and world stay as you chose them.",
                )
              : category === "Skins"
                ? t(
                    "Dein Skin gilt nur in deinem OBI-Spiel. Andere sehen ihn erst, wenn du die PNG offiziell auf minecraft.net hochlädst.",
                    "Your skin only applies in your OBI game. Others see it only after you upload the PNG officially on minecraft.net.",
                  )
                : t(
                    "Client-Presets: Obsidian als Basis, mit abgestimmten Akzenten und Farbverläufen.",
                    "Client presets: an obsidian base with coordinated accents and gradients.",
                  )}
          </p>
        </>
      )}
      {page === "Items" && (
        <React.Suspense fallback={<p className="area-note">{t("Items laden …", "Loading items …")}</p>}>
          <ItemDesigns t={t} profileId={bridge?.profile?.id} aiEnabled={bridge?.config?.settings?.aiEnabled !== false} />
        </React.Suspense>
      )}
      <div hidden={page !== "AI Studio"}>
        <Studio t={t} profile={bridge?.profile} aiEnabled={bridge?.config?.settings?.aiEnabled !== false} />
      </div>
      {page === "Community" && <Community b={bridge} t={t} />}
      {page === "Einstellungen" && (
        <SettingsPanel b={bridge} t={t}/>
      )}
    </section>
  );
}
