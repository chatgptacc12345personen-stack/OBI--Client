import React, { useEffect, useRef, useState } from "react";
import { Plus, Check, ImagePlus, RotateCcw, SlidersHorizontal, FolderInput, Copy, Trash2, Download, Compass } from "lucide-react";
import { createProfile, removeProfile, defaultSettings } from "../../../../packages/configuration";
import AiPanel from "./AiPanel";
import { profileImages } from "./profileImages";
import { PICTURE_ACCEPT } from "../studio/picture";
import { copyPicture, removePicture, savePicture, usePictures } from "./profilePictures";

const LOADERS = { vanilla: "Vanilla", fabric: "Fabric", quilt: "Quilt", neoforge: "NeoForge", forge: "Forge" };

/** Profiles: pick one, change its version, everything else is behind "Edit". */
export function Profiles({ b, t, editId, onEditDone }) {
  const all = b.config.profiles, profiles = b.shown;
  const copyOf = (p) => ({ ...p, jvmArgs: [...p.jvmArgs] });
  const [draft, setDraft] = useState(() => {
    const p = profiles.find((x) => x.id === editId);
    return p ? copyOf(p) : null;
  });
  const own = usePictures();
  const pics = profileImages(profiles, own);
  const [note, setNote] = useState("");
  const form = useRef(null);
  const known = !!draft && profiles.some((p) => p.id === draft.id);
  const releases = b.versions.filter((v) => v.type === "release");
  useEffect(() => { onEditDone?.(); }, []);
  useEffect(() => { if (draft) form.current?.scrollIntoView({ block: "nearest" }); }, [draft?.id]);
  const set = (x) => setDraft({ ...draft, ...x });

  const paint = async (id, file) => {
    if (!file) return;
    setNote("");
    try {
      await savePicture(id, file);
      await b.commit(b.config); // a fresh install has not saved its first profile yet
    } catch (e) {
      setNote(e.message === "size"
        ? t("Das Bild ist zu groß, höchstens 40 MB.", "The picture is too big, 40 MB at most.")
        : e.message === "full"
          ? t("Kein Platz mehr für eigene Bilder. Setze ein anderes Profil auf das OBI-Bild zurück.", "No room left for own pictures. Put another profile back to the OBI picture.")
          : t("Dieses Bild kann OBI nicht lesen. Nimm PNG, JPG oder WebP.", "OBI cannot read this picture. Use PNG, JPG or WebP."));
    }
  };
  const save = async (e) => {
    e.preventDefault();
    const next = known ? all.map((p) => (p.id === draft.id ? draft : p)) : [...all, draft];
    if (await b.commit({ ...b.config, profiles: next })) setDraft(null);
  };
  const duplicate = async (p) => {
    const id = b.idStart + crypto.randomUUID();
    copyPicture(p.id, id);
    if (await b.commit({ ...b.config, profiles: [...all, { ...copyOf(p), id, name: p.name.slice(0, 70) + " (Copy)" }] })) setDraft(null);
  };
  const drop = async (p) => {
    if (!confirm(t("Profil löschen? Spieldateien bleiben erhalten.", "Delete profile? Game files are kept."))) return;
    removePicture(p.id);
    const next = removeProfile(b.config, p.id);
    if (p.id === b.config.activeProfile) next.activeProfile = profiles.find((x) => x.id !== p.id).id; // stay on this side of OBI
    if (await b.commit(next)) setDraft(null);
  };
  const versions = (value) => (
    <>
      {!value && <option value="">{t("Version wählen", "Pick version")}</option>}
      {value && !releases.some((v) => v.id === value) && <option>{value}</option>}
      {releases.map((v) => <option key={v.id}>{v.id}</option>)}
    </>
  );

  return (
    <>
      <div className="area-toolbar profile-toolbar">
        <button className="quiet-button" disabled={b.busy} onClick={() => setDraft({ ...createProfile(b.config.settings.ram), name: t("Neues Profil", "New profile"), version: releases[0]?.id || "" })}>
          <Plus size={14} />{t("Profil erstellen", "Create profile")}
        </button>
        <button className="quiet-button" disabled={b.busy} onClick={() => b.openImport?.()}>
          <FolderInput size={14} />{t("Aus anderen Clients importieren", "Import from other clients")}
        </button>
      </div>

      {draft && (
        <form ref={form} className="glass native-editor" onSubmit={save}>
          <h2>{known ? t("Profil bearbeiten", "Edit profile") : t("Neues Profil", "New profile")}</h2>
          <div className="native-fields">
            <label>{t("Name", "Name")}
              <input required maxLength={80} value={draft.name} onChange={(e) => set({ name: e.target.value })} />
            </label>
            <label>Minecraft
              <select required value={draft.version} onChange={(e) => set({ version: e.target.value })}>{versions(draft.version)}</select>
            </label>
            <label>{t("Modloader (für Mods meist Fabric)", "Mod loader (for mods usually Fabric)")}
              <select value={draft.loader} onChange={(e) => set({ loader: e.target.value })}>
                {Object.entries(LOADERS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
              </select>
            </label>
            <label>{t("Arbeitsspeicher", "Memory")} · {draft.ram / 1024} GB
              <input type="range" min={1024} max={16384} step={512} value={draft.ram} onChange={(e) => set({ ram: +e.target.value })} />
            </label>
          </div>
          <details className="tool-more">
            <summary>{t("Mehr: Bild, Ordner, duplizieren, löschen", "More: picture, folder, duplicate, delete")}</summary>
            {known && (
              <div className="profile-tools">
                <label className="quiet-button profile-picture">
                  <ImagePlus size={14} />{t("Eigenes Bild", "Own picture")}
                  <input type="file" accept={PICTURE_ACCEPT} aria-label={t("Hintergrundbild von ", "Background picture of ") + draft.name} onChange={(e) => { void paint(draft.id, e.target.files[0]); e.target.value = ""; }} />
                </label>
                {own[draft.id] && <button type="button" className="quiet-button" onClick={() => { setNote(""); removePicture(draft.id); }}><RotateCcw size={14} />{t("Zurück zum OBI-Bild", "Back to the OBI picture")}</button>}
                <button type="button" className="quiet-button" disabled={b.busy} onClick={() => duplicate(profiles.find((p) => p.id === draft.id))}><Copy size={14} />{t("Duplizieren", "Duplicate")}</button>
                {draft.id === b.profile.id && (
                  <button type="button" className="quiet-button" title={t("Passiert beim Spielstart von selbst. Hier geht es schon vorher.", "Happens by itself when you start the game. Here you can do it earlier.")} disabled={b.busy || !b.desktop || !b.profile.version} onClick={b.install}><Download size={14} />{t("Spieldateien vorab laden", "Download game files now")}</button>
                )}
                <button type="button" className="quiet-button is-danger" disabled={b.busy || profiles.length === 1} onClick={() => drop(draft)}><Trash2 size={14} />{t("Löschen", "Delete")}</button>
              </div>
            )}
            <div className="native-fields">
              <label className="span-2">{t("Spielverzeichnis (optional)", "Game directory (optional)")}
                <input value={draft.gameDirectory || ""} maxLength={260} placeholder={t("Leer = eigener OBI-Ordner für dieses Profil", "Empty = separate OBI folder for this profile")} pattern="^$|^[A-Za-z]:[\\/].*" title={t("Absoluter Pfad, z. B. C:\\Games\\Survival", "Absolute path, e.g. C:\\Games\\Survival")} onChange={(e) => set({ gameDirectory: e.target.value.trim() })} />
                <small>{t("Hier liegen Welten, Mods und Optionen dieses Profils.", "Worlds, mods and options of this profile live here.")}</small>
              </label>
              <label className="span-2">{t("JVM-Argumente, eins pro Zeile", "JVM arguments, one per line")}
                <textarea value={draft.jvmArgs.join("\n")} onChange={(e) => set({ jvmArgs: e.target.value.split("\n").filter(Boolean) })} />
              </label>
            </div>
          </details>
          {note && <p className="area-note" role="status">{note}</p>}
          <div className="native-actions">
            <button type="button" className="quiet-button" onClick={() => setDraft(null)}>{t("Abbrechen", "Cancel")}</button>
            <button className="launch" disabled={b.busy}>{t("Profil speichern", "Save profile")}</button>
          </div>
        </form>
      )}

      <div className="profile-grid">
        {profiles.map((p) => (
          <article key={p.id} className={"profile-tile profile-auto glass " + (p.id === b.profile.id ? "picked" : "")}>
            <button className="profile-select" disabled={b.busy} onClick={() => b.select(p.id)}>
              <div className="profile-art photo-art">
                <img src={pics[p.id]} alt="" />
                <span>{p.version || t("Keine Version", "No version")} · {LOADERS[p.loader]}</span>
              </div>
              <div className="tile-caption">
                <h3>{p.name}</h3>
                <span className="selection-label">{p.id === b.profile.id ? <><Check size={14} />{t("Ausgewählt", "Selected")}</> : t("Profil auswählen", "Select profile")}</span>
              </div>
            </button>
            <div className="native-actions">
              <select className="tile-version" aria-label={t("Minecraft-Version von ", "Minecraft version of ") + p.name} disabled={b.busy} value={p.version}
                onChange={(e) => b.commit({ ...b.config, profiles: all.map((x) => (x.id === p.id ? { ...x, version: e.target.value } : x)) })}>{versions(p.version)}</select>
              <button className="quiet-button" disabled={b.busy} aria-label={t("Bearbeiten: ", "Edit: ") + p.name} onClick={() => setDraft(copyOf(p))}><SlidersHorizontal size={14} />{t("Bearbeiten", "Edit")}</button>
            </div>
          </article>
        ))}
      </div>
    </>
  );
}

/** Settings: everyday switches, help. What you hardly ever need is folded. */
export function SettingsPanel({ b, t, onTour }) {
  const s = b.config.settings;
  const toggle = (label, key) => (
    <button className="setting-row" role="switch" aria-checked={s[key]} onClick={() => b.setting(key, !s[key])}>
      <span>{label}</span>
      <span className={"switch " + (s[key] ? "on" : "")}><i /></span>
    </button>
  );
  return (
    <div className="settings-grid">
      <section className="glass settings-panel">
        <h2>{t("Allgemein", "General")}</h2>
        <label className="setting-row">{t("Sprache", "Language")}
          <select value={s.language} onChange={(e) => b.setting("language", e.target.value)}><option value="de">Deutsch</option><option value="en">English</option></select>
        </label>
        <label className="setting-row">{t("OBI beim Spielstart", "OBI on game launch")}
          <select value={s.launchBehavior} onChange={(e) => b.setting("launchBehavior", e.target.value)}><option value="keep">{t("Geöffnet lassen", "Keep open")}</option><option value="hide">{t("Ausblenden", "Hide")}</option></select>
        </label>
        {toggle(t("Bewegte Szenen", "Animated scenes"), "animations")}
        {toggle(t("Glaseffekt", "Glass effect"), "blur")}
        <AiPanel b={b} t={t} />
      </section>
      <section className="glass settings-panel">
        <h2>{t("Hilfe und Updates", "Help and updates")}</h2>
        <div className="setting-row">
          <span>{t("Kurze Tour durch OBI", "Short tour of OBI")}</span>
          <button className="quiet-button" onClick={onTour}><Compass size={14} />{t("Tour starten", "Start tour")}</button>
        </div>
        <UpdateRow u={b.updater} t={t} />
        <details className="tool-more settings-more">
          <summary>{t("Erweitert: Speicher, Ordner, Fehlersuche", "Advanced: memory, folder, troubleshooting")}</summary>
          <label className="ram-label">{t("Arbeitsspeicher für neue Profile", "Memory for new profiles")}<span>{s.ram / 1024} GB</span></label>
          <input aria-label="RAM" type="range" min={1024} max={16384} step={512} value={s.ram} onChange={(e) => b.setting("ram", +e.target.value)} />
          <label className="native-field">{t("Spielverzeichnis", "Game directory")}
            <input key={s.gameDirectory} defaultValue={s.gameDirectory} placeholder={t("Automatisch (App-Daten)", "Automatic (app data)")} onBlur={(e) => { if (e.target.value !== s.gameDirectory) b.setting("gameDirectory", e.target.value); }} />
          </label>
          <div className="native-actions">
            <button className="quiet-button" onClick={() => b.diagnostics().catch(b.fail)}>{t("System prüfen", "Check system")}</button>
            <button className="quiet-button" onClick={() => b.logs().catch(b.fail)}>{t("Logs anzeigen", "View logs")}</button>
            <button className="quiet-button" onClick={() => { if (confirm(t("Einstellungen zurücksetzen?", "Reset settings?"))) b.commit({ ...b.config, settings: defaultSettings() }); }}>{t("Einstellungen zurücksetzen", "Reset settings")}</button>
          </div>
        </details>
      </section>
    </div>
  );
}

function UpdateRow({ u, t }) {
  if (!u || u.state.phase === "off") return null;
  const s = u.state;
  const text = {
    idle: "",
    checking: t("Suche nach Updates …", "Checking for updates …"),
    none: t("OBI ist aktuell.", "OBI is up to date."),
    available: t(`Version ${s.next} ist verfügbar.`, `Version ${s.next} is available.`),
    downloading: t("Update wird geladen …", "Downloading update …") + (s.pct != null ? " " + s.pct + " %" : ""),
    installing: t("Update wird installiert, OBI startet neu …", "Installing update, OBI restarts …"),
    error: t("Update-Server nicht erreichbar oder noch kein Update veröffentlicht.", "Update server unreachable or no update published yet."),
  }[s.phase];
  return (
    <div className="update-row">
      <div><strong>{t("Version", "Version")} {u.current}</strong><small role="status">{text}</small></div>
      {s.phase === "available"
        ? <button className="primary" onClick={u.install}>{t("Jetzt aktualisieren", "Update now")}</button>
        : <button className="quiet-button" disabled={["checking", "downloading", "installing"].includes(s.phase)} onClick={u.check}>{t("Nach Updates suchen", "Check for updates")}</button>}
    </div>
  );
}
