import React, { useEffect, useRef, useState } from "react";
import { Check, Copy, LoaderCircle, Undo2, Wrench, X } from "lucide-react";
import * as api from "../api";
import { phaseLabel } from "../errors";

/**
 * Start field on the home screen: while OBI installs and starts Minecraft (and while it runs) it shows
 * the phase and the live launcher/game log instead of dimming the client. Lines come already redacted
 * from the backend; at most 400 are kept. After a crash "Automatisch reparieren" looks for known causes and
 * fixes them one by one, each with an undo; what it does not recognise it says so.
 */
const CAUSE = {
  "missing-dependency": ["Einer Mod fehlt eine andere Mod, die sie braucht.", "A mod is missing another mod it needs."],
  "wrong-minecraft": ["Eine Mod ist für eine andere Minecraft-Version gebaut.", "A mod is built for another Minecraft version."],
  incompatible: ["Zwei Mods vertragen sich nicht.", "Two mods do not work together."],
  mixin: ["Eine Mod greift in Minecraft ein und ist dabei abgestürzt.", "A mod crashed while changing Minecraft."],
  "broken-jar": ["Eine Mod-Datei ist kaputt.", "A mod file is broken."],
  memory: ["Dem Spiel ist der Arbeitsspeicher ausgegangen.", "The game ran out of memory."],
  java: ["Das Java auf deinem PC passt nicht oder ist kaputt.", "The Java on your PC does not fit or is broken."],
};

export default function LaunchLog({ busy, running, progress, en, profileId, onConfig }) {
  const t = (de, e) => (en ? e : de);
  const [lines, setLines] = useState([]);
  const [open, setOpen] = useState(false);
  const box = useRef(null);
  const stick = useRef(true);
  const lastPhase = useRef("");
  const [exit, setExit] = useState(null); // exit code of the last run, null while none ended
  const [repair, setRepair] = useState(null); // null | "busy" | findings[]
  const [applied, setApplied] = useState({}); // index -> true
  const push = (l) => {
    const m = /^Minecraft exited: (?:Some\((-?\d+)\)|None)/.exec(l);
    if (m) setExit(m[1] === undefined ? -1 : Number(m[1]));
    setLines((cur) => [...cur.slice(-399), l]);
  };
  const crashed = !busy && !running && exit !== null && exit !== 0;
  const diagnose = async () => {
    if (!profileId) return;
    setRepair("busy");
    setApplied({});
    try { setRepair(await api.repairDiagnose(profileId)); } catch { setRepair([]); }
  };
  const apply = async (i, f, undo) => {
    try {
      await api.repairApply(profileId, f, undo);
      setApplied((a) => ({ ...a, [i]: !undo }));
      if (f.kind === "ram") onConfig?.();
    } catch (e) {
      push("Repair: " + String(e));
    }
  };
  const fixLabel = (f) => f.kind === "disableMod" ? t(`„${f.name}“ ausschalten`, `Turn off "${f.name}"`)
    : f.kind === "ram" ? t(`Arbeitsspeicher von ${f.from / 1024} auf ${f.to / 1024} GB`, `Memory from ${f.from / 1024} to ${f.to / 1024} GB`)
    : t("Mojangs eigenes Java nutzen", "Use Mojang's own Java");

  useEffect(() => {
    let off = () => {};
    void api.onGameLog(push).then((u) => (off = u));
    return () => off();
  }, []);
  useEffect(() => {
    if (busy) { setOpen(true); setExit(null); setRepair(null); if (!running) { setLines([]); lastPhase.current = ""; } }
  }, [busy]);
  useEffect(() => {
    const ph = progress?.phase;
    if (ph && ph !== lastPhase.current) { lastPhase.current = ph; push("» " + phaseLabel(ph, en ? "en" : "de")); }
  }, [progress?.phase]);
  useEffect(() => {
    if (stick.current && box.current) box.current.scrollTop = box.current.scrollHeight;
  }, [lines]);

  if (!open && !busy && !running) return null;
  const state = running ? t("Minecraft läuft", "Minecraft is running") : busy ? t("Startet …", "Starting …") : crashed ? t("Abgestürzt", "Crashed") : t("Beendet", "Stopped");
  return (
    <section className="launch-log glass" aria-label={t("Start-Logs", "Launch log")}>
      <header>
        <span className={"dot" + (running ? " on" : busy ? " busy" : crashed ? " bad" : "")} />
        <strong>{state}</strong>
        <small>{t("Start-Logs", "Launch log")}</small>
        <button className="icon-only" title={t("Kopieren", "Copy")} aria-label={t("Logs kopieren", "Copy log")} onClick={() => void navigator.clipboard?.writeText(lines.join("\n"))}><Copy size={14} /></button>
        {crashed && profileId && repair === null && <button className="quiet-button repair-start" onClick={() => void diagnose()}><Wrench size={14} />{t("Automatisch reparieren", "Repair automatically")}</button>}
        {!busy && !running && <button className="icon-only" aria-label={t("Schließen", "Close")} onClick={() => setOpen(false)}><X size={14} /></button>}
      </header>
      {crashed && repair !== null && (
        <div className="repair" role="status">
          {repair === "busy" ? <p><LoaderCircle size={14} className="spin" />{t("Lese die Logs …", "Reading the logs …")}</p>
            : repair.length === 0 ? <p>{t("Ich habe keine bekannte Ursache gefunden und ändere darum nichts. Kopier die Logs oben rechts, wenn du Hilfe suchst.", "I found no known cause, so I change nothing. Copy the log (top right) if you look for help.")}</p>
            : repair.map((f, i) => (
              <div className="repair-item" key={i}>
                <div>
                  <strong>{(CAUSE[f.cause] || ["Unbekannte Ursache.", "Unknown cause."])[en ? 1 : 0]}</strong>
                  <small title={f.evidence}>{f.evidence}</small>
                </div>
                {f.fix ? (applied[i]
                  ? <><span className="repair-done"><Check size={13} />{t("Erledigt", "Done")}</span><button className="quiet-button" onClick={() => void apply(i, f.fix, true)}><Undo2 size={13} />{t("Rückgängig", "Undo")}</button></>
                  : <button className="launch" onClick={() => void apply(i, f.fix, false)}>{fixLabel(f.fix)}</button>)
                  : <small className="muted">{t("Dafür kenne ich keine sichere Reparatur.", "I know no safe fix for this.")}</small>}
              </div>
            ))}
          {Array.isArray(repair) && repair.some((f, i) => applied[i]) && <p className="muted">{t("Starte Minecraft jetzt neu. Ausgeschaltete Mods schaltest du unter Mods wieder ein.", "Start Minecraft again now. Turned-off mods can be switched on again under Mods.")}</p>}
        </div>
      )}
      <pre ref={box} onScroll={(e) => { const el = e.currentTarget; stick.current = el.scrollHeight - el.scrollTop - el.clientHeight < 24; }}>
        {lines.length ? lines.join("\n") : t("Warte auf Ausgabe …", "Waiting for output …")}
      </pre>
    </section>
  );
}
