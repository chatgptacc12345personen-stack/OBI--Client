import React, { useCallback, useEffect, useState } from "react";
import { LoaderCircle, RefreshCw, TriangleAlert, Undo2 } from "lucide-react";
import * as api from "../api";
import { offReason, reportRows, reportSummary } from "./modReport";

/**
 * Top of "Installiert": all mods of the profile are kept at the newest version that fits its Minecraft
 * version. Shows when it was last checked, what changed (with undo) and which mods had to be switched off.
 */
export default function ModUpdates({ b, t, profile, installed, working, setWorking, onDone, onTurnOn }) {
  const en = b.config.settings.language === "en";
  const auto = b.config.settings.modUpdates;
  const [st, setSt] = useState(null);
  const [progress, setProgress] = useState(null);
  const load = useCallback(() => {
    api.modsUpdateState(profile.id).then(setSt).catch(() => setSt(null));
  }, [profile.id]);
  useEffect(load, [load, installed]);
  const busy = working === "updates";
  async function job(run) {
    setWorking("updates");
    const off = await api.onInstallProgress(setProgress);
    try {
      await run();
    } catch (e) {
      b.fail(e);
    } finally {
      off();
      setProgress(null);
      setWorking("");
      onDone();
      load();
    }
  }
  const when = (s) => {
    const d = new Date(s * 1000);
    const time = d.toLocaleTimeString(en ? "en" : "de", { hour: "2-digit", minute: "2-digit" });
    return d.toDateString() === new Date().toDateString()
      ? t(`heute um ${time}`, `today at ${time}`)
      : t(`am ${d.toLocaleDateString("de")} um ${time}`, `on ${d.toLocaleDateString("en")} at ${time}`);
  };
  const own = !!profile.gameDirectory;
  const checked = st?.lastCheck ? t(`Zuletzt geprüft ${when(st.lastCheck)}.`, `Last checked ${when(st.lastCheck)}.`) : t("Noch nicht geprüft.", "Not checked yet.");
  const mode = own
    ? t("Dieses Profil nutzt einen eigenen Spielordner. Dort ändert OBI nur etwas, wenn du es anstößt.", "This profile uses its own game folder. OBI only changes it when you ask.")
    : st?.paused
      ? t("Pausiert, weil du ein Update zurückgenommen hast. „Jetzt aktualisieren“ macht weiter.", "Paused because you took an update back. “Update now” continues.")
      : auto
        ? t(`Vor dem Start holt OBI die neueste Version für Minecraft ${profile.version} und ergänzt, was fehlt.`, `Before a start OBI gets the newest version for Minecraft ${profile.version} and adds what is missing.`)
        : t("Aus. OBI aktualisiert nur, wenn du es anstößt.", "Off. OBI only updates when you ask.");
  const change = st?.lastChange;
  // still switched off, and still there
  const off = (change?.switchedOff ?? []).map((c) => [c, installed.find((m) => m.fileName === c.file && m.enabled === false)]).filter(([, m]) => m);
  const unknown = (st?.last?.unknown ?? []).filter((n) => !off.some(([c]) => c.title === n));
  return (
    <section className="mod-updates" aria-label={t("Mods aktuell halten", "Keep mods up to date")}>
      <div className="mod-updates-head">
        <span className="repair-badge"><RefreshCw size={17} /></span>
        <div>
          <strong>{t("Mods automatisch aktuell halten", "Keep mods up to date automatically")}</strong>
          <small>{mode}<br />{checked}</small>
        </div>
        <button className="quiet-button" disabled={!!working || b.busy} onClick={() => void job(() => api.modsUpdate(profile.id))}>
          {busy ? <LoaderCircle size={14} className="spin" /> : <RefreshCw size={14} />}
          {busy ? (progress?.total > 1 ? t(`${progress.completed} von ${progress.total}`, `${progress.completed} of ${progress.total}`) : t("Prüfe …", "Checking …")) : t("Jetzt aktualisieren", "Update now")}
        </button>
        {!own && (
          <button className={"mod-switch" + (auto ? " on" : "")} role="switch" aria-checked={auto} aria-label={t("Mods automatisch aktuell halten", "Keep mods up to date automatically")} onClick={() => void b.setting("modUpdates", !auto)}>
            <i />
          </button>
        )}
      </div>
      {off.length > 0 && (
        <ul className="mod-off-list">
          {off.map(([c, m]) => (
            <li key={c.file}>
              <TriangleAlert size={15} />
              <div>
                <strong>{t(`${c.title} ist aus`, `${c.title} is off`)}</strong>
                <small>{offReason(c, change, t)}. {t("Sonst würde das Spiel nicht starten.", "Otherwise the game would not start.")}</small>
              </div>
              <button className="quiet-button" disabled={!!working} onClick={() => onTurnOn(m)}>{t("Trotzdem einschalten", "Turn on anyway")}</button>
            </li>
          ))}
        </ul>
      )}
      {change && (
        <details className="mod-last">
          <summary>
            <span><b>{when(change.checkedAt).replace(/^./, (c) => c.toUpperCase())}:</b> {reportSummary(change, t)}</span>
            <em>{t("Anzeigen", "Show")}</em>
          </summary>
          <ul>
            {reportRows(change, t).map(([kind, c, what]) => <li key={kind + c.file} className={"is-" + kind}><b>{c.title}</b><span>{what}</span></li>)}
          </ul>
          {change.backup && (
            <button className="quiet-button" disabled={!!working || b.busy} onClick={() => void job(() => api.modsUpdateUndo(profile.id))}><Undo2 size={13} />{t("Dieses Update zurücknehmen", "Take this update back")}</button>
          )}
        </details>
      )}
      {st?.last?.failed.length > 0 && <p>{t(`Nicht geladen, die alte Version bleibt: ${st.last.failed.join(", ")}.`, `Not downloaded, the old version stays: ${st.last.failed.join(", ")}.`)}</p>}
      {unknown.length > 0 && <p>{t(`Bei Modrinth nicht gefunden, bleibt unverändert: ${unknown.join(", ")}.`, `Not found on Modrinth, stays as it is: ${unknown.join(", ")}.`)}</p>}
    </section>
  );
}
