// Studio area "Effekte": crosshair, block outline, swing animation, cape, enchantment glint,
// jump circles, step tiles, inspect animation, wings and crown.
// Split into three Studio areas (area prop): "effects" (glint, jump circles, steps, wings, crown),
// "animations" (swing and inspect) and "outline" (block outline). The OBI AI changes the settings
// from the chat; the buttons are for Premium. A 2D preview shows the result live.
import { useEffect, useRef, useState } from "react";
import { Gamepad2, RotateCcw } from "lucide-react";
import * as api from "../api";
import { COLORS, ColorName } from "./colors";
import AiChat, { useAiReady } from "./AiChat";
import { PremiumLock } from "./premium";
import {
  CAPES, OUTLINE_STYLES, outlineLook, CROSSHAIRS, CROWNS, defaultVisuals, drawCape, drawGlint, INSPECT_KEYS, INSPECTS, normalizeVisuals, SWINGS, Visuals, WINGS,
  visualsFiles, visualsForGame, visualsSummary,
} from "./visuals";

type T = (de: string, en: string) => string;
const SWATCH: ColorName[] = ["white", "red", "orange", "gold", "yellow", "lime", "green", "teal", "cyan", "sky", "blue", "violet", "purple", "magenta", "pink", "black"];

export type EffectsArea = "effects" | "animations" | "outline";
const EXAMPLES: Record<EffectsArea, [string, string][]> = {
  effects: [["Glanz türkis schneller", "teal glint, faster"], ["Engel: Flügel und Heiligenschein", "angel: wings and halo"], ["Sprungkreise lila doppelt", "purple double jump circles"], ["Schritt-Kacheln Regenbogen", "rainbow step tiles"]],
  animations: [["Schlag sanft ohne Wackeln", "smooth swing, no equip dip"], ["Inspect wie ein Karambit, schnell", "karambit inspect, fast"], ["Item kleiner und weiter rechts", "smaller item, further right"]],
  outline: [["Umrandung wie ein Herzschlag in Rot", "red heartbeat outline"], ["Verlauf von Lila zu Türkis", "purple to teal gradient"], ["Flackert wie eine Fackel", "flickers like a torch"]],
};
const AREA_KEYS: Record<EffectsArea, (keyof Visuals)[]> = {
  effects: ["glint", "jump", "steps", "wings", "crown", "back", "menu"],
  animations: ["swing", "inspect"],
  outline: ["outline"],
};

/** Wings, seen from behind, in the same feather layout as AccessoryMesh.java (2D, for the preview). */
function drawWings(x: CanvasRenderingContext2D, v: Visuals, cx: number, cy: number, k: number) {
  const w = v.wings, crystal = w.style === "crystal";
  const angles = crystal ? [62, 28, -6, -40] : [74, 50, 26, 2, -24];
  const lengths = crystal ? [0.66, 0.84, 0.62, 0.42] : [0.82, 0.78, 0.68, 0.56, 0.42];
  const width = (crystal ? 0.12 : 0.075) * w.size, mid = crystal ? 0.45 : 0.32;
  for (const side of [-1, 1])
    angles.forEach((deg, i) => {
      const th = (deg * Math.PI) / 180, du = Math.cos(th), dv = Math.sin(th), len = lengths[i] * w.size;
      const p = (u: number, vv: number) => [cx + side * (0.07 + u * 0.93) * k, cy - vv * k] as const;
      const pts = [p(du * 0.04, dv * 0.04), p(du * len * mid - dv * width, dv * len * mid + du * width), p(du * len, dv * len), p(du * len * mid + dv * width, dv * len * mid - du * width)];
      const a = crystal && i % 2 ? COLORS[w.b] : COLORS[w.a], b = crystal && i % 2 ? COLORS[w.a] : COLORS[w.b];
      const g = x.createLinearGradient(pts[0][0], pts[0][1], pts[2][0], pts[2][1]);
      g.addColorStop(0, a); g.addColorStop(1, b);
      x.fillStyle = g; x.globalAlpha = 0.93 - i * 0.05;
      x.beginPath(); pts.forEach(([px, py], n) => (n ? x.lineTo(px, py) : x.moveTo(px, py))); x.closePath(); x.fill();
    });
  x.globalAlpha = 1;
}

/** Crown (eight sides, spikes on every other one) or halo above a head at (cx, top). */
function drawCrown(x: CanvasRenderingContext2D, v: Visuals, cx: number, top: number, s: number) {
  const c = v.crown;
  if (c.style === "halo") {
    x.strokeStyle = COLORS[c.color]; x.lineWidth = s * 0.08; x.globalAlpha = 0.9;
    x.beginPath(); x.ellipse(cx, top - s * 0.3, s * 0.55, s * 0.14, 0, 0, Math.PI * 2); x.stroke(); x.globalAlpha = 1;
    return;
  }
  const w = s * 0.72, h = s * 0.18, base = top - s * 0.02;
  x.fillStyle = COLORS[c.color];
  x.beginPath(); x.moveTo(cx - w / 2, base);
  for (let i = 0; i <= 4; i++) {
    const px = cx - w / 2 + (w * i) / 4;
    x.lineTo(px, base - h - (i % 2 === 0 ? s * 0.26 : s * 0.08));
    if (i < 4) x.lineTo(px + w / 8, base - h);
  }
  x.lineTo(cx + w / 2, base); x.closePath(); x.fill();
  x.fillStyle = COLORS[c.gem];
  for (const dx of [-0.25, 0, 0.25]) { x.beginPath(); x.arc(cx + dx * w, base - h / 2, s * 0.045, 0, Math.PI * 2); x.fill(); }
}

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

/** Each area has its own picture: the outline only shows the block, effects only the player and the ground. */
function Preview({ v, t, area }: { v: Visuals; t: T; area: EffectsArea }) {
  const block = area === "outline", fx = area !== "outline";
  const ref = useRef<HTMLCanvasElement>(null);
  useEffect(() => {
    const cv = ref.current!, x = cv.getContext("2d")!;
    const cape = drawCape(v.cape, 6), glint = drawGlint(v.glint);
    let raf = 0;
    const frame = (ms: number) => {
      const W = cv.width, H = cv.height;
      const g = x.createLinearGradient(0, 0, 0, H);
      g.addColorStop(0, "#2a66cf"); g.addColorStop(0.7, "#9cc9f2"); g.addColorStop(1, "#5f8f3a");
      x.fillStyle = g; x.fillRect(0, 0, W, H);
      // block in the middle with the outline
      const bs = block ? 200 : 150, bx = (block ? W * 0.5 : W * 0.36) - bs / 2, by = H * 0.5 - bs / 2;
      if (block) {
      x.fillStyle = "#7c7c7c"; x.fillRect(bx, by, bs, bs);
      let s = 3;
      const r = () => ((s = (s * 16807) % 2147483647) / 2147483647);
      for (let i = 0; i < 90; i++) { x.fillStyle = r() > 0.5 ? "#6a6a6a" : "#8d8d8d"; const c = bs / 15; x.fillRect(bx + Math.floor(r() * 15) * c, by + Math.floor(r() * 15) * c, c, c); }
      if (v.outline.on) {
        const look = outlineLook(v.outline.style, COLORS[v.outline.color], COLORS[v.outline.color2], ms);
        const a = (v.outline.pulse ? 0.55 + 0.45 * Math.sin(ms / 260) : 1) * look.alpha;
        x.globalAlpha = Math.max(0, Math.min(1, a));
        x.strokeStyle = v.outline.rainbow ? hsv((ms % 4000) / 4000) : look.color;
        x.lineWidth = v.outline.width * 1.6;
        x.strokeRect(bx, by, bs, bs);
        x.globalAlpha = 1;
      } else { x.strokeStyle = "rgba(0,0,0,0.6)"; x.lineWidth = 2; x.strokeRect(bx, by, bs, bs); }
      drawCrosshair(x, v, Math.round(bx + bs / 2), Math.round(H * 0.5), 3);
      }
      if (fx) {
      // cape (outside face, 10x16 pixels from the 64x32 texture)
      const cw = 60, ch = 96, kx = W * 0.72, ky = H * 0.5 - ch / 2 - 18;
      if (v.wings.on) drawWings(x, v, kx + cw / 2, ky + 20, 120); // behind the back, so drawn first
      x.fillStyle = "rgba(0,0,0,0.25)"; x.fillRect(kx - 4, ky - 4, cw + 8, ch + 8);
      if (v.cape.on) { x.imageSmoothingEnabled = false; x.drawImage(cape, 6, 6, cw, ch, kx, ky, cw, ch); }
      else { x.fillStyle = "rgba(255,255,255,0.5)"; x.font = "12px sans-serif"; x.fillText(t("kein Umhang", "no cape"), kx - 2, ky + ch / 2); }
      // crown/halo above the head (head drawn only when needed)
      if (v.crown.on) {
        x.fillStyle = "#4a3a2e"; x.fillRect(kx + cw / 2 - 18, ky - 40, 36, 36);
        drawCrown(x, v, kx + cw / 2, ky - 40, 36);
      }
      // ground: jump circles and step tiles (static picture, the game animates them)
      const gy0 = H * 0.9;
      if (v.steps.on) {
        for (let i = 0; i < 4; i++) {
          const tx = 24 + i * 46, fade = 1 - i * 0.22;
          x.globalAlpha = Math.max(0.1, fade);
          x.fillStyle = v.steps.rainbow ? hsv(i / 5) : COLORS[v.steps.color];
          x.globalAlpha *= 0.3; x.fillRect(tx, gy0 - 8, 38, 16);
          x.globalAlpha = Math.max(0.1, fade); x.strokeStyle = x.fillStyle; x.lineWidth = 2; x.strokeRect(tx, gy0 - 8, 38, 16);
        }
        x.globalAlpha = 1;
      }
      if (v.jump.on) {
        const rings = v.jump.double ? [1, 0.6] : [1];
        rings.forEach((r, i) => {
          x.strokeStyle = v.jump.rainbow ? hsv(0.15 + i * 0.3) : COLORS[v.jump.color];
          x.lineWidth = 3; x.globalAlpha = 0.85 - i * 0.2;
          x.beginPath(); x.ellipse(W * 0.4, gy0, 46 * v.jump.size * r, 11 * v.jump.size * r, 0, 0, Math.PI * 2); x.stroke();
        });
        x.globalAlpha = 1;
      }
      // glint swatch: a bar scrolled by the glint texture
      const gx = W * 0.62, gy = H * 0.5 + ch / 2 + 2, gw = 110, gh = 18;
      x.fillStyle = "#2b2f3a"; x.fillRect(gx, gy, gw, gh);
      if (v.glint.on) {
        x.save(); x.beginPath(); x.rect(gx, gy, gw, gh); x.clip();
        x.globalCompositeOperation = "lighter"; x.globalAlpha = v.glint.strength;
        const off = ((ms / 1000) * (0.2 + v.glint.speed * 1.6) * 40) % 64;
        for (let i = -1; i < 3; i++) x.drawImage(glint, gx + i * 64 - off, gy - 20);
        x.restore();
      }
      }
      raf = requestAnimationFrame(frame);
    };
    raf = requestAnimationFrame(frame);
    return () => cancelAnimationFrame(raf);
  }, [v, t, block, fx]);
  return <canvas ref={ref} width={640} height={360} className="visuals-preview" aria-label={t("Vorschau der Effekte", "Effects preview")} />;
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

export default function VisualsEditor({ t, area = "effects", aiEnabled = true }: { t: T; area?: EffectsArea; aiEnabled?: boolean }) {
  const de = t("de", "en") === "de";
  const [v, setV] = useState<Visuals>(defaultVisuals);
  const aiReady = useAiReady(aiEnabled);
  const show = (k: keyof Visuals) => AREA_KEYS[area].includes(k);
  const [status, setStatus] = useState("");
  const [busy, setBusy] = useState(false);
  useEffect(() => { api.visualsGet().then((s) => s && setV(normalizeVisuals(s))).catch(() => {}); }, []);

  const set = (f: (d: Visuals) => void) => setV((cur) => { const d = normalizeVisuals(JSON.parse(JSON.stringify(cur))); f(d); return normalizeVisuals(d); });
  const forAi = () => {
    if (area === "outline") return { outline: v.outline };
    const { crosshair: _c, cape: _k, v: _v, ...rest } = v;
    return { ...rest, inspect: { on: v.inspect.on, style: v.inspect.style, speed: v.inspect.speed } };
  };
  const onWish = (_text: string, ai: unknown | null) => {
    if (!ai || typeof ai !== "object") return null;
    const { reply: _r, ...o } = ai as Record<string, unknown>;
    delete o.inspectKeys;
    const inspect = { ...v.inspect, ...((o.inspect as object) ?? {}), key: v.inspect.key };
    const next = normalizeVisuals({ ...v, ...o, inspect, crosshair: v.crosshair, cape: v.cape });
    if (JSON.stringify(next) === JSON.stringify(v)) return null;
    setV(next);
    return t("Geändert: ", "Changed: ") + visualsSummary(next, de);
  };
  const save = async () => {
    setBusy(true);
    try {
      await api.visualsSave(v, visualsForGame(v), await visualsFiles(v));
      setStatus(t("Gespeichert. Gilt ab dem nächsten Spielstart (Minecraft 1.21.6 bis 26.4). Nur du siehst die Effekte.", "Saved. Applies from the next game start (Minecraft 1.21.6 to 26.4). Only you see the effects."));
    } catch (e) {
      setStatus(t("Speichern fehlgeschlagen: ", "Saving failed: ") + String(e).slice(0, 120));
    } finally { setBusy(false); }
  };

  const CH: Record<string, [string, string]> = { vanilla: ["Standard", "Default"], cross: ["Kreuz", "Cross"], dot: ["Punkt", "Dot"], circle: ["Kreis", "Circle"], cross_dot: ["Kreuz + Punkt", "Cross + dot"], brackets: ["Klammern", "Brackets"], pixel: ["Eigenes (Pixel)", "Own (pixels)"] };
  const OS: Record<string, [string, string]> = { solid: ["Fest", "Solid"], gradient: ["Farbverlauf", "Gradient"], heartbeat: ["Herzschlag", "Heartbeat"], flicker: ["Fackel-Flackern", "Torch flicker"] };
  const SW: Record<string, [string, string]> = { vanilla: ["Standard", "Default"], smooth: ["Sanft", "Smooth"], slow: ["Langsam", "Slow"], punch: ["Punch", "Punch"] };
  const CP: Record<string, [string, string]> = { gradient: ["Verlauf", "Gradient"], stars: ["Sterne", "Stars"], waves: ["Wellen", "Waves"], split: ["Zweifarbig", "Split"] };
  const IN: Record<string, [string, string]> = { karambit: ["Karambit", "Karambit"], flip: ["Hochwerfen", "Flip"], spin: ["Drehen", "Spin"], toss: ["Doppel-Flip", "Double flip"], edge: ["Klinge zeigen", "Show the edge"], heft: ["Schulter", "Shoulder"] };
  const WG: Record<string, [string, string]> = { feather: ["Federn", "Feathers"], crystal: ["Kristall", "Crystal"] };
  const CR: Record<string, [string, string]> = { crown: ["Krone", "Crown"], halo: ["Heiligenschein", "Halo"] };
  const KEYS = Object.fromEntries(INSPECT_KEYS.map((k) => [k, [k, k]])) as Record<string, [string, string]>;
  const L = (m: Record<string, [string, string]>) => (k: string) => m[k][de ? 0 : 1];

  return (
    <div className="design-editor visuals-editor">
      <section className="design-chat glass" aria-label={t("Effekte einstellen", "Set effects")}>
        <AiChat t={t} kind={area === "outline" ? "outline" : area === "animations" ? "anim" : "effects"} aiReady={aiReady} current={forAi}
          hello={{ effects: t("Sag mir, welche Effekte du willst: Flügel, Krone, Glanz, Sprungkreise, Schritte …", "Tell me which effects you want: wings, crown, glint, jump circles, steps …"),
            animations: t("Sag mir, wie sich dein Item in der Hand bewegen soll. Die eigenen Schläge von Waffen und Tools findest du bei „Waffen & Tools“ (Knopf „Schlag“).", "Tell me how your item should move in your hand. Weapons and tools have their own swings under \"Weapons & tools\" (\"Swing\" button)."),
            outline: t("Sag mir, wie die Umrandung des Blocks aussehen soll, auf den du schaust.", "Tell me how the outline of the block you look at should look.") }[area]}
          examples={EXAMPLES[area]} placeholder={t("Beschreib deinen Wunsch …", "Describe your wish …")} onWish={onWish} />
        <PremiumLock t={t}>
        <div className="visuals-controls">

          {show("outline") && <>
          <h3>{t("Block-Umrandung", "Block outline")}</h3>
          <label className="check"><input type="checkbox" checked={v.outline.on} onChange={(e) => set((d) => { d.outline.on = e.target.checked; })} />{t("Eigene Umrandung", "Custom outline")}</label>
          {v.outline.on && <>
            <Chips list={OUTLINE_STYLES} value={v.outline.style} label={L(OS)} onPick={(k) => set((d) => { d.outline.style = k; })} />
            <Colors value={v.outline.color} t={t} onPick={(c) => set((d) => { d.outline.color = c; d.outline.rainbow = false; })} />
            {v.outline.style === "gradient" && <Colors value={v.outline.color2} t={t} onPick={(c) => set((d) => { d.outline.color2 = c; d.outline.rainbow = false; })} />}
            <label>{t("Breite", "Width")}<input type="range" min={1} max={6} value={v.outline.width} onChange={(e) => set((d) => { d.outline.width = +e.target.value; })} /></label>
            <label className="check"><input type="checkbox" checked={v.outline.pulse} onChange={(e) => set((d) => { d.outline.pulse = e.target.checked; })} />{t("Pulsieren", "Pulse")}</label>
            <label className="check"><input type="checkbox" checked={v.outline.rainbow} onChange={(e) => set((d) => { d.outline.rainbow = e.target.checked; })} />{t("Regenbogen", "Rainbow")}</label>
          </>}

          </>}

          {show("swing") && <>
          <h3>{t("Schlag-Animation", "Swing animation")}</h3>
          <Chips list={SWINGS} value={v.swing.style} label={L(SW)} onPick={(k) => set((d) => { d.swing.style = k; })} />
          {v.swing.style !== "vanilla" && <>
            <label>{t("Tempo", "Speed")}<input type="range" min={0.4} max={2} step={0.1} value={v.swing.speed} onChange={(e) => set((d) => { d.swing.speed = +e.target.value; })} /></label>
            <label>{t("Größe in der Hand", "Size in hand")}<input type="range" min={0.5} max={1.5} step={0.05} value={v.swing.scale} onChange={(e) => set((d) => { d.swing.scale = +e.target.value; })} /></label>
            <label>{t("Links / rechts", "Left / right")}<input type="range" min={-0.5} max={0.5} step={0.05} value={v.swing.x} onChange={(e) => set((d) => { d.swing.x = +e.target.value; })} /></label>
            <label>{t("Hoch / runter", "Up / down")}<input type="range" min={-0.5} max={0.5} step={0.05} value={v.swing.y} onChange={(e) => set((d) => { d.swing.y = +e.target.value; })} /></label>
          </>}
          <label className="check"><input type="checkbox" checked={v.swing.noEquipDip} onChange={(e) => set((d) => { d.swing.noEquipDip = e.target.checked; })} />{t("Kein Wackeln beim Wechseln", "No dip when switching")}</label>

          </>}

          {show("glint") && <>
          <h3>{t("Verzauberungs-Glanz", "Enchantment glint")}</h3>
          <label className="check"><input type="checkbox" checked={v.glint.on} onChange={(e) => set((d) => { d.glint.on = e.target.checked; })} />{t("Eigene Glanz-Farbe", "Custom glint color")}</label>
          {v.glint.on && <>
            <Colors value={v.glint.color} t={t} onPick={(c) => set((d) => { d.glint.color = c; })} />
            <label>{t("Tempo", "Speed")}<input type="range" min={0} max={1} step={0.05} value={v.glint.speed} onChange={(e) => set((d) => { d.glint.speed = +e.target.value; })} /></label>
            <label>{t("Stärke", "Strength")}<input type="range" min={0.1} max={1} step={0.05} value={v.glint.strength} onChange={(e) => set((d) => { d.glint.strength = +e.target.value; })} /></label>
          </>}

          </>}

          {show("jump") && <>
          <h3>{t("Sprung-Kreise", "Jump circles")}</h3>
          <label className="check"><input type="checkbox" checked={v.jump.on} onChange={(e) => set((d) => { d.jump.on = e.target.checked; })} />{t("Leuchtender Kreis beim Springen", "Glowing ring when you jump")}</label>
          {v.jump.on && <>
            <Colors value={v.jump.color} t={t} onPick={(c) => set((d) => { d.jump.color = c; d.jump.rainbow = false; })} />
            <label>{t("Größe", "Size")}<input type="range" min={0.5} max={2} step={0.1} value={v.jump.size} onChange={(e) => set((d) => { d.jump.size = +e.target.value; })} /></label>
            <label className="check"><input type="checkbox" checked={v.jump.double} onChange={(e) => set((d) => { d.jump.double = e.target.checked; })} />{t("Doppelter Kreis", "Double ring")}</label>
            <label className="check"><input type="checkbox" checked={v.jump.rainbow} onChange={(e) => set((d) => { d.jump.rainbow = e.target.checked; })} />{t("Regenbogen", "Rainbow")}</label>
          </>}

          </>}

          {show("steps") && <>
          <h3>{t("Schritt-Kacheln", "Step tiles")}</h3>
          <label className="check"><input type="checkbox" checked={v.steps.on} onChange={(e) => set((d) => { d.steps.on = e.target.checked; })} />{t("Blöcke unter dir leuchten kurz auf", "Blocks under you light up briefly")}</label>
          {v.steps.on && <>
            <Colors value={v.steps.color} t={t} onPick={(c) => set((d) => { d.steps.color = c; d.steps.rainbow = false; })} />
            <label>{t("Dauer", "Duration")}<input type="range" min={0.5} max={3} step={0.1} value={v.steps.fade} onChange={(e) => set((d) => { d.steps.fade = +e.target.value; })} /></label>
            <label className="check"><input type="checkbox" checked={v.steps.rainbow} onChange={(e) => set((d) => { d.steps.rainbow = e.target.checked; })} />{t("Regenbogen", "Rainbow")}</label>
          </>}

          </>}

          {show("inspect") && <>
          <h3>{t("Inspect-Animation", "Inspect animation")}</h3>
          <label className="check"><input type="checkbox" checked={v.inspect.on} onChange={(e) => set((d) => { d.inspect.on = e.target.checked; })} />{t("Item per Taste in der Hand drehen (nur Ego-Sicht)", "Turn the held item with a key (first person)")}</label>
          {v.inspect.on && <>
            <Chips list={INSPECTS} value={v.inspect.style} label={L(IN)} onPick={(k) => set((d) => { d.inspect.style = k; })} />
            <span className="area-note">{t("Taste", "Key")}</span>
            <Chips list={INSPECT_KEYS} value={v.inspect.key} label={L(KEYS)} onPick={(k) => set((d) => { d.inspect.key = k; })} />
            <label>{t("Tempo", "Speed")}<input type="range" min={0.5} max={2} step={0.1} value={v.inspect.speed} onChange={(e) => set((d) => { d.inspect.speed = +e.target.value; })} /></label>
          </>}

          </>}

          {show("wings") && <>
          <h3>{t("Flügel", "Wings")}</h3>
          <label className="check"><input type="checkbox" checked={v.wings.on} onChange={(e) => set((d) => { d.wings.on = e.target.checked; })} />{t("Flügel tragen (nur du siehst sie)", "Wear wings (only you see them)")}</label>
          {v.wings.on && <>
            <Chips list={WINGS} value={v.wings.style} label={L(WG)} onPick={(k) => set((d) => { d.wings.style = k; })} />
            <Colors value={v.wings.a} t={t} onPick={(c) => set((d) => { d.wings.a = c; })} />
            <Colors value={v.wings.b} t={t} onPick={(c) => set((d) => { d.wings.b = c; })} />
            <label>{t("Größe", "Size")}<input type="range" min={0.6} max={1.4} step={0.05} value={v.wings.size} onChange={(e) => set((d) => { d.wings.size = +e.target.value; })} /></label>
          </>}

          </>}

          {show("crown") && <>
          <h3>{t("Krone", "Crown")}</h3>
          <label className="check"><input type="checkbox" checked={v.crown.on} onChange={(e) => set((d) => { d.crown.on = e.target.checked; })} />{t("Krone oder Heiligenschein (nur du siehst sie)", "Crown or halo (only you see it)")}</label>
          {v.crown.on && <>
            <Chips list={CROWNS} value={v.crown.style} label={L(CR)} onPick={(k) => set((d) => { d.crown.style = k; })} />
            <Colors value={v.crown.color} t={t} onPick={(c) => set((d) => { d.crown.color = c; })} />
            {v.crown.style === "crown" && <Colors value={v.crown.gem} t={t} onPick={(c) => set((d) => { d.crown.gem = c; })} />}
          </>}
          </>}

          {show("menu") && <>
          <h3>{t("Menüs im Spiel", "Menus in game")}</h3>
          <label className="check"><input type="checkbox" checked={v.menu.on} onChange={(e) => set((d) => { d.menu.on = e.target.checked; })} />{t("OBI-Look für Titelbildschirm und Menüs: ruhiger dunkler Hintergrund und flache Knöpfe (Minecraft 1.21.6 bis 26.4)", "OBI look for the title screen and menus: calm dark background and flat buttons (Minecraft 1.21.6 to 26.4)")}</label>
          </>}

          {show("back") && <>
          <h3>{t("Waffe auf dem Rücken", "Weapon on your back")}</h3>
          <label className="check"><input type="checkbox" checked={v.back.on} onChange={(e) => set((d) => { d.back.on = e.target.checked; })} />{t("Dein bestes Schwert, Axt, Streitkolben oder Dreizack aus der Hotbar hängt auf dem Rücken, solange du etwas anderes hältst (Third Person, nur du siehst es)", "Your best sword, axe, mace or trident from the hotbar hangs on your back while you hold something else (third person, only you see it)")}</label>
          </>}
        </div>
        </PremiumLock>
      </section>

      <section className="design-stage glass">
        <div className="preview-top"><span>{t("Vorschau", "Preview")}</span><span>{area === "outline" ? t("Blockumrandung", "Block outline") : t("Effekte", "Effects")}</span></div>
        <Preview v={v} t={t} area={area} />
        <p className="design-summary">{visualsSummary(v, de)}</p>
        <div className="design-actions">
          <button className="quiet-button" onClick={() => { const d = defaultVisuals(); setV((cur) => normalizeVisuals({ ...cur, ...Object.fromEntries(AREA_KEYS[area].map((k) => [k, d[k]])) })); setStatus(""); }}><RotateCcw size={14} />{t("Alles normal", "All default")}</button>
          <button className="launch" disabled={busy} onClick={() => void save()}><Gamepad2 size={15} />{t("Im Spiel nutzen", "Use in game")}</button>
        </div>
        <p className="area-note" role="status">
          {status || t("Alles nur Optik und nur bei dir: keine Vorteile im Spiel, andere Spieler sehen nichts davon.", "Visual only and only for you: no gameplay advantage, other players see none of it.")}
        </p>
      </section>
    </div>
  );
}
