import React, { useEffect, useState } from "react";
import { createRoot } from "react-dom/client";
import {
  Home,
  SlidersHorizontal,
  Layers,
  Plus,
  Copy,
  Trash2,
  ChevronRight,
  Download,
  Info,
  Check,
  ArrowUpRight,
  UserRound,
  Folder,
  Activity,
  Settings as SettingsIcon,
} from "lucide-react";
import logo from "../../../assets/branding/onyx.svg";
import {
  createProfile,
  defaultSettings,
  removeProfile,
} from "../../../packages/configuration";
import type {
  Config,
  Profile,
  Version,
  Progress,
} from "../../../packages/shared-types";
import * as api from "./api";
import { AccountDialog } from "./AccountDialog";
import "./style.css";
import DesignHome from "./design/DesignHome";

function App() {
  const [config, setConfig] = useState<Config>();
  const [page, setPage] = useState("home");
  const [allVersions, setVersions] = useState<Version[]>([]);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const [progress, setProgress] = useState<Progress>();
  const [notice, setNotice] = useState("");
  const [draft, setDraft] = useState<Profile>();
  const [log, setLog] = useState("");
  const [account, setAccount] = useState(false);
  const [auth, setAuth] = useState<api.AuthStatus>({
    configured: false,
    account: null,
  });
  useEffect(() => {
    api
      .accountStatus()
      .then(setAuth)
      .catch((e) => setError(String(e)));
  }, []);
  const [loadingVersions, setLoadingVersions] = useState(false);
  const en = config?.settings.language === "en";
  const t = (de: string, enText: string) => (en ? enText : de);
  useEffect(() => {
    api
      .loadConfig()
      .then(setConfig)
      .catch((e) => setError(String(e)));
  }, []);
  useEffect(() => {
    document.documentElement.lang = en ? "en" : "de";
  }, [en]);
  useEffect(() => {
    if (!account && !log) return;
    const onKey = (event: KeyboardEvent) => {
      if (event.key === "Escape") {
        setAccount(false);
        setLog("");
      }
      if (event.key === "Tab") {
        const items = Array.from(
          document.querySelectorAll<HTMLElement>(
            '.overlay button:not(:disabled), .overlay [tabindex="0"]',
          ),
        );
        const first = items[0];
        const last = items[items.length - 1];
        if (event.shiftKey && document.activeElement === first) {
          event.preventDefault();
          last?.focus();
        } else if (!event.shiftKey && document.activeElement === last) {
          event.preventDefault();
          first?.focus();
        }
      }
    };
    document.addEventListener("keydown", onKey);
    return () => document.removeEventListener("keydown", onKey);
  }, [account, log]);
  async function loadVersions() {
    setLoadingVersions(true);
    try {
      setVersions(await api.versions());
    } catch (e) {
      setError(String(e));
    } finally {
      setLoadingVersions(false);
    }
  }
  useEffect(() => {
    void loadVersions();
  }, []);
  async function commit(next: Config) {
    try {
      await api.saveConfig(next);
      setConfig(next);
      setNotice(t("Gespeichert", "Saved"));
      return true;
    } catch (e) {
      setError(String(e));
      return false;
    }
  }
  if (!config)
    return (
      <main className="boot">
        <img src={logo} width="64" />
        <h1>OBI Client</h1>
        <p role="alert">{error || "Loading…"}</p>
        {error && (
          <p>
            Die gespeicherte Konfiguration konnte nicht geladen werden. Sie
            wurde nicht überschrieben.
          </p>
        )}
      </main>
    );
  const c = config;
  const profile = c.profiles.find((p) => p.id === c.activeProfile)!;
  const releases = allVersions.filter((v) => v.type === "release");
  async function startGame() {
    if (!profile.version) {
      setError(
        t(
          "Wähle zuerst eine Minecraft-Version im Profil.",
          "Choose a Minecraft version in the profile first.",
        ),
      );
      return;
    }
    setBusy(true);
    setError("");
    try {
      setNotice(await api.launch(profile.id, setProgress));
    } catch (e) {
      setError(String(e));
    } finally {
      setBusy(false);
      setProgress(undefined);
    }
  }
  async function download() {
    setBusy(true);
    setError("");
    setNotice("");
    try {
      setNotice(await api.install(profile.id, setProgress));
    } catch (e) {
      setError(String(e));
    } finally {
      setBusy(false);
      setProgress(undefined);
    }
  }
  function setting<K extends keyof Config["settings"]>(
    key: K,
    value: Config["settings"][K],
  ) {
    void commit({ ...c, settings: { ...c.settings, [key]: value } });
  }
  const hint = (text: string) => (
    <span className="hint" title={text} aria-label={text} tabIndex={0}>
      <Info size={14} />
    </span>
  );
  if (page === "home")
    return (
      <div
        className={
          "app " +
          (!c.settings.animations ? "still " : "") +
          (c.settings.blur ? "blur" : "")
        }
        style={{ display: "block" }}
      >
        <DesignHome
          config={c}
          auth={auth}
          busy={busy}
          progress={progress}
          error={error}
          notice={notice}
          desktop={api.desktop}
          navigate={setPage}
          account={() => setAccount(true)}
          start={() => {
            if (!auth.account) setAccount(true);
            else void startGame();
          }}
          install={() => void download()}
          select={(id) => void commit({ ...c, activeProfile: id })}
          language={() => setting("language", en ? "de" : "en")}
          motion={() => setting("animations", !c.settings.animations)}
          diagnostics={() =>
            void api
              .diagnostics()
              .then(setLog)
              .catch((e) => setError(String(e)))
          }
        />
        {account && (
          <AccountDialog
            status={auth}
            onUpdate={setAuth}
            onClose={() => setAccount(false)}
            en={en}
          />
        )}
        {log && (
          <div className="overlay">
            <section
              className="dialog wide"
              role="dialog"
              aria-modal="true"
              aria-label="Diagnostics"
            >
              <pre>{log}</pre>
              <button autoFocus onClick={() => setLog("")}>
                {t("Schließen", "Close")}
              </button>
            </section>
          </div>
        )}
      </div>
    );
  return (
    <div
      className={`app ${!c.settings.animations ? "still" : ""} ${c.settings.blur ? "blur" : ""}`}
      style={{ "--accent": c.settings.accent } as React.CSSProperties}
    >
      <aside>
        <a
          className="brand"
          href="#"
          onClick={(e) => {
            e.preventDefault();
            setPage("home");
          }}
        >
          <img src={logo} />
          <span>
            OBI<small>CLIENT</small>
          </span>
        </a>
        <div className="edition">
          FOUNDATION <span>0.0.1</span>
        </div>
        <nav>
          {[
            ["home", Home, t("Home", "Home")],
            ["profiles", Layers, t("Profile", "Profiles")],
            ["settings", SettingsIcon, t("Einstellungen", "Settings")],
          ].map(([id, Icon, label]) => {
            const I = Icon as typeof Home;
            return (
              <button
                key={String(id)}
                className={page === id ? "active" : ""}
                onClick={() => {
                  setPage(String(id));
                  setDraft(undefined);
                }}
              >
                <I size={18} />
                {String(label)}
                {page === id && <ChevronRight size={14} />}
              </button>
            );
          })}
        </nav>
        <div className="sidebar-bottom">
          <div className="local">
            <span className="dot" />
            {t("Lokal. Privat. Dein.", "Local. Private. Yours.")}
          </div>
          <p>OBI Standard</p>
          <small>{t("Keine Telemetrie", "No telemetry")}</small>
        </div>
      </aside>
      <main>
        <header>
          <div className="breadcrumb">
            OBI Client <ChevronRight size={13} />
            <span>
              {page === "home"
                ? "Home"
                : page === "profiles"
                  ? t("Profile", "Profiles")
                  : t("Einstellungen", "Settings")}
            </span>
          </div>
          <button className="account" onClick={() => setAccount(true)}>
            <span className="voxel-avatar" aria-hidden="true">
              <UserRound size={17} />
            </span>
            {auth.account?.name || t("Nicht angemeldet", "Not signed in")}
          </button>
        </header>
        {!api.desktop && (
          <div className="preview">
            {t(
              "Browser-Vorschau · Profile werden nur in diesem Browser gespeichert. Downloads benötigen die Desktop-App.",
              "Browser preview · Profiles are saved in this browser only. Downloads require the desktop app.",
            )}
          </div>
        )}
        <div className="content" key={page}>
          <div className="page-heading">
            <div>
              <div className="eyebrow">YOUR WORLD. YOUR WAY.</div>
              <h1>
                {page === "home"
                  ? t(
                      "Bereit für deine nächste Welt?",
                      "Ready for your next world?",
                    )
                  : page === "profiles"
                    ? t(
                        "Dein Spiel. Deine Profile.",
                        "Your game. Your profiles.",
                      )
                    : t("Mach OBI zu deinem.", "Make OBI yours.")}
              </h1>
              <p>
                {page === "home"
                  ? t(
                      "Ein klarer Start für dein Minecraft.",
                      "A fresh start for your Minecraft.",
                    )
                  : page === "profiles"
                    ? t(
                        "Getrennte Welten, eigene Einstellungen. Alles an einem Ort.",
                        "Separate worlds, personal settings. All in one place.",
                      )
                    : t(
                        "Weniger Ablenkung. Mehr von dem, was zählt.",
                        "Less distraction. More of what matters.",
                      )}
              </p>
            </div>
            <span className="badge">EARLY FOUNDATION</span>
          </div>
          {error && (
            <div className="message error" role="alert">
              {error}
              <button onClick={() => setError("")} aria-label="Close">
                ×
              </button>
            </div>
          )}
          {notice && (
            <div className="message" role="status">
              <Check size={16} />
              {notice}
              <button onClick={() => setNotice("")} aria-label="Close">
                ×
              </button>
            </div>
          )}
          {page === "home" && (
            <>
              <section className="hero">
                <div className="world-art" aria-hidden="true" />
                <div className="hero-copy">
                  <span className="pill">
                    <span className="dot" />
                    MINECRAFT JAVA EDITION
                  </span>
                  <h2 className="hero-wordmark">
                    OBI <span>CLIENT</span>
                  </h2>
                  <p>
                    {t(
                      "Dein Minecraft. Dein eigener Horizont.",
                      "Your Minecraft. Your own horizon.",
                    )}
                  </p>
                  <div className="hero-tags">
                    <span>Vanilla & Fabric</span>
                    <span>{t("Eigene Profile", "Your profiles")}</span>
                    <span>Liquid Glass</span>
                  </div>
                </div>
              </section>
              <section className="launch-panel">
                <div className="launch-top">
                  <div className="profile-icon">
                    <Layers size={25} />
                  </div>
                  <div className="profile-picker">
                    <label htmlFor="active-profile">
                      {t("AKTIVES PROFIL", "ACTIVE PROFILE")}
                    </label>
                    <select
                      id="active-profile"
                      disabled={busy}
                      value={profile.id}
                      onChange={(e) =>
                        void commit({ ...c, activeProfile: e.target.value })
                      }
                    >
                      {c.profiles.map((p) => (
                        <option key={p.id} value={p.id}>
                          {p.name}
                        </option>
                      ))}
                    </select>
                    <small>
                      {profile.version ||
                        t("Version auswählen", "Choose a version")}{" "}
                      <span>·</span>{" "}
                      {profile.loader === "vanilla" ? "Vanilla" : "Fabric"}{" "}
                      <span>·</span> {profile.ram / 1024} GB RAM
                    </small>
                  </div>
                  <button
                    className="icon-button"
                    title={t("Profil bearbeiten", "Edit profile")}
                    onClick={() => {
                      setPage("profiles");
                      setDraft({ ...profile });
                    }}
                  >
                    <SlidersHorizontal size={18} />
                  </button>
                  <button
                    className="primary"
                    disabled={busy}
                    onClick={() => {
                      if (!auth.account) {
                        setAccount(true);
                        return;
                      }
                      void startGame();
                    }}
                  >
                    <span>{t("Minecraft starten", "Launch Minecraft")}</span>
                    <ChevronRight size={19} />
                  </button>
                </div>
                <div className="launch-bottom">
                  <span>
                    <span className="dot muted" />
                    {t(
                      auth.account
                        ? "Konto verbunden · bereit zum Start"
                        : "Anmeldung für den Spielstart erforderlich",
                      auth.account
                        ? "Account connected · ready to launch"
                        : "Sign-in required to launch",
                    )}
                  </span>
                  <button
                    disabled={busy || !profile.version || !api.desktop}
                    onClick={download}
                  >
                    <Download size={15} />
                    {busy
                      ? t("Installation läuft…", "Installing…")
                      : t("Spieldateien installieren", "Install game files")}
                  </button>
                </div>
                {progress && (
                  <div className="progress">
                    <progress
                      max={progress.total || 1}
                      value={progress.completed}
                    />
                    <small>
                      {progress.phase} · {progress.completed} / {progress.total}
                    </small>
                  </div>
                )}
              </section>
              <div className="section-title">
                <h3>{t("Dein Setup", "Your setup")}</h3>
                <span>01 — FOUNDATION</span>
              </div>
              <div className="cards">
                <button className="card" onClick={() => setPage("profiles")}>
                  <Layers />
                  <ArrowUpRight className="corner" size={17} />
                  <h3>{t("Profile verwalten", "Manage profiles")}</h3>
                  <p>
                    {c.profiles.length}{" "}
                    {t(
                      "Profil(e) · individuell konfigurierbar",
                      "profile(s) · individually configurable",
                    )}
                  </p>
                </button>
                <button className="card" onClick={() => setPage("settings")}>
                  <SlidersHorizontal />
                  <ArrowUpRight className="corner" size={17} />
                  <h3>{t("Deine Einstellungen", "Your settings")}</h3>
                  <p>
                    {t(
                      "Sprache, Design und Ressourcen",
                      "Language, appearance and resources",
                    )}
                  </p>
                </button>
                <button
                  className="card"
                  onClick={() =>
                    void api
                      .diagnostics()
                      .then(setLog)
                      .catch((e) => setError(String(e)))
                  }
                >
                  <Activity />
                  <ArrowUpRight className="corner" size={17} />
                  <h3>{t("System prüfen", "Check system")}</h3>
                  <p>
                    {t(
                      "Java und lokale Umgebung",
                      "Java and local environment",
                    )}
                  </p>
                </button>
              </div>
              <div className="future">
                <span className="pill">{t("AUSBLICK", "COMING LATER")}</span>
                <p>Performance, Customize & Connect</p>
                <span>
                  {t(
                    "Schritt für Schritt. Auf einem stabilen Fundament.",
                    "Step by step. On a solid foundation.",
                  )}
                </span>
              </div>
            </>
          )}
          {page === "profiles" && (
            <>
              <div className="toolbar">
                <span>
                  {c.profiles.length} {t("Profile", "profiles")}
                </span>
                <button
                  className="primary"
                  disabled={busy}
                  onClick={() =>
                    setDraft({
                      ...createProfile(c.settings.ram),
                      name: t("Neues Profil", "New profile"),
                      version: releases[0]?.id || "",
                    })
                  }
                >
                  <Plus size={17} />
                  {t("Neues Profil", "New profile")}
                </button>
              </div>
              <div className="profile-list">
                {c.profiles.map((p) => (
                  <div
                    className={`profile-row ${p.id === c.activeProfile ? "selected" : ""}`}
                    key={p.id}
                  >
                    <div className="profile-icon">
                      <Layers />
                    </div>
                    <div>
                      <h3>{p.name}</h3>
                      <p>
                        {p.version || "—"} · {p.loader} · {p.ram / 1024} GB
                      </p>
                    </div>
                    <div className="row-actions">
                      <button
                        disabled={busy || p.id === c.activeProfile}
                        onClick={() =>
                          void commit({ ...c, activeProfile: p.id })
                        }
                      >
                        {p.id === c.activeProfile
                          ? t("Aktiv", "Active")
                          : t("Auswählen", "Select")}
                      </button>
                      <button
                        disabled={busy}
                        onClick={() => setDraft({ ...p })}
                      >
                        {t("Bearbeiten", "Edit")}
                      </button>
                      <button
                        disabled={busy}
                        title={t("Duplizieren", "Duplicate")}
                        onClick={() =>
                          void commit({
                            ...c,
                            profiles: [
                              ...c.profiles,
                              {
                                ...p,
                                id: crypto.randomUUID(),
                                name: `${p.name.slice(0, 70)} (Copy)`,
                              },
                            ],
                          })
                        }
                      >
                        <Copy size={16} />
                      </button>
                      <button
                        disabled={busy || c.profiles.length === 1}
                        title={t(
                          "Löschen (Spieldateien bleiben erhalten)",
                          "Delete (game files are kept)",
                        )}
                        onClick={() => {
                          if (
                            confirm(
                              t(
                                `Profil „${p.name}“ löschen? Spieldateien bleiben erhalten.`,
                                `Delete profile “${p.name}”? Game files are kept.`,
                              ),
                            )
                          )
                            void commit(removeProfile(c, p.id));
                        }}
                      >
                        <Trash2 size={16} />
                      </button>
                    </div>
                  </div>
                ))}
              </div>
              {draft && (
                <form
                  className="editor"
                  onSubmit={async (e) => {
                    e.preventDefault();
                    const next = {
                      ...c,
                      profiles: c.profiles.some((p) => p.id === draft.id)
                        ? c.profiles.map((p) => (p.id === draft.id ? draft : p))
                        : [...c.profiles, draft],
                    };
                    if (await commit(next)) setDraft(undefined);
                  }}
                >
                  <h2>{t("Profil bearbeiten", "Edit profile")}</h2>
                  <div className="form-grid">
                    <label>
                      {t("Name", "Name")}
                      {hint(
                        t(
                          "Ein Name für dieses Profil.",
                          "A name for this profile.",
                        ),
                      )}
                      <input
                        required
                        maxLength={80}
                        value={draft.name}
                        onChange={(e) =>
                          setDraft({ ...draft, name: e.target.value })
                        }
                      />
                    </label>
                    <label>
                      Minecraft{" "}
                      {hint(
                        t(
                          "Offizielle Release-Versionen. Nicht alle sind bereits getestet.",
                          "Official releases. Not all have been tested.",
                        ),
                      )}
                      <select
                        required
                        value={draft.version}
                        onChange={(e) =>
                          setDraft({ ...draft, version: e.target.value })
                        }
                      >
                        <option value="">
                          {loadingVersions
                            ? t("Wird geladen…", "Loading…")
                            : t("Version wählen", "Choose version")}
                        </option>
                        {draft.version &&
                          !releases.some((v) => v.id === draft.version) && (
                            <option>{draft.version}</option>
                          )}
                        {releases.map((v) => (
                          <option key={v.id}>{v.id}</option>
                        ))}
                      </select>
                    </label>
                    <label>
                      Modloader{" "}
                      {hint(
                        t(
                          "Fabric wird mit einer passenden stabilen Loader-Version installiert.",
                          "Fabric installs with a matching stable loader version.",
                        ),
                      )}
                      <select
                        value={draft.loader}
                        onChange={(e) =>
                          setDraft({
                            ...draft,
                            loader: e.target.value as Profile["loader"],
                          })
                        }
                      >
                        <option value="vanilla">Vanilla</option>
                        <option value="fabric">Fabric</option>
                      </select>
                    </label>
                    <label>
                      RAM · {draft.ram} MB{" "}
                      {hint(
                        t(
                          "Arbeitsspeicher für Minecraft. Lass Speicher für Windows frei.",
                          "Memory for Minecraft. Leave memory available for Windows.",
                        ),
                      )}
                      <input
                        type="range"
                        min="1024"
                        max="16384"
                        step="512"
                        value={draft.ram}
                        onChange={(e) =>
                          setDraft({ ...draft, ram: Number(e.target.value) })
                        }
                      />
                    </label>
                  </div>
                  <p className="path">
                    <Folder size={15} />
                    {c.settings.gameDirectory ||
                      "%APPDATA%/de.onyx.client/games"}
                    /profiles/{draft.id}
                  </p>
                  <details>
                    <summary>
                      {t("Erweitert: JVM-Argumente", "Advanced: JVM arguments")}
                    </summary>
                    <p>
                      {t(
                        "Ein -XX: oder -D Argument pro Zeile. Nur für erfahrene Nutzer.",
                        "One -XX: or -D argument per line. For experienced users only.",
                      )}
                    </p>
                    <textarea
                      value={draft.jvmArgs.join("\n")}
                      onChange={(e) =>
                        setDraft({
                          ...draft,
                          jvmArgs: e.target.value.split("\n").filter(Boolean),
                        })
                      }
                    />
                  </details>
                  <div className="form-actions">
                    <button type="button" onClick={() => setDraft(undefined)}>
                      {t("Abbrechen", "Cancel")}
                    </button>
                    <button className="primary" disabled={busy}>
                      {t("Profil speichern", "Save profile")}
                    </button>
                  </div>
                </form>
              )}
              <button
                className="text-button"
                disabled={loadingVersions}
                onClick={() => void loadVersions()}
              >
                {t("Versionsliste aktualisieren", "Refresh version list")}
              </button>
            </>
          )}
          {page === "settings" && (
            <section className="settings">
              <h2>{t("Allgemein", "General")}</h2>
              <label className="setting">
                <span>
                  {t("Sprache", "Language")}
                  {hint(
                    t("Sprache der Benutzeroberfläche.", "Interface language."),
                  )}
                </span>
                <select
                  value={c.settings.language}
                  onChange={(e) =>
                    setting("language", e.target.value as "de" | "en")
                  }
                >
                  <option value="de">Deutsch</option>
                  <option value="en">English</option>
                </select>
              </label>
              <label className="setting">
                <span>
                  {t("Akzentfarbe", "Accent color")}
                  {hint(
                    t(
                      "Farbe für aktive Elemente.",
                      "Color for active elements.",
                    ),
                  )}
                </span>
                <input
                  type="color"
                  value={c.settings.accent}
                  onChange={(e) => setting("accent", e.target.value)}
                />
              </label>
              {(["animations", "blur"] as const).map((key) => (
                <label className="setting" key={key}>
                  <span>
                    {key === "animations"
                      ? t("Animationen", "Animations")
                      : t("Hintergrund-Blur", "Background blur")}
                    {hint(
                      t(
                        "Optionaler visueller Effekt. Abschaltbar für weniger GPU-Nutzung.",
                        "Optional visual effect. Disable to reduce GPU usage.",
                      ),
                    )}
                  </span>
                  <input
                    type="checkbox"
                    checked={c.settings[key]}
                    onChange={(e) => setting(key, e.target.checked)}
                  />
                </label>
              ))}
              <h2>{t("Spiel & Ressourcen", "Game & resources")}</h2>
              <label className="setting">
                <span>
                  {t("Spielverzeichnis", "Game directory")}
                  {hint(
                    t(
                      "Absoluter Pfad für neue Installationen. Bestehende Dateien werden nicht verschoben. Leer = App-Datenordner.",
                      "Absolute path for new installs. Existing files are not moved. Empty = app data.",
                    ),
                  )}
                </span>
                <input
                  key={c.settings.gameDirectory}
                  disabled={busy}
                  defaultValue={c.settings.gameDirectory}
                  placeholder={t(
                    "Automatisch (App-Daten)",
                    "Automatic (app data)",
                  )}
                  onBlur={(e) => {
                    if (e.target.value !== c.settings.gameDirectory)
                      setting("gameDirectory", e.target.value);
                  }}
                />
              </label>
              <label className="setting">
                <span>
                  {t("Standard-RAM", "Default RAM")}
                  {hint(
                    t(
                      "Voreinstellung für neue Profile.",
                      "Default for new profiles.",
                    ),
                  )}
                </span>
                <select
                  value={c.settings.ram}
                  onChange={(e) => setting("ram", Number(e.target.value))}
                >
                  {[2048, 4096, 6144, 8192, 12288, 16384].map((v) => (
                    <option key={v} value={v}>
                      {v / 1024} GB
                    </option>
                  ))}
                </select>
              </label>
              <label className="setting">
                <span>
                  {t("Beim Spielstart", "On game launch")}
                  {hint(
                    t(
                      "Wird aktiv, sobald der authentifizierte Spielstart verfügbar ist.",
                      "Takes effect once authenticated launch is available.",
                    ),
                  )}
                </span>
                <select
                  value={c.settings.launchBehavior}
                  onChange={(e) =>
                    setting("launchBehavior", e.target.value as "keep" | "hide")
                  }
                >
                  <option value="keep">
                    {t("Geöffnet lassen", "Keep open")}
                  </option>
                  <option value="hide">{t("Ausblenden", "Hide")}</option>
                </select>
              </label>
              <div className="form-actions">
                <button
                  onClick={() =>
                    void api
                      .logs()
                      .then(setLog)
                      .catch((e) => setError(String(e)))
                  }
                >
                  {t("Logs anzeigen", "View logs")}
                </button>
                <button
                  onClick={() => {
                    if (
                      confirm(
                        t(
                          "Einstellungen zurücksetzen? Profile bleiben erhalten.",
                          "Reset settings? Profiles will be kept.",
                        ),
                      )
                    )
                      void commit({ ...c, settings: defaultSettings() });
                  }}
                >
                  {t("Einstellungen zurücksetzen", "Reset settings")}
                </button>
              </div>
            </section>
          )}
          <footer>
            <span>
              <span className="dot" />
              {t("Lokal gespeichert", "Stored locally")}
            </span>
            <span>
              OBI CLIENT <b>0.0.1</b> ·{" "}
              {t("Entwicklungsstand", "Development build")}
            </span>
          </footer>
        </div>
      </main>
      {account && (
        <AccountDialog
          status={auth}
          onUpdate={setAuth}
          onClose={() => setAccount(false)}
          en={en}
        />
      )}
      {log && (
        <div className="overlay">
          <section
            className="dialog wide"
            role="dialog"
            aria-modal="true"
            aria-label="Diagnostics"
          >
            <h2>{t("Diagnose & Logs", "Diagnostics & logs")}</h2>
            <pre>{log}</pre>
            <button className="primary" autoFocus onClick={() => setLog("")}>
              {t("Schließen", "Close")}
            </button>
          </section>
        </div>
      )}
    </div>
  );
}
createRoot(document.getElementById("root")!).render(
  <React.StrictMode>
    <App />
  </React.StrictMode>,
);
