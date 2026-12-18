import React, { useEffect, useState } from "react";
import * as api from "../api";

/** Settings section for the Studio AI: on/off and whether the OBI AI server is reachable. */
export default function AiPanel({ b, t }) {
  const on = b.config.settings.aiEnabled;
  const [st, setSt] = useState(null);
  const refresh = () => api.aiStatus().then(setSt).catch(() => setSt(null));
  useEffect(() => {
    refresh();
  }, []);
  const toggle = async () => {
    if (!(await b.commit({ ...b.config, settings: { ...b.config.settings, aiEnabled: !on } }))) return;
    setTimeout(refresh, 200);
  };
  let line = t("Nur in der Desktop-App verfügbar.", "Only available in the desktop app.");
  if (st) {
    if (!on) line = t("Ausgeschaltet. Es wird nichts an die KI gesendet.", "Turned off. Nothing is sent to the AI.");
    else if (st.ready) line = t("Bereit · OBI-KI online", "Ready · OBI AI online");
    else line = t("Gerade nicht erreichbar. Ohne KI ändert das Studio nichts von selbst.", "Not reachable right now. Without the AI the studio changes nothing by itself.");
  }
  return (
    <section className="glass settings-panel">
      <h2>{t("Studio-KI", "Studio AI")}</h2>
      <button className="setting-row" role="switch" aria-checked={on} disabled={!b.desktop} onClick={toggle}>
        <span>{t("KI-Vorschläge in Studio", "AI proposals in Studio")}</span>
        <span className={"switch " + (on ? "on" : "")}>
          <i />
        </span>
      </button>
      <p className="area-note" role="status">{line}</p>
      {st && on && !st.ready && (
        <div className="native-actions">
          <button className="quiet-button" onClick={refresh}>{t("Erneut prüfen", "Check again")}</button>
        </div>
      )}
      <p className="area-note">
        {t(
          "Die OBI-KI läuft auf dem OBI-Server. Gesendet werden nur deine Wünsche im Studio und das aktuelle Design, keine Konto- oder PC-Daten. Sie erzeugt Pläne für Designs, keine Bilder oder Sounds. Nichts muss heruntergeladen werden.",
          "The OBI AI runs on the OBI server. Only your Studio wishes and the current design are sent, no account or PC data. It plans designs, no images or sounds. Nothing to download.",
        )}
      </p>
    </section>
  );
}
