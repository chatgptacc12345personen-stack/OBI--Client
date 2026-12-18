// Paint of the tool kit: finishes (fade, rainbow, damascus …), shine, glow, glove and skin.
// Everything is painted into one 256×256 atlas, used by the preview and by the game, so both look
// the same. The game has no reflections, so the shine is baked into the texture as highlights.
import { COLORS, ColorName, mix, shade } from "./colors";
import type { Finish, ToolColor, ToolSpec } from "./toolSpec";
import { FREE_AREAS } from "./freeModel";

export interface Surface { color: string; metal: number; rough: number; clearcoat?: number }
export interface ToolLook {
  main: string; second: string; handle: string; accent: string; glow: string; glove: string; cuff: string; skin: string;
  blade: Surface; guard: Surface; grip: Surface; hand: Surface; glowLevel: number;
}

const c = (n: ToolColor | undefined) => (n ? (n.startsWith("#") ? n : COLORS[n as ColorName]) : undefined);
const HANDLE_COLOR: Record<ToolSpec["handle"], string> = { rubber: "#2a2a2f", wrap: "#1e1d22", wood: "#7a4f2a", metal: "#b9bec7", carbon: "#232427", bone: "#e4d9bd" };
const SKIN: Record<ToolSpec["skin"], string> = { light: "#f0c6a4", medium: "#d6a07a", tan: "#b47a52", dark: "#6c452f" };
/** Second color when only one is given: a partner that suits the finish. */
const SECOND: Partial<Record<Finish, string>> = { fade: "#7cc6f5", gradient: "#1f2d6b", tiger: "#1c1b1f", camo: "#6e4a2a", galaxy: "#b07cf0", lines: "#4fe3e0", marble: "#f2f2f2", damascus: "#5a5f6a" };
const SHINE = { matte: { metal: 0.55, rough: 0.62 }, satin: { metal: 0.85, rough: 0.36 }, polished: { metal: 0.95, rough: 0.16 }, mirror: { metal: 1, rough: 0.04 } };

export function toolLookOf(s: ToolSpec): ToolLook {
  const main = c(s.colors.main) ?? (s.slot === "bow" ? "#6b4428" : "#c4c8cf");
  const second = c(s.colors.second) ?? SECOND[s.finish] ?? mix(main, "#ffffff", 0.45);
  const handle = c(s.colors.handle) ?? HANDLE_COLOR[s.handle];
  const accent = c(s.colors.accent) ?? (s.handle === "wood" ? "#8d939e" : "#3c3f47");
  const glow = c(s.colors.glow) ?? (s.finish === "lines" ? second : mix(second, "#ffffff", 0.2));
  const glove = c(s.colors.glove) ?? "#1f1f25";
  const cuff = c(s.colors.cuff) ?? "#3a3d48";
  const sh = SHINE[s.shine];
  const bowWood = s.slot === "bow" && s.model !== "compound";
  return {
    main, second, handle, accent, glow, glove, cuff, skin: SKIN[s.skin],
    blade: { color: main, metal: bowWood ? 0.1 : sh.metal, rough: bowWood ? 0.5 : sh.rough, clearcoat: s.shine === "mirror" || s.finish === "galaxy" ? 1 : 0 },
    guard: { color: accent, metal: 0.9, rough: 0.28 },
    grip: { color: handle, metal: s.handle === "metal" ? 1 : s.handle === "carbon" ? 0.3 : 0, rough: s.handle === "metal" ? 0.3 : s.handle === "carbon" ? 0.35 : 0.78 },
    hand: { color: glove, metal: s.hand === "armored" ? 0.9 : 0, rough: s.hand === "armored" ? 0.3 : 0.82 },
    glowLevel: s.free ? (s.free.materials.some((m) => m.glow) ? 1.6 : 0) : s.glow === "strong" ? 2.2 : s.glow === "soft" ? 1.1 : 0,
  };
}

/** Surface of one paint area of an own AI shape (preview reflections). */
export function freeSurface(s: ToolSpec, part: string): Surface | null {
  const i = FREE_AREAS.indexOf(part as (typeof FREE_AREAS)[number]);
  const m = s.free?.materials[i];
  if (!m) return null;
  const k = { matte: { metal: 0, rough: 0.75 }, satin: { metal: 0.3, rough: 0.45 }, polished: { metal: 0.7, rough: 0.2 }, mirror: { metal: 1, rough: 0.04 } }[m.shine];
  return { color: m.color, ...k, clearcoat: m.shine === "mirror" ? 1 : 0 };
}

/** Own AI shape: every material gets its paint area (color, optional second color along the length, baked shine). */
function paintFree(t: Ctx, e: Ctx, s: ToolSpec) {
  s.free!.materials.forEach((m, i) => {
    const [x, y, w, h] = TOOL_ATLAS[FREE_AREAS[i]];
    const along = t.createLinearGradient(x, y + h, x, y);
    along.addColorStop(0, m.color); along.addColorStop(1, m.color2 ?? m.color);
    t.fillStyle = along; t.fillRect(x, y, w, h);
    const k = { matte: 0.2, satin: 0.45, polished: 0.75, mirror: 1 }[m.shine];
    const across = t.createLinearGradient(x, y, x + w, y);
    across.addColorStop(0, `rgba(0,0,0,${0.16 * k})`); across.addColorStop(0.35, `rgba(255,255,255,${0.22 * k})`); across.addColorStop(0.6, "rgba(255,255,255,0)"); across.addColorStop(1, `rgba(0,0,0,${0.12 * k})`);
    t.fillStyle = across; t.fillRect(x, y, w, h);
    if (m.glow) { const g = e.createLinearGradient(x, y + h, x, y); g.addColorStop(0, m.color); g.addColorStop(1, m.color2 ?? m.color); e.fillStyle = g; e.fillRect(x, y, w, h); }
  });
}

// ---------------- atlas layout ----------------
export const TOOL_ATLAS: Record<string, [number, number, number, number]> = {
  blade: [0, 0, 128, 256], guard: [128, 0, 64, 64], pommel: [192, 0, 64, 64], grip: [128, 64, 64, 64], gem: [192, 64, 64, 64],
  hand: [128, 128, 64, 64], cuff: [192, 128, 64, 64], skin: [128, 192, 64, 64], string: [192, 192, 64, 64],
};
export function toolAtlasUv(part: string, u: number, v: number): [number, number] {
  const [x, y, w, h] = TOOL_ATLAS[part] ?? TOOL_ATLAS.guard;
  const uu = Math.min(0.98, Math.max(0.02, u)), vv = Math.min(0.98, Math.max(0.02, v));
  return [(x + uu * w) / 256, (y + (1 - vv) * h) / 256];
}

// ---------------- painting ----------------
type Ctx = CanvasRenderingContext2D;
const mkCanvas = (w: number, h: number) => { const el = document.createElement("canvas"); el.width = w; el.height = h; return el; };
function rng(seed: number) { let s = seed >>> 0 || 1; return () => ((s = (s * 1664525 + 1013904223) >>> 0) / 2 ** 32); }
const seedOf = (s: ToolSpec) => [...(s.name + s.model + s.finish + (s.colors.main ?? "") + (s.colors.second ?? ""))].reduce((h, ch) => (h * 31 + ch.charCodeAt(0)) >>> 0, 11);
const hsl = (h: number, s: number, l: number) => `hsl(${Math.round(h) % 360},${s}%,${l}%)`;

/** The main surface (blade or head). x = across (0..W), y = along, y = H is the base. */
export function paintFinish(g: Ctx, s: ToolSpec, L: ToolLook, W: number, H: number, glowG?: Ctx) {
  const r = rng(seedOf(s));
  const { main, second } = L;
  g.fillStyle = main; g.fillRect(0, 0, W, H);
  const lineGlow = (draw: (x: Ctx) => void) => { if (glowG && L.glowLevel > 0) draw(glowG); };
  switch (s.finish) {
    case "solid":
      break;
    case "fade": {
      // colors melt from the base into the tip, slightly diagonal
      const gr = g.createLinearGradient(W * 0.2, H, W * 0.8, 0);
      gr.addColorStop(0, main); gr.addColorStop(0.35, main); gr.addColorStop(0.65, second); gr.addColorStop(1, mix(second, "#ffffff", 0.25));
      g.fillStyle = gr; g.fillRect(0, 0, W, H);
      break;
    }
    case "gradient": {
      const gr = g.createLinearGradient(0, 0, W, 0);
      gr.addColorStop(0, second); gr.addColorStop(0.55, main); gr.addColorStop(1, mix(main, "#ffffff", 0.3));
      g.fillStyle = gr; g.fillRect(0, 0, W, H);
      break;
    }
    case "rainbow": {
      // anodized titanium look: hue runs along the blade with oily waves
      for (let y = 0; y < H; y += 2) for (let x = 0; x < W; x += 4) {
        const h = 200 + (1 - y / H) * 300 + Math.sin(x / W * 5 + y / H * 9) * 30;
        g.fillStyle = hsl(h, 80, 55); g.fillRect(x, y, 4, 2);
      }
      break;
    }
    case "damascus": {
      g.fillStyle = shade(main, 0.75); g.fillRect(0, 0, W, H);
      g.lineWidth = Math.max(1, W * 0.016);
      for (let k = 0; k < 60; k++) {
        g.strokeStyle = k % 2 ? mix(main, "#ffffff", 0.35) : shade(second, 0.7);
        g.beginPath();
        for (let x = 0; x <= W; x += 2) {
          const v = k / 60 + 0.014 * Math.sin((x / W) * 9 + k) + 0.009 * Math.sin((x / W) * 23 + k * 2.3);
          x === 0 ? g.moveTo(x, H * (1 - v)) : g.lineTo(x, H * (1 - v));
        }
        g.stroke();
      }
      break;
    }
    case "marble": {
      g.lineCap = "round";
      const veins = (x: Ctx, col: string, wd: number, blur: number) => {
        const rr = rng(seedOf(s) + 9);
        x.save(); x.strokeStyle = col; x.lineWidth = wd; x.shadowColor = col; x.shadowBlur = blur;
        for (let k = 0; k < 14; k++) {
          let px = rr() * W, py = rr() * H;
          x.beginPath(); x.moveTo(px, py);
          for (let i = 0; i < 8; i++) { px += (rr() - 0.5) * W * 0.5; py += (rr() - 0.3) * H * 0.12; x.quadraticCurveTo(px + (rr() - 0.5) * 20, py - 10, px, py); }
          x.stroke();
        }
        x.restore();
      };
      veins(g, second, W * 0.02, 4);
      lineGlow((x) => veins(x, L.glow, W * 0.025, 6));
      break;
    }
    case "tiger": {
      g.fillStyle = second;
      for (let k = 0; k < 12; k++) {
        const y0 = H * (k / 12 + r() * 0.03), th = H * (0.012 + r() * 0.02);
        g.beginPath(); g.moveTo(-5, y0);
        g.bezierCurveTo(W * 0.3, y0 - th * 2 - r() * 20, W * 0.6, y0 + th + r() * 20, W + 5, y0 - H * 0.06);
        g.lineTo(W + 5, y0 - H * 0.06 + th); g.bezierCurveTo(W * 0.6, y0 + th * 2, W * 0.3, y0 - th, -5, y0 + th * 1.5);
        g.fill();
      }
      break;
    }
    case "carbon": {
      const a = shade(main, 0.35), b = shade(main, 0.55), cs = 6;
      for (let y = 0; y < H; y += cs) for (let x = 0; x < W; x += cs) {
        const odd = ((x / cs + y / cs) | 0) % 2;
        const gr = g.createLinearGradient(x, y, odd ? x + cs : x, odd ? y : y + cs);
        gr.addColorStop(0, a); gr.addColorStop(0.5, b); gr.addColorStop(1, a);
        g.fillStyle = gr; g.fillRect(x, y, cs, cs);
      }
      break;
    }
    case "camo": {
      const cols = [shade(main, 0.7), second, shade(second, 0.6), mix(main, "#d8cfa0", 0.4)];
      for (let k = 0; k < 70; k++) {
        g.fillStyle = cols[k % cols.length];
        const x = r() * W, y = r() * H, rx = W * (0.1 + r() * 0.18), ry = H * (0.02 + r() * 0.05);
        g.beginPath(); g.ellipse(x, y, rx, ry, r() * Math.PI, 0, Math.PI * 2); g.fill();
      }
      break;
    }
    case "galaxy": {
      g.fillStyle = shade(main, 0.35); g.fillRect(0, 0, W, H);
      for (let k = 0; k < 6; k++) {
        const x = r() * W, y = r() * H, rad = W * (0.4 + r() * 0.6);
        const gr = g.createRadialGradient(x, y, 0, x, y, rad);
        gr.addColorStop(0, k % 2 ? second + "cc" : mix(main, "#ffffff", 0.2) + "aa"); gr.addColorStop(1, "#00000000");
        g.fillStyle = gr; g.fillRect(0, 0, W, H);
      }
      const stars = (x: Ctx, col: string) => { const rr = rng(seedOf(s) + 4); x.fillStyle = col; for (let k = 0; k < 160; k++) { const sz = rr() < 0.9 ? 1 : 2; x.fillRect(rr() * W, rr() * H, sz, sz); } };
      stars(g, "#ffffff");
      lineGlow((x) => stars(x, "#ffffff"));
      break;
    }
    case "stonewash": {
      for (let k = 0; k < 1400; k++) {
        g.fillStyle = r() < 0.5 ? shade(main, 0.7 + r() * 0.2) : mix(main, "#ffffff", 0.15 + r() * 0.2);
        g.fillRect(r() * W, r() * H, 1 + r() * 3, 1 + r() * 2);
      }
      break;
    }
    case "lines": {
      const draw = (x: Ctx, col: string, wd: number) => {
        x.save(); x.strokeStyle = col; x.lineWidth = wd; x.lineCap = "round";
        // a temper line along the blade plus thin neon tracks
        x.beginPath();
        for (let y = 0; y <= H; y += 4) { const px = W * (0.55 + 0.06 * Math.sin(y / H * 26)); y === 0 ? x.moveTo(px, y) : x.lineTo(px, y); }
        x.stroke();
        for (const off of [0.25, 0.32]) { x.beginPath(); x.moveTo(W * off, H * 0.95); x.lineTo(W * off, H * 0.35); x.lineTo(W * (off + 0.1), H * 0.25); x.lineTo(W * (off + 0.1), H * 0.08); x.stroke(); }
        x.restore();
      };
      draw(g, second, W * 0.03);
      lineGlow((x) => draw(x, L.glow, W * 0.04));
      break;
    }
  }
  // fine brushed grain for every metal finish
  if (s.finish !== "carbon" && s.finish !== "galaxy") for (let i = 0; i < 70; i++) { g.fillStyle = `rgba(255,255,255,${0.02 + r() * 0.04})`; g.fillRect(r() * W, 0, 1, H); }
}

// ---------------- realistic details on the main surface ----------------
/** Which side of the atlas (u across) carries the sharpened edge: right = x near W. */
const EDGE_SIDE: Record<string, "right" | "both"> = { knife: "right", karambit: "right", butterfly: "right", katana: "right", machete: "right", sword: "both", dagger: "both" };
const QUIET = new Set<Finish>(["solid", "fade", "gradient", "damascus", "stonewash"]);

/** Ground bevel along the edge with its grind line, and the katana's hamon (temper line). */
export function paintEdge(g: Ctx, s: ToolSpec, W: number, H: number) {
  const side = EDGE_SIDE[s.model];
  if (!side) return;
  const bevel = (flip: boolean) => {
    const x0 = flip ? W * 0.2 : W * 0.8, x1 = flip ? 0 : W;
    const gr = g.createLinearGradient(x0, 0, x1, 0);
    gr.addColorStop(0, "rgba(255,255,255,0.04)"); gr.addColorStop(0.7, "rgba(255,255,255,0.16)"); gr.addColorStop(1, "rgba(255,255,255,0.34)");
    g.fillStyle = gr; g.fillRect(Math.min(x0, x1), 0, Math.abs(x1 - x0), H);
    g.fillStyle = "rgba(0,0,0,0.28)"; g.fillRect(x0 - (flip ? 1 : 0), 0, 1.5, H); // grind line
  };
  bevel(false);
  if (side === "both") bevel(true);
  if (s.model === "katana" && QUIET.has(s.finish)) {
    // hamon: misty hardened zone between a wavy line and the edge
    g.save();
    g.beginPath(); g.moveTo(W, 0);
    for (let y = 0; y <= H; y += 3) g.lineTo(W * (0.6 + 0.05 * Math.sin((y / H) * 31) + 0.025 * Math.sin((y / H) * 83 + 1)), y);
    g.lineTo(W, H); g.closePath(); g.clip();
    const gr = g.createLinearGradient(W * 0.55, 0, W, 0);
    gr.addColorStop(0, "rgba(255,255,255,0.32)"); gr.addColorStop(0.3, "rgba(255,255,255,0.16)"); gr.addColorStop(1, "rgba(255,255,255,0.1)");
    g.fillStyle = gr; g.fillRect(0, 0, W, H);
    g.restore();
  }
}

/** Engraved ornaments or runes along the middle of the blade/head (runes also into the glow layer). */
export function paintDetail(g: Ctx, s: ToolSpec, L: ToolLook, W: number, H: number, glowG?: Ctx) {
  if (s.detail !== "engraved" && s.detail !== "runes") return;
  const r = rng(seedOf(s) + 77);
  const cx = W * (EDGE_SIDE[s.model] === "right" ? 0.36 : 0.5);
  if (s.detail === "engraved") {
    const vine = (x: Ctx, col: string, dx: number) => {
      x.save(); x.strokeStyle = col; x.lineWidth = 1.4; x.lineCap = "round";
      x.beginPath();
      for (let y = H * 0.82; y >= H * 0.18; y -= 2) { const px = cx + dx + W * 0.08 * Math.sin(y / H * 22); y === H * 0.82 ? x.moveTo(px, y) : x.lineTo(px, y); }
      x.stroke();
      // curls on both sides of the vine
      for (let y = H * 0.78; y > H * 0.2; y -= H * 0.07) {
        const px = cx + dx + W * 0.08 * Math.sin(y / H * 22), dir = Math.cos(y / H * 22) > 0 ? 1 : -1;
        x.beginPath(); x.arc(px + dir * W * 0.06, y, W * 0.045, 0, Math.PI * 1.5 * (0.8 + r() * 0.2)); x.stroke();
      }
      x.restore();
    };
    vine(g, shade(L.main, 0.45), 0);
    vine(g, mix(L.main, "#ffffff", 0.45), 1);
    return;
  }
  const glyphs = (x: Ctx, col: string, wd: number) => {
    const rr = rng(seedOf(s) + 5);
    x.save(); x.strokeStyle = col; x.lineWidth = wd; x.lineCap = "round";
    for (let y = H * 0.8; y > H * 0.15; y -= 15) {
      const h = 10, w = 6;
      x.beginPath(); x.moveTo(cx, y); x.lineTo(cx, y - h);
      const k = Math.floor(rr() * 4);
      if (k === 0) { x.moveTo(cx, y - h); x.lineTo(cx + w, y - h * 0.6); }
      if (k === 1) { x.moveTo(cx - w * 0.7, y - h * 0.3); x.lineTo(cx + w * 0.7, y - h * 0.7); }
      if (k === 2) { x.moveTo(cx, y - h * 0.5); x.lineTo(cx + w, y - h); x.moveTo(cx, y - h * 0.5); x.lineTo(cx + w, y); }
      if (k === 3) { x.moveTo(cx - w * 0.6, y - h); x.lineTo(cx + w * 0.6, y - h * 0.4); x.moveTo(cx + w * 0.6, y - h); x.lineTo(cx - w * 0.6, y - h * 0.4); }
      x.stroke();
    }
    x.restore();
  };
  const glow = L.glowLevel > 0;
  glyphs(g, glow ? L.glow : shade(L.main, 0.42), 1.8);
  if (glow && glowG) glyphs(glowG, L.glow, 2.4);
}

/** Use marks: fine scratches (used) or deep scratches, edge nicks and grime (battle). */
export function paintWear(g: Ctx, s: ToolSpec, W: number, H: number, edgeX: number | null) {
  if (s.wear === "new") return;
  const r = rng(seedOf(s) + 31), battle = s.wear === "battle";
  const n = battle ? 170 : 70;
  for (let i = 0; i < n; i++) {
    const x = r() * W, y = r() * H, len = (battle ? 6 : 3) + r() * (battle ? 26 : 14), a = -0.6 + r() * 1.2;
    g.strokeStyle = r() < 0.6 ? `rgba(255,255,255,${0.1 + r() * (battle ? 0.22 : 0.14)})` : `rgba(0,0,0,${0.1 + r() * 0.2})`;
    g.lineWidth = r() < 0.85 ? 0.7 : 1.3;
    g.beginPath(); g.moveTo(x, y); g.lineTo(x + Math.sin(a) * len, y + Math.cos(a) * len); g.stroke();
  }
  if (battle) {
    // grime toward the base, dark nicks in the edge
    const gr = g.createLinearGradient(0, H, 0, H * 0.45);
    gr.addColorStop(0, "rgba(40,30,20,0.28)"); gr.addColorStop(1, "rgba(40,30,20,0)");
    g.fillStyle = gr; g.fillRect(0, 0, W, H);
    for (let i = 0; i < 26; i++) { g.fillStyle = `rgba(60,40,25,${0.08 + r() * 0.12})`; g.beginPath(); g.ellipse(r() * W, r() * H, 2 + r() * 5, 1 + r() * 3, r() * 3, 0, Math.PI * 2); g.fill(); }
    if (edgeX !== null) for (let i = 0; i < 10; i++) { const y = H * (0.1 + r() * 0.8); g.fillStyle = "rgba(10,10,12,0.75)"; g.beginPath(); g.arc(edgeX, y, 1.5 + r() * 2.5, 0, Math.PI * 2); g.fill(); }
  }
}

/** Hammer marks on forged tool heads (pickaxe, axe, shovel, mace). */
function paintForged(g: Ctx, s: ToolSpec, W: number, H: number) {
  if (s.slot === "blade" || s.slot === "bow" || s.slot === "spear" || !QUIET.has(s.finish)) return;
  const r = rng(seedOf(s) + 13);
  for (let i = 0; i < 90; i++) {
    g.fillStyle = r() < 0.5 ? `rgba(0,0,0,${0.05 + r() * 0.07})` : `rgba(255,255,255,${0.04 + r() * 0.05})`;
    g.beginPath(); g.ellipse(r() * W, r() * H, 3 + r() * 9, 2 + r() * 6, r() * 3, 0, Math.PI * 2); g.fill();
  }
}

function boxPaint(t: Ctx, part: string, col: string, metal: number, pattern: "none" | "wrap" | "rubber" | "wood" | "seams" | "pads" | "carbon" = "none") {
  const [x, y, w, h] = TOOL_ATLAS[part];
  const gr = t.createLinearGradient(x, y, x + w, y);
  const hi = mix(col, "#ffffff", metal > 0.5 ? 0.45 : 0.12), lo = shade(col, metal > 0.5 ? 0.55 : 0.82);
  gr.addColorStop(0, lo); gr.addColorStop(0.3, hi); gr.addColorStop(0.55, col); gr.addColorStop(1, lo);
  t.fillStyle = gr; t.fillRect(x, y, w, h);
  t.save(); t.beginPath(); t.rect(x, y, w, h); t.clip();
  if (pattern === "wrap") { t.strokeStyle = shade(col, 0.55); t.lineWidth = 3; for (let k = -h; k < w + h; k += 8) { t.beginPath(); t.moveTo(x + k, y); t.lineTo(x + k + h * 0.6, y + h); t.stroke(); t.beginPath(); t.moveTo(x + k + h * 0.6, y); t.lineTo(x + k, y + h); t.stroke(); } }
  if (pattern === "rubber") { t.fillStyle = shade(col, 0.7); for (let k = 0; k < w; k += 4) for (let j = 0; j < h; j += 4) if ((k + j) % 8 === 0) t.fillRect(x + k, y + j, 2, 2); }
  if (pattern === "wood") { t.strokeStyle = shade(col, 0.75); t.lineWidth = 1.5; for (let k = 0; k < 10; k++) { t.beginPath(); t.moveTo(x, y + k * 7); t.bezierCurveTo(x + w / 3, y + k * 7 + 4, x + w * 0.6, y + k * 7 - 4, x + w, y + k * 7 + 2); t.stroke(); } }
  if (pattern === "carbon") { for (let k = 0; k < w; k += 6) for (let j = 0; j < h; j += 6) { t.fillStyle = ((k + j) / 6) % 2 ? shade(col, 0.7) : mix(col, "#ffffff", 0.08); t.fillRect(x + k, y + j, 6, 6); } }
  if (pattern === "seams") { t.strokeStyle = mix(col, "#ffffff", 0.25); t.setLineDash([3, 3]); t.lineWidth = 1; for (const k of [0.2, 0.8]) { t.beginPath(); t.moveTo(x + w * k, y); t.lineTo(x + w * k, y + h); t.stroke(); } t.setLineDash([]); }
  if (pattern === "pads") { t.fillStyle = shade(col, 0.75); for (let k = 0; k < w; k += 10) for (let j = 0; j < h; j += 10) { t.beginPath(); t.arc(x + k + 5, y + j + 5, 3, 0, Math.PI * 2); t.fill(); } }
  t.restore();
}

/** One texture for the game (shine baked in) plus the glow layer (black = no glow). */
export function paintToolAtlas(s: ToolSpec, L: ToolLook = toolLookOf(s)) {
  const tex = mkCanvas(256, 256), em = mkCanvas(256, 256);
  const t = tex.getContext("2d")!, e = em.getContext("2d")!;
  e.fillStyle = "#000"; e.fillRect(0, 0, 256, 256);
  // main surface: paint into its own canvas so the finish can be clipped and shaded
  const main = mkCanvas(128, 256), mg = main.getContext("2d")!;
  const glowMain = mkCanvas(128, 256), gg = glowMain.getContext("2d")!;
  gg.fillStyle = "#000"; gg.fillRect(0, 0, 128, 256);
  paintFinish(mg, s, L, 128, 256, gg);
  paintForged(mg, s, 128, 256);
  paintEdge(mg, s, 128, 256);
  paintDetail(mg, s, L, 128, 256, gg);
  // baked shine: bright ridge and darker flats, stronger for polished / mirror
  const k = { matte: 0.25, satin: 0.55, polished: 0.85, mirror: 1.1 }[s.shine];
  if (!(s.slot === "bow" && s.model !== "compound")) {
    const gr = mg.createLinearGradient(0, 0, 128, 0);
    gr.addColorStop(0, `rgba(0,0,0,${0.18 * k})`); gr.addColorStop(0.35, `rgba(255,255,255,${0.26 * k})`); gr.addColorStop(0.5, `rgba(255,255,255,${0.05 * k})`); gr.addColorStop(0.65, `rgba(0,0,0,${0.14 * k})`); gr.addColorStop(0.9, `rgba(255,255,255,${0.3 * k})`);
    mg.fillStyle = gr; mg.fillRect(0, 0, 128, 256);
    if (s.shine === "mirror") for (const y of [60, 150, 210]) { const g2 = mg.createLinearGradient(0, y - 18, 0, y + 18); g2.addColorStop(0, "rgba(255,255,255,0)"); g2.addColorStop(0.5, "rgba(255,255,255,0.28)"); g2.addColorStop(1, "rgba(255,255,255,0)"); mg.fillStyle = g2; mg.fillRect(0, y - 18, 128, 36); }
  }
  paintWear(mg, s, 128, 256, EDGE_SIDE[s.model] ? 126 : null);
  t.drawImage(main, 0, 0);
  // glowing edge
  if (L.glowLevel > 0) {
    const ge = gg.createLinearGradient(128 * 0.78, 0, 128, 0);
    ge.addColorStop(0, "#00000000"); ge.addColorStop(1, L.glow);
    gg.fillStyle = ge; gg.fillRect(128 * 0.78, 0, 128 * 0.22, 256);
    if (s.glow === "strong") { const g2 = gg.createLinearGradient(0, 0, 128 * 0.2, 0); g2.addColorStop(0, L.glow); g2.addColorStop(1, "#00000000"); gg.fillStyle = g2; gg.fillRect(0, 0, 128 * 0.2, 256); }
  }
  e.drawImage(glowMain, 0, 0);
  const handlePattern = ({ rubber: "rubber", wrap: "wrap", wood: "wood", metal: "none", carbon: "carbon", bone: "none" } as const)[s.handle];
  boxPaint(t, "guard", L.accent, 1);
  boxPaint(t, "pommel", L.accent, 1);
  boxPaint(t, "grip", L.handle, L.grip.metal, handlePattern);
  if (s.wear !== "new") { const [x, y, w, h] = TOOL_ATLAS.grip, rr = rng(seedOf(s) + 3); for (let i = 0; i < (s.wear === "battle" ? 60 : 22); i++) { t.fillStyle = `rgba(0,0,0,${0.08 + rr() * 0.14})`; t.fillRect(x + rr() * w, y + rr() * h, 1 + rr() * 3, 1 + rr() * 2); } }
  boxPaint(t, "gem", L.glowLevel > 0 ? L.glow : L.second, 1);
  boxPaint(t, "hand", L.glove, s.hand === "armored" ? 1 : 0, s.hand === "tactical" ? "pads" : "seams");
  boxPaint(t, "cuff", L.cuff, s.hand === "armored" ? 1 : 0, "seams");
  boxPaint(t, "skin", L.skin, 0);
  boxPaint(t, "string", s.slot === "bow" ? "#e8e2d0" : L.accent, 0);
  if (L.glowLevel > 0 && !s.free) { const [x, y, w, h] = TOOL_ATLAS.gem; e.fillStyle = L.glow; e.fillRect(x, y, w, h); }
  if (s.free) { e.fillStyle = "#000"; e.fillRect(0, 0, 256, 128); e.fillRect(0, 128, 128, 128); paintFree(t, e, s); }
  return { texture: tex, glow: em, hasGlow: L.glowLevel > 0 };
}
