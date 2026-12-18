import React, { useEffect, useState } from "react";
import { Check, Download, FolderInput, LoaderCircle, X } from "lucide-react";
import * as api from "../api";

/**
 * Import profiles from other launchers (Minecraft Launcher, NoRisk, Lunar, Prism/MultiMC, CurseForge, Modrinth App, ATLauncher).
 * OBI only reads their folders; each picked entry becomes an OBI profile with its own folder: mods (switched-off
 * ones stay off), packs, settings, server list and, if wanted, the singleplayer worlds are copied in. The size of
 * the worlds is shown before. Entries already imported (same folder and name) are skipped.
 */
export default function ImportProfiles({ b, t, onClose, welcome = false }) {
  const [list, setList] = useState(null);
  const [pick, setPick] = useState({});
  const [done, setDone] = useState(null);
  const [step, setStep] = useState("");
  const [withWorlds, setWithWorlds] = useState(true);
  const [tidied, setTidied] = useState({});
  const has = (c) => b.config.profiles.some((p) => p.name === c.name && (!p.gameDirectory || p.gameDirectory === c.gameDirectory));
  // profiles imported by an older OBI still run the old client's mods
  const ours = (c) => b.config.profiles.find((p) => p.name === c.name && !p.gameDirectory);
  const tidy = async (i, c) => {
    const n = await api.tidyImportedProfile(ours(c).id).catch(() => -1);
    setTidied((x) => ({ ...x, [i]: n < 0 ? t("Das ging nicht. Ist Minecraft noch offen?", "That did not work. Is Minecraft still open?") : n ? t(`${n} Mod(s) ausgeschaltet`, `${n} mod(s) switched off`) : t("Alles passt schon", "Everything fits already") }));
  };
  const latest = (b.versions || []).find((v) => v.type === "release")?.id || b.profile?.version || "1.21.11";

  useEffect(() => {
    api.scanImportProfiles().then((l) => {
      setList(l);
      setPick(Object.fromEntries(l.map((c, i) => [i, !has(c)])));
    }).catch(() => setList([]));
  }, []);

  // Each pick becomes an OBI profile with its own folder; mods, packs, options and servers are copied in.
  const run = async (all) => {
    const chosen = list.filter((c, i) => (all || pick[i]) && !has(c));
    const room = Math.max(0, 100 - b.config.profiles.length);
    const pairs = chosen.slice(0, room).map((c) => [c, {
      id: crypto.randomUUID(), name: c.name, version: c.version || latest, loader: c.loader,
      ram: b.config.settings.ram, jvmArgs: [], gameDirectory: "",
    }]);
    if (!pairs.length) return;
    if (!(await b.commit({ ...b.config, profiles: [...b.config.profiles, ...pairs.map(([, p]) => p)] }))) return;
    const sum = { profiles: pairs.length, mods: 0, resourcepacks: 0, shaderpacks: 0, worlds: 0, skipped: 0, own: 0, switchedOff: 0, failed: 0, worldsCopied: withWorlds };
    for (const [n, [c, p]] of pairs.entries()) {
      setStep(t(`Kopiere „${c.name}“ (${n + 1}/${pairs.length}) …`, `Copying "${c.name}" (${n + 1}/${pairs.length}) …`));
      try {
        const r = await api.importProfileContent(c.gameDirectory, c.name, p.id, withWorlds);
        sum.mods += r.mods; sum.resourcepacks += r.resourcepacks; sum.shaderpacks += r.shaderpacks; sum.skipped += r.skipped; sum.own += r.own || 0; sum.switchedOff += r.switchedOff || 0; sum.worlds += r.worlds || 0;
      } catch { sum.failed += 1; }
    }
    setStep("");
    setDone(sum);
  };
  const size = (mb) => mb >= 1024 ? `${(mb / 1024).toLocaleString(t("de-DE", "en-US"), { maximumFractionDigits: 1 })} GB` : `${Math.max(1, mb)} MB`;
  const what = (x) => [x.mods && t(`${x.mods} Mods`, `${x.mods} mods`), x.resourcepacks && `${x.resourcepacks} Resourcepacks`, x.shaderpacks && `${x.shaderpacks} Shader`,
    x.worlds && (x.worldsMb != null ? t(`${x.worlds} Welt(en), ${size(x.worldsMb)}`, `${x.worlds} world(s), ${size(x.worldsMb)}`) : t(`${x.worlds} Welt(en)`, `${x.worlds} world(s)`)),
    x.options && t("Einstellungen", "settings"), x.servers && t("Serverliste", "server list")].filter(Boolean).join(" · ");

  const fresh = list ? list.filter((c) => !has(c)).length : 0;
  // size of the worlds that would be copied (picked entries, or all new ones when nothing is picked)
  const picked = list ? list.filter((c, i) => pick[i] && !has(c)) : [];
  const worldMb = (picked.length ? picked : list ? list.filter((c) => !has(c)) : []).reduce((s, c) => s + (c.content?.worldsMb || 0), 0);
  const worldCount = (picked.length ? picked : list ? list.filter((c) => !has(c)) : []).reduce((s, c) => s + (c.content?.worlds || 0), 0);
  return (
    <div className="overlay" onClick={onClose}>
      <section className="dialog import-dialog" role="dialog" aria-modal="true" aria-labelledby="import-title" onClick={(e) => e.stopPropagation()}>
        <button className="icon-only import-close" aria-label={t("Schließen", "Close")} onClick={onClose}><X size={16} /></button>
        <FolderInput size={30} />
        <h2 id="import-title">{welcome ? t("Deine alten Profile mitnehmen?", "Bring your old profiles?") : t("Profile importieren", "Import profiles")}</h2>
        <p>{t("OBI sucht auf deinem PC nach Profilen aus dem Minecraft Launcher, NoRisk Client, Lunar, OneClient, Prism, MultiMC, CurseForge, ATLauncher und der Modrinth App. OBI übernimmt Mods, Shader, Resourcepacks, Einstellungen, Serverliste und auf Wunsch deine Welten in ein eigenes Profil, Cheat-Clients und Mods, die zum alten Client gehören, lässt es weg. Die alten Ordner bleiben unverändert.",
          "OBI looks for profiles from the Minecraft Launcher, NoRisk Client, Lunar, OneClient, Prism, MultiMC, CurseForge, ATLauncher and the Modrinth App on your PC. OBI copies mods, shaders, resource packs, settings, server list and, if you want, your worlds into its own profile and leaves out cheat clients and mods that belong to the old client. The old folders stay unchanged.")}</p>
        {!b.desktop ? <p className="area-note">{t("Nur in der Desktop-App.", "Desktop app only.")}</p>
          : list === null ? <p className="import-wait"><LoaderCircle size={16} className="spin" />{t("Suche Profile …", "Looking for profiles …")}</p>
          : step ? <p className="import-wait" role="status"><LoaderCircle size={16} className="spin" />{step}</p>
          : done ? <p className="import-done" role="status"><Check size={16} />{t(`${done.profiles} Profil(e) übernommen: ${what(done) || "nur Einstellungen"}.`, `${done.profiles} profile(s) imported: ${what(done) || "settings only"}.`)}
            {done.skipped ? " " + t(`${done.skipped} Cheat-Client(s) habe ich weggelassen.`, `I left out ${done.skipped} cheat client(s).`) : ""}
            {done.own ? " " + t(`${done.own} Mod(s) gehören zum alten Client oder laufen nur mit ihm und bleiben dort.`, `${done.own} mod(s) belong to the old client or only run with it, so they stay there.`) : ""}
            {done.switchedOff ? " " + t(`${done.switchedOff} Mod(s) sind ausgeschaltet, weil sie das OBI-Design überdecken oder oft abstürzen. Unter Mods kannst du sie einschalten.`, `${done.switchedOff} mod(s) are switched off because they cover the OBI design or crash often. You can switch them on under Mods.`) : ""}
            {done.failed ? " " + t(`${done.failed} Profil(e) konnte ich nicht kopieren.`, `${done.failed} profile(s) could not be copied.`) : ""}
            {" " + (done.worldsCopied
              ? t(`${done.worlds} Welt(en) kopiert, die Originale sind unverändert. Du findest alles unter Profile.`, `${done.worlds} world(s) copied, the originals are unchanged. You find everything under Profiles.`)
              : t("Welten bleiben im alten Ordner. Du findest alles unter Profile.", "Worlds stay in the old folder. You find everything under Profiles."))}</p>
          : list.length === 0 ? <p className="area-note">{t("Keine Profile anderer Launcher gefunden.", "No profiles of other launchers found.")}</p>
          : <>
            {worldCount > 0 && (
              <label className="check-inline import-worlds">
                <input type="checkbox" checked={withWorlds} onChange={(e) => setWithWorlds(e.target.checked)} />
                {t(`Welten mitkopieren: ${worldCount} Welt(en), zusammen ${size(worldMb)}`, `Copy worlds too: ${worldCount} world(s), ${size(worldMb)} in total`)}
              </label>
            )}
            <button className="launch import-all" disabled={!fresh} onClick={() => run(true)}><Download size={16} />{fresh ? t(`Alle ${fresh} automatisch übernehmen`, `Import all ${fresh} automatically`) : t("Schon alles übernommen", "Everything is already imported")}</button>
            <div className="import-list">
              {list.map((c, i) => (
                <div key={i} className="import-entry"><label className={"import-row" + (has(c) ? " done" : "")}>
                  <input type="checkbox" disabled={has(c)} checked={!!pick[i] && !has(c)} onChange={(e) => setPick({ ...pick, [i]: e.target.checked })} />
                  <span>
                    <strong>{c.name}</strong>
                    <small>{c.source} · {c.version || latest} · {c.loader}{has(c) ? " · " + t("schon da", "already there") : ""}</small>
                    {c.content && what(c.content) && <small>{what(c.content)}</small>}
                    {c.content?.own > 0 && <small className="muted">{t(`${c.content.own} Mods vom alten Client bleiben dort`, `${c.content.own} mods of the old client stay there`)}</small>}
                    {c.note && <small className="muted">{c.note}</small>}
                  </span>
                </label>
                {ours(c) && (tidied[i] ? <small role="status">{tidied[i]}</small> : <button className="quiet-button" title={t("Schaltet Mods des alten Clients und solche aus, die das OBI-Design überdecken. Gelöscht wird nichts.", "Switches off mods of the old client and those that cover the OBI design. Nothing is deleted.")} onClick={() => tidy(i, c)}>{t("Mods ans OBI-Design anpassen", "Fit mods to the OBI design")}</button>)}</div>
              ))}
            </div>
            <button className="quiet-button" disabled={!list.some((c, i) => pick[i] && !has(c))} onClick={() => run(false)}>{t("Nur ausgewählte übernehmen", "Import selected only")}</button>
          </>}
      </section>
    </div>
  );
}
