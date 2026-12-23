import React, { useRef } from "react";
import Studio from "./Studio.jsx";
import ModLibrary from "./ModLibrary.jsx";
import Community from "./Community.jsx";
import Appearance from "./Appearance";
import { Profiles, SettingsPanel } from "./NativeAreas";
export default function Areas({ bridge, theme, onTheme, page, t, editId, onEditDone, onTour }) {
  // the studio (3D previews) only loads once you open it, then it stays so your drafts survive
  const studio = useRef(false);
  if (page === "AI Studio") studio.current = true;
  const subtitles = {
    Profile: t("Jedes Profil hat eine eigene Version, eigene Mods und Welten.", "Every profile has its own version, mods and worlds."),
    Mods: t(
      "Mods, Ressourcenpakete, Shader und Modpacks von Modrinth, passend zu deinem Profil.",
      "Mods, resource packs, shaders and modpacks from Modrinth, matched to your profile.",
    ),
    Community: t(
      "Deine Freunde und der Chat mit anderen OBI-Spielern.",
      "Your friends and the chat with other OBI players.",
    ),
    Designs: t(
      "Welt, Stil und Farbe: so sieht dein OBI aus.",
      "World, style and color: how your OBI looks.",
    ),
    Einstellungen: t(
      "Wie OBI sich verhält.",
      "How OBI behaves.",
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
        {subtitles[page] && <p>{subtitles[page]}</p>}
      </header>
      {page === "Profile" && (
        <Profiles b={bridge} t={t} editId={editId} onEditDone={onEditDone} />
      )}
      <div hidden={page !== "Mods"}>
        <ModLibrary b={bridge} t={t} />
      </div>
      {studio.current && (
        <div hidden={page !== "AI Studio"}>
          <Studio t={t} profile={bridge?.profile} aiEnabled={bridge?.config?.settings?.aiEnabled !== false} />
        </div>
      )}
      {page === "Community" && <Community b={bridge} t={t} />}
      {page === "Designs" && <Appearance b={bridge} t={t} theme={theme} onTheme={onTheme} />}
      {page === "Einstellungen" && (
        <SettingsPanel b={bridge} t={t} onTour={onTour} />
      )}
    </section>
  );
}
