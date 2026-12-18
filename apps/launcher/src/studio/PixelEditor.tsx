// Pixel editor: paint a texture (totem, obsidian, skin, …) pixel by pixel, or turn a picture into its pixels.
// Works on plain ARGB images, so items and skins share it. Runs only in the launcher, nothing is uploaded.
import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { createPortal } from "react-dom";
import { Eraser, Grid3x3, ImagePlus, PaintBucket, Pencil, Pipette, Redo2, RotateCcw, Undo2, X } from "lucide-react";

type T = (de: string, en: string) => string;
export interface Img { w: number; h: number; px: Int32Array } // ARGB
export interface Layer { label: string; img: Img; original: Img }
type Tool = "pen" | "erase" | "fill" | "pick";

const hex = (p: number) => "#" + (p & 0xffffff).toString(16).padStart(6, "0");
const argb = (h: string) => (0xff << 24) | parseInt(h.slice(1), 16);
const copy = (i: Img): Img => ({ w: i.w, h: i.h, px: i.px.slice() });

/** The colours a texture uses most (for the palette next to the canvas). */
export function colours(i: Img, n = 16): string[] {
  const count = new Map<number, number>();
  for (const p of i.px) if (p >>> 24 > 128) count.set(p & 0xffffff, (count.get(p & 0xffffff) ?? 0) + 1);
  return [...count.entries()].sort((a, b) => b[1] - a[1]).slice(0, n).map(([c]) => hex(c));
}

/** Flood fill from (x, y) with colour c (same colour, 4 neighbours). */
export function fill(i: Img, x: number, y: number, c: number): Img {
  const out = copy(i), from = i.px[y * i.w + x];
  if (from === c) return out;
  const stack = [y * i.w + x];
  while (stack.length) {
    const k = stack.pop()!;
    if (out.px[k] !== from) continue;
    out.px[k] = c;
    const kx = k % i.w, ky = (k - kx) / i.w;
    if (kx > 0) stack.push(k - 1);
    if (kx < i.w - 1) stack.push(k + 1);
    if (ky > 0) stack.push(k - i.w);
    if (ky < i.h - 1) stack.push(k + i.w);
  }
  return out;
}

/** A picture fitted into the texture (cropped, never stretched). keep = only where the original has pixels. */
export function fromPicture(pic: { width: number; height: number; data: Uint8ClampedArray }, target: Img, keep: boolean): Img {
  const out = copy(target), k = Math.max(target.w / pic.width, target.h / pic.height);
  const ox = (pic.width - target.w / k) / 2, oy = (pic.height - target.h / k) / 2;
  for (let y = 0; y < target.h; y++) for (let x = 0; x < target.w; x++) {
    const i = y * target.w + x;
    if (keep && target.px[i] >>> 24 < 8) continue;
    // average of the picture's pixels that fall into this texture pixel
    const x0 = Math.floor(ox + x / k), x1 = Math.max(x0 + 1, Math.floor(ox + (x + 1) / k)), y0 = Math.floor(oy + y / k), y1 = Math.max(y0 + 1, Math.floor(oy + (y + 1) / k));
    let r = 0, g = 0, b = 0, a = 0, n = 0;
    for (let v = y0; v < y1; v++) for (let u = x0; u < x1; u++) {
      const j = (Math.min(pic.height - 1, Math.max(0, v)) * pic.width + Math.min(pic.width - 1, Math.max(0, u))) * 4;
      r += pic.data[j]; g += pic.data[j + 1]; b += pic.data[j + 2]; a += pic.data[j + 3]; n++;
    }
    const alpha = keep ? target.px[i] >>> 24 : Math.round(a / n);
    out.px[i] = alpha < 8 ? 0 : (alpha << 24) | (Math.round(r / n) << 16) | (Math.round(g / n) << 8) | Math.round(b / n);
  }
  return out;
}

async function readPicture(file: File) {
  const url = URL.createObjectURL(file);
  try {
    const im = new Image();
    im.src = url;
    await im.decode();
    const s = Math.min(1, 1024 / Math.max(im.width, im.height)), c = document.createElement("canvas");
    c.width = Math.max(1, Math.round(im.width * s));
    c.height = Math.max(1, Math.round(im.height * s));
    const g = c.getContext("2d", { willReadFrequently: true })!;
    g.drawImage(im, 0, 0, c.width, c.height);
    return g.getImageData(0, 0, c.width, c.height);
  } finally {
    URL.revokeObjectURL(url);
  }
}

export default function PixelEditor({ t, title, layers, onSave, onClose }: {
  t: T; title: string; layers: Layer[]; onSave: (imgs: Img[]) => void; onClose: () => void;
}) {
  const [imgs, setImgs] = useState<Img[]>(() => layers.map((l) => copy(l.img)));
  const [at, setAt] = useState(0);
  const [tool, setTool] = useState<Tool>("pen");
  const [colour, setColour] = useState(() => colours(layers[0].img, 1)[0] ?? "#8b5cf6");
  const [grid, setGrid] = useState(true);
  const [keep, setKeep] = useState(true);
  const [note, setNote] = useState("");
  const undo = useRef<Img[][]>([]), redo = useRef<Img[][]>([]);
  const canvas = useRef<HTMLCanvasElement>(null), file = useRef<HTMLInputElement>(null), down = useRef(false);
  const img = imgs[at];
  const zoom = Math.max(2, Math.floor(Math.min(480 / img.w, 420 / img.h)));
  const palette = useMemo(() => colours(layers[at].original), [layers, at]);

  useEffect(() => {
    // drawn in the next frame: the portal's canvas is sized by then
    const f = requestAnimationFrame(() => draw());
    return () => cancelAnimationFrame(f);
  }, [img, zoom, grid]); // eslint-disable-line react-hooks/exhaustive-deps
  function draw() {
    const g = canvas.current?.getContext("2d");
    if (!g) return;
    const W = img.w * zoom, H = img.h * zoom;
    g.clearRect(0, 0, W, H);
    for (let y = 0; y < img.h; y++) for (let x = 0; x < img.w; x++) {
      const p = img.px[y * img.w + x], a = p >>> 24;
      // checkerboard behind see-through pixels
      g.fillStyle = (x + y) % 2 ? "#1c1926" : "#24202f";
      g.fillRect(x * zoom, y * zoom, zoom, zoom);
      if (a < 8) continue;
      g.fillStyle = `rgb(${(p >> 16) & 255} ${(p >> 8) & 255} ${p & 255} / ${(a / 255).toFixed(3)})`;
      g.fillRect(x * zoom, y * zoom, zoom, zoom);
    }
    if (grid && zoom >= 6) {
      g.strokeStyle = "rgb(255 255 255 / 0.07)";
      g.lineWidth = 1;
      g.beginPath();
      for (let x = 1; x < img.w; x++) { g.moveTo(x * zoom + 0.5, 0); g.lineTo(x * zoom + 0.5, H); }
      for (let y = 1; y < img.h; y++) { g.moveTo(0, y * zoom + 0.5); g.lineTo(W, y * zoom + 0.5); }
      g.stroke();
    }
  }

  const change = useCallback((next: Img, remember: boolean) => {
    setImgs((cur) => {
      if (remember) { undo.current.push(cur); redo.current = []; if (undo.current.length > 80) undo.current.shift(); }
      return cur.map((x, i) => (i === at ? next : x));
    });
  }, [at]);

  const cell = (e: React.PointerEvent) => {
    const r = canvas.current!.getBoundingClientRect();
    const x = Math.floor(((e.clientX - r.left) / r.width) * img.w), y = Math.floor(((e.clientY - r.top) / r.height) * img.h);
    return x >= 0 && y >= 0 && x < img.w && y < img.h ? [x, y] : null;
  };
  const act = (e: React.PointerEvent, first: boolean) => {
    const c = cell(e);
    if (!c) return;
    const [x, y] = c, i = y * img.w + x;
    if (tool === "pick") { if (img.px[i] >>> 24 >= 8) { setColour(hex(img.px[i])); setTool("pen"); } return; }
    if (tool === "fill") { if (first) change(fill(img, x, y, argb(colour)), true); return; }
    const want = tool === "erase" ? 0 : argb(colour);
    if (img.px[i] === want && !first) return;
    const next = copy(img);
    next.px[i] = want;
    change(next, first);
  };

  const back = () => { const u = undo.current.pop(); if (!u) return; redo.current.push(imgs); setImgs(u); };
  const fwd = () => { const r = redo.current.pop(); if (!r) return; undo.current.push(imgs); setImgs(r); };
  useEffect(() => {
    const key = (e: KeyboardEvent) => {
      if (e.key === "Escape") onClose();
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "z") { e.preventDefault(); if (e.shiftKey) fwd(); else back(); }
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "y") { e.preventDefault(); fwd(); }
    };
    window.addEventListener("keydown", key);
    return () => window.removeEventListener("keydown", key);
  });

  const picture = async (f: File | undefined) => {
    if (!f) return;
    try {
      const pic = await readPicture(f);
      change(fromPicture(pic, keep ? layers[at].original : img, keep), true);
      setNote(t("Bild übernommen. Du kannst jetzt noch einzelne Pixel ändern.", "Picture applied. You can still change single pixels now."));
    } catch {
      setNote(t("Dieses Bild konnte nicht gelesen werden.", "This picture could not be read."));
    }
  };

  const tools: [Tool, typeof Pencil, string][] = [["pen", Pencil, t("Stift", "Pen")], ["erase", Eraser, t("Radierer", "Eraser")], ["fill", PaintBucket, t("Füllen", "Fill")], ["pick", Pipette, t("Farbe aufnehmen", "Pick colour")]];
  // above everything: the editor leaves the page it was opened from
  return createPortal(
    <div className="overlay" role="dialog" aria-modal="true" aria-label={title} onPointerUp={() => (down.current = false)}>
      <div className="dialog pixel-editor">
        <header className="pixel-head">
          <h2>{title}</h2>
          <button className="icon-button" aria-label={t("Schließen", "Close")} onClick={onClose}><X size={16} /></button>
        </header>
        {layers.length > 1 && (
          <div className="tabs pixel-layers" role="tablist">
            {layers.map((l, i) => <button key={l.label + i} role="tab" aria-selected={i === at} className={i === at ? "chosen" : ""} onClick={() => setAt(i)}>{l.label}</button>)}
          </div>
        )}
        <div className="pixel-body">
          <div className="pixel-canvas">
            <canvas ref={canvas} width={img.w * zoom} height={img.h * zoom} style={{ cursor: tool === "pick" ? "copy" : "crosshair" }}
              onPointerDown={(e) => { down.current = true; e.currentTarget.setPointerCapture(e.pointerId); act(e, true); }}
              onPointerMove={(e) => { if (down.current && (tool === "pen" || tool === "erase")) act(e, false); }}
              onPointerUp={() => (down.current = false)} />
            <small className="muted">{img.w} × {img.h} Pixel</small>
          </div>
          <div className="pixel-tools">
            <div className="pixel-row">
              {tools.map(([id, Icon, label]) => (
                <button key={id} className={"icon-button" + (tool === id ? " chosen" : "")} aria-pressed={tool === id} aria-label={label} title={label} onClick={() => setTool(id)}><Icon size={16} /></button>
              ))}
            </div>
            <label className="pixel-colour">
              <input type="color" value={colour} onChange={(e) => { setColour(e.target.value); if (tool === "erase" || tool === "pick") setTool("pen"); }} />
              <span>{t("Farbe", "Colour")}</span>
            </label>
            <div className="pixel-palette">
              {palette.map((c) => <button key={c} style={{ background: c }} aria-label={c} title={c} className={c === colour ? "chosen" : ""} onClick={() => { setColour(c); setTool("pen"); }} />)}
            </div>
            <div className="pixel-row">
              <button className="icon-button" aria-label={t("Rückgängig", "Undo")} title={t("Rückgängig (Strg+Z)", "Undo (Ctrl+Z)")} onClick={back}><Undo2 size={16} /></button>
              <button className="icon-button" aria-label={t("Wiederholen", "Redo")} title={t("Wiederholen (Strg+Y)", "Redo (Ctrl+Y)")} onClick={fwd}><Redo2 size={16} /></button>
              <button className={"icon-button" + (grid ? " chosen" : "")} aria-pressed={grid} aria-label={t("Raster", "Grid")} title={t("Raster", "Grid")} onClick={() => setGrid(!grid)}><Grid3x3 size={16} /></button>
              <button className="icon-button" aria-label={t("Original", "Original")} title={t("Zurück zum Minecraft-Look", "Back to the Minecraft look")} onClick={() => change(copy(layers[at].original), true)}><RotateCcw size={16} /></button>
            </div>
            <button className="quiet-button" onClick={() => file.current?.click()}><ImagePlus size={15} />{t("Bild übernehmen", "Use a picture")}</button>
            <input ref={file} type="file" accept="image/png,image/jpeg,image/webp,image/gif" hidden onChange={(e) => { void picture(e.target.files?.[0]); e.target.value = ""; }} />
            <button className="setting-row" role="switch" aria-checked={keep} onClick={() => setKeep(!keep)}>
              <span>{t("Form behalten", "Keep the shape")}</span>
              <span className={"switch " + (keep ? "on" : "")}><i /></span>
            </button>
            <small className="muted">{note || t("Ein Bild wird auf die Pixel des Items umgerechnet. Mit „Form behalten“ bleibt der Umriss gleich.", "A picture is turned into the item's pixels. With \"Keep the shape\" the outline stays the same.")}</small>
          </div>
        </div>
        <footer className="pixel-foot">
          <button className="quiet-button" onClick={onClose}>{t("Abbrechen", "Cancel")}</button>
          <button className="primary" onClick={() => onSave(imgs)}>{t("Übernehmen", "Apply")}</button>
        </footer>
      </div>
    </div>,
    document.body,
  );
}
