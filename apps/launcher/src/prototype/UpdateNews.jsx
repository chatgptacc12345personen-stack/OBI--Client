import React, { useEffect, useRef } from "react";
import { Download } from "lucide-react";
import picture from "../../../../assets/branding/update.jpg";
import * as api from "../api";

/** The big message about a new version. It opens by itself only once per version; later the button in the rail stays. */
export default function UpdateNews({ updater, running, t }) {
  const { phase, next, pct, portable } = updater.state;
  const busy = phase === "downloading" || phase === "installing";
  const main = useRef(null);
  useEffect(() => {
    const origin = document.activeElement;
    main.current?.focus();
    return () => origin?.focus?.();
  }, []);
  useEffect(() => {
    const esc = (e) => e.key === "Escape" && !busy && updater.closeNews();
    document.addEventListener("keydown", esc);
    return () => document.removeEventListener("keydown", esc);
  }, [busy]);
  return (
    <div className="overlay update-overlay">
      <section className="dialog update-dialog" role="dialog" aria-modal="true" aria-labelledby="update-title">
        <div className="update-picture"><img src={picture} alt="" /></div>
        <div className="update-text">
        <h2 id="update-title">{t(`OBI ${next} ist da`, `OBI ${next} is here`)}</h2>
        <p role="status">
          {phase === "error"
            ? t("Das Update ließ sich nicht installieren. Versuche es später noch einmal.", "The update could not be installed. Please try again later.")
            : phase === "installing"
              ? t("Wird installiert, OBI startet gleich neu …", "Installing, OBI restarts in a moment …")
              : busy
                ? t("Wird geladen …", "Downloading …") + (pct != null ? ` ${pct} %` : "")
                : portable
                  ? t("Du nutzt die ZIP-Version. Sie kann sich nicht selbst aktualisieren: Lade die neue Version auf der OBI-Seite. Deine Profile bleiben, wie sie sind.", "You use the ZIP version. It cannot update itself: download the new version from the OBI website. Your profiles stay as they are.")
                : running
                  ? t("Minecraft läuft noch. Beende erst das Spiel, dann kannst du das Update installieren.", "Minecraft is still running. Close the game first, then you can install the update.")
                  : t("OBI lädt das Update, installiert es und startet neu. Deine Profile bleiben, wie sie sind.", "OBI downloads the update, installs it and restarts. Your profiles stay as they are.")}
        </p>
        </div>
        <div className="update-actions">
          <button ref={main} className="primary" disabled={busy || (running && !portable)} onClick={updater.install}>
            <Download size={17} /> {portable ? t("Neue Version laden", "Download the new version") : t("Jetzt aktualisieren", "Update now")}
          </button>
          <button onClick={() => void api.openSite("updates.html")}>{t("Was ist neu?", "What is new?")}</button>
          <button disabled={busy} onClick={updater.closeNews}>{t("Später", "Later")}</button>
        </div>
      </section>
    </div>
  );
}
