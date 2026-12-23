import React from "react";
import { Check, CircleHelp, LoaderCircle, TriangleAlert, Undo2, Wrench } from "lucide-react";
import { reportRows, reportSummary } from "./modReport";

/** What went wrong, in plain words. The name of the mod comes from the log. */
const CAUSE = {
  "missing-dependency": (m) => [`${m} braucht eine andere Mod, die gefehlt hat.`, `${m} needs another mod that was missing.`],
  "wrong-minecraft": (m) => [`${m} ist für eine andere Minecraft-Version gebaut.`, `${m} is built for another Minecraft version.`],
  incompatible: (m) => [`${m} verträgt sich nicht mit einer anderen Mod.`, `${m} does not work together with another mod.`],
  mixin: (m) => [`${m} ist beim Laden abgestürzt.`, `${m} crashed while loading.`],
  entrypoint: (m) => [`${m} ist beim Laden abgestürzt.`, `${m} crashed while loading.`],
  "broken-jar": (m) => [`Die Datei von ${m} ist kaputt.`, `The file of ${m} is broken.`],
  "after-update": () => ["Nach dem Mod-Update ist das Spiel nicht mehr gestartet.", "The game no longer started after the mod update."],
  memory: () => ["Dem Spiel ist der Arbeitsspeicher ausgegangen.", "The game ran out of memory."],
  java: () => ["Das Java auf deinem PC passt nicht oder ist kaputt.", "The Java on your PC does not fit or is broken."],
};
const cause = (r, t) => t(...(CAUSE[r.cause] || (() => ["Unbekannte Ursache.", "Unknown cause."]))(r.name ? `„${r.name}“` : t("Eine Mod", "A mod")));

function fixText(f, round, t) {
  switch (f.kind) {
    case "disableMod": return t(`„${f.name}“ ausgeschaltet`, `Turned “${f.name}” off`);
    case "restoreMod": return t(`„${f.name}“ auf die vorige Version zurückgesetzt`, `Put “${f.name}” back to its previous version`);
    case "ram": return t(`Arbeitsspeicher von ${f.from / 1024} auf ${f.to / 1024} GB geändert`, `Memory changed from ${f.from / 1024} to ${f.to / 1024} GB`);
    case "officialJava": return t("Mojangs eigenes Java eingestellt", "Switched to Mojang's own Java");
    case "undoUpdate": return t("Letztes Mod-Update zurückgenommen", "Took the last mod update back");
    default: return round.report ? reportSummary(round.report, t) : t("Mods aktualisiert", "Updated the mods");
  }
}

/** One card for the whole repair: what was wrong, what OBI changed, one undo per change. */
export default function RepairPanel({ run, busy, running, t, onUndo, onStart }) {
  const n = run.rounds.length;
  const working = busy && !running && ["working", "restarting"].includes(run.state);
  // the start after the repair did not even get to the game (no internet, ...)
  const state = run.state === "restarting" && !busy ? "ready" : run.state;
  const [tone, title, text] = working
    ? ["work", run.state === "restarting" || n ? t("Fehler gefunden, OBI startet Minecraft neu", "Found it, OBI starts Minecraft again") : t("Minecraft ist abgestürzt, OBI sucht den Fehler", "Minecraft crashed, OBI is looking for the cause"),
        n ? t(`Versuch ${n} von 3`, `Attempt ${n} of 3`) : t("Du musst nichts tun.", "You do not need to do anything.")]
    : state === "fixed" ? ["good", t("Startfehler behoben", "Start problem fixed"), t("Minecraft startet wieder.", "Minecraft starts again.")]
    : state === "restarting" ? ["work", t("Fehler gefunden, Minecraft lädt", "Found it, Minecraft is loading"), t(`Versuch ${n} von 3`, `Attempt ${n} of 3`)]
    : state === "ready" ? ["good", t("Repariert", "Repaired"), t("Starte Minecraft jetzt neu.", "Start Minecraft again now.")]
    : state === "stuck" ? ["bad", t("Minecraft startet noch nicht", "Minecraft does not start yet"), t("OBI hat geändert, was es sicher ändern kann. Kopiere die Logs, wenn du Hilfe suchst.", "OBI changed what it can change safely. Copy the log if you look for help.")]
    : ["none", t("Keine bekannte Ursache gefunden", "No known cause found"), t("Darum hat OBI nichts verändert. Kopiere die Logs, wenn du Hilfe suchst.", "So OBI changed nothing. Copy the log if you look for help.")];
  const Icon = { work: LoaderCircle, good: Check, bad: TriangleAlert, none: CircleHelp }[tone];
  return (
    <div className={"repair is-" + tone} role="status">
      <div className="repair-head">
        <span className="repair-badge"><Icon size={17} className={tone === "work" ? "spin" : ""} /></span>
        <div>
          <strong>{title}</strong>
          <small>{text}</small>
        </div>
        {!busy && state === "ready" && <button className="launch" onClick={onStart}>{t("Minecraft starten", "Start Minecraft")}</button>}
      </div>
      {n > 0 && (
        <ol>
          {run.rounds.map((r, i) => (
            <li key={i}>
              <Wrench size={14} />
              <div>
                <strong>{cause(r, t)}</strong>
                {r.fixes.map((f, k) => <span key={k}>{fixText(f, r, t)}</span>)}
                {(r.report || r.evidence) && (
                  <details>
                    <summary>{t("Einzelheiten", "Details")}</summary>
                    {r.report && <ul>{reportRows(r.report, t).map(([kind, c, what]) => <li key={kind + c.file}><b>{c.title}</b> {what}</li>)}</ul>}
                    {r.evidence && <code>{r.evidence}</code>}
                  </details>
                )}
              </div>
              {!busy && r.fixes.every((f) => f.kind !== "undoUpdate") && (
                <button className="quiet-button" onClick={() => onUndo(i)}><Undo2 size={13} />{t("Rückgängig", "Undo")}</button>
              )}
            </li>
          ))}
        </ol>
      )}
      {run.left && !working && (
        <p className="repair-left">
          {cause(run.left, t)} {t("Dafür kennt OBI keine sichere Reparatur.", "OBI knows no safe fix for this.")}
          <code>{run.left.evidence}</code>
        </p>
      )}
    </div>
  );
}
