// Studio area "Sound": the AI (or you) writes a sound recipe, OBI synthesizes it, you hear it at once
// and can save it to your library or export a WAV. Getting the sounds into the game is not wired up
// yet (Minecraft needs OGG files and an OBI mod update); the area says so honestly.
import { useEffect, useMemo, useRef, useState } from "react";
import { Check, Download, Play, Plus, Trash2 } from "lucide-react";
import * as api from "../api";
import { PremiumLock } from "./premium";
import AiChat, { useAiReady } from "./AiChat";
import { applySoundRequest, EVENTS, FILTERS, layer, normalizeSound, PRESETS, RATE, render, SoundLayer, SoundSpec, toWav, WAVES } from "./sound";
import { newId } from "./design";

type T = (de: string, en: string) => string;
const EVENT_LABEL: Record<string, [string, string]> = {
  hit: ["Treffer", "Hit"], crit: ["Kritischer Treffer", "Critical hit"], swing: ["Schwung", "Swing"], bow: ["Bogenschuss", "Bow shot"], pickup: ["Aufheben", "Pickup"],
  levelup: ["Level-Up", "Level up"], click: ["Menü-Klick", "Menu click"], hover: ["Menü-Hover", "Menu hover"], notify: ["Chat-Ping", "Chat ping"], jump: ["Sprung", "Jump"],
  land: ["Landen", "Land"], break: ["Block abbauen", "Break block"], place: ["Block setzen", "Place block"], kill: ["Kill", "Kill"],
};

function Wave({ samples, label }: { samples: Float32Array; label: string }) {
  const ref = useRef<HTMLCanvasElement>(null);
  useEffect(() => {
    const c = ref.current!, x = c.getContext("2d")!, w = c.width, h = c.height;
    x.clearRect(0, 0, w, h);
    const accent = getComputedStyle(c).getPropertyValue("--accent").trim() || "#b493e5";
    x.fillStyle = accent;
    const per = Math.max(1, Math.floor(samples.length / w));
    for (let i = 0; i < w; i++) {
      let mx = 0;
      for (let k = i * per; k < Math.min(samples.length, (i + 1) * per); k++) mx = Math.max(mx, Math.abs(samples[k]));
      const a = mx * h * 0.46;
      x.fillRect(i, h / 2 - a, 1, Math.max(1, a * 2));
    }
  }, [samples]);
  return <canvas ref={ref} width={600} height={160} className="sound-wave" role="img" aria-label={label} />;
}

export default function SoundEditor({ t, aiEnabled }: { t: T; aiEnabled: boolean }) {
  const de = t("de", "en") === "de";
  const [s, setS] = useState<SoundSpec>(() => normalizeSound(PRESETS.hit));
  const [id, setId] = useState<string | null>(null);
  const [saved, setSaved] = useState<api.StoredDesign[]>([]);
  const [status, setStatus] = useState("");
  const aiReady = useAiReady(aiEnabled);
  const audio = useRef<AudioContext | null>(null);
  const samples = useMemo(() => render(s), [JSON.stringify(s)]);
  const reload = () => api.designList().then((l) => setSaved(l.filter((d) => d.kind === "sound").sort((a, b) => b.updated - a.updated))).catch(() => {});
  useEffect(() => { reload(); }, []);

  const play = (spec = s) => {
    const ctx = audio.current ?? (audio.current = new AudioContext());
    const data = spec === s ? samples : render(spec);
    const pitch = 1 + (Math.random() * 2 - 1) * spec.pitchJitter;
    const buf = ctx.createBuffer(1, data.length, RATE);
    buf.copyToChannel(new Float32Array(data), 0);
    const src = ctx.createBufferSource();
    src.buffer = buf; src.playbackRate.value = pitch;
    const g = ctx.createGain(); g.gain.value = 0.7;
    src.connect(g).connect(ctx.destination);
    src.start();
  };
  const onWish = (text: string, ai: unknown | null) => {
    const next = ai ? normalizeSound(ai, s) : applySoundRequest(s, text);
    if (JSON.stringify(next) === JSON.stringify(s)) return null;
    setS(next);
    setTimeout(() => play(next), 30);
    return t(`Sound „${next.name || EVENT_LABEL[next.event][0]}“ gebaut (${next.layers.length} Schicht${next.layers.length > 1 ? "en" : ""}). Spielt gleich ab, unten kannst du jede Schicht fein einstellen.`,
      `Built "${next.name || EVENT_LABEL[next.event][1]}" (${next.layers.length} layer${next.layers.length > 1 ? "s" : ""}). It plays now; fine-tune every layer below.`);
  };
  // simple buttons: change the whole sound at once and play it right away
  const tweak = (f: (l: SoundLayer) => Partial<SoundLayer>, g: Partial<SoundSpec> = {}) => {
    const next = normalizeSound({ ...s, ...g, layers: s.layers.map((l) => ({ ...l, ...f(l) })) }, s);
    setS(next); setTimeout(() => play(next), 30);
  };
  const setL = (i: number, p: Partial<SoundLayer>) => setS((cur) => normalizeSound({ ...cur, layers: cur.layers.map((l, k) => (k === i ? { ...l, ...p } : l)) }, cur));
  const save = async () => {
    const name = s.name.trim() || EVENT_LABEL[s.event][de ? 0 : 1];
    const did = id ?? newId();
    await api.designSave({ id: did, kind: "sound", name, spec: { ...s, name }, updated: Date.now() });
    setId(did); setS({ ...s, name });
    setStatus(t("In deiner Sound-Bibliothek gespeichert.", "Saved to your sound library."));
    reload();
  };
  const exportWav = () => {
    const blob = new Blob([toWav(samples)], { type: "audio/wav" });
    const a = document.createElement("a");
    a.href = URL.createObjectURL(blob);
    a.download = (s.name.trim() || s.event).replace(/[^\w\-äöüÄÖÜß ]/g, "") + ".wav";
    a.click();
    setTimeout(() => URL.revokeObjectURL(a.href), 2000);
  };
  const N = (v: number, lo: number, hi: number, step: number, on: (x: number) => void, label: string) => (
    <label>{label}<input type="range" min={lo} max={hi} step={step} value={v} onChange={(e) => on(+e.target.value)} /></label>
  );

  return (
    <div className="design-editor visuals-editor">
      <section className="design-chat glass" aria-label={t("Sound", "Sound")}>
        <AiChat t={t} kind="sound" aiReady={aiReady} current={() => ({ event: s.event, layers: s.layers, drive: s.drive, echo: s.echo, pitchJitter: s.pitchJitter, name: s.name })}
          hello={t("Beschreib deinen Sound: „harter Treffer mit Bass“, „sanfter Klick“, „Level-Up wie in einem Arcade-Spiel“. OBI baut ihn aus eigenen Klängen, keine fremden Dateien.", "Describe your sound: \"hard hit with bass\", \"soft click\", \"arcade level up\". OBI builds it from its own synth, no foreign files.")}
          examples={[["harter Treffer mit Bass", "hard hit with bass"], ["leiser weicher Menü-Klick", "soft quiet menu click"], ["Level-Up wie Arcade", "arcade style level up"], ["schneller Schwert-Swoosh", "fast sword swoosh"]]}
          placeholder={t("z. B. „Treffer wie Glas“", "e.g. \"hit like glass\"")} onWish={onWish} />
        <PremiumLock t={t}>
        <div className="visuals-controls">
          <h3>{t("Wofür", "For")}</h3>
          <div className="material-row">
            {EVENTS.map((e) => <button key={e} className={s.event === e ? "chosen" : ""} aria-pressed={s.event === e} onClick={() => setS({ ...s, event: e })}>{EVENT_LABEL[e][de ? 0 : 1]}</button>)}
          </div>
          <h3>{t("Schnell anpassen", "Quick tweaks")}</h3>
          <div className="material-row sound-quick">
            <button onClick={() => tweak((l) => ({ freq: l.freq * 0.8, freqEnd: l.freqEnd * 0.8 }))}>{t("Tiefer", "Lower")}</button>
            <button onClick={() => tweak((l) => ({ freq: l.freq * 1.25, freqEnd: l.freqEnd * 1.25 }))}>{t("Höher", "Higher")}</button>
            <button onClick={() => tweak((l) => ({ decay: l.decay * 0.7 }))}>{t("Kürzer", "Shorter")}</button>
            <button onClick={() => tweak((l) => ({ decay: l.decay * 1.4 }))}>{t("Länger", "Longer")}</button>
            <button onClick={() => tweak(() => ({}), { drive: Math.min(1, s.drive + 0.2) })}>{t("Härter", "Harder")}</button>
            <button onClick={() => tweak(() => ({}), { drive: Math.max(0, s.drive - 0.2) })}>{t("Weicher", "Softer")}</button>
            <button onClick={() => tweak((l) => ({ volume: Math.min(1, l.volume * 1.2) }))}>{t("Lauter", "Louder")}</button>
            <button onClick={() => tweak((l) => ({ volume: l.volume * 0.8 }))}>{t("Leiser", "Quieter")}</button>
          </div>
          {N(s.echo, 0, 1, 0.01, (x) => setS({ ...s, echo: x }), t("Hall", "Echo"))}
          <details className="tool-more">
          <summary>{t("Profi: einzelne Klang-Schichten", "Pro: single sound layers")}</summary>
          {s.layers.map((l, i) => (
            <div key={i} className="sound-layer">
              <header><span>{t(`Schicht ${i + 1}`, `Layer ${i + 1}`)}</span>
                {s.layers.length > 1 && <button className="icon-only" aria-label={t("Schicht löschen", "Delete layer")} onClick={() => setS(normalizeSound({ ...s, layers: s.layers.filter((_, k) => k !== i) }, s))}><Trash2 size={13} /></button>}
              </header>
              <div className="material-row">{WAVES.map((w) => <button key={w} className={l.wave === w ? "chosen" : ""} onClick={() => setL(i, { wave: w })}>{w === "noise" ? t("Rauschen", "noise") : w}</button>)}</div>
              {N(Math.log2(l.freq), Math.log2(20), Math.log2(8000), 0.01, (x) => setL(i, { freq: Math.round(2 ** x) }), t(`Ton ${l.freq} Hz`, `Pitch ${l.freq} Hz`))}
              {N(Math.log2(l.freqEnd), Math.log2(20), Math.log2(8000), 0.01, (x) => setL(i, { freqEnd: Math.round(2 ** x) }), t(`Ende ${l.freqEnd} Hz`, `End ${l.freqEnd} Hz`))}
              {N(l.decay, 0.02, 1.5, 0.01, (x) => setL(i, { decay: x }), t("Ausklingen", "Decay"))}
              {N(l.start, 0, 0.5, 0.01, (x) => setL(i, { start: x }), t("Verzögerung", "Delay"))}
              {N(l.volume, 0, 1, 0.01, (x) => setL(i, { volume: x }), t("Lautstärke", "Volume"))}
              <div className="material-row">{FILTERS.map((f) => <button key={f} className={l.filter === f ? "chosen" : ""} onClick={() => setL(i, { filter: f })}>{{ none: t("ohne Filter", "no filter"), lowpass: t("dumpf", "low-pass"), highpass: t("hell", "high-pass"), bandpass: t("Band", "band-pass") }[f]}</button>)}</div>
              {l.filter !== "none" && N(Math.log2(l.cutoff), Math.log2(40), Math.log2(12000), 0.01, (x) => setL(i, { cutoff: Math.round(2 ** x) }), t(`Filter ${l.cutoff} Hz`, `Filter ${l.cutoff} Hz`))}
            </div>
          ))}
          {s.layers.length < 4 && <button className="quiet-button" onClick={() => setS(normalizeSound({ ...s, layers: [...s.layers, layer()] }, s))}><Plus size={13} />{t("Schicht dazu", "Add layer")}</button>}
          {N(s.drive, 0, 1, 0.01, (x) => setS({ ...s, drive: x }), t("Crunch", "Crunch"))}
          {N(s.pitchJitter, 0, 0.2, 0.005, (x) => setS({ ...s, pitchJitter: x }), t("Zufällige Tonhöhe", "Random pitch"))}
          </details>
        </div>
        </PremiumLock>
      </section>
      <section className="design-stage glass">
        <div className="preview-top"><span>{t("Wellenform", "Waveform")}</span><span>{EVENT_LABEL[s.event][de ? 0 : 1]}</span></div>
        <Wave samples={samples} label={t("Wellenform des Sounds", "Sound waveform")} />
        <div className="design-actions">
          <input aria-label={t("Name", "Name")} value={s.name} maxLength={40} placeholder={t("Name", "Name")} onChange={(e) => setS({ ...s, name: e.target.value })} />
          <button className="launch" onClick={() => play()}><Play size={15} />{t("Anhören", "Play")}</button>
          <button className="quiet-button" onClick={save}><Check size={14} />{t("Speichern", "Save")}</button>
          <button className="quiet-button" onClick={exportWav}><Download size={14} />WAV</button>
        </div>
        <p className="area-note" role="status">{status || t("Im Spiel noch nicht angebunden: Minecraft braucht dafür OGG-Dateien und ein Update der OBI-Mod. Bis dahin kannst du Sounds bauen, speichern und als WAV exportieren.", "Not wired into the game yet: Minecraft needs OGG files and an OBI mod update for that. Until then, build, save and export sounds as WAV.")}</p>
        {saved.length > 0 && (
          <section className="saved-drafts design-saved">
            <h2>{t("Deine Sounds", "Your sounds")}</h2>
            <div>
              {saved.map((d) => (
                <div key={d.id} className={"glass saved-design" + (d.id === id ? " current" : "")}>
                  <button onClick={() => { const n = normalizeSound(d.spec); setS(n); setId(d.id); play(n); }}>
                    <strong>{d.name}</strong><small>{EVENT_LABEL[normalizeSound(d.spec).event][de ? 0 : 1]}</small>
                  </button>
                  <button className="icon-only" aria-label={t("Löschen", "Delete")} onClick={async () => { await api.designDelete(d.id); if (id === d.id) setId(null); reload(); }}><Trash2 size={14} /></button>
                </div>
              ))}
            </div>
          </section>
        )}
      </section>
    </div>
  );
}
