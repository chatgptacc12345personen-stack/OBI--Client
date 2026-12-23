import React, { useCallback, useEffect, useRef, useState } from "react";
import { Search, Check, Download, Upload, Puzzle, Trash2, LoaderCircle, Layers, Image, Sun, Package, Gauge, Coffee, Users, Sparkles, ShieldCheck } from "lucide-react";
import { createProfile } from "../../../../packages/configuration";
import * as api from "../api";
import ModUpdates from "./ModUpdates.jsx";
import { PACKS, CATEGORY_GROUPS, packMod, groupInstalled } from "./modPacks";

const PACK_ICONS = { basic: ShieldCheck, fps: Gauge, chill: Coffee, smp: Users, pretty: Sparkles };

/* Modrinth category ids → labels, per content type. */
const CATEGORIES = {
  mod: [
    ["optimization", "Performance", "Performance"],
    ["utility", "Werkzeuge", "Utility"],
    ["library", "Bibliotheken", "Libraries"],
    ["adventure", "Abenteuer", "Adventure"],
    ["decoration", "Deko", "Decoration"],
    ["equipment", "Ausrüstung", "Equipment"],
    ["game-mechanics", "Spielmechanik", "Game mechanics"],
    ["magic", "Magie", "Magic"],
    ["mobs", "Kreaturen", "Mobs"],
    ["storage", "Lager", "Storage"],
    ["technology", "Technik", "Technology"],
    ["transportation", "Transport", "Transportation"],
    ["worldgen", "Weltgenerierung", "World generation"],
    ["food", "Essen", "Food"],
    ["management", "Verwaltung", "Management"],
    ["social", "Sozial", "Social"],
    ["economy", "Wirtschaft", "Economy"],
    ["minigame", "Minispiele", "Minigames"],
    ["cursed", "Verflucht", "Cursed"],
  ],
  resourcepack: [
    ["vanilla-like", "Wie Vanilla", "Vanilla-like"],
    ["simplistic", "Schlicht", "Simplistic"],
    ["realistic", "Realistisch", "Realistic"],
    ["themed", "Thematisch", "Themed"],
    ["combat", "Kampf", "Combat"],
    ["tweaks", "Anpassungen", "Tweaks"],
    ["utility", "Werkzeuge", "Utility"],
    ["decoration", "Deko", "Decoration"],
    ["modded", "Für Mods", "Modded"],
    ["16x", "16×", "16×"],
    ["32x", "32×", "32×"],
    ["64x", "64×", "64×"],
    ["128x", "128×", "128×"],
  ],
  modpack: [
    ["optimization", "Performance", "Performance"],
    ["lightweight", "Leicht", "Lightweight"],
    ["adventure", "Abenteuer", "Adventure"],
    ["quests", "Quests", "Quests"],
    ["technology", "Technik", "Technology"],
    ["magic", "Magie", "Magic"],
    ["kitchen-sink", "Alles drin", "Kitchen sink"],
    ["multiplayer", "Multiplayer", "Multiplayer"],
    ["challenging", "Herausfordernd", "Challenging"],
    ["combat", "Kampf", "Combat"],
  ],
  shader: [
    ["vanilla-like", "Wie Vanilla", "Vanilla-like"],
    ["semi-realistic", "Halbrealistisch", "Semi-realistic"],
    ["realistic", "Realistisch", "Realistic"],
    ["fantasy", "Fantasy", "Fantasy"],
    ["cartoon", "Cartoon", "Cartoon"],
    ["path-tracing", "Path Tracing", "Path tracing"],
    ["shadows", "Schatten", "Shadows"],
    ["reflections", "Spiegelungen", "Reflections"],
    ["potato", "Sehr leicht", "Potato"],
    ["low", "Leicht", "Low"],
    ["medium", "Mittel", "Medium"],
    ["high", "Hoch", "High"],
  ],
};
const KINDS = [
  ["mod", "Mods", "Mods", Puzzle],
  ["resourcepack", "Ressourcenpakete", "Resource packs", Image],
  ["shader", "Shader", "Shaders", Sun],
  ["modpack", "Modpacks", "Modpacks", Package],
];
const LOADER_NAMES = { vanilla: "Vanilla", fabric: "Fabric", quilt: "Quilt", neoforge: "NeoForge", forge: "Forge" };
const SORTS = [
  ["relevance", "Relevanz", "Relevance"],
  ["downloads", "Downloads", "Downloads"],
  ["follows", "Beliebt", "Popular"],
  ["newest", "Neu", "Newest"],
  ["updated", "Aktualisiert", "Updated"],
];

function ModIcon({ url, kind }) {
  const [broken, setBroken] = useState(false);
  const Fallback = kind === "shader" ? Sun : kind === "resourcepack" ? Image : kind === "modpack" ? Package : Puzzle;
  return (
    <span className="mod-symbol">
      {url && !broken ? <img src={url} alt="" loading="lazy" onError={() => setBroken(true)} /> : <Fallback size={20} />}
    </span>
  );
}

function PackPicker({ packId, setPackId, t, disabled }) {
  return (
    <div className="pack-picker" role="tablist" aria-label={t("Pakete", "Packs")}>
      {PACKS.map((p) => {
        const Icon = PACK_ICONS[p.id] || Package;
        return (
          <button key={p.id} role="tab" aria-selected={packId === p.id} className={"pack-tile" + (packId === p.id ? " chosen" : "")} disabled={disabled} onClick={() => setPackId(p.id)}>
            <Icon size={18} />
            <strong>{t(...p.name)}</strong>
            <small>{t(...p.tagline)}</small>
            <em>{t(`${p.mods.length} Mods`, `${p.mods.length} mods`)}</em>
          </button>
        );
      })}
    </div>
  );
}

/** The chosen pack: what it is for, its mods and one install button. */
function PackDetail({ pack, hits, live, en, t, card, missing = 0, working = "", onInstall, installed }) {
  const ready = live && hits.length > 0;
  const allThere = ready && missing === 0;
  return (
    <div className="pack-detail">
      <div className="pack-about">
        <p>{t(...pack.about)}</p>
        {live && (
          <button className="quiet-button pack-install" disabled={!ready || !missing || !!working} onClick={onInstall}>
            {working === "all" ? <LoaderCircle size={15} className="spin" /> : allThere ? <Check size={15} /> : <Download size={15} />}
            {!ready
              ? t("Lädt …", "Loading …")
              : allThere
                ? t("Alles installiert", "All installed")
                : t(`Paket installieren (${missing})`, `Install pack (${missing})`)}
          </button>
        )}
      </div>
      {ready ? (
        <div className="mod-grid essentials-grid">{hits.map((hit) => card(hit, packMod(hit.slug, en).why))}</div>
      ) : (
        <ul className="pack-list">
          {pack.mods.map((slug) => {
            const m = packMod(slug, en);
            return (
              <li key={slug}>
                <strong>{m.title}</strong>
                <span>{m.why}</span>
              </li>
            );
          })}
        </ul>
      )}
    </div>
  );
}

/** Whether a profile can take this kind of content as it is. */
function fits(profile, kind) {
  if (!profile.version) return false;
  if (kind === "mod") return profile.loader !== "vanilla";
  if (kind === "shader") return ["fabric", "quilt", "neoforge"].includes(profile.loader);
  if (kind === "modpack") return true;
  return true;
}

export default function ModLibrary({ b, t }) {
  const en = b.config.settings.language === "en";
  const profile = b.profile;
  const [kind, setKind] = useState("mod");
  const isPack = kind === "modpack";
  const ready = b.desktop && (isPack || fits(profile, kind));
  // Forge has no Iris, so shaders cannot be set up automatically there.
  const blocked = kind === "shader" && profile.loader === "forge";
  // Mods for a Vanilla profile: Fabric is the default; existing loaders are kept.
  const loader = profile.loader === "vanilla" ? "fabric" : profile.loader;
  const loaderName = LOADER_NAMES[loader];
  const releases = b.versions.filter((v) => v.type === "release");
  const [pick, setPick] = useState("");
  const target = (profile.version || pick || releases[0]?.id) || "";
  const canBrowse = b.desktop && (isPack || !!target);
  const [packId, setPackId] = useState("fps");
  const pack = PACKS.find((p) => p.id === packId) || PACKS[0];
  const [packHits, setPackHits] = useState([]);
  const [filter, setFilter] = useState("");
  const [tab, setTab] = useState("discover");
  const [query, setQuery] = useState("");
  const [category, setCategory] = useState("");
  const [sort, setSort] = useState("relevance");
  const [page, setPage] = useState({ hits: [], total: 0, offset: 0 });
  const [loading, setLoading] = useState(false);
  const [installed, setInstalled] = useState([]);
  const [working, setWorking] = useState(""); // project id, file name, "import" or "all"
  const [status, setStatus] = useState("");
  const request = useRef(0);
  const fmt = new Intl.NumberFormat(en ? "en" : "de", { notation: "compact", maximumFractionDigits: 1 });
  const noun = {
    mod: [t("Mod", "mod"), t("Mods", "mods")],
    resourcepack: [t("Ressourcenpaket", "resource pack"), t("Ressourcenpakete", "resource packs")],
    shader: [t("Shader", "shader"), t("Shader", "shaders")],
    modpack: [t("Modpack", "modpack"), t("Modpacks", "modpacks")],
  }[kind];

  const refresh = useCallback(() => {
    if (kind === "modpack") return setInstalled([]);
    api.modList(profile.id, kind).then(setInstalled).catch(() => setInstalled([]));
  }, [profile.id, kind]);
  useEffect(refresh, [refresh, profile.loader, profile.version, profile.gameDirectory]);
  useEffect(() => {
    setCategory("");
    setStatus("");
    if ((kind !== "mod" && tab === "import") || kind === "modpack") setTab("discover");
  }, [kind]);

  const load = useCallback(
    async (offset) => {
      if (!canBrowse) return;
      const id = ++request.current;
      setLoading(true);
      try {
        const next = await api.modSearch({ query, gameVersion: isPack ? "" : target, category, sort, offset, kind, loader: isPack ? "" : loader });
        if (id !== request.current) return;
        setPage((prev) => (offset ? { ...next, hits: [...prev.hits, ...next.hits] } : next));
      } catch (e) {
        if (id === request.current) b.fail(e);
      } finally {
        if (id === request.current) setLoading(false);
      }
    },
    [canBrowse, query, category, sort, target, kind, loader],
  );
  // Live details (icon, compatibility) for the chosen pack.
  useEffect(() => {
    if (!canBrowse || kind !== "mod") return setPackHits([]);
    let alive = true;
    setPackHits([]);
    api
      .modProjects(pack.mods, target, loader)
      .then((list) => alive && setPackHits(list))
      .catch(() => alive && setPackHits([]));
    return () => {
      alive = false;
    };
  }, [canBrowse, target, loader, kind, pack]);
  // Search as you type (debounced); filters apply immediately.
  useEffect(() => {
    const timer = setTimeout(() => void load(0), query ? 320 : 0);
    return () => clearTimeout(timer);
  }, [load]);

  const byProject = new Set(installed.map((m) => m.projectId).filter(Boolean));

  // The first install sets the profile up: version, and Fabric if it was Vanilla.
  async function ensureReady() {
    if (ready) return true;
    if (blocked) return false;
    const next = { version: profile.version || target, loader: kind === "resourcepack" ? profile.loader : loader };
    const ok = await b.commit({
      ...b.config,
      profiles: b.config.profiles.map((p) => (p.id === profile.id ? { ...p, ...next } : p)),
    });
    if (ok)
      setStatus(
        t(
          `„${profile.name}“ nutzt jetzt ${LOADER_NAMES[next.loader]} für Minecraft ${next.version}.`,
          `“${profile.name}” now uses ${LOADER_NAMES[next.loader]} for Minecraft ${next.version}.`,
        ),
      );
    return ok;
  }
  // A modpack becomes its own profile: create it, fill its folder, then set version and loader.
  async function installPack(hit) {
    setWorking(hit.projectId);
    setStatus(t(`${hit.title} wird als neues Profil installiert …`, `Installing ${hit.title} as a new profile …`));
    const fresh = { ...createProfile(b.config.settings.ram), name: hit.title.slice(0, 80), version: "", loader: "vanilla" };
    const base = { ...b.config, profiles: [...b.config.profiles, fresh] };
    try {
      if (!(await b.commit(base))) return setStatus("");
      const pack = await api.modpackInstall(fresh.id, hit.projectId);
      const done = { ...fresh, version: pack.gameVersion, loader: pack.loader };
      await b.commit({ ...base, profiles: base.profiles.map((p) => (p.id === fresh.id ? done : p)), activeProfile: fresh.id });
      setStatus(
        t(
          `„${done.name}“ ist bereit: ${pack.files} Dateien, Minecraft ${pack.gameVersion} mit ${LOADER_NAMES[pack.loader]}. Beim ersten Start lädt OBI Spiel und Modloader.`,
          `“${done.name}” is ready: ${pack.files} files, Minecraft ${pack.gameVersion} with ${LOADER_NAMES[pack.loader]}. OBI downloads the game and mod loader on first launch.`,
        ),
      );
    } catch (e) {
      setStatus(t(`Das Profil „${fresh.name}“ wurde angelegt, aber das Modpack ist unvollständig. Du kannst es löschen oder erneut versuchen.`, `The profile “${fresh.name}” was created but the modpack is incomplete. You can delete it or try again.`));
      b.fail(e);
    } finally {
      setWorking("");
    }
  }
  async function install(hit) {
    if (isPack) return installPack(hit);
    if (!(await ensureReady())) return;
    setWorking(hit.projectId);
    setStatus(t(`${hit.title} wird installiert …`, `Installing ${hit.title} …`));
    try {
      const added = await api.modInstall(profile.id, hit.projectId, kind);
      const deps = added.filter((m) => m.requiredBy).map((m) => m.title);
      setStatus(
        deps.length
          ? t(`${hit.title} installiert, dazu benötigt: ${deps.join(", ")}.`, `${hit.title} installed, plus required: ${deps.join(", ")}.`)
          : t(`${hit.title} installiert.`, `${hit.title} installed.`),
      );
    } catch (e) {
      setStatus("");
      b.fail(e);
    } finally {
      setWorking("");
      refresh();
    }
  }
  async function remove(mod) {
    setWorking(mod.fileName);
    try {
      await api.modRemove(profile.id, kind, mod.fileName);
      setStatus(t(`${mod.title} entfernt.`, `${mod.title} removed.`));
    } catch (e) {
      b.fail(e);
    } finally {
      setWorking("");
      refresh();
    }
  }
  async function toggle(mod) {
    if (working) return;
    const on = mod.enabled !== false;
    setWorking(mod.fileName);
    try {
      await api.modToggle(profile.id, kind, mod.fileName, !on);
      setStatus(on
        ? t(`${mod.title} ist aus. Nichts gelöscht, ein Klick schaltet es wieder ein.`, `${mod.title} is off. Nothing deleted, one click turns it back on.`)
        : t(`${mod.title} ist wieder an.`, `${mod.title} is on again.`));
    } catch (e) {
      b.fail(e);
    } finally {
      setWorking("");
      refresh();
    }
  }
  async function importFiles(e) {
    const files = Array.from(e.target.files || []);
    e.target.value = "";
    if (!files.length || !(await ensureReady())) return;
    setWorking("import");
    const done = [];
    try {
      for (const file of files) done.push(await api.modImport(profile.id, file));
      setStatus(t(`Importiert: ${done.join(", ")}`, `Imported: ${done.join(", ")}`));
    } catch (err) {
      if (done.length) setStatus(t(`Importiert: ${done.join(", ")}`, `Imported: ${done.join(", ")}`));
      b.fail(err);
    } finally {
      setWorking("");
      refresh();
    }
  }
  const missing = packHits.filter((m) => m.compatible && !byProject.has(m.projectId));
  const skipped = packHits.filter((m) => m.compatible === false);
  // Installs every missing mod of the pack; one failure does not stop the rest.
  async function installPackMods() {
    if (!missing.length || !(await ensureReady())) return;
    setWorking("all");
    const done = [];
    const failed = [];
    let firstError = null;
    for (const m of missing) {
      setStatus(t(`${m.title} wird installiert … (${done.length + failed.length + 1}/${missing.length})`, `Installing ${m.title} … (${done.length + failed.length + 1}/${missing.length})`));
      try {
        await api.modInstall(profile.id, m.projectId, "mod");
        done.push(m.title);
      } catch (e) {
        failed.push(m.title);
        firstError ??= e;
      }
    }
    const name = t(...pack.name);
    setStatus(
      [
        done.length ? t(`Paket „${name}“: ${done.length} Mods installiert.`, `Pack “${name}”: ${done.length} mods installed.`) : "",
        failed.length ? t(`Fehlgeschlagen: ${failed.join(", ")}.`, `Failed: ${failed.join(", ")}.`) : "",
        skipped.length ? t(`Übersprungen, noch nicht für ${target}: ${skipped.map((m) => m.title).join(", ")}.`, `Skipped, not available for ${target} yet: ${skipped.map((m) => m.title).join(", ")}.`) : "",
      ]
        .filter(Boolean)
        .join(" "),
    );
    if (firstError && !done.length) b.fail(firstError);
    setWorking("");
    refresh();
  }
  const card = (hit, why) => {
    const has = byProject.has(hit.projectId);
    const unavailable = hit.compatible === false;
    const busy = working === hit.projectId;
    return (
      <article className={"mod-card" + (unavailable ? " is-unavailable" : "")} key={hit.projectId}>
        <ModIcon url={hit.iconUrl} kind={kind} />
        <div>
          <h3>{hit.title}</h3>
          <small className="mod-meta">
            {unavailable
              ? t(`Noch nicht für ${loaderName} ${target}`, `Not available for ${loaderName} ${target} yet`)
              : why || `${hit.author} · ${fmt.format(hit.downloads)} ${t("Downloads", "downloads")}`}
          </small>
          <p>{hit.description}</p>
        </div>
        <button
          className={"add-mod " + (has ? "added" : "")}
          disabled={has || unavailable || blocked || !!working}
          aria-label={(has ? t("Installiert: ", "Installed: ") : isPack ? t("Als Profil installieren: ", "Install as profile: ") : t("Installieren: ", "Install: ")) + hit.title}
          title={has ? t("Installiert", "Installed") : isPack ? t("Als neues Profil installieren", "Install as new profile") : t("Installieren", "Install")}
          onClick={() => install(hit)}
        >
          {busy ? <LoaderCircle size={16} className="spin" /> : has ? <Check size={17} /> : <Download size={16} />}
        </button>
      </article>
    );
  };

  const row = (m) => {
    const on = m.enabled !== false;
    return (
    <div className={"mod-row toggle-row " + (on ? "on" : "off")} key={m.fileName}
      onClick={(e) => { if (!e.target.closest("button")) void toggle(m); }}>
      <ModIcon url={m.iconUrl} kind={kind} />
      <div>
        <strong>{m.title}</strong>
        <small>
          {!on && <>{t("Aus", "Off")}{" · "}</>}
          {m.projectId ? m.versionNumber : t("Eigene Datei", "Your file")}
          {m.requiredBy && (
            <>
              {" · "}
              {t("benötigt von ", "required by ")}
              {m.requiredBy}
            </>
          )}
        </small>
      </div>
      <button
        className={"mod-switch" + (on ? " on" : "")}
        role="switch"
        aria-checked={on}
        disabled={!!working}
        aria-label={(on ? t("Ausschalten: ", "Turn off: ") : t("Einschalten: ", "Turn on: ")) + m.title}
        title={on ? t("Ausschalten", "Turn off") : t("Einschalten", "Turn on")}
        onClick={() => void toggle(m)}
      >
        <i />
      </button>
      <button
        className="ghost-icon"
        disabled={!!working}
        aria-label={t("Entfernen: ", "Remove: ") + m.title}
        title={t("Entfernen", "Remove")}
        onClick={() => remove(m)}
      >
        {working === m.fileName ? <LoaderCircle size={14} className="spin" /> : <Trash2 size={14} />}
      </button>
    </div>
    );
  };

  const hint = !b.desktop
    ? t("Suchen und Installieren geht nur in der Desktop-App.", "Searching and installing needs the desktop app.")
    : isPack
      ? ""
      : blocked
      ? t("Shader brauchen Iris, und Iris gibt es nicht für Forge. Nutze ein Fabric-, Quilt- oder NeoForge-Profil.", "Shaders need Iris, which does not exist for Forge. Use a Fabric, Quilt or NeoForge profile.")
      : ready
        ? ""
        : !profile.version
          ? t(`„${profile.name}“ hat noch keine Version. Alles unten passt zu Minecraft ${target}; beim ersten Download wird das Profil darauf eingerichtet.`, `“${profile.name}” has no version yet. Everything below fits Minecraft ${target}; your first download sets the profile up for it.`)
          : t(`„${profile.name}“ startet gerade Vanilla. Beim ersten ${noun[0]} stellt OBI das Profil auf Fabric um.`, `“${profile.name}” launches Vanilla right now. Your first ${noun[0]} switches the profile to Fabric.`);

  return (
    <>
      <div className="creation-types kind-switch" role="tablist" aria-label={t("Inhalt", "Content")}>
        {KINDS.map(([id, de, eng, Icon]) => (
          <button key={id} role="tab" aria-selected={kind === id} className={kind === id ? "chosen" : ""} disabled={!!working} onClick={() => setKind(id)}>
            <Icon size={16} />
            {t(de, eng)}
          </button>
        ))}
      </div>
      <div className="library-top">
        <div className="tabs" role="tablist">
          {[
            ["discover", t("Entdecken", "Discover")],
            ["installed", t("Installiert", "Installed")],
            ...(kind === "mod" ? [["import", t("Eigene Mods", "Your files")]] : []),
          ].filter(([key]) => !isPack || key === "discover").map(([key, label]) => (
            <button key={key} role="tab" aria-selected={tab === key} className={tab === key ? "chosen" : ""} onClick={() => setTab(key)}>
              {label}
              {key === "installed" && installed.length > 0 && <small>{installed.length}</small>}
            </button>
          ))}
        </div>
        {!isPack && <label className="mod-target" title={t("Für dieses Profil", "For this profile")}>
          <Layers size={15} />
          <select aria-label={t("Profil für Mods", "Profile for mods")} value={profile.id} disabled={!!working} onChange={(e) => b.select(e.target.value)}>
            {b.shown.map((p) => (
              <option key={p.id} value={p.id}>
                {p.name} · {p.version || "–"} · {LOADER_NAMES[p.loader]}
              </option>
            ))}
          </select>
        </label>}
      </div>

      {hint && (
        <div className={"mod-callout" + (b.desktop && !blocked ? " is-hint" : "")}>
          <p>{hint}</p>
          {b.desktop && !blocked && !profile.version && (
            <select className="mod-version" aria-label="Minecraft" value={target} onChange={(e) => setPick(e.target.value)}>
              {releases.map((v) => (
                <option key={v.id}>{v.id}</option>
              ))}
            </select>
          )}
        </div>
      )}

      {status && (
        <p className="mod-status" role="status">
          {status}
        </p>
      )}

      {tab === "discover" && !b.desktop && kind === "mod" && (
        <section className="mod-packs" aria-labelledby="packs-title">
          <div className="mod-section-head">
            <div>
              <h2 id="packs-title">{t("Pakete", "Packs")}</h2>
              <p>{t("Fertige Mod-Sammlungen für jede Spielart. Installieren geht in der Desktop-App.", "Ready-made mod sets for every play style. Installing needs the desktop app.")}</p>
            </div>
          </div>
          <PackPicker packId={packId} setPackId={setPackId} t={t} />
          <PackDetail pack={pack} hits={[]} live={false} en={en} t={t} />
        </section>
      )}

      {tab === "discover" && canBrowse && (
        <>
          {kind === "mod" && !query && !category && (
            <section className="mod-packs" aria-labelledby="packs-title">
              <div className="mod-section-head">
                <div>
                  <h2 id="packs-title">{t("Pakete", "Packs")}</h2>
                  <p>{t("Fertige Mod-Sammlungen für jede Spielart. Ein Klick installiert alles, was fehlt.", "Ready-made mod sets for every play style. One click installs whatever is missing.")}</p>
                </div>
              </div>
              <PackPicker packId={packId} setPackId={setPackId} t={t} disabled={!!working} />
              <PackDetail
                pack={pack}
                hits={packHits}
                live={canBrowse}
                en={en}
                t={t}
                card={card}
                missing={missing.length}
                working={working}
                onInstall={installPackMods}
              />
            </section>
          )}
          <h2 className="mod-section-title">
            {query || category ? t("Ergebnisse", "Results") : t(`Alle ${noun[1]}`, `All ${noun[1]}`)}
          </h2>
          <div className="area-toolbar mod-toolbar">
            <label className="search-box">
              <Search size={16} />
              <input
                type="search"
                aria-label={t(`${noun[1]} suchen`, `Search ${noun[1]}`)}
                value={query}
                onChange={(e) => setQuery(e.target.value)}
                placeholder={
                  kind === "mod"
                    ? t(`Alle ${loaderName}-Mods auf Modrinth durchsuchen`, `Search every ${loaderName} mod on Modrinth`)
                    : t(`Alle ${noun[1]} auf Modrinth durchsuchen`, `Search every ${noun[1]} on Modrinth`)
                }
              />
            </label>
            <label className="mod-sort">
              {t("Sortieren", "Sort")}
              <select value={sort} onChange={(e) => setSort(e.target.value)}>
                {SORTS.map(([id, de, eng]) => (
                  <option key={id} value={id}>
                    {t(de, eng)}
                  </option>
                ))}
              </select>
            </label>
            <span className="muted mod-count" aria-live="polite">
              {loading && !page.hits.length
                ? t("Suche …", "Searching …")
                : isPack
                  ? `${page.total.toLocaleString(en ? "en" : "de")} ${noun[1]}`
                  : `${page.total.toLocaleString(en ? "en" : "de")} ${t("für", "for")} ${kind === "mod" ? loaderName + " " : ""}${target}`}
            </span>
          </div>
          <div className="filter-chips" role="group" aria-label={t("Kategorie", "Category")}>
            <button className={category === "" ? "chosen" : ""} aria-pressed={category === ""} onClick={() => setCategory("")}>
              {t("Alle", "All")}
            </button>
            {kind !== "mod" &&
              CATEGORIES[kind].map(([id, de, eng]) => (
                <button key={id} className={category === id ? "chosen" : ""} aria-pressed={category === id} onClick={() => setCategory(id)}>
                  {t(de, eng)}
                </button>
              ))}
          </div>
          {kind === "mod" && (
            <div className="chip-groups">
              {CATEGORY_GROUPS.map(([de, eng, ids]) => (
                <div className="chip-group" role="group" aria-label={t(de, eng)} key={de}>
                  <span>{t(de, eng)}</span>
                  <div className="filter-chips">
                    {ids.map((id) => {
                      const [, cde, ceng] = CATEGORIES.mod.find((c) => c[0] === id);
                      return (
                        <button key={id} className={category === id ? "chosen" : ""} aria-pressed={category === id} onClick={() => setCategory(category === id ? "" : id)}>
                          {t(cde, ceng)}
                        </button>
                      );
                    })}
                  </div>
                </div>
              ))}
            </div>
          )}
          <div className={"mod-grid" + (loading ? " is-loading" : "")}>{page.hits.map((hit) => card(hit))}</div>
          {!loading && page.hits.length === 0 && (
            <p className="empty-search">{t("Nichts Passendes für diese Version.", "Nothing matching for this version.")}</p>
          )}
          {page.hits.length > 0 && page.hits.length < page.total && (
            <div className="native-actions mod-more">
              <button className="quiet-button" disabled={loading} onClick={() => load(page.hits.length)}>
                {loading ? t("Lädt …", "Loading …") : t("Mehr laden", "Load more")}
              </button>
            </div>
          )}
          <p className="area-note">
            {isPack
              ? t(
                  "Quelle: Modrinth. Ein Modpack wird als neues Profil mit eigenem Ordner angelegt; Minecraft-Version und Modloader übernimmt OBI aus dem Pack. Jede Datei wird per SHA-1 und Größe geprüft, Dateien außerhalb von Modrinth werden abgelehnt.",
                  "Source: Modrinth. A modpack becomes a new profile with its own folder; OBI takes the Minecraft version and mod loader from the pack. Every file is checked by SHA-1 and size; files hosted outside Modrinth are refused.",
                )
              : kind === "shader"
              ? t(
                  "Quelle: Modrinth. Shader laufen mit Iris; OBI installiert Iris (und Sodium) beim ersten Shader automatisch mit. Jede Datei wird per SHA-1 und Größe geprüft.",
                  "Source: Modrinth. Shaders run with Iris; OBI installs Iris (and Sodium) with your first shader. Every file is checked by SHA-1 and size.",
                )
              : t(
                  "Quelle: Modrinth. Jede Datei wird vor dem Speichern per SHA-1 und Größe geprüft, benötigte Abhängigkeiten kommen automatisch mit. CurseForge folgt, sobald ein offizieller API-Schlüssel vorliegt.",
                  "Source: Modrinth. Every file is checked by SHA-1 and size before it is saved; required dependencies are added automatically. CurseForge follows once an official API key is available.",
                )}
          </p>
        </>
      )}

      {tab === "installed" && b.desktop && kind === "mod" && installed.length > 0 && ready && (
        <ModUpdates b={b} t={t} profile={profile} installed={installed} working={working} setWorking={setWorking} onDone={refresh} onTurnOn={toggle} />
      )}
      {tab === "installed" && b.desktop && (
        <section className="mod-installed">
          {installed.length === 0 ? (
            <p className="empty-search">{t(`In diesem Profil sind noch keine ${noun[1]}.`, `No ${noun[1]} in this profile yet.`)}</p>
          ) : (
            <>
              {installed.length > 6 && (
                <label className="search-box installed-filter">
                  <Search size={16} />
                  <input type="search" aria-label={t("Installierte filtern", "Filter installed")} value={filter} onChange={(e) => setFilter(e.target.value)} placeholder={t("Installierte filtern", "Filter installed")} />
                </label>
              )}
              {(() => {
                const shown = installed.filter((m) => !filter || m.title.toLowerCase().includes(filter.toLowerCase()));
                const g = groupInstalled(shown);
                const sections = [
                  ["chosen", t("Von dir installiert", "Installed by you")],
                  ["deps", t("Automatisch mitinstalliert", "Added as dependencies")],
                  ["own", t("Eigene Dateien", "Your own files")],
                ];
                if (!shown.length) return <p className="empty-search">{t("Nichts gefunden.", "Nothing found.")}</p>;
                return sections
                  .filter(([key]) => g[key].length)
                  .map(([key, label]) => (
                    <div className="installed-group" key={key}>
                      <h3 className="installed-group-title">
                        {label} <small>{g[key].length}</small>
                      </h3>
                      {g[key].map((m) => row(m))}
                    </div>
                  ));
              })()}
            </>
          )}
        </section>
      )}

      {tab === "import" && kind === "mod" && canBrowse && (
        <section className="import-panel glass">
          <div className="import-title">
            <Upload size={24} />
            <h2>{t("Eigene Mods hinzufügen", "Add your own mods")}</h2>
          </div>
          <p>
            {t(
              "Mods als .jar-Datei für Fabric, Quilt, NeoForge oder Forge. OBI prüft, ob es ein echter Mod ist, und legt die Datei in den Mods-Ordner dieses Profils.",
              "Mods as .jar files for Fabric, Quilt, NeoForge or Forge. OBI checks that each is a real mod and puts it in this profile's mods folder.",
            )}
          </p>
          <label className="drop-zone">
            {working === "import" ? <LoaderCircle size={24} className="spin" /> : <Download size={24} />}
            <strong>{t(".jar-Dateien auswählen", "Choose .jar files")}</strong>
            <span>{t("Mehrere Dateien möglich, je bis 128 MB", "Multiple files, up to 128 MB each")}</span>
            <input type="file" accept=".jar" multiple disabled={!!working} onChange={importFiles} aria-label={t("Mod-Dateien auswählen", "Choose mod files")} />
          </label>
        </section>
      )}
    </>
  );
}
