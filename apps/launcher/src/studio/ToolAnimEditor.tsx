// "Tool-Animationen": how weapons and tools move in your hand (swing) and when you inspect them.
// Applies to every item without its own design from "Waffen & Tools". The preview plays the animation on an
// example weapon exactly like the game (animPose.ts = InspectAnim.java). Own tracks come from the AI (tool AI,
// it answers with an inspect style or own keys) or from a dropped video (motion read locally, rough copy).
import { useEffect, useRef, useState } from "react";
import { Film, Gamepad2, Play, RotateCcw } from "lucide-react";
import * as api from "../api";
import AiChat, { useAiReady } from "./AiChat";
import { PremiumLock } from "./premium";
import Preview3D, { PlayAnim } from "./Preview3D";
import { AnimKey, normalizeKeys } from "./animPose";
import { defaultTool, Model, Slot, ToolSpec } from "./toolSpec";

import { defaultVisuals, INSPECT_KEYS, INSPECTS, normalizeVisuals, SWINGS, Visuals, visualsFiles, visualsForGame } from "./visuals";

type T = (de: string, en: string) => string;
const EXAMPLES: [Slot, Model, string, string][] = [["blade", "katana", "Katana", "Katana"], ["axe", "bearded", "Axt", "Axe"], ["blade", "karambit", "Karambit", "Karambit"], ["blade", "sword", "Schwert", "Sword"], ["mace", "hammer", "Hammer", "Hammer"]];
const IN: Record<string, [string, string]> = {
  karambit: ["Zeigen", "Show"], flip: ["Hochwerfen", "Flip"], spin: ["Drehen", "Spin"], toss: ["Hochwerfen + Drehen", "Toss + spin"], edge: ["Klinge zeigen", "Show the edge"],
  heft: ["Schulter", "Shoulder"], raise: ["Hochhalten", "Hold up"], twirl: ["Wirbeln", "Twirl"], custom: ["Eigene", "Own"],
};
const SW: Record<string, [string, string]> = { vanilla: ["Standard", "Default"], smooth: ["Sanft", "Smooth"], slow: ["Langsam", "Slow"], punch: ["Punch", "Punch"] };
/** Visuals inspect → the style name the preview (and the mod) plays. */
const playStyle = (i: Visuals["inspect"]) => (i.style === "karambit" ? "show" : i.style);

/** Reads the motion of a short clip locally: where things move (centroid) and how they turn (main axis). */
async function videoKeys(file: File): Promise<AnimKey[] | null> {
  const url = URL.createObjectURL(file);
  try {
    const vid = document.createElement("video");
    vid.muted = true; vid.src = url; vid.preload = "auto";
    vid.playsInline = true;
    await new Promise<void>((ok, bad) => {
      vid.onloadeddata = () => ok(); vid.onerror = () => bad(new Error("video"));
      setTimeout(() => bad(new Error("video")), 15000);
    });
    const W = 48, H = 27, N = 13, dur = Math.min(vid.duration || 0, 8);
    if (!(dur > 0.2)) return null;
    const cv = document.createElement("canvas"); cv.width = W; cv.height = H;
    const x = cv.getContext("2d", { willReadFrequently: true })!;
    const frames: Float32Array[] = [];
    for (let n = 0; n < N; n++) {
      // seek; some files never fire "seeked" for the same spot, so never wait longer than 1.5 s
      await new Promise<void>((ok) => { vid.onseeked = () => ok(); setTimeout(ok, 1500); vid.currentTime = 0.01 + ((dur - 0.02) * n) / (N - 1); });
      x.drawImage(vid, 0, 0, W, H);
      const d = x.getImageData(0, 0, W, H).data, g = new Float32Array(W * H);
      for (let p = 0; p < W * H; p++) g[p] = (d[p * 4] + d[p * 4 + 1] + d[p * 4 + 2]) / 765;
      frames.push(g);
    }
    const out: AnimKey[] = [];
    let spin = 0, lastA: number | null = null;
    for (let n = 1; n < N; n++) {
      let m = 0, sx = 0, sy = 0;
      const a = frames[n - 1], b = frames[n];
      for (let p = 0; p < W * H; p++) { const w = Math.abs(b[p] - a[p]); if (w > 0.08) { m += w; sx += w * (p % W); sy += w * Math.floor(p / W); } }
      if (m < 0.5) continue;
      const cx = sx / m / W, cy = sy / m / H;
      let xx = 0, yy = 0, xy = 0;
      for (let p = 0; p < W * H; p++) { const w = Math.abs(b[p] - a[p]); if (w > 0.08) { const dx = (p % W) / W - cx, dy = Math.floor(p / W) / H - cy; xx += w * dx * dx; yy += w * dy * dy; xy += w * dx * dy; } }
      const ang = (0.5 * Math.atan2(2 * xy, xx - yy) * 180) / Math.PI;
      if (lastA !== null) { let dA = ang - lastA; while (dA > 90) dA -= 180; while (dA < -90) dA += 180; spin += dA * 2; }
      lastA = ang;
      out.push({ at: 0, x: (cx - 0.5) * 0.5, y: (0.5 - cy) * 0.5, z: 0.04, rx: -20, ry: Math.max(-80, Math.min(80, ang)), rz: Math.max(-60, Math.min(60, (cx - 0.5) * 80)), spin });
    }
    if (out.length < 2) return null;
    const pick = out.filter((_, i) => i % Math.ceil(out.length / 7) === 0).slice(0, 7);
    return normalizeKeys(pick.map((k, i) => ({ ...k, at: 0.1 + (0.8 * i) / Math.max(1, pick.length - 1) })));
  } finally { URL.revokeObjectURL(url); }
}

export default function ToolAnimEditor({ t, aiEnabled = true }: { t: T; aiEnabled?: boolean }) {
  const de = t("de", "en") === "de";
  const [v, setV] = useState<Visuals>(defaultVisuals);
  const [ex, setEx] = useState(0);
  const [play, setPlay] = useState<PlayAnim | null>(null);
  const [slow, setSlow] = useState(false);
  const [status, setStatus] = useState("");
  const [busy, setBusy] = useState(false);
  const [drag, setDrag] = useState(false);
  const file = useRef<HTMLInputElement>(null);
  const aiReady = useAiReady(aiEnabled);
  useEffect(() => { api.visualsGet().then((s) => s && setV(normalizeVisuals(s))).catch(() => {}); }, []);
  const set = (f: (d: Visuals) => void) => setV((cur) => { const d = normalizeVisuals(JSON.parse(JSON.stringify(cur))); f(d); return normalizeVisuals(d); });

  const [slot, model] = EXAMPLES[ex];
  const tool: ToolSpec = { ...defaultTool(slot, model), swing: "vanilla", inspect: v.inspect.style === "custom" ? "custom" : (playStyle(v.inspect) as ToolSpec["inspect"]), ...(v.inspect.keys ? { inspectKeys: v.inspect.keys } : {}) };
  const go = (what: PlayAnim["what"]) => setPlay((p) => ({ what, slow, n: (p?.n ?? 0) + 1 }));

  const forAi = () => ({ inspect: { on: v.inspect.on, style: v.inspect.style, speed: v.inspect.speed }, inspectKeys: v.inspect.keys ?? null, swing: v.swing });
  const onWish = (_text: string, ai: unknown | null) => {
    if (!ai || typeof ai !== "object") return null;
    const o = ai as { inspect?: Record<string, unknown>; inspectKeys?: unknown; swing?: Record<string, unknown> };
    const i = o.inspect && typeof o.inspect === "object" ? o.inspect : {};
    const keys = i.style === "custom" ? normalizeKeys(o.inspectKeys) : null;
    // custom without usable keys would be no motion at all: keep the old one
    const style = i.style === "custom" && !keys ? v.inspect.style : i.style;
    const next = normalizeVisuals({ ...v, inspect: { ...v.inspect, ...i, style, key: v.inspect.key, keys: style === "custom" ? keys ?? v.inspect.keys : undefined }, swing: { ...v.swing, ...(o.swing ?? {}) } });
    const inspectNew = JSON.stringify(next.inspect) !== JSON.stringify(v.inspect), swingNew = JSON.stringify(next.swing) !== JSON.stringify(v.swing);
    if (!inspectNew && !swingNew) return null;
    setV(next);
    setTimeout(() => go(inspectNew ? "inspect" : "swing"), 80);
    return [inspectNew && t("Inspect: ", "Inspect: ") + IN[next.inspect.style][de ? 0 : 1], swingNew && t("Schlag: ", "Swing: ") + SW[next.swing.style][de ? 0 : 1]].filter(Boolean).join(" · ");
  };

  const onVideo = async (f: File | undefined) => {
    if (!f || busy) return;
    const isVideo = f.type.startsWith("video/") || /\.(mp4|m4v|webm|mov|mkv|avi)$/i.test(f.name);
    if (!isVideo || f.size > 200 * 1024 * 1024) { setStatus(t("Bitte ein kurzes Video (MP4, WebM, MOV) ablegen.", "Please drop a short video (MP4, WebM, MOV).")); return; }
    setBusy(true);
    setStatus(t("Lese die Bewegung aus dem Video …", "Reading the motion from the video …"));
    try {
      const keys = await videoKeys(f);
      if (!keys) { setStatus(t("Im Video war kaum Bewegung zu erkennen. Versuch einen Clip, in dem sich die Waffe deutlich bewegt.", "I could hardly see motion in the video. Try a clip where the weapon clearly moves.")); return; }
      set((d) => { d.inspect.on = true; d.inspect.style = "custom"; d.inspect.keys = keys; });
      setStatus(t("Bewegung grob aus dem Video nachgebaut. Spiel sie in der Vorschau ab und passe sie per KI an.", "Motion roughly rebuilt from the video. Play it in the preview and refine it with the AI."));
      setTimeout(() => go("inspect"), 80);
    } catch {
      setStatus(t("Dieses Video kann ich nicht abspielen. Am sichersten klappt MP4 (H.264) oder WebM, zum Beispiel direkt vom Handy oder aus OBS.", "I can't play this video. MP4 (H.264) or WebM work best, e.g. straight from a phone or OBS."));
    } finally { setBusy(false); if (file.current) file.current.value = ""; }
  };

  const save = async () => {
    setBusy(true);
    try {
      await api.visualsSave(v, visualsForGame(v), await visualsFiles(v));
      setStatus(t("Gespeichert. Gilt ab dem nächsten Spielstart (Minecraft 1.21.6 bis 26.4) für alle Items ohne eigenes Design aus „Waffen & Tools“.", "Saved. Applies from the next game start (Minecraft 1.21.6 to 26.4) to every item without its own design from \"Weapons & tools\"."));
    } catch (e) {
      setStatus(t("Speichern fehlgeschlagen: ", "Saving failed: ") + String(e).slice(0, 120));
    } finally { setBusy(false); }
  };

  const L = (m: Record<string, [string, string]>) => (k: string) => m[k]?.[de ? 0 : 1] ?? k;
  return (
    <div className="design-editor visuals-editor tool-anim-editor">
      <section className="design-chat glass" aria-label={t("Tool-Animationen einstellen", "Set tool animations")}>
        <AiChat t={t} kind="anim" aiReady={aiReady} current={forAi}
          hello={t("Beschreib, wie deine Waffe beim Inspect fliegen, drehen oder gezeigt werden soll. Ich baue dir daraus eine eigene Animation. Auch den Schlag und die Größe in der Hand kann ich ändern.", "Describe how your weapon should fly, spin or be shown when you inspect it. I build an own animation from it. I can also change the swing and the size in your hand.")}
          examples={[["Hochwerfen, zweimal drehen und fangen", "toss it up, spin twice, catch"], ["Langsam die Klinge entlangzeigen", "slowly show along the blade"], ["Größer in der Hand und langsamer schlagen", "bigger in the hand and a slower swing"]]}
          placeholder={t("Beschreib deine Animation …", "Describe your animation …")} onWish={onWish} />
        <PremiumLock t={t}>
        <div className="visuals-controls">
          <h3>{t("Inspect-Animation", "Inspect animation")}</h3>
          <label className="check"><input type="checkbox" checked={v.inspect.on} onChange={(e) => set((d) => { d.inspect.on = e.target.checked; })} />{t("Inspect auf Taste", "Inspect on key")}</label>
          <div className="material-row">
            {INSPECTS.filter((k) => k !== "custom" || v.inspect.keys).map((k) => (
              <button key={k} className={v.inspect.style === k ? "chosen" : ""} aria-pressed={v.inspect.style === k} onClick={() => { set((d) => { d.inspect.style = k; d.inspect.on = true; }); setTimeout(() => go("inspect"), 60); }}>{L(IN)(k)}</button>
            ))}
          </div>
          <div className="material-row" role="group" aria-label={t("Taste", "Key")}>
            {INSPECT_KEYS.map((k) => <button key={k} className={v.inspect.key === k ? "chosen" : ""} aria-pressed={v.inspect.key === k} onClick={() => set((d) => { d.inspect.key = k; })}>{k}</button>)}
          </div>
          <label>{t("Tempo", "Speed")}<input type="range" min={0.5} max={2} step={0.1} value={v.inspect.speed} onChange={(e) => set((d) => { d.inspect.speed = +e.target.value; })} /></label>
          <div className={"video-drop" + (drag ? " over" : "")} onDragOver={(e) => { e.preventDefault(); setDrag(true); }} onDragLeave={() => setDrag(false)}
            onDrop={(e) => { e.preventDefault(); setDrag(false); void onVideo(e.dataTransfer.files[0]); }}>
            <Film size={18} />
            <span>{t("Video hier ablegen: die Bewegung wird grob als eigene Animation nachgebaut (alles lokal).", "Drop a video here: its motion is roughly rebuilt as your own animation (all local).")}</span>
            <button className="quiet-button" disabled={busy} onClick={() => file.current?.click()}>{t("Video wählen", "Pick video")}</button>
            <input ref={file} type="file" accept="video/*" hidden onChange={(e) => void onVideo(e.target.files?.[0])} />
          </div>

          <h3>{t("Schlag-Animation", "Swing animation")}</h3>
          <div className="material-row">
            {SWINGS.map((k) => <button key={k} className={v.swing.style === k ? "chosen" : ""} aria-pressed={v.swing.style === k} onClick={() => set((d) => { d.swing.style = k; })}>{L(SW)(k)}</button>)}
          </div>
          {v.swing.style !== "vanilla" && <>
            <label>{t("Tempo", "Speed")}<input type="range" min={0.4} max={2} step={0.1} value={v.swing.speed} onChange={(e) => set((d) => { d.swing.speed = +e.target.value; })} /></label>
            <label>{t("Größe in der Hand", "Size in hand")}<input type="range" min={0.5} max={1.5} step={0.05} value={v.swing.scale} onChange={(e) => set((d) => { d.swing.scale = +e.target.value; })} /></label>
          </>}
          <label className="check"><input type="checkbox" checked={v.swing.noEquipDip} onChange={(e) => set((d) => { d.swing.noEquipDip = e.target.checked; })} />{t("Kein Wackeln beim Wechseln", "No dip when switching")}</label>
          <p className="area-note">{t("Eigene Schläge pro Waffe stellst du bei „Waffen & Tools“ ein.", "Own swings per weapon are set under \"Weapons & tools\".")}</p>
        </div>
        </PremiumLock>
      </section>

      <section className="design-stage glass">
        <div className="preview-top"><span>{t("Vorschau mit Beispielwaffe", "Preview with example weapon")}</span><span>{L(IN)(v.inspect.style)}</span></div>
        <div className="material-row" role="group" aria-label={t("Beispielwaffe", "Example weapon")}>
          {EXAMPLES.map((e, i) => <button key={i} className={ex === i ? "chosen" : ""} aria-pressed={ex === i} onClick={() => setEx(i)}>{de ? e[2] : e[3]}</button>)}
        </div>
        <Preview3D spec={tool} view="hand" play={play} label={de ? EXAMPLES[ex][2] : EXAMPLES[ex][3]} />
        <div className="design-actions">
          <button className="quiet-button" onClick={() => go("inspect")}><Play size={14} />{t("Inspect abspielen", "Play inspect")}</button>
          <button className="quiet-button" onClick={() => go("swing")}><Play size={14} />{t("Schlag abspielen", "Play swing")}</button>
          <label className="check"><input type="checkbox" checked={slow} onChange={(e) => setSlow(e.target.checked)} />{t("Zeitlupe", "Slow motion")}</label>
        </div>
        <div className="design-actions">
          <button className="quiet-button" onClick={() => { const d = defaultVisuals(); setV((cur) => normalizeVisuals({ ...cur, swing: d.swing, inspect: d.inspect })); setStatus(""); }}><RotateCcw size={14} />{t("Alles normal", "All default")}</button>
          <button className="launch" disabled={busy} onClick={() => void save()}><Gamepad2 size={15} />{t("Im Spiel nutzen", "Use in game")}</button>
        </div>
        <p className="area-note" role="status">{status || t("Nur Optik und nur bei dir: keine Vorteile im Spiel.", "Visual only and only for you: no gameplay advantage.")}</p>
      </section>
    </div>
  );
}
