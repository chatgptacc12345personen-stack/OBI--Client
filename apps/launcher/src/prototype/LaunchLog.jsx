import React, { useEffect, useRef, useState } from "react";
import { ChevronDown, Copy, RefreshCw, Wrench, X } from "lucide-react";
import * as api from "../api";
import { phaseLabel } from "../errors";
import RepairPanel from "./RepairPanel.jsx";
import { reportSummary } from "./modReport";

/**
 * Start field on the home screen: while OBI installs and starts Minecraft (and while it runs) it shows
 * the phase and the live launcher/game log instead of dimming the client. Lines come already redacted
 * from the backend; at most 400 are kept. A crash while starting is repaired by the backend on its own, a
 * later one with the button; the card says in plain words what was wrong and what was changed. The log
 * folds away as soon as there is such a card.
 */
export default function LaunchLog({ busy, running, progress, en, profileId, onConfig, onStart, onError }) {
  const t = (de, e) => (en ? e : de);
  const [lines, setLines] = useState([]);
  const [open, setOpen] = useState(false);
  const box = useRef(null);
  const stick = useRef(true);
  const lastPhase = useRef("");
  const [exit, setExit] = useState(null); // exit code of the last run, null while none ended
  const [repair, setRepair] = useState(null); // api.RepairRun
  const [mods, setMods] = useState(null); // api.ModReport of this start
  const [showLog, setShowLog] = useState(null); // null: open unless there is a repair card
  const push = (l) => {
    const m = /^Minecraft exited: (?:Some\((-?\d+)\)|None)/.exec(l);
    if (m) setExit(m[1] === undefined ? -1 : Number(m[1]));
    setLines((cur) => [...cur.slice(-399), l]);
  };
  const crashed = !busy && !running && exit !== null && exit !== 0;
  const card = repair?.state && repair.profileId === profileId ? repair : null;
  const act = (job) => job.catch((e) => onError?.(e));
  const logOpen = showLog ?? !card;

  useEffect(() => {
    let off = () => {};
    void api.onGameLog(push).then((u) => (off = u));
    return () => off();
  }, []);
  useEffect(() => {
    const offs = [];
    let gone = false;
    const keep = (u) => (gone ? u() : offs.push(u));
    void api.onRepair((r) => {
      setRepair(r);
      if (r.state) setOpen(true);
    }).then(keep);
    void api.onModsUpdated(setMods).then(keep);
    return () => { gone = true; offs.forEach((u) => u()); };
  }, []);
  // the repair can change the memory of the profile
  const ram = JSON.stringify(repair?.rounds.flatMap((r) => r.fixes.filter((f) => f.kind === "ram")) ?? []);
  const lastRam = useRef("[]");
  useEffect(() => { if (ram !== lastRam.current) { lastRam.current = ram; onConfig?.(); } }, [ram]);
  useEffect(() => {
    if (busy) { setOpen(true); setExit(null); setMods(null); setShowLog(null); if (!running) { setLines([]); lastPhase.current = ""; } }
  }, [busy]);
  useEffect(() => {
    const ph = progress?.phase;
    if (ph && ph !== lastPhase.current) { lastPhase.current = ph; push("» " + phaseLabel(ph, en ? "en" : "de")); }
  }, [progress?.phase]);
  useEffect(() => {
    if (stick.current && box.current) box.current.scrollTop = box.current.scrollHeight;
  }, [lines]);

  if (!open && !busy && !running) return null;
  const state = running ? t("Minecraft läuft", "Minecraft is running") : busy ? (card ? t("Repariert …", "Repairing …") : t("Startet …", "Starting …")) : crashed ? t("Abgestürzt", "Crashed") : t("Beendet", "Stopped");
  return (
    <section className="launch-log glass" aria-label={t("Start-Logs", "Launch log")}>
      <header>
        <span className={"dot" + (running ? " on" : busy ? " busy" : crashed ? " bad" : "")} />
        <strong>{state}</strong>
        <small>{t("Start-Logs", "Launch log")}</small>
        <button className="icon-only" title={t("Kopieren", "Copy")} aria-label={t("Logs kopieren", "Copy log")} onClick={() => void navigator.clipboard?.writeText(lines.join("\n"))}><Copy size={14} /></button>
        {crashed && profileId && !card && <button className="quiet-button repair-start" onClick={() => void act(api.repairNow(profileId))}><Wrench size={14} />{t("Automatisch reparieren", "Repair automatically")}</button>}
        {card && <button className="quiet-button log-toggle" aria-expanded={logOpen} onClick={() => setShowLog(!logOpen)}><ChevronDown size={14} />{t("Log", "Log")}</button>}
        {!busy && !running && <button className="icon-only" aria-label={t("Schließen", "Close")} onClick={() => setOpen(false)}><X size={14} /></button>}
      </header>
      {card && <RepairPanel run={card} busy={busy} running={running} t={t} onStart={onStart} onUndo={(i) => void act(api.repairUndo(profileId, i))} />}
      {!card && mods && reportSummary(mods, t) && (
        <p className="mods-note"><RefreshCw size={13} />{reportSummary(mods, t)}. {t("Alles dazu unter Mods › Installiert.", "See Mods › Installed.")}</p>
      )}
      {logOpen &&       <pre ref={box} onScroll={(e) => { const el = e.currentTarget; stick.current = el.scrollHeight - el.scrollTop - el.clientHeight < 24; }}>
        {lines.length ? lines.join("\n") : t("Warte auf Ausgabe …", "Waiting for output …")}
      </pre>}
    </section>
  );
}
