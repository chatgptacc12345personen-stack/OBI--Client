// How each material looks (preview: physically based; game: baked into one texture) and the
// engraving/glow textures painted onto the blade. Painting needs a canvas (browser / launcher only).
import { COLORS, ColorName, mix, shade } from "./colors";
import type { SwordSpec, BladeMaterial, HiltMaterial } from "./swordSpec";

export interface Surface {
  color: string; edge: string; metal: number; rough: number;
  clearcoat?: number; transmission?: number; emissive?: number;
}

const BLADE: Record<BladeMaterial, Surface> = {
  steel: { color: "#c9ced6", edge: "#f1f4f8", metal: 1, rough: 0.2 },
  darksteel: { color: "#3c3f47", edge: "#9097a6", metal: 1, rough: 0.3 },
  gold: { color: "#e8bb4f", edge: "#fff0b4", metal: 1, rough: 0.18 },
  copper: { color: "#c27449", edge: "#f2b48c", metal: 1, rough: 0.28 },
  diamond: { color: "#69e3da", edge: "#e6fffd", metal: 0.15, rough: 0.05, clearcoat: 1, transmission: 0.25 },
  crystal: { color: "#b28cff", edge: "#f4ecff", metal: 0, rough: 0.04, clearcoat: 1, transmission: 0.55 },
  obsidian: { color: "#231a31", edge: "#7558b0", metal: 0.25, rough: 0.07, clearcoat: 1 },
  netherite: { color: "#4d4549", edge: "#9a8e95", metal: 0.85, rough: 0.4 },
  bone: { color: "#e4d9bd", edge: "#fff8e8", metal: 0, rough: 0.62 },
  wood: { color: "#9a6a3c", edge: "#c49a64", metal: 0, rough: 0.72 },
  stone: { color: "#8a8c90", edge: "#b8babd", metal: 0, rough: 0.85 },
  ice: { color: "#bfe6ff", edge: "#ffffff", metal: 0, rough: 0.04, clearcoat: 1, transmission: 0.55 },
  lava: { color: "#2b1813", edge: "#ff8a2a", metal: 0.1, rough: 0.5, emissive: 0.2 },
  energy: { color: "#4fe3e0", edge: "#ffffff", metal: 0, rough: 0.2, emissive: 1 },
};
const HILT: Record<HiltMaterial, Surface> = {
  steel: { color: "#b9bec7", edge: "#e8ebf0", metal: 1, rough: 0.25 },
  darksteel: { color: "#34363d", edge: "#7c8290", metal: 1, rough: 0.32 },
  gold: { color: "#e3b54a", edge: "#fff0b4", metal: 1, rough: 0.2 },
  copper: { color: "#bd7046", edge: "#f2b48c", metal: 1, rough: 0.3 },
  wood: { color: "#7a4f2a", edge: "#a47447", metal: 0, rough: 0.7 },
  bone: { color: "#e4d9bd", edge: "#fff8e8", metal: 0, rough: 0.6 },
  obsidian: { color: "#231a31", edge: "#7558b0", metal: 0.25, rough: 0.08, clearcoat: 1 },
  netherite: { color: "#4d4549", edge: "#9a8e95", metal: 0.85, rough: 0.42 },
  diamond: { color: "#69e3da", edge: "#e6fffd", metal: 0.15, rough: 0.06, clearcoat: 1 },
};
const GRIP: Record<SwordSpec["grip"], Surface> = {
  leather: { color: "#4b2f1e", edge: "#6d4630", metal: 0, rough: 0.78 },
  cord: { color: "#2d2722", edge: "#4a4038", metal: 0, rough: 0.9 },
  wood: { color: "#7a4f2a", edge: "#a47447", metal: 0, rough: 0.7 },
  metal: { color: "#b9bec7", edge: "#e8ebf0", metal: 1, rough: 0.3 },
  bone: { color: "#e4d9bd", edge: "#fff8e8", metal: 0, rough: 0.6 },
};

const c = (n: ColorName | undefined) => (n ? COLORS[n] : undefined);

export interface Look { blade: Surface; guard: Surface; grip: Surface; gem: Surface; glow: string; glowLevel: number; pattern: string }

export function lookOf(s: SwordSpec): Look {
  const bm = BLADE[s.bladeMaterial];
  const tint = c(s.colors.blade);
  const bladeColor = tint ? (bm.metal > 0.5 ? mix(tint, "#ffffff", 0.12) : tint) : bm.color;
  const edge = c(s.colors.edge) ?? (tint ? mix(bladeColor, "#ffffff", 0.5) : bm.edge);
  const hm = s.grip === "metal" ? HILT[s.hiltMaterial] : HILT[s.hiltMaterial];
  const guardColor = c(s.colors.guard) ? mix(c(s.colors.guard)!, "#ffffff", hm.metal > 0.5 ? 0.1 : 0) : hm.color;
  const gm = s.grip === "metal" ? hm : GRIP[s.grip];
  const gripColor = c(s.colors.grip) ? shade(c(s.colors.grip)!, gm.metal > 0.5 ? 1 : 0.8) : gm.color;
  const glow = c(s.colors.glow) ?? (s.bladeMaterial === "lava" ? "#ff7a1a" : s.bladeMaterial === "energy" ? bladeColor : c(s.colors.edge) ?? c(s.colors.gem) ?? (s.bladeMaterial === "ice" ? "#9fe2ff" : "#7fd8ff"));
  const gem = c(s.colors.gem) ?? (s.glow !== "none" ? glow : s.bladeMaterial === "diamond" ? "#4fe3e0" : "#c0283a");
  return {
    blade: { ...bm, color: bladeColor, edge },
    guard: { ...hm, color: guardColor },
    grip: { ...gm, color: gripColor },
    gem: { color: gem, edge: mix(gem, "#ffffff", 0.6), metal: 0, rough: 0.03, clearcoat: 1, emissive: s.glow === "none" ? 0.08 : 0.6 },
    glow,
    glowLevel: s.bladeMaterial === "energy" ? 2.6 : s.glow === "strong" ? 2.2 : s.glow === "soft" ? 1.1 : s.bladeMaterial === "lava" ? 1.4 : 0,
    // what is painted on the blade: AI choice, or the material's own texture
    pattern: s.engraving !== "none" ? s.engraving : s.bladeMaterial === "lava" ? "cracks" : "none",
  };
}

// ---------------- painting ----------------
type Ctx = CanvasRenderingContext2D;
export function canvas(w: number, h: number): HTMLCanvasElement {
  const el = document.createElement("canvas");
  el.width = w; el.height = h;
  return el;
}
function rng(seed: number) {
  let s = seed >>> 0 || 1;
  return () => ((s = (s * 1664525 + 1013904223) >>> 0) / 2 ** 32);
}
const seedOf = (s: SwordSpec) => [...(s.name + s.blade + s.engraving + s.bladeMaterial)].reduce((h, ch) => (h * 31 + ch.charCodeAt(0)) >>> 0, 7);

/** Draws the engraving in uv space: x = across (0..W), y = along the blade, y=H is the base. */
function drawPattern(g: Ctx, s: SwordSpec, pattern: string, W: number, H: number, color: string, glow: boolean) {
  const r = rng(seedOf(s));
  g.save();
  g.strokeStyle = color; g.fillStyle = color; g.lineCap = "round"; g.lineJoin = "round";
  if (glow) { g.shadowColor = color; g.shadowBlur = W * 0.06; }
  const single = ["katana", "sabre", "scimitar", "cleaver", "falchion"].includes(s.blade);
  const cx = single ? W * 0.38 : W * 0.5;
  const Y = (v: number) => H * (1 - v); // v=0 base, 1 tip
  switch (pattern) {
    case "runes": {
      g.lineWidth = W * 0.035;
      for (let v = 0.08; v < 0.72; v += 0.06) {
        const y = Y(v), h = H * 0.022, w = W * 0.07;
        g.beginPath();
        const kind = Math.floor(r() * 5);
        g.moveTo(cx, y - h); g.lineTo(cx, y + h);
        if (kind === 0) { g.moveTo(cx, y - h); g.lineTo(cx + w, y); }
        if (kind === 1) { g.moveTo(cx - w, y - h); g.lineTo(cx + w, y + h); }
        if (kind === 2) { g.moveTo(cx, y); g.lineTo(cx + w, y - h); g.moveTo(cx, y); g.lineTo(cx - w, y - h); }
        if (kind === 3) { g.moveTo(cx - w, y); g.lineTo(cx + w, y); }
        if (kind === 4) { g.moveTo(cx, y - h * 0.3); g.lineTo(cx + w, y + h * 0.4); g.lineTo(cx, y + h); }
        g.stroke();
      }
      break;
    }
    case "flames": {
      for (let k = 0; k < 3; k++) {
        g.globalAlpha = 0.45 + k * 0.25;
        g.beginPath();
        g.moveTo(0, H);
        const n = 7;
        for (let i = 0; i <= n; i++) {
          const x = (i / n) * W, top = 0.14 + 0.2 * r() + (i % 2 ? 0.08 : 0.22) - k * 0.05;
          g.quadraticCurveTo(x - W / n / 2, Y(top * 0.55), x, Y(top));
        }
        g.lineTo(W, H); g.closePath(); g.fill();
      }
      g.globalAlpha = 1;
      break;
    }
    case "stripes": {
      g.lineWidth = W * 0.09;
      for (let v = -0.2; v < 0.9; v += 0.07) { g.beginPath(); g.moveTo(0, Y(v)); g.lineTo(W, Y(v + 0.05)); g.stroke(); }
      break;
    }
    case "damascus": {
      g.globalAlpha = glow ? 0.9 : 0.35;
      g.lineWidth = Math.max(1, W * 0.012);
      for (let k = 0; k < 46; k++) {
        g.beginPath();
        for (let x = 0; x <= W; x += 2) {
          const v = k / 46 + 0.012 * Math.sin(x / W * 9 + k) + 0.008 * Math.sin(x / W * 23 + k * 2.3);
          x === 0 ? g.moveTo(x, Y(v)) : g.lineTo(x, Y(v));
        }
        g.stroke();
      }
      g.globalAlpha = 1;
      break;
    }
    case "cracks": {
      g.lineWidth = W * 0.022;
      for (let k = 0; k < 9; k++) {
        let x = W * (0.2 + 0.6 * r()), v = r() * 0.6;
        g.beginPath(); g.moveTo(x, Y(v));
        for (let i = 0; i < 9; i++) { x += (r() - 0.5) * W * 0.22; v += 0.015 + r() * 0.03; g.lineTo(Math.max(2, Math.min(W - 2, x)), Y(v)); }
        g.stroke();
      }
      break;
    }
    case "circuit": {
      g.lineWidth = W * 0.022;
      for (let k = 0; k < 8; k++) {
        let x = W * (0.25 + 0.5 * r()), v = 0.04 + r() * 0.15;
        g.beginPath(); g.moveTo(x, Y(v));
        for (let i = 0; i < 5; i++) {
          v += 0.05 + r() * 0.08; g.lineTo(x, Y(v));
          x = Math.max(W * 0.2, Math.min(W * 0.8, x + (r() < 0.5 ? -1 : 1) * W * 0.12)); g.lineTo(x, Y(v + 0.02)); v += 0.02;
        }
        g.stroke();
        g.beginPath(); g.arc(x, Y(v), W * 0.035, 0, Math.PI * 2); g.fill();
      }
      break;
    }
    case "frost": {
      g.lineWidth = W * 0.016;
      const branch = (x: number, v: number, a: number, l: number, d: number) => {
        if (d > 3 || l < 0.008) return;
        const x2 = x + Math.cos(a) * l * W * 3, v2 = v + Math.sin(a) * l;
        g.beginPath(); g.moveTo(x, Y(v)); g.lineTo(x2, Y(v2)); g.stroke();
        branch(x2, v2, a + 0.6, l * 0.6, d + 1); branch(x2, v2, a - 0.6, l * 0.6, d + 1); branch(x2, v2, a, l * 0.7, d + 1);
      };
      for (let k = 0; k < 7; k++) branch(r() < 0.5 ? 2 : W - 2, 0.05 + r() * 0.7, r() < 0.5 ? 0.4 : Math.PI - 0.4, 0.05, 0);
      break;
    }
    case "waves": {
      g.lineWidth = W * 0.03;
      for (const off of [-0.18, 0, 0.18]) {
        g.beginPath();
        for (let v = 0.03; v <= 0.8; v += 0.01) {
          const x = cx + off * W + Math.sin(v * 40) * W * 0.06;
          v === 0.03 ? g.moveTo(x, Y(v)) : g.lineTo(x, Y(v));
        }
        g.stroke();
      }
      break;
    }
  }
  g.restore();
}

/** Blade textures: albedo (with edge bands and engraving) and glow (black = no glow). */
export function paintBlade(s: SwordSpec, look: Look, W = 128, H = 512) {
  const albedo = canvas(W, H), glowC = canvas(W, H);
  const a = albedo.getContext("2d")!, gl = glowC.getContext("2d")!;
  const b = look.blade;
  const single = ["katana", "sabre", "scimitar", "cleaver", "falchion"].includes(s.blade);
  // base + subtle material texture
  a.fillStyle = b.color; a.fillRect(0, 0, W, H);
  const r = rng(seedOf(s) + 3);
  if (s.bladeMaterial === "wood") for (let i = 0; i < 40; i++) { a.strokeStyle = shade(b.color, 0.8 + r() * 0.3); a.lineWidth = 1 + r() * 2; a.beginPath(); const x = r() * W; a.moveTo(x, 0); a.bezierCurveTo(x + 6, H / 3, x - 6, H * 0.6, x + 3, H); a.stroke(); }
  else if (s.bladeMaterial === "stone") for (let i = 0; i < 900; i++) { a.fillStyle = shade(b.color, 0.75 + r() * 0.5); a.fillRect(r() * W, r() * H, 2, 2); }
  else if (b.metal > 0.5) for (let i = 0; i < 60; i++) { a.fillStyle = `rgba(255,255,255,${0.02 + r() * 0.05})`; a.fillRect(r() * W, 0, 1, H); }
  // polished edge bands
  const band = (x0: number, x1: number) => { const gr = a.createLinearGradient(x0, 0, x1, 0); gr.addColorStop(0, b.color + "00"); gr.addColorStop(1, look.blade.edge); a.fillStyle = gr; a.fillRect(Math.min(x0, x1), 0, Math.abs(x1 - x0), H); };
  band(W * 0.72, W);
  if (!single) band(W * 0.28, 0);
  // engraving: glowing if the design glows, else etched darker
  if (look.pattern !== "none") {
    const etched = look.glowLevel > 0 ? mix(look.glow, "#ffffff", 0.25) : shade(b.color, b.metal > 0.5 ? 0.55 : 0.7);
    drawPattern(a, s, look.pattern, W, H, etched, false);
  }
  // glow map
  gl.fillStyle = "#000"; gl.fillRect(0, 0, W, H);
  if (s.bladeMaterial === "energy") {
    const gr = gl.createLinearGradient(0, 0, W, 0);
    gr.addColorStop(0, look.glow); gr.addColorStop(0.5, mix(look.glow, "#ffffff", 0.7)); gr.addColorStop(1, look.glow);
    gl.fillStyle = gr; gl.fillRect(0, 0, W, H);
  } else if (look.glowLevel > 0) {
    if (look.pattern !== "none") drawPattern(gl, s, look.pattern, W, H, look.glow, true);
    if (s.glow === "strong") {
      const e = (x0: number, x1: number) => { const gr = gl.createLinearGradient(x0, 0, x1, 0); gr.addColorStop(0, "#00000000"); gr.addColorStop(1, look.glow); gl.fillStyle = gr; gl.fillRect(Math.min(x0, x1), 0, Math.abs(x1 - x0), H); };
      e(W * 0.8, W); if (!single) e(W * 0.2, 0);
    }
  }
  return { albedo, glow: glowC };
}

// ---------------- game atlas ----------------
/** Layout of the 256×256 game texture. Each part's own uv (0..1) is squeezed into its box. */
export const ATLAS: Record<string, [number, number, number, number]> = {
  blade: [0, 0, 128, 256], guard: [128, 0, 64, 64], pommel: [192, 0, 64, 64], grip: [128, 64, 64, 64], gem: [192, 64, 64, 64],
};
export function atlasUv(part: string, u: number, v: number): [number, number] {
  const [x, y, w, h] = ATLAS[part] ?? ATLAS.guard;
  const uu = Math.min(0.98, Math.max(0.02, u)), vv = Math.min(0.98, Math.max(0.02, v));
  return [(x + uu * w) / 256, (y + (1 - vv) * h) / 256];
}

/** One texture for the game, with metal shading baked in (the game has no reflections), plus glow. */
export function paintAtlas(s: SwordSpec, look: Look) {
  const { albedo, glow } = paintBlade(s, look, 128, 256);
  const tex = canvas(256, 256), em = canvas(256, 256);
  const t = tex.getContext("2d")!, e = em.getContext("2d")!;
  t.drawImage(albedo, 0, 0);
  // fake reflection: brighter ridge, darker flats for metals
  if (look.blade.metal > 0.5 || look.blade.clearcoat) {
    const gr = t.createLinearGradient(0, 0, 128, 0);
    gr.addColorStop(0, "rgba(0,0,0,0.18)"); gr.addColorStop(0.35, "rgba(255,255,255,0.22)"); gr.addColorStop(0.5, "rgba(255,255,255,0.05)"); gr.addColorStop(0.65, "rgba(0,0,0,0.12)"); gr.addColorStop(1, "rgba(255,255,255,0.18)");
    t.fillStyle = gr; t.fillRect(0, 0, 128, 256);
  }
  const box = (part: string, col: string, metal: number, stripes = 0) => {
    const [x, y, w, h] = ATLAS[part];
    const gr = t.createLinearGradient(x, y, x + w, y);
    const hi = mix(col, "#ffffff", metal > 0.5 ? 0.45 : 0.15), lo = shade(col, metal > 0.5 ? 0.55 : 0.8);
    gr.addColorStop(0, lo); gr.addColorStop(0.3, hi); gr.addColorStop(0.55, col); gr.addColorStop(1, lo);
    t.fillStyle = gr; t.fillRect(x, y, w, h);
    if (stripes) { t.strokeStyle = shade(col, 0.6); t.lineWidth = 3; for (let k = -h; k < w + h; k += stripes) { t.beginPath(); t.moveTo(x + k, y); t.lineTo(x + k + h * 0.6, y + h); t.stroke(); } }
  };
  box("guard", look.guard.color, look.guard.metal);
  box("pommel", look.guard.color, look.guard.metal);
  box("grip", look.grip.color, look.grip.metal, s.grip === "leather" || s.grip === "cord" ? 8 : 0);
  box("gem", look.gem.color, 1);
  e.fillStyle = "#000"; e.fillRect(0, 0, 256, 256);
  e.drawImage(glow, 0, 0);
  if (s.glow !== "none") { const [x, y, w, h] = ATLAS.gem; e.fillStyle = look.gem.color; e.fillRect(x, y, w, h); }
  return { texture: tex, glow: em, hasGlow: look.glowLevel > 0 || s.glow !== "none" };
}
