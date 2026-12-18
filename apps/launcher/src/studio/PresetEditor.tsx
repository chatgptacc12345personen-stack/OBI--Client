// Studio area "Client Preset": graphics settings by wish ("mehr FPS auf meinem Laptop", "PvP mit FOV 90")
// or by hand. Saved in the launcher and written into options.txt of the profile once at the next game start.
import { useEffect, useState } from "react";
import { Gamepad2, Power } from "lucide-react";
import * as api from "../api";
import { PremiumLock } from "./premium";
import AiChat, { useAiReady } from "./AiChat";
import { applyPresetRequest, heaviness, normalizePreset, Preset, PRESETS } from "./preset";

type T = (de: string, en: string) => string;

export default function PresetEditor({ t, aiEnabled }: { t: T; aiEnabled: boolean }) {
  const de = t("de", "en") === "de";
  const [p, setP] = useState<Preset>(PRESETS.balanced);
  const [on, setOn] = useState(false);
  const [status, setStatus] = useState("");
  const aiReady = useAiReady(aiEnabled);
  useEffect(() => {
    api.presetGet().then((raw) => {
      const o = raw as { on?: boolean; current?: unknown } | null;
      if (o?.current) setP(normalizePreset(o.current));
      setOn(!!o?.on);
    }).catch(() => {});
  }, []);
  const set = (x: Partial<Preset>) => setP((cur) => normalizePreset({ ...cur, ...x }, cur));
  const onWish = (text: string, ai: unknown | null) => {
    const next = ai ? normalizePreset(ai, p) : applyPresetRequest(p, text);
    if (JSON.stringify(next) === JSON.stringify(p)) return null;
    setP(next);
    return t(`Eingestellt: Sichtweite ${next.renderDistance}, Grafik ${G[next.graphics][0]}, ${next.maxFps >= 260 ? "FPS unbegrenzt" : `max. ${next.maxFps} FPS`}, FOV ${next.fov}.`,
      `Set: render distance ${next.renderDistance}, graphics ${G[next.graphics][1]}, ${next.maxFps >= 260 ? "unlimited FPS" : `max ${next.maxFps} FPS`}, FOV ${next.fov}.`);
  };
  const save = async (active: boolean) => {
    try {
      await api.presetSave({ on: active, saved: Date.now(), current: p });
      setOn(active);
      setStatus(active
        ? t("Gespeichert. Wird beim nächsten Spielstart einmal übernommen. Was du danach im Spiel änderst, bleibt.", "Saved. Applied once at the next game start. Whatever you change in the game afterwards stays.")
        : t("Preset aus: Minecraft behält deine eigenen Einstellungen.", "Preset off: Minecraft keeps your own settings."));
    } catch (e) { setStatus(t("Speichern fehlgeschlagen: ", "Saving failed: ") + String(e).slice(0, 120)); }
  };
  const G: Record<Preset["graphics"], [string, string]> = { fast: ["Schnell", "Fast"], fancy: ["Schön", "Fancy"], fabulous: ["Fabelhaft", "Fabulous"] };
  const R = (label: string, v: number, lo: number, hi: number, step: number, on: (x: number) => void, show = String(v)) => (
    <label>{label} <b>{show}</b><input type="range" min={lo} max={hi} step={step} value={v} onChange={(e) => on(+e.target.value)} /></label>
  );
  const C = (label: string, v: boolean, on: (x: boolean) => void) => (
    <label className="check"><input type="checkbox" checked={v} onChange={(e) => on(e.target.checked)} />{label}</label>
  );
  const load = heaviness(p);

  return (
    <div className="design-editor visuals-editor">
      <section className="design-chat glass" aria-label={t("Client Preset", "Client preset")}>
        <AiChat t={t} kind="preset" aiReady={aiReady} current={() => p}
          hello={t("Sag, was du willst: „mehr FPS auf meinem Laptop“, „PvP mit FOV 90“, „schön für Screenshots“. Es sind nur normale Minecraft-Einstellungen.", "Say what you want: \"more FPS on my laptop\", \"PvP with FOV 90\", \"pretty for screenshots\". Only normal Minecraft settings.")}
          examples={[["mehr FPS auf meinem Laptop", "more FPS on my laptop"], ["PvP mit FOV 90", "PvP with FOV 90"], ["schön für Screenshots", "pretty for screenshots"], ["Sichtweite 16 aber flüssig", "render distance 16 but smooth"]]}
          placeholder={t("z. B. „mehr FPS“", "e.g. \"more FPS\"")} onWish={onWish} />
        <div className="visuals-controls">
          <h3>{t("Schnellwahl", "Quick pick")}</h3>
          <div className="material-row">
            {(Object.keys(PRESETS) as (keyof typeof PRESETS)[]).map((k) => <button key={k} className={p.name === PRESETS[k].name ? "chosen" : ""} onClick={() => setP(PRESETS[k])}>{PRESETS[k].name}</button>)}
          </div>
        </div>
      </section>
      <section className="design-stage glass">
        <div className="preview-top"><span>{t("Video-Einstellungen", "Video settings")}</span><span>{on ? t("im Spiel aktiv", "active in game") : t("nicht aktiv", "not active")}</span></div>
        <PremiumLock t={t}>
        <div className="visuals-controls preset-grid">
          {R(t("Sichtweite (Chunks)", "Render distance"), p.renderDistance, 2, 32, 1, (x) => set({ renderDistance: x }))}
          {R(t("Max. FPS", "Max FPS"), p.maxFps, 10, 260, 5, (x) => set({ maxFps: x }), p.maxFps >= 260 ? t("unbegrenzt", "unlimited") : String(p.maxFps))}
          {R("FOV", p.fov, 30, 110, 1, (x) => set({ fov: x }))}
          {R(t("Helligkeit", "Brightness"), p.brightness, 0, 1, 0.05, (x) => set({ brightness: x }), `${Math.round(p.brightness * 100)} %`)}
          <div className="material-row">{(["fast", "fancy", "fabulous"] as const).map((g) => <button key={g} className={p.graphics === g ? "chosen" : ""} onClick={() => set({ graphics: g })}>{G[g][de ? 0 : 1]}</button>)}</div>
          {C("V-Sync", p.vsync, (x) => set({ vsync: x }))}
        </div>
        <details className="tool-more preset-more">
          <summary>{t("Mehr Einstellungen", "More settings")}</summary>
          <div className="visuals-controls preset-grid">
            {R(t("Simulationsdistanz", "Simulation distance"), p.simulationDistance, 5, 32, 1, (x) => set({ simulationDistance: x }))}
            {R(t("Wesen-Sichtweite", "Entity distance"), p.entityDistance, 0.5, 5, 0.25, (x) => set({ entityDistance: x }), `${Math.round(p.entityDistance * 100)} %`)}
            {R(t("Biom-Übergang", "Biome blend"), p.biomeBlend, 0, 7, 1, (x) => set({ biomeBlend: x }))}
            {R("Mipmap", p.mipmap, 0, 4, 1, (x) => set({ mipmap: x }))}
            {R(t("GUI-Größe (0 = auto)", "GUI scale (0 = auto)"), p.guiScale, 0, 4, 1, (x) => set({ guiScale: x }))}
            <div className="material-row">{(["all", "decreased", "minimal"] as const).map((g) => <button key={g} className={p.particles === g ? "chosen" : ""} onClick={() => set({ particles: g })}>{{ all: t("Partikel: alle", "Particles: all"), decreased: t("weniger", "decreased"), minimal: t("minimal", "minimal") }[g]}</button>)}</div>
            <div className="material-row">{(["off", "fast", "fancy"] as const).map((g) => <button key={g} className={p.clouds === g ? "chosen" : ""} onClick={() => set({ clouds: g })}>{{ off: t("Wolken aus", "Clouds off"), fast: t("schnell", "fast"), fancy: t("schön", "fancy") }[g]}</button>)}</div>
            {C(t("Schatten von Wesen", "Entity shadows"), p.entityShadows, (x) => set({ entityShadows: x }))}
            {C(t("Weiche Beleuchtung", "Smooth lighting"), p.smoothLighting, (x) => set({ smoothLighting: x }))}
            {C(t("Kamerawackeln", "View bobbing"), p.bobbing, (x) => set({ bobbing: x }))}
          </div>
        </details>
        </PremiumLock>
        <p className="area-note">{t(`Grafiklast etwa ${load} von 100: je weniger, desto mehr FPS. Für den großen FPS-Sprung zusätzlich das Mod-Paket „Max FPS“ nutzen.`, `Graphics load about ${load} of 100: lower means more FPS. For the big FPS jump also use the "Max FPS" mod pack.`)}</p>
        <div className="design-actions">
          <button className="launch" onClick={() => save(true)}><Gamepad2 size={15} />{t("Im Spiel nutzen", "Use in game")}</button>
          {on && <button className="quiet-button" onClick={() => save(false)}><Power size={14} />{t("Preset aus", "Preset off")}</button>}
        </div>
        <p className="area-note" role="status">{status || t("Nur normale Minecraft-Video-Einstellungen, so wie im Spielmenü. Was du im Spiel änderst, bleibt.", "Only normal Minecraft video settings, like in the game menu. Whatever you change in the game stays.")}</p>
      </section>
    </div>
  );
}
