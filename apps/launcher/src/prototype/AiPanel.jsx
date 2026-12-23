import React, { useEffect, useState } from "react";
import * as api from "../api";

/** Settings row for the studio AI: on/off and whether the OBI AI server is reachable. */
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
  const line = !st
    ? t("Nur in der Desktop-App verfügbar.", "Only available in the desktop app.")
    : !on
      ? t("Ausgeschaltet. Es wird nichts an die KI gesendet.", "Turned off. Nothing is sent to the AI.")
      : st.ready
        ? t("Bereit.", "Ready.")
        : t("Gerade nicht erreichbar.", "Not reachable right now.");
  return (
    <>
      <button className="setting-row" role="switch" aria-checked={on} disabled={!b.desktop} onClick={toggle}>
        <span>{t("KI im AI Studio", "AI in the AI Studio")}</span>
        <span className={"switch " + (on ? "on" : "")}>
          <i />
        </span>
      </button>
      <p className="area-note setting-note">
        <span role="status">{line}</span>{" "}
        {st && on && !st.ready && <button className="link-button" onClick={refresh}>{t("Erneut prüfen", "Check again")}</button>}{" "}
        {t("An den OBI-Server gehen nur deine Wünsche, Bilder, die du anhängst, und das aktuelle Design.", "Only your wishes, pictures you attach and the current design go to the OBI server.")}
      </p>
    </>
  );
}
