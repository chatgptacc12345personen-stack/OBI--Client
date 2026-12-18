import { obiMod, OBI_RANGE } from "../obiVersions";
import React, { useEffect, useState } from "react";
import * as api from "../api";
import { gate, describe } from "../ai/planner";
// three.js only loads when the sword/sky editor opens
const DesignEditor = React.lazy(() => import("../studio/DesignEditor"));
const VisualsEditor = React.lazy(() => import("../studio/VisualsEditor"));
const ToolAnimEditor = React.lazy(() => import("../studio/ToolAnimEditor"));
const SkinEditor = React.lazy(() => import("../studio/SkinEditor"));
const CapeEditor = React.lazy(() => import("../studio/CapeEditor"));
const CrosshairEditor = React.lazy(() => import("../studio/CrosshairEditor"));
const SoundEditor = React.lazy(() => import("../studio/SoundEditor"));
const PresetEditor = React.lazy(() => import("../studio/PresetEditor"));
import {
  Check,
  ArrowUpRight,
  Palette,
  SlidersHorizontal,
  Image,
  UserRound,
  Volume2,
  Swords,
  Crosshair,
  Shirt,
  Play,
  Wand2,
  Undo2,
  X,
  Activity,
  BoxSelect,
} from "lucide-react";
export const palettes = [
  ["Amethyst", "#b493e5"],
  ["Rose Quartz", "#e29bb8"],
  ["Glacier", "#8ebee6"],
  ["Emerald", "#8fc7ad"],
  ["Amber", "#dbb77e"],
  ["Graphite", "#b2b5c3"],
];
export default function Studio({ t, profile = null, aiEnabled = true }) {
  const [kind, setKind] = useState("Tools"),
    [color, setColor] = useState(0),
    [prompt, setPrompt] = useState(""),
    [name, setName] = useState("Midnight"),
    [density, setDensity] = useState(false),
    [saved, setSaved] = useState([]),
    [status, setStatus] = useState(""),
    [ai, setAi] = useState(null),
    [aiBusy, setAiBusy] = useState(false),
    [proposal, setProposal] = useState(null),
    [undo, setUndo] = useState(null);
  const de = t("de", "en") === "de";
  useEffect(() => {
    const refresh = () => api.aiStatus().then(setAi).catch(() => setAi(null));
    refresh();
  }, []);
  const askAi = async () => {
    if (!prompt.trim()) return;
    setAiBusy(true);
    setProposal(null);
    try {
      const raw = await api.aiPlan(kind, prompt);
      const { proposal: p, reasons } = gate(raw, prompt, kind);
      setProposal({ ...p, text: describe(p, reasons, de) });
    } catch (e) {
      setProposal({ status: "error", text: String(e) });
    } finally {
      setAiBusy(false);
    }
  };
  const applyProposal = () => {
    const c = proposal.changes;
    setUndo({ kind, color, name, density, prompt });
    setKind(shown(proposal.area === "Item" ? "Tools" : proposal.area));
    if (c.palette) setColor(palettes.findIndex((p) => p[0] === c.palette));
    if (c.compact !== undefined) setDensity(c.compact);
    if (c.name) setName(c.name.trim().slice(0, 40));
    if (c.description) setPrompt(c.description);
    setProposal(null);
    setStatus(t("KI-Vorschlag übernommen (nur Entwurf).", "AI proposal applied (draft only)."));
  };
  const revert = () => {
    setKind(undo.kind);
    setColor(undo.color);
    setName(undo.name);
    setDensity(undo.density);
    setPrompt(undo.prompt);
    setUndo(null);
    setStatus(t("Rückgängig gemacht.", "Undone."));
  };
  // HUD, effects and sound were taken out of the studio (they distracted and the game's own sound is better)
  const shown = (k) => (k === "HUD" || k === "Effects" || k === "Sound" ? "Client Preset" : k);
  const kinds = [
    ["Client Preset", SlidersHorizontal],
    ["Skin", UserRound],
    ["Tools", Swords],
    ["Sky", Image],
    ["Capes", Shirt],
    ["Crosshair", Crosshair],
    ["Animations", Activity],
    ["Outline", BoxSelect],
  ];
  const accent = palettes[color][1];
  const save = () => {
    if (!name.trim()) {
      setStatus(
        t("Gib deinem Preset einen Namen.", "Give your preset a name."),
      );
      return;
    }
    setSaved([...saved, { name: name.trim(), color: accent, kind, prompt }]);
    setStatus(
      t(
        "Entwurf für diese Sitzung gespeichert.",
        "Draft saved for this session.",
      ),
    );
  };
  return (
    <>
      {profile && profile.version && !(obiMod(profile.version) && (profile.loader === "fabric" || profile.loader === "vanilla")) && (
        <p className="area-note studio-profile-note" role="note">
          {t(`Dein Profil „${profile.name}“ läuft mit ${profile.version} (${profile.loader}). Designs aus dem AI Studio erscheinen im Spiel nur mit Minecraft ${OBI_RANGE[0]} bis ${OBI_RANGE[1]} (Vanilla oder Fabric). Wähle unter Profile ein passendes Profil.`,
            `Your profile "${profile.name}" runs ${profile.version} (${profile.loader}). AI Studio designs only show in game on Minecraft ${OBI_RANGE[0]} to ${OBI_RANGE[1]} (vanilla or Fabric). Pick a matching profile under Profiles.`)}
        </p>
      )}
      <div className="creation-types">
        {kinds.map(([label, Icon]) => (
          <button
            key={label}
            aria-pressed={kind === label}
            className={kind === label ? "chosen" : ""}
            onClick={() => {
              setKind(label);
              setStatus("");
            }}
          >
            <Icon size={18} />
            {label === "Effects" ? t("Effekte", "Effects") : label === "Animations" ? t("Tool-Animationen", "Tool animations") : label === "Outline" ? t("Blockumrandung", "Block outline") : label === "Tools" ? t("Waffen & Tools", "Weapons & tools") : label === "Crosshair" ? t("Fadenkreuz", "Crosshair") : label}
          </button>
        ))}
      </div>
      {kind === "Skin" ? (
        <React.Suspense fallback={<p className="area-note">{t("Editor lädt …", "Loading editor …")}</p>}>
          <SkinEditor t={t} aiEnabled={aiEnabled} />
        </React.Suspense>
      ) : kind === "Capes" || kind === "Crosshair" || kind === "Sound" || kind === "Client Preset" ? (
        <React.Suspense fallback={<p className="area-note">{t("Editor lädt …", "Loading editor …")}</p>}>
          {kind === "Capes" ? <CapeEditor t={t} aiEnabled={aiEnabled} />
            : kind === "Crosshair" ? <CrosshairEditor t={t} aiEnabled={aiEnabled} />
            : kind === "Sound" ? <SoundEditor t={t} aiEnabled={aiEnabled} />
            : <PresetEditor t={t} aiEnabled={aiEnabled} />}
        </React.Suspense>
      ) : kind === "Animations" ? (
        <React.Suspense fallback={<p className="area-note">{t("Editor lädt …", "Loading editor …")}</p>}>
          <ToolAnimEditor t={t} aiEnabled={aiEnabled} />
        </React.Suspense>
      ) : kind === "Effects" || kind === "Outline" ? (
        <React.Suspense fallback={<p className="area-note">{t("Editor lädt …", "Loading editor …")}</p>}>
          <VisualsEditor key={kind} t={t} aiEnabled={aiEnabled} area={kind === "Outline" ? "outline" : "effects"} />
        </React.Suspense>
      ) : (kind === "Sky" || kind === "Tools") ? (
        <React.Suspense fallback={<p className="area-note">{t("Editor lädt …", "Loading editor …")}</p>}>
          <DesignEditor t={t} kind={kind === "Tools" ? "tool" : "sky"} ai={ai} aiEnabled={aiEnabled} />
        </React.Suspense>
      ) : (<>
      <div className="studio-workspace">
        <section className="studio-editor glass">
          <label htmlFor="preset-name">
            {t("Name deines Entwurfs", "Draft name")}
          </label>
          <input
            id="preset-name"
            value={name}
            maxLength={40}
            onChange={(e) => setName(e.target.value)}
          />
          <label>{t("Akzentfarbe", "Accent color")}</label>
          <div className="palette-options">
            {palettes.map(([label, c], i) => (
              <button
                style={{ "--swatch": c }}
                key={label}
                aria-label={label}
                aria-pressed={color === i}
                onClick={() => setColor(i)}
                className={color === i ? "picked" : ""}
              >
                <span />
                {color === i && <Check size={13} />}
              </button>
            ))}
          </div>
          <p className="palette-name">
            {palettes[color][0]} <span>{accent}</span>
          </p>
          <label htmlFor="studio-idea">
            {t("Beschreibe deine Idee", "Describe your idea")}
          </label>
          <textarea
            id="studio-idea"
            value={prompt}
            onChange={(e) => setPrompt(e.target.value)}
            placeholder={t(
              "Zum Beispiel: dunkles Obsidian, feine roséfarbene Akzente, ein kompaktes HUD …",
              "For example: dark obsidian, soft rose accents, a compact HUD …",
            )}
          />
          <div className="ai-row">
            <button
              className="quiet-button"
              disabled={!aiEnabled || !ai?.ready || aiBusy || !prompt.trim()}
              onClick={askAi}
            >
              <Wand2 size={14} />
              {aiBusy
                ? t("KI denkt …", "AI is thinking …")
                : t("KI-Vorschlag", "AI proposal")}
            </button>
            {undo && (
              <button className="quiet-button" onClick={revert}>
                <Undo2 size={14} />
                {t("Rückgängig", "Undo")}
              </button>
            )}
            <small className="muted">
              {!api.desktop
                ? t("KI nur in der Desktop-App.", "AI only in the desktop app.")
                : !aiEnabled
                  ? t("KI in den Einstellungen ausgeschaltet.", "AI turned off in settings.")
                  : !ai?.ready
                    ? t("OBI-KI gerade nicht erreichbar.", "OBI AI not reachable right now.")
                    : t("OBI-KI · Online", "OBI AI · online")}
            </small>
          </div>
          {proposal && (
            <div className={"ai-proposal " + (proposal.status === "preview" ? "" : "muted-card")} role="status">
              <span>{proposal.text}</span>
              {proposal.status === "preview" && proposal.changes.description && (
                <small className="muted">„{proposal.changes.description}“</small>
              )}
              <div className="ai-row">
                {proposal.status === "preview" && (
                  <button className="quiet-button" onClick={applyProposal}>
                    <Check size={14} />
                    {t("Übernehmen", "Apply")}
                  </button>
                )}
                <button className="quiet-button" onClick={() => setProposal(null)}>
                  <X size={14} />
                  {t("Verwerfen", "Dismiss")}
                </button>
              </div>
            </div>
          )}
          {(kind === "Client Preset" || kind === "HUD") && (
            <button
              className="setting-row"
              role="switch"
              aria-checked={density}
              onClick={() => setDensity(!density)}
            >
              {t("Kompaktes Layout", "Compact layout")}
              <span className={"switch " + (density ? "on" : "")}>
                <i />
              </span>
            </button>
          )}
          <button className="launch studio-save" onClick={save}>
            <Check size={15} />
            {t("Entwurf merken", "Save draft")}
          </button>
          <p className="area-note" role="status">
            {status ||
              t(
                "Die KI schlägt nur Änderungen an Farbe, Name, Layout und Konzepttext vor. Bilder, Sounds und Modelle erzeugt sie nicht.",
                "The AI only proposes color, name, layout and concept text changes. It does not create images, sounds or models.",
              )}
          </p>
        </section>
        <section
          className="studio-preview glass"
          style={{ "--accent": accent }}
        >
          <div className="preview-top">
            <span>{t("Vorschau", "Preview")}</span>
            <span>{kind}</span>
          </div>
          {kind === "Client Preset" ? (
            <div className={"mini-client " + (density ? "compact" : "")}>
              <div className="mini-nav">
                <b>O</b>
                <i />
                <i />
                <i />
              </div>
              <div className="mini-main">
                <span className="mini-title">OBI</span>
                <div className="mini-hero">
                  <span>{name || "Untitled"}</span>
                </div>
                <div className="mini-launch">
                  <span className="mini-socket"><Play size={10} fill="currentColor" /></span>
                  {t("Spielen", "Play")}
                </div>
                <div className="mini-cards">
                  <i />
                  <i />
                  <i />
                </div>
              </div>
            </div>
          ) : kind === "HUD" ? (
            <div className={"hud-canvas " + (density ? "compact" : "")}>
              <span>120 FPS</span>
              <div>
                W<br />A S D
              </div>
              <p>+ + + + +</p>
            </div>
          ) : (
            <div className="concept-canvas">
              {kind === "Skin" ? (
                <UserRound size={90} />
              ) : kind === "Sound" ? (
                <div className="sound-bars">
                  {[20, 45, 75, 60, 30, 50, 24].map((h, i) => (
                    <i key={i} style={{ height: h, background: accent }} />
                  ))}
                </div>
              ) : (
                <div className="sky-orbit" />
              )}
              <h3>{name || kind}</h3>
              <p>
                {t(
                  "Stilkonzept · noch kein generiertes Asset",
                  "Style concept · not a generated asset",
                )}
              </p>
            </div>
          )}
          <div className="preview-summary">
            <h3>
              {palettes[color][0]} / {name}
            </h3>
            <p>
              {t(
                "Obsidian bleibt die Basis. Deine Farbe setzt die Akzente.",
                "Obsidian stays the base. Your color adds the accents.",
              )}
            </p>
          </div>
        </section>
      </div>
      </>)}
      {saved.length > 0 && kind === "HUD" && (
        <section className="saved-drafts">
          <h2>{t("Deine Entwürfe", "Your drafts")}</h2>
          <div>
            {saved.map((draft, i) => (
              <button
                key={i}
                className="glass"
                onClick={() => {
                  setName(draft.name);
                  setKind(shown(draft.kind === "Item" ? "Tools" : draft.kind));
                  setColor(palettes.findIndex((p) => p[1] === draft.color));
                  setPrompt(draft.prompt);
                  setStatus("");
                }}
              >
                <span style={{ background: draft.color }} />
                <strong>{draft.name}</strong>
                <small>{draft.kind}</small>
                <ArrowUpRight size={14} />
              </button>
            ))}
          </div>
        </section>
      )}
    </>
  );
}
