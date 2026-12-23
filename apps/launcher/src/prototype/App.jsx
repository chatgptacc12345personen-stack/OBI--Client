import { CreditsButton, CreditsProvider, useCredits } from "../studio/credits";
import React, { useState, useRef, useEffect } from "react";
import { AccountDialog } from "../AccountDialog";
import {
  Home,
  UserRound,
  Puzzle,
  Palette,
  Paintbrush,
  Globe,
  Sparkles,
  Users,
  Settings,
  ChevronDown,
  Play,
  Check,
  X,
  SlidersHorizontal,
  LoaderCircle,
} from "lucide-react";
import logo from "../../../../assets/branding/onyx.svg";
import "@fontsource-variable/unbounded";
import "@fontsource-variable/instrument-sans";
import "../theme/onyx.css";
import "../theme/window.css";
import "../theme/styles.css";
import Areas from "./Areas.jsx";
import Scene from "./Scene.jsx";
import LaunchLog from "./LaunchLog.jsx";
import ImportProfiles from "./ImportProfiles.jsx";
import UpdateNews from "./UpdateNews.jsx";
import TitleBar from "./TitleBar.jsx";
import Splash from "./Splash.jsx";
import News from "./News.jsx";
import Tour, { tourSeen } from "./Tour.jsx";
import * as api from "../api";
import { scenes } from "./scenes.js";
import { profileImages } from "./profileImages.js";
import { usePictures } from "./profilePictures";
import { phaseLabel } from "../errors";
import { useUpdater } from "../updates";
const LOADER_NAMES = { vanilla: "Vanilla", fabric: "Fabric", quilt: "Quilt", neoforge: "NeoForge", forge: "Forge" };

const EASE = "cubic-bezier(.22,1,.36,1)";

export default function App({ bridge }) {
  const en = bridge.config.settings.language === "en";
  const t = (de, eng) => (en ? eng : de);
  const b = { ...bridge, shown: bridge.config.profiles, idStart: "" };
  const profile = b.profile.id;
  const motion = b.config.settings.animations && !b.reduced;
  const [menu, setMenu] = useState(false);
  const [page, setPage] = useState("Home");
  const settings = b.config.settings;
  // World (background) is independent from the accent color. Old configs encoded the
  // world in the accent; fall back to that match, then to the default world.
  const byName = scenes.findIndex((s) => s.name === settings.world);
  const byAccent = scenes.findIndex((s) => s.accent.toLowerCase() === settings.accent.toLowerCase());
  const theme = byName >= 0 ? byName : Math.max(0, byAccent);
  const scene = scenes[theme];
  const setTheme = (index) => b.setting("world", scenes[index].name);
  const uiStyle = settings.uiStyle || "obsidian";
  useEffect(() => {
    document.documentElement.dataset.ui = uiStyle;
  }, [uiStyle]);
  const updater = useUpdater(en);
  const [splash, setSplash] = useState(true);
  const [running, setRunning] = useState(false);
  const [importOpen, setImportOpen] = useState(null);
  // the tour is offered once, after signing in and after the question about old profiles
  const [tour, setTour] = useState(null);
  const [scanned, setScanned] = useState(false);
  const [editId, setEditId] = useState(null);
  b.openImport = () => setImportOpen("manual");
  // offer the profiles of other launchers, every one of them once: also those that appear later or that an
  // older OBI could not read yet (the list survives a reinstall, so a plain "already asked" was too much)
  useEffect(() => {
    if (!b.auth.account || !b.desktop) return;
    void api.scanImportProfiles().then((l) => {
      let seen = [];
      try { seen = JSON.parse(localStorage.getItem("obi-import-seen")) || []; } catch { /* ask again */ }
      const keys = l.map((c) => `${c.source}|${c.gameDirectory}|${c.name}`);
      if (l.some((c, i) => !seen.includes(keys[i]) && !b.config.profiles.some((p) => p.name === c.name))) setImportOpen("welcome");
      localStorage.setItem("obi-import-seen", JSON.stringify([...new Set([...seen, ...keys])].slice(-400)));
    }).catch(() => {}).finally(() => setScanned(true));
  }, [b.auth.account]);
  const tourReady = scanned && !!b.auth.account && !splash && !importOpen && !updater.news && !b.accountOpen && !b.busy;
  useEffect(() => {
    let off = () => {};
    void api.onGameStatus((s) => setRunning(s === "running")).then((u) => (off = u));
    return () => off();
  }, []);
  const photos = profileImages(b.config.profiles, usePictures());
  const content = useRef(null);
  const menuRef = useRef(null);
  const arrived = useRef(false);

  const navigate = (next) => {
    setPage(next);
    setMenu(false);
  };

  // Page change: one short crossfade-rise on the content column. No remount, so drafts survive.
  useEffect(() => {
    if (!arrived.current) {
      arrived.current = true;
      return;
    }
    if (!motion || !content.current?.animate) return;
    content.current.animate(
      [
        { opacity: 0, transform: "translateY(10px)" },
        { opacity: 1, transform: "none" },
      ],
      { duration: 320, easing: EASE },
    );
  }, [page]);

  useEffect(() => {
    if (!menu) return;
    const away = (e) => {
      if (!menuRef.current?.contains(e.target)) setMenu(false);
    };
    const esc = (e) => e.key === "Escape" && setMenu(false);
    document.addEventListener("pointerdown", away);
    document.addEventListener("keydown", esc);
    return () => {
      document.removeEventListener("pointerdown", away);
      document.removeEventListener("keydown", esc);
    };
  }, [menu]);

  const nav = [
    [Home, "Home", "Home"],
    [UserRound, "Profile", "Profiles"],
    [Puzzle, "Mods", "Mods"],
    [Sparkles, "AI Studio", "AI Studio"],
    [Paintbrush, "Designs", "Designs"],
    [Users, "Community", "Community"],
    [Settings, "Einstellungen", "Settings"],
  ];
  const navIndex = Math.max(0, nav.findIndex(([, de]) => de === page));
  const pct = b.progress?.total ? Math.round((b.progress.completed / b.progress.total) * 100) : null;
  const wordmark = "OBI";
  const loaderName = LOADER_NAMES[b.profile.loader] || "Vanilla";
  const launchState = running
    ? { label: t("Minecraft läuft", "Minecraft is running"), sub: b.profile.name + " · " + b.profile.version }
    : b.busy && b.progress
      ? {
          label: t("Wird vorbereitet", "Preparing"),
          sub: phaseLabel(b.progress.phase, en ? "en" : "de") + (pct !== null ? " · " + pct + " %" : ""),
        }
      : b.busy
        ? { label: t("Wird gestartet", "Starting"), sub: t("Einen Moment …", "One moment …") }
        : !b.auth.account
          ? { label: t("Anmelden & spielen", "Sign in & play"), sub: t("Microsoft-Konto verbinden", "Connect Microsoft account") }
          : !b.profile.version
            ? { label: t("Version wählen", "Choose version"), sub: t("Im Profil festlegen", "Set it in your profile") }
            : { label: t("Minecraft starten", "Launch Minecraft"), sub: b.profile.version + " · " + loaderName };

  return (
    <CreditsProvider>
    <div
      className={`stage native-stage ${motion ? "" : "still"} ${b.config.settings.blur ? "" : "no-blur"}`}
      style={{ "--accent": settings.accent }}
    >
      {splash && <Splash motion={motion} onDone={() => setSplash(false)} />}
      <TitleBar t={t} account={b.auth.account} onAccount={b.openAccount} />
      <div className={"launcher" + (splash ? " behind-splash" : "")} data-page={page}>
        <aside className="rail" data-tauri-drag-region>
          <div className="brand-row">
          <a
            className="brand"
            href="#"
            onClick={(e) => {
              e.preventDefault();
              navigate("Home");
            }}
            aria-label="OBI Home"
          >
            <img src={logo} alt="" />
            <span>OBI</span>
          </a>
          </div>
          <nav aria-label={t("Hauptnavigation", "Main navigation")} style={{ "--i": navIndex }}>
            <span className="nav-indicator" aria-hidden="true" />
            {nav.map(([Icon, de, eng]) => (
              <button
                key={de}
                data-nav={de}
                aria-label={t(de, eng)}
                className={page === de ? "nav-item active" : "nav-item"}
                aria-current={page === de ? "page" : undefined}
                onClick={() => navigate(de)}
              >
                <Icon size={18} strokeWidth={1.75} />
                <span>{t(de, eng)}</span>
              </button>
            ))}
          </nav>
          <div className="rail-foot">
            <CreditsButton t={t} />
            <button className="lang" aria-label={t("Sprache wechseln", "Switch language")} title="Deutsch / English" onClick={() => b.setting("language", en ? "de" : "en")}>
              <Globe size={15} strokeWidth={1.75} />
              <span>{en ? "English" : "Deutsch"}</span>
            </button>
            {["available", "downloading", "installing"].includes(updater.state.phase) ? (
              <button
                className="update-pill"
                disabled={updater.state.phase !== "available"}
                onClick={updater.install}
                title={t("Lädt das Update, installiert es und startet OBI neu", "Downloads the update, installs it and restarts OBI")}
              >
                <i className="status-dot" />
                <span>
                  {updater.state.phase === "available"
                    ? updater.state.portable
                    ? t(`Update ${updater.state.next} laden`, `Download update ${updater.state.next}`)
                    : t(`Update ${updater.state.next} installieren`, `Install update ${updater.state.next}`)
                    : updater.state.phase === "installing"
                      ? t("Wird installiert …", "Installing …")
                      : t("Lädt …", "Downloading …") + (updater.state.pct != null ? " " + updater.state.pct + " %" : "")}
                </span>
              </button>
            ) : (
              <span className="build">
                <i className="status-dot" /> OBI {updater.current || "0.0.5"}
              </span>
            )}
          </div>
        </aside>

        <main className={page === "Home" ? "home-scene" : "inner-page"}>
          {page === "Home" ? (
            <Scene scene={scene} />
          ) : (
            <div className="page-tint" aria-hidden="true" style={{ backgroundImage: `url(${scene.image})` }} />
          )}
          <div className="toasts">
            {(b.error || b.notice) && (
              <div className={"native-message " + (b.error ? "is-error" : "")} role={b.error ? "alert" : "status"}>
                <span>{b.error || b.notice}</span>
                <button onClick={b.clear} aria-label={t("Meldung schließen", "Dismiss message")}>
                  <X size={14} />
                </button>
              </div>
            )}
          </div>

          <div className="content" ref={content}>
            {page === "Home" && (
              <div className={"home " + (motion && !splash ? "arrive" : "") + (splash ? " waiting" : "")}>
                <section className="greeting">
                  <div>
                    <h1>
                      {b.auth.account
                        ? t(`Willkommen zurück, ${b.auth.account.name}`, `Welcome back, ${b.auth.account.name}`)
                        : t("Willkommen bei OBI", "Welcome to OBI")}
                    </h1>
                    <p>{t("Bereit für dein nächstes Abenteuer?", "Ready for your next adventure?")}</p>
                  </div>
                </section>

                <div className="home-stage">
                <div className="stage-main">
                <section className="hero" aria-label="OBI Client">
                  <h2 className="wordmark" aria-label="OBI">
                    {[...wordmark].map((ch, i) => (
                      <span key={i} style={{ "--d": i }} aria-hidden="true">
                        {ch}
                      </span>
                    ))}
                  </h2>
                </section>
                <div className="scene-meta world-strip">
                  <span className="world-name">
                    <strong>{scene.name}</strong>
                    <small>{t("Aktive Welt", "Active world")}</small>
                  </span>
                  <div className="world-switch" role="group" aria-label={t("Welt wählen", "Choose world")}>
                    {scenes.map((s, i) => (
                      <button
                        key={s.name}
                        style={{ "--swatch": s.accent }}
                        aria-pressed={theme === i}
                        aria-label={t("Welt: ", "World: ") + s.name}
                        title={s.name}
                        onClick={() => setTheme(i)}
                      >
                        <img src={s.image} alt="" />
                      </button>
                    ))}
                  </div>
                  <button
                    className="ghost-icon"
                    onClick={() => navigate("Designs")}
                    title={t("Stil und Farbe ändern", "Change style and color")}
                    aria-label={t("Stil und Farbe ändern", "Change style and color")}
                  >
                    <Palette size={14} />
                  </button>
                </div>

                </div>
                <div className="stage-side">
                <News t={t} en={en} />
                <section className="launch-card" aria-label={t("Spielen", "Play")}>
                  <div className="launch-head">
                  <div className="profile-wrap" ref={menuRef}>
                    <button
                      className={"profile " + (menu ? "selected" : "")}
                      aria-expanded={menu}
                      aria-controls="profile-menu"
                      onClick={() => setMenu(!menu)}
                    >
                      <span className="profile-icon">
                        <img src={photos[profile]} alt="" />
                      </span>
                      <span className="profile-text">
                        <strong>{b.profile.name}</strong>
                        <small>
                          {b.profile.version || t("Version auswählen", "Choose version")}
                          <span className="sep" />
                          {loaderName}
                          <span className="sep" />
                          {Math.round(b.profile.ram / 1024)} GB
                        </small>
                      </span>
                      <ChevronDown size={16} className={menu ? "rotate" : ""} />
                    </button>
                    {menu && (
                      <div className="profile-menu" id="profile-menu">
                        {b.shown.map((p) => (
                          <button
                            key={p.id}
                            onClick={() => {
                              b.select(p.id);
                              setMenu(false);
                            }}
                          >
                            <img src={photos[p.id]} alt="" />
                            <span>
                              {p.name}
                              <small>Minecraft {p.version || "–"}</small>
                            </span>
                            {p.id === profile && <Check size={16} />}
                          </button>
                        ))}
                      </div>
                    )}
                  </div>
                  <button
                    className="edit"
                    title={t("Profil bearbeiten", "Edit profile")}
                    aria-label={t("Profil bearbeiten", "Edit profile")}
                    onClick={() => {
                      setEditId(profile);
                      navigate("Profile");
                    }}
                  >
                    <SlidersHorizontal size={17} strokeWidth={1.75} />
                  </button>
                  </div>
                  <button
                    className={"launch " + (b.busy ? "is-busy" : "")}
                    disabled={b.busy}
                    onClick={() => b.start()}
                    style={pct !== null ? { "--p": pct + "%" } : undefined}
                    aria-busy={b.busy}
                  >
                    <span className="launch-fill" aria-hidden="true" />
                    <span className="launch-socket" aria-hidden="true">
                      {running ? <span className="live-dot" /> : b.busy ? <LoaderCircle size={20} className="spin" /> : <Play size={18} fill="currentColor" />}
                    </span>
                    <span className="launch-text">
                      <span className="launch-label">{launchState.label}</span>
                      <small className="launch-sub" aria-live="polite">{launchState.sub}</small>
                    </span>
                  </button>
                </section>
                </div>
                </div>

                <LaunchLog busy={b.busy} running={running} progress={b.progress} en={en} profileId={b.profile?.id} onConfig={() => b.reload?.()} onStart={() => b.start()} onError={(e) => b.fail(e)} />
              </div>
            )}
            <div hidden={page === "Home"}>
              <Areas
                bridge={{ ...b, updater }}
                theme={theme}
                onTheme={setTheme}
                editId={editId}
                onEditDone={() => setEditId(null)}
                onTour={() => setTour(1)}
                page={page}
                t={t}
              />
            </div>
          </div>
        </main>
      </div>

      {updater.news && !splash && <UpdateNews updater={updater} running={running} t={t} />}
      {importOpen && !(updater.news && !splash) && <ImportProfiles b={b} t={t} welcome={importOpen === "welcome"} onClose={() => setImportOpen(null)} />}
      <TourOffer ready={tourReady} onOffer={() => setTour((x) => x ?? 0)} />
      {tour !== null && <Tour t={t} page={page} go={navigate} from={tour} motion={motion} onLanguage={(l) => b.setting("language", l)} onClose={() => setTour(null)} />}
      {b.accountOpen && <AccountDialog status={b.auth} onUpdate={b.setAuth} onClose={b.closeAccount} en={en} />}
    </div>
    </CreditsProvider>
  );
}

/** Waits until nothing else is open. Own component because the credits window is known only inside CreditsProvider. */
function TourOffer({ ready, onOffer }) {
  const { open } = useCredits();
  const free = ready && !open;
  useEffect(() => {
    if (free && !tourSeen()) onOffer();
  }, [free]);
  return null;
}
