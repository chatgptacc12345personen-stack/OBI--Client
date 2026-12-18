import { useState, useEffect, useRef } from "react";
import { createPortal } from "react-dom";
import {
  Home,
  UserRound,
  Settings,
  Puzzle,
  Paintbrush,
  Sparkles,
  Users,
  Globe,
  Box,
  Play,
  SlidersHorizontal,
  Download,
  Activity,
  ArrowUpRight,
} from "lucide-react";
import css from "./handoff.css?inline";
import world from "./assets/world-0.webp";
import logo from "../../../../assets/branding/onyx.svg";
import type { Config, Progress } from "../../../../packages/shared-types";
import type { AuthStatus } from "../api";
type Props = {
  config: Config;
  auth: AuthStatus;
  busy: boolean;
  progress?: Progress;
  error: string;
  notice: string;
  desktop: boolean;
  navigate: (p: string) => void;
  account: () => void;
  start: () => void;
  install: () => void;
  select: (id: string) => void;
  language: () => void;
  motion: () => void;
  diagnostics: () => void;
};
export default function DesignHome(p: Props) {
  const host = useRef<HTMLDivElement>(null);
  const [root, setRoot] = useState<ShadowRoot>();
  useEffect(() => {
    if (host.current)
      setRoot(
        host.current.shadowRoot || host.current.attachShadow({ mode: "open" }),
      );
  }, []);
  const t = (de: string, en: string) =>
    p.config.settings.language === "en" ? en : de;
  const profile = p.config.profiles.find(
    (x) => x.id === p.config.activeProfile,
  )!;
  return (
    <div ref={host}>
      {root &&
        createPortal(
          <>
            <style>{css}</style>
            <div
              className={`stage ${p.config.settings.animations ? "" : "still"} ${p.config.settings.blur ? "" : "no-blur"}`}
            >
              <div className="ambient" />
              <div
                className="launcher scene-edition obsidian-design boot-ready"
                style={{ "--scene-accent": "#b99ae7" } as React.CSSProperties}
              >
                <header className="titlebar">
                  <a
                    className="brand"
                    href="#"
                    aria-label="OBI Home"
                    onClick={(e) => e.preventDefault()}
                  >
                    <img src={logo} alt="" />
                    <span>
                      OBI<small>CLIENT</small>
                    </span>
                  </a>
                  <div className="title-actions">
                    <span className="preview-label">OBI · 0.0.1</span>
                    <button
                      onClick={p.language}
                      aria-label={t("Sprache wechseln", "Switch language")}
                    >
                      <Globe size={16} />
                      {p.config.settings.language.toUpperCase()}
                    </button>
                  </div>
                </header>
                <aside>
                  <nav aria-label={t("Hauptnavigation", "Main navigation")}>
                    {[
                      [Home, "Home", "Home", "home"],
                      [UserRound, "Profile", "Profiles", "profiles"],
                      [Puzzle, "Mods", "Mods", ""],
                      [Paintbrush, "Designs", "Designs", "settings"],
                      [Sparkles, "AI Studio", "AI Studio", ""],
                      [Users, "Community", "Community", ""],
                      [Settings, "Einstellungen", "Settings", "settings"],
                    ].map(([Icon, de, en, page]) => {
                      const I = Icon as typeof Home;
                      return (
                        <button
                          key={String(de)}
                          className={
                            "nav-item " + (page === "home" ? "active" : "")
                          }
                          disabled={!page}
                          title={
                            !page
                              ? t("Noch nicht verfügbar", "Not yet available")
                              : undefined
                          }
                          onClick={() => p.navigate(String(page))}
                        >
                          <I size={20} />
                          <span>{t(String(de), String(en))}</span>
                          {page === "home" && (
                            <span className="nav-spark">✦</span>
                          )}
                        </button>
                      );
                    })}
                  </nav>
                  <div className="sidebar-bottom">
                    <span className="status-dot" /> FOUNDATION{" "}
                    <span>0.0.1</span>
                  </div>
                </aside>
                <main className="home-scene">
                  <div
                    className={
                      "scene-backdrop " +
                      (p.config.settings.animations ? "scene-live" : "")
                    }
                    aria-hidden="true"
                  >
                    <div className="scene-picture">
                      <img src={world} alt="" />
                    </div>
                    <div className="scene-mist" />
                    <div className="scene-fade" />
                  </div>
                  <section className="greeting">
                    <div>
                      <p className="eyebrow">
                        {t("DEIN NÄCHSTES KAPITEL", "YOUR NEXT CHAPTER")}
                      </p>
                      <h1>
                        {authGreeting()}
                        <span className="wave">✦</span>
                      </h1>
                      <p>
                        {t(
                          "Bereit für dein nächstes Abenteuer?",
                          "Ready for your next adventure?",
                        )}
                      </p>
                    </div>
                    <button
                      className="account"
                      onClick={p.account}
                      aria-label={
                        p.auth.account?.name ||
                        t("Nicht angemeldet", "Not signed in")
                      }
                    >
                      <div className="avatar">
                        <UserRound size={20} />
                      </div>
                      <span className="account-label">
                        <strong>
                          {p.auth.account?.name ||
                            t("Dein Konto", "Your account")}
                        </strong>
                        <small>
                          {p.auth.account
                            ? t("Verbunden", "Connected")
                            : t("Nicht angemeldet", "Not signed in")}
                        </small>
                      </span>
                    </button>
                  </section>
                  <section className="hero" aria-label="OBI Client">
                    <div className="hero-content">
                      <span className="hero-kicker">
                        <span />
                        {t(
                          "DEINE WELT. DEIN MOMENT.",
                          "YOUR WORLD. YOUR MOMENT.",
                        )}
                      </span>
                      <h2>
                        OBI <span>CLIENT</span>
                      </h2>
                      <p>
                        {t(
                          "Deine Welten warten auf dich.",
                          "Your worlds are waiting for you.",
                        )}
                      </p>
                    </div>
                    <div className="scene-meta">
                      <span>Amethyst</span>
                      <button
                        aria-pressed={p.config.settings.animations}
                        onClick={p.motion}
                      >
                        {p.config.settings.animations
                          ? t("Szene pausieren", "Pause scene")
                          : t("Szene abspielen", "Play scene")}
                      </button>
                    </div>
                  </section>
                  <section className="launch-row">
                    <div className="profile-wrap">
                      <div className="profile glass">
                        <span className="profile-icon">
                          <Box size={23} />
                        </span>
                        <span>
                          <select
                            id="active-profile"
                            aria-label={t("Aktives Profil", "Active profile")}
                            value={profile.id}
                            disabled={p.busy}
                            onChange={(e) => p.select(e.target.value)}
                          >
                            {p.config.profiles.map((x) => (
                              <option key={x.id} value={x.id}>
                                {x.name}
                              </option>
                            ))}
                          </select>
                          <small>
                            {profile.version ||
                              t("Version auswählen", "Choose version")}{" "}
                            · {profile.loader}
                          </small>
                        </span>
                      </div>
                    </div>
                    <button
                      className="edit glass"
                      onClick={() => p.navigate("profiles")}
                      title={t("Profil bearbeiten", "Edit profile")}
                    >
                      <SlidersHorizontal size={18} />
                    </button>
                    <button
                      className="launch"
                      disabled={p.busy}
                      onClick={p.start}
                    >
                      {t("Minecraft starten", "Launch Minecraft")}
                      <Play size={17} fill="currentColor" />
                    </button>
                  </section>
                  {(p.error || p.notice) && (
                    <p
                      className="status-message"
                      role={p.error ? "alert" : "status"}
                    >
                      {p.error || p.notice}
                    </p>
                  )}
                  {p.progress && (
                    <div className="status-message" role="status">
                      {p.progress.phase}{" "}
                      <progress
                        max={p.progress.total || 1}
                        value={p.progress.completed}
                      />
                    </div>
                  )}
                  <div className="explore-label">
                    {t("DEIN OBI", "YOUR OBI")}
                    <span>
                      {t("Alles an einem Ort", "Everything in one place")}
                    </span>
                  </div>
                  <section className="cards">
                    {[
                      [
                        UserRound,
                        t("Profile verwalten", "Manage profiles"),
                        () => p.navigate("profiles"),
                        false,
                      ],
                      [
                        Paintbrush,
                        t("Deine Einstellungen", "Your settings"),
                        () => p.navigate("settings"),
                        false,
                      ],
                      [
                        Download,
                        t("Spieldateien installieren", "Install game files"),
                        p.install,
                        p.busy || !profile.version || !p.desktop,
                      ],
                      [
                        Activity,
                        t("System prüfen", "Check system"),
                        p.diagnostics,
                        false,
                      ],
                    ].map(([Icon, title, action, disabled]) => {
                      const I = Icon as typeof Home;
                      return (
                        <button
                          className="card glass"
                          key={String(title)}
                          onClick={action as () => void}
                          disabled={Boolean(disabled)}
                        >
                          <div className="card-top">
                            <I size={27} />
                            <ArrowUpRight size={16} />
                          </div>
                          <h3>{String(title)}</h3>
                        </button>
                      );
                    })}
                  </section>
                </main>
              </div>
            </div>
          </>,
          root,
        )}
    </div>
  );
  function authGreeting() {
    return p.auth.account
      ? t(
          `Willkommen zurück, ${p.auth.account.name}`,
          `Welcome back, ${p.auth.account.name}`,
        )
      : t("Willkommen bei OBI", "Welcome to OBI");
  }
}
