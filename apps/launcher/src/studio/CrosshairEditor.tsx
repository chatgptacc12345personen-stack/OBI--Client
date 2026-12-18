// Studio area "Crosshair": ready styles or an own pixel crosshair (15 × 15), made by the AI or drawn by
// hand. Big preview on different backgrounds plus the real in-game size. Saved into the same visuals
// file as the effects; the OBI mod draws it (only the look of the aim mark, never aim help).
import { useEffect, useRef, useState } from "react";
import { ClipboardPaste, Copy, Eraser, Gamepad2, RotateCcw } from "lucide-react";
import * as api from "../api";
import { COLORS, ColorName } from "./colors";
import { PremiumLock } from "./premium";
import AiChat, { useAiReady } from "./AiChat";
import { drawCrosshair } from "./VisualsEditor";
import { applyVisualsRequest, crosshairCode, CROSSHAIRS, parseCrosshairCode, defaultVisuals, normalizeVisuals, palette4, PIXEL_N, Visuals, visualsFiles, visualsForGame } from "./visuals";

type T = (de: string, en: string) => string;
const SWATCH: ColorName[] = ["white", "red", "orange", "gold", "yellow", "lime", "green", "teal", "cyan", "sky", "blue", "violet", "purple", "magenta", "pink", "black"];
const BACKS = { sky: ["#7fb0ff", "#cfe3ff", "#5d8c3a"], grass: ["#4f7f2e", "#6aa040", "#3d6324"], cave: ["#1b1b20", "#2c2c33", "#121216"], snow: ["#f4f7fb", "#ffffff", "#dfe6ee"] } as const;
type Back = keyof typeof BACKS;
const empty = () => Array.from({ length: PIXEL_N }, () => ".".repeat(PIXEL_N));

/** A small own start motif so "Eigenes (Pixel)" never starts empty: thin cross with a gap and a dot. */
function starter(): string[] {
  const g = empty().map((r) => [...r]);
  const c = 7;
  for (let i = 2; i <= 5; i++) { g[c][c - i] = "1"; g[c][c + i] = "1"; g[c - i][c] = "1"; g[c + i][c] = "1"; }
  g[c][c] = "2";
  return g.map((r) => r.join(""));
}

function Preview({ v, back, t }: { v: Visuals; back: Back; t: T }) {
  const ref = useRef<HTMLCanvasElement>(null);
  useEffect(() => {
    const c = ref.current!, x = c.getContext("2d")!;
    const [a, b, ground] = BACKS[back];
    const g = x.createLinearGradient(0, 0, 0, c.height);
    g.addColorStop(0, a); g.addColorStop(0.62, b); g.addColorStop(0.62, ground); g.addColorStop(1, ground);
    x.fillStyle = g; x.fillRect(0, 0, c.width, c.height);
    // a few blocks for contrast
    x.fillStyle = "rgba(0,0,0,0.18)";
    for (let i = 0; i < 9; i++) x.fillRect(40 + i * 70, 230 + (i % 3) * 14, 46, 46);
    x.imageSmoothingEnabled = !!v.crosshair.smooth;
    drawCrosshair(x, v, c.width / 2, c.height / 2 - 20, 6); // big
    // real size at GUI scale 2 (1 crosshair pixel = 2 screen pixels) in the corner
    x.fillStyle = "rgba(0,0,0,0.35)"; x.fillRect(c.width - 104, c.height - 104, 96, 96);
    drawCrosshair(x, v, c.width - 56, c.height - 56, 2);
  }, [v, back]);
  return <canvas ref={ref} width={640} height={360} className="visuals-preview" aria-label={t("Vorschau des Fadenkreuzes", "Crosshair preview")} />;
}

export default function CrosshairEditor({ t, aiEnabled }: { t: T; aiEnabled: boolean }) {
  const de = t("de", "en") === "de";
  const [v, setV] = useState<Visuals>(defaultVisuals);
  const [back, setBack] = useState<Back>("sky");
  const [ink, setInk] = useState<"." | "1" | "2" | "3" | "4">("1");
  const [status, setStatus] = useState("");
  const [busy, setBusy] = useState(false);
  const aiReady = useAiReady(aiEnabled);
  useEffect(() => { api.visualsGet().then((s) => s && setV(normalizeVisuals(s))).catch(() => {}); }, []);
  const c = v.crosshair;
  const setC = (patch: Partial<Visuals["crosshair"]>) => setV((cur) => normalizeVisuals({ ...cur, crosshair: { ...cur.crosshair, ...patch } }));

  const onWish = (text: string, ai: unknown | null) => {
    let next: Visuals;
    if (ai && typeof ai === "object") {
      const o = ai as Record<string, unknown>;
      next = normalizeVisuals({ ...v, crosshair: { ...o, pixels: o.style === "pixel" ? o.pixels : undefined } });
    } else next = applyVisualsRequest(v, /fadenkreuz|crosshair/i.test(text) ? text : "fadenkreuz " + text);
    if (JSON.stringify(next.crosshair) === JSON.stringify(v.crosshair)) return null;
    setV(next);
    const s = next.crosshair;
    return s.style === "pixel"
      ? t("Eigenes Pixel-Fadenkreuz gebaut. Du kannst unten einzelne Pixel nachmalen.", "Built an own pixel crosshair. You can repaint single pixels below.")
      : t(`Fadenkreuz: ${STY[s.style][0]}, ${s.color}, Größe ${s.size}, Abstand ${s.gap}.`, `Crosshair: ${STY[s.style][1]}, ${s.color}, size ${s.size}, gap ${s.gap}.`);
  };

  const paint = (x: number, y: number) => {
    const rows = (c.pixels ?? starter()).map((r) => [...r]);
    rows[y][x] = ink;
    const px = rows.map((r) => r.join(""));
    setV((cur) => normalizeVisuals({ ...cur, crosshair: { ...cur.crosshair, style: "pixel", pixels: px.some((r) => /[1-4]/.test(r)) ? px : starter(), palette: cur.crosshair.palette ?? palette4(null, COLORS[cur.crosshair.color]) } }));
  };

  const save = async () => {
    setBusy(true);
    try {
      // the effects may have changed in the other tab: only the crosshair is taken from here
      const cur = normalizeVisuals((await api.visualsGet().catch(() => null)) ?? defaultVisuals());
      const all = normalizeVisuals({ ...cur, crosshair: v.crosshair });
      await api.visualsSave(all, visualsForGame(all), await visualsFiles(all));
      setStatus(t("Gespeichert. Gilt ab dem nächsten Spielstart (Minecraft 1.21.6 bis 26.4). Nur du siehst es.", "Saved. Applies from the next game start (Minecraft 1.21.6 to 26.4). Only you see it."));
    } catch (e) {
      setStatus(t("Speichern fehlgeschlagen: ", "Saving failed: ") + String(e).slice(0, 120));
    } finally { setBusy(false); }
  };

  const [code, setCode] = useState("");
  const copyCode = async () => {
    const s = crosshairCode(c);
    setCode(s);
    try { await navigator.clipboard.writeText(s); setStatus(t("Code kopiert. Andere können ihn hier einfügen.", "Code copied. Others can paste it here.")); }
    catch { setStatus(t("Code steht im Feld, bitte selbst kopieren.", "The code is in the field, please copy it yourself.")); }
  };
  const loadCode = () => {
    const next = parseCrosshairCode(code);
    if (!next) { setStatus(t("Das ist kein gültiger OBI-Fadenkreuz-Code.", "That is not a valid OBI crosshair code.")); return; }
    setV((cur) => normalizeVisuals({ ...cur, crosshair: next }));
    setStatus(t("Fadenkreuz aus dem Code geladen. „Im Spiel nutzen“ speichert es.", "Crosshair loaded from the code. \"Use in game\" saves it."));
  };

  const STY: Record<string, [string, string]> = { vanilla: ["Standard", "Default"], cross: ["Kreuz", "Cross"], dot: ["Punkt", "Dot"], circle: ["Kreis + Punkt", "Circle + dot"], ring: ["Kreis", "Circle"], none: ["Keins", "None"], cross_dot: ["Kreuz + Punkt", "Cross + dot"], t_cross: ["T-Form", "T shape"], brackets: ["Klammern", "Brackets"], pixel: ["Eigenes (Pixel)", "Own (pixels)"] };
  const pal = c.palette ?? palette4(null, COLORS[c.color]);
  const grid = c.pixels ?? starter();

  return (
    <div className="design-editor visuals-editor">
      <section className="design-chat glass" aria-label={t("Fadenkreuz", "Crosshair")}>
        <AiChat t={t} kind="crosshair" aiReady={aiReady} current={() => ({ ...c, pixels: c.pixels ?? null, palette: c.palette ?? null, name: "" })}
          hello={t("Beschreib dein Fadenkreuz: „kleiner pinker Punkt“, „Herz“, „Stern in Türkis“, „wie ein Zielfernrohr“. Die KI kann auch eigene Pixel-Formen zeichnen.", "Describe your crosshair: \"small pink dot\", \"heart\", \"teal star\", \"like a scope\". The AI can also draw own pixel shapes.")}
          examples={[["kleiner pinker Punkt", "small pink dot"], ["Herz in Rot", "red heart"], ["Stern türkis mit weißem Rand", "teal star with white edge"], ["dünnes Kreuz mit Lücke", "thin cross with a gap"]]}
          placeholder={t("z. B. „Herz in Rot“", "e.g. \"red heart\"")} onWish={onWish} />
        <PremiumLock t={t}>
        <div className="visuals-controls">
          <h3>{t("Stil", "Style")}</h3>
          <div className="material-row">
            {CROSSHAIRS.map((k) => (
              <button key={k} className={c.style === k ? "chosen" : ""} aria-pressed={c.style === k}
                onClick={() => (k === "pixel" ? setC({ style: "pixel", pixels: c.pixels ?? starter(), palette: pal }) : setC({ style: k }))}>{STY[k][de ? 0 : 1]}</button>
            ))}
          </div>
          {c.style !== "vanilla" && c.style !== "pixel" && c.style !== "none" && <>
            <label className="check"><input type="checkbox" checked={!!c.smooth} onChange={(e) => setC({ smooth: e.target.checked })} />
              {t("Glatt: echte Rundungen, weiche Kanten statt Pixel-Treppen", "Smooth: real curves, soft edges instead of pixel steps")}</label>
            <div className="color-row" role="group" aria-label={t("Farbe", "Color")}>{SWATCH.map((n) => <button key={n} className={"swatch" + (c.color === n ? " chosen" : "")} style={{ background: COLORS[n] }} aria-label={n} aria-pressed={c.color === n} onClick={() => setC({ color: n })} />)}</div>
            <label className="check"><input type="checkbox" checked={!!c.exact} onChange={(e) => setC(e.target.checked
              ? { exact: true, size: Math.min(40, c.size * 2), gap: c.gap * 2, thickness: Math.min(8, c.thickness * 2) }
              : { exact: false, size: Math.max(2, Math.min(12, Math.round(c.size / 2))), gap: Math.min(8, Math.round(c.gap / 2)), thickness: Math.max(1, Math.min(3, Math.round(c.thickness / 2))) })} />
              {t("Exakt: echte Bildschirmpixel (feiner, bis zum 1-Pixel-Punkt)", "Exact: real screen pixels (finer, down to a 1-pixel dot)")}</label>
            <label>{t("Größe", "Size")}<input type="range" min={c.exact ? 1 : 2} max={c.exact ? 40 : 12} value={c.size} onChange={(e) => setC({ size: +e.target.value })} /></label>
            <label>{t("Abstand", "Gap")}<input type="range" min={0} max={c.exact ? 30 : 8} value={c.gap} onChange={(e) => setC({ gap: +e.target.value })} /></label>
            <label>{t("Dicke", "Thickness")}<input type="range" min={1} max={c.exact ? 8 : 3} value={c.thickness} onChange={(e) => setC({ thickness: +e.target.value })} /></label>
          </>}
          {c.style !== "vanilla" && c.style !== "none" && <label className="check"><input type="checkbox" checked={c.outline} onChange={(e) => setC({ outline: e.target.checked })} />{t("Dunkler Rand (besser auf hellem Boden)", "Dark outline (better on bright ground)")}</label>}
          {c.style === "pixel" && <>
            <h3>{t("Pixel malen", "Paint pixels")}</h3>
            <div className="pixel-tools" role="group" aria-label={t("Farbe zum Malen", "Paint color")}>
              {pal.map((h, i) => (
                <label key={i} className={"pixel-ink" + (ink === String(i + 1) ? " chosen" : "")}>
                  <input type="radio" name="ink" checked={ink === String(i + 1)} onChange={() => setInk(String(i + 1) as "1")} />
                  <input type="color" value={h} aria-label={t(`Farbe ${i + 1}`, `Color ${i + 1}`)} onChange={(e) => setC({ palette: pal.map((p, k) => (k === i ? e.target.value : p)) })} />
                </label>
              ))}
              <button className={"quiet-button" + (ink === "." ? " chosen" : "")} onClick={() => setInk(".")}><Eraser size={13} />{t("Radierer", "Eraser")}</button>
              <button className="quiet-button" onClick={() => setC({ pixels: starter() })}><RotateCcw size={13} />{t("Neu", "Reset")}</button>
            </div>
            <div className="pixel-grid" style={{ gridTemplateColumns: `repeat(${PIXEL_N}, 1fr)` }}>
              {grid.flatMap((row, y) => [...row].map((ch, x) => (
                <button key={`${x}-${y}`} aria-label={`${x + 1},${y + 1}`} className={x === 7 && y === 7 ? "center" : ""}
                  style={{ background: ch === "." ? undefined : pal[+ch - 1] }} onClick={() => paint(x, y)} />
              )))}
            </div>
          </>}
        </div>
        </PremiumLock>
      </section>
      <section className="design-stage glass">
        <div className="preview-top">
          <span>{t("Vorschau · groß und unten rechts in echter Größe", "Preview · big, and real size bottom right")}</span>
          <span className="pixel-tools">
            {(Object.keys(BACKS) as Back[]).map((b) => (
              <button key={b} className={"quiet-button" + (back === b ? " chosen" : "")} aria-pressed={back === b} onClick={() => setBack(b)}>
                {{ sky: t("Himmel", "Sky"), grass: t("Gras", "Grass"), cave: t("Höhle", "Cave"), snow: t("Schnee", "Snow") }[b]}
              </button>
            ))}
          </span>
        </div>
        <Preview v={v} back={back} t={t} />
        <div className="design-actions">
          <input aria-label={t("Fadenkreuz-Code", "Crosshair code")} value={code} maxLength={2000} placeholder={t("Code einfügen (OBI-X1-…)", "Paste code (OBI-X1-…)")}
            onChange={(e) => setCode(e.target.value)} />
          <button className="quiet-button" disabled={!code.trim()} onClick={loadCode}><ClipboardPaste size={14} />{t("Laden", "Load")}</button>
          <button className="quiet-button" onClick={copyCode}><Copy size={14} />{t("Code kopieren", "Copy code")}</button>
          <button className="launch" onClick={save} disabled={busy}><Gamepad2 size={15} />{t("Im Spiel nutzen", "Use in game")}</button>
        </div>
        <p className="area-note" role="status">{status || t("Nur die Optik des Fadenkreuzes. Keine Zielhilfe, nichts was andere Spieler nicht auch einstellen könnten.", "Only the look of the crosshair. No aim help.")}</p>
      </section>
    </div>
  );
}
