// Studio, Fadenkreuz → "Blockrand": the outline of the block you look at. A 2D preview shows it live.
// drawCrosshair is shared with the crosshair editor.
import { useEffect, useRef, useState } from "react";
import { Step } from "./More";
import { Gamepad2, RotateCcw } from "lucide-react";
import * as api from "../api";
import { COLORS, ColorName } from "./colors";
import AiChat, { useAiReady } from "./AiChat";
import { defaultVisuals, normalizeVisuals, OUTLINE_STYLES, outlineLook, Visuals, visualsFiles, visualsForGame } from "./visuals";

type T = (de: string, en: string) => string;
const SWATCH: ColorName[] = ["white", "red", "orange", "gold", "yellow", "lime", "green", "teal", "cyan", "sky", "blue", "violet", "purple", "magenta", "pink", "black"];

const EXAMPLES: [string, string][] = [["Herzschlag in Rot", "red heartbeat"], ["Verlauf von Lila zu Türkis", "purple to teal gradient"], ["Flackert wie eine Fackel", "flickers like a torch"]];

/** Same shapes as Crosshair.java, scaled up for the preview. */
export function drawCrosshair(x: CanvasRenderingContext2D, v: Visuals, cx: number, cy: number, kGui: number) {
  // exact: sizes are real screen pixels (the preview assumes GUI scale 2, so half of kGui)
  const k = v.crosshair.exact ? Math.max(1, kGui / 2) : kGui;
  const c = v.crosshair, col = COLORS[c.color], t = c.thickness, s = c.size, gap = c.gap;
  const rect = (x0: number, y0: number, x1: number, y1: number) => {
    if (c.outline) { x.fillStyle = "rgba(0,0,0,0.75)"; x.fillRect(cx + (x0 - 1) * k, cy + (y0 - 1) * k, (x1 - x0 + 2) * k, (y1 - y0 + 2) * k); }
    x.fillStyle = col; x.fillRect(cx + x0 * k, cy + y0 * k, (x1 - x0) * k, (y1 - y0) * k);
  };
  const h0 = -Math.floor(t / 2), h1 = h0 + t;
  if (c.style === "none") return;
  if (c.smooth && c.style !== "pixel" && c.style !== "vanilla") {
    // the same shapes as Smooth.java in the mod: round lines and real circles, soft edges
    const r = Math.max(0.5, t / 2), a0 = gap + r, a1 = Math.max(a0, gap + s - r);
    const path = new Path2D();
    const line = (ax: number, ay: number, bx: number, by: number) => { path.moveTo(cx + ax * k, cy + ay * k); path.lineTo(cx + bx * k, cy + by * k); };
    const ring = new Path2D();
    ring.arc(cx, cy, (gap + s) * k, 0, Math.PI * 2);
    const dotR = c.style === "dot" ? Math.max(0.8, c.exact ? t / 2 : t) : Math.max(0.8, r * 1.2);
    const dot = new Path2D();
    dot.arc(cx, cy, dotR * k, 0, Math.PI * 2);
    const arms = ["cross", "cross_dot", "t_cross"].includes(c.style);
    if (arms) { line(-a0, 0, -a1, 0); line(a0, 0, a1, 0); line(0, a0, 0, a1); if (c.style !== "t_cross") line(0, -a0, 0, -a1); }
    if (c.style === "brackets") {
      const b = gap + s;
      line(-b, -s, -b, s); line(-b, -s, -b + 2.2, -s); line(-b, s, -b + 2.2, s);
      line(b, -s, b, s); line(b, -s, b - 2.2, -s); line(b, s, b - 2.2, s);
    }
    const withRing = c.style === "ring" || c.style === "circle", withDot = ["dot", "circle", "cross_dot", "brackets"].includes(c.style);
    x.save();
    x.lineCap = "round"; x.lineJoin = "round";
    for (const pass of c.outline ? [0, 1] : [1]) {
      const edge = pass === 0 ? Math.max(1, k * 0.6) * 2 : 0;
      x.strokeStyle = x.fillStyle = pass === 0 ? "rgba(0,0,0,0.72)" : col;
      x.lineWidth = 2 * r * k + edge;
      if (arms || c.style === "brackets") x.stroke(path);
      if (withRing) x.stroke(ring);
      if (withDot) { if (pass === 0) { x.lineWidth = edge; x.stroke(dot); } x.fill(dot); }
    }
    x.restore();
    return;
  }
  if (c.style === "pixel" && c.pixels && c.palette) {
    const n = c.pixels.length, o = Math.floor(n / 2);
    for (let pass = c.outline ? 0 : 1; pass < 2; pass++)
      c.pixels.forEach((row, py) => [...row].forEach((ch, px) => {
        if (ch === ".") return;
        if (pass === 0) { x.fillStyle = "rgba(0,0,0,0.6)"; x.fillRect(cx + (px - o - 1) * k, cy + (py - o - 1) * k, 3 * k, 3 * k); }
        else { x.fillStyle = c.palette![+ch - 1]; x.fillRect(cx + (px - o) * k, cy + (py - o) * k, k, k); }
      }));
  } else if (c.style === "vanilla") {
    x.fillStyle = "rgba(255,255,255,0.9)";
    x.fillRect(cx - 7 * k, cy, 15 * k, k); x.fillRect(cx, cy - 7 * k, k, 15 * k);
  } else if (c.style === "dot" && c.exact) {
    if (t >= 4) {
      const r = t / 2;
      if (c.outline) { x.fillStyle = "rgba(0,0,0,0.75)"; x.beginPath(); x.arc(cx, cy, (r + 1) * k, 0, Math.PI * 2); x.fill(); }
      x.fillStyle = col; x.beginPath(); x.arc(cx, cy, r * k, 0, Math.PI * 2); x.fill();
    } else rect(h0, h0, h1, h1);
  } else if (c.style === "dot") rect(-t, -t, t, t);
  else if (c.style === "circle" || c.style === "ring") {
    const n = Math.max(16, s * 8);
    for (let pass = c.outline ? 0 : 1; pass < 2; pass++)
      for (let i = 0; i < n; i++) {
        const a = (2 * Math.PI * i) / n, px = Math.round(Math.cos(a) * (s + gap)), py = Math.round(Math.sin(a) * (s + gap));
        x.fillStyle = pass === 0 ? "rgba(0,0,0,0.55)" : col;
        if (pass === 0) x.fillRect(cx + (px - 1) * k, cy + (py - 1) * k, (t + 2) * k, (t + 2) * k);
        else x.fillRect(cx + px * k, cy + py * k, t * k, t * k);
      }
    if (c.style === "circle") rect(h0, h0, h1, h1);
  } else if (c.style === "brackets") {
    const r = gap + s;
    rect(-r - t, -s, -r, s); rect(-r, -s, -r + 2, -s + t); rect(-r, s - t, -r + 2, s);
    rect(r, -s, r + t, s); rect(r - 2, -s, r, -s + t); rect(r - 2, s - t, r, s);
    rect(h0, h0, h1, h1);
  } else {
    const odd = t % 2;
    rect(-gap - s, h0, -gap, h1); rect(gap + odd, h0, gap + s + odd, h1);
    if (c.style !== "t_cross") rect(h0, -gap - s, h1, -gap);
    rect(h0, gap + odd, h1, gap + s + odd);
    if (c.style === "cross_dot") rect(h0, h0, h1, h1);
  }
}

function hsv(h: number) {
  const f = (n: number) => { const k = (n + h * 6) % 6; return Math.round(255 * (1 - 0.75 * Math.max(0, Math.min(k, 4 - k, 1)))); };
  return `rgb(${f(5)},${f(3)},${f(1)})`;
}

function Preview({ v, t }: { v: Visuals; t: T }) {
  const ref = useRef<HTMLCanvasElement>(null);
  useEffect(() => {
    const cv = ref.current!, x = cv.getContext("2d")!, o = v.outline;
    const moves = o.on && (o.pulse || o.rainbow || o.style === "heartbeat" || o.style === "flicker" || o.style === "gradient");
    let raf = 0;
    const frame = (ms: number) => {
      if (moves) raf = requestAnimationFrame(frame);
      if (moves && !cv.offsetParent) return; // the page is hidden
      const W = cv.width, H = cv.height;
      const g = x.createLinearGradient(0, 0, 0, H);
      g.addColorStop(0, "#2a66cf"); g.addColorStop(0.7, "#9cc9f2"); g.addColorStop(1, "#5f8f3a");
      x.fillStyle = g; x.fillRect(0, 0, W, H);
      const bs = 200, bx = (W - bs) / 2, by = (H - bs) / 2;
      x.fillStyle = "#7c7c7c"; x.fillRect(bx, by, bs, bs);
      let s = 3;
      const r = () => ((s = (s * 16807) % 2147483647) / 2147483647);
      for (let i = 0; i < 90; i++) { x.fillStyle = r() > 0.5 ? "#6a6a6a" : "#8d8d8d"; const c = bs / 15; x.fillRect(bx + Math.floor(r() * 15) * c, by + Math.floor(r() * 15) * c, c, c); }
      if (o.on) {
        const look = outlineLook(o.style, COLORS[o.color], COLORS[o.color2], ms);
        x.globalAlpha = Math.max(0, Math.min(1, (o.pulse ? 0.55 + 0.45 * Math.sin(ms / 260) : 1) * look.alpha));
        x.strokeStyle = o.rainbow ? hsv((ms % 4000) / 4000) : look.color;
        x.lineWidth = o.width * 1.6;
        x.strokeRect(bx, by, bs, bs);
        x.globalAlpha = 1;
      } else { x.strokeStyle = "rgba(0,0,0,0.6)"; x.lineWidth = 2; x.strokeRect(bx, by, bs, bs); }
      drawCrosshair(x, v, W / 2, H / 2, 3);
    };
    raf = requestAnimationFrame(frame);
    return () => cancelAnimationFrame(raf);
  }, [v]);
  return <canvas ref={ref} width={640} height={360} className="visuals-preview" aria-label={t("Vorschau des Blockrands", "Block outline preview")} />;
}

function Chips<K extends string>({ list, value, label, onPick }: { list: readonly K[]; value: K; label: (k: K) => string; onPick: (k: K) => void }) {
  return (
    <div className="material-row">
      {list.map((k) => (
        <button key={k} className={value === k ? "chosen" : ""} aria-pressed={value === k} onClick={() => onPick(k)}>{label(k)}</button>
      ))}
    </div>
  );
}
function Colors({ value, onPick, t }: { value: ColorName; onPick: (c: ColorName) => void; t: T }) {
  return (
    <div className="color-row" role="group" aria-label={t("Farbe", "Color")}>
      {SWATCH.map((c) => (
        <button key={c} className={"swatch" + (value === c ? " chosen" : "")} style={{ background: COLORS[c] }} aria-label={c} aria-pressed={value === c} onClick={() => onPick(c)} />
      ))}
    </div>
  );
}

export default function OutlineEditor({ t, aiEnabled = true }: { t: T; aiEnabled?: boolean }) {
  const de = t("de", "en") === "de";
  const [v, setV] = useState<Visuals>(defaultVisuals);
  const aiReady = useAiReady(aiEnabled);
  const [status, setStatus] = useState("");
  const [busy, setBusy] = useState(false);
  useEffect(() => { api.visualsGet().then((s) => s && setV(normalizeVisuals(s))).catch(() => {}); }, []);

  const set = (f: (d: Visuals) => void) => setV((cur) => { const d = normalizeVisuals(JSON.parse(JSON.stringify(cur))); f(d); return normalizeVisuals(d); });
  const onWish = (_text: string, ai: unknown | null) => {
    if (!ai || typeof ai !== "object") return null;
    const next = normalizeVisuals({ ...v, outline: { ...v.outline, ...((ai as { outline?: object }).outline ?? {}) } });
    if (JSON.stringify(next.outline) === JSON.stringify(v.outline)) return null;
    setV(next);
    return t("Blockrand geändert.", "Block outline changed.");
  };
  const save = async () => {
    setBusy(true);
    try {
      await api.visualsSave(v, visualsForGame(v), await visualsFiles(v));
      setStatus(t("Gespeichert. Gilt ab dem nächsten Spielstart. Nur du siehst den Blockrand.", "Saved. Applies from the next game start. Only you see the outline."));
    } catch (e) {
      setStatus(t("Speichern fehlgeschlagen: ", "Saving failed: ") + String(e).slice(0, 120));
    } finally { setBusy(false); }
  };

  const OS: Record<string, [string, string]> = { solid: ["Fest", "Solid"], gradient: ["Farbverlauf", "Gradient"], heartbeat: ["Herzschlag", "Heartbeat"], flicker: ["Fackel-Flackern", "Torch flicker"] };
  const L = (m: Record<string, [string, string]>) => (k: string) => m[k][de ? 0 : 1];

  return (
    <div className="design-editor visuals-editor">
      <section className="design-chat glass" aria-label={t("Blockrand", "Block outline")}>
        <AiChat t={t} kind="outline" aiReady={aiReady} current={() => ({ outline: v.outline })}
          examples={EXAMPLES} placeholder={t("z. B. „lila und breit“", "e.g. \"purple and wide\"")} onWish={onWish} />
        <div className="visuals-controls">
          <label className="check"><input type="checkbox" checked={v.outline.on} onChange={(e) => set((d) => { d.outline.on = e.target.checked; })} />{t("Eigener Blockrand", "Custom outline")}</label>
          {v.outline.on && <>
            <Chips list={OUTLINE_STYLES} value={v.outline.style} label={L(OS)} onPick={(k) => set((d) => { d.outline.style = k; })} />
            <Colors value={v.outline.color} t={t} onPick={(c) => set((d) => { d.outline.color = c; d.outline.rainbow = false; })} />
            {v.outline.style === "gradient" && <Colors value={v.outline.color2} t={t} onPick={(c) => set((d) => { d.outline.color2 = c; d.outline.rainbow = false; })} />}
            <label>{t("Breite", "Width")}<input type="range" min={1} max={6} value={v.outline.width} onChange={(e) => set((d) => { d.outline.width = +e.target.value; })} /></label>
            <label className="check"><input type="checkbox" checked={v.outline.pulse} onChange={(e) => set((d) => { d.outline.pulse = e.target.checked; })} />{t("Pulsieren", "Pulse")}</label>
            <label className="check"><input type="checkbox" checked={v.outline.rainbow} onChange={(e) => set((d) => { d.outline.rainbow = e.target.checked; })} />{t("Regenbogen", "Rainbow")}</label>
          </>}

        </div>
      </section>

      <section className="design-stage glass">
        <div className="preview-top"><span><Step n={2}>{t("Ansehen", "Look at it")}</Step></span><span>{v.outline.on ? t("Eigener Rand", "Own outline") : t("Minecraft-Standard", "Minecraft default")}</span></div>
        <Preview v={v} t={t} />
        <div className="design-actions use-row">
          <Step n={3} />
          <button className="launch" disabled={busy} onClick={() => void save()}><Gamepad2 size={15} />{t("Im Spiel nutzen", "Use in game")}</button>
          <button className="quiet-button" onClick={() => { set((d) => { d.outline = defaultVisuals().outline; }); setStatus(""); }}><RotateCcw size={14} />{t("Zurücksetzen", "Reset")}</button>
        </div>
        <p className="area-note" role="status">
          {status || t("Nur Optik und nur bei dir: keine Vorteile im Spiel.", "Visual only and only for you: no gameplay advantage.")}
        </p>
      </section>
    </div>
  );
}
