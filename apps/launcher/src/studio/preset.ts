// Graphics preset (Studio "Client Preset"): vanilla Minecraft video settings. The launcher writes them
// into the profile's options.txt before the game starts (src-tauri/src/preset.rs). Same ranges as the
// vanilla menu, so nothing here can give an advantage.

export interface Preset {
  renderDistance: number; simulationDistance: number; graphics: "fast" | "fancy" | "fabulous"; maxFps: number; vsync: boolean;
  particles: "all" | "decreased" | "minimal"; clouds: "off" | "fast" | "fancy"; entityShadows: boolean; biomeBlend: number; mipmap: number;
  smoothLighting: boolean; entityDistance: number; fov: number; guiScale: number; bobbing: boolean; brightness: number; name: string;
}

export const PRESETS: Record<"fps" | "balanced" | "pretty" | "pvp", Preset> = {
  fps: { name: "Max FPS", renderDistance: 8, simulationDistance: 6, graphics: "fast", maxFps: 260, vsync: false, particles: "minimal", clouds: "off", entityShadows: false, biomeBlend: 0, mipmap: 0, smoothLighting: false, entityDistance: 0.75, fov: 70, guiScale: 0, bobbing: true, brightness: 0.5 },
  balanced: { name: "Ausgewogen", renderDistance: 12, simulationDistance: 8, graphics: "fancy", maxFps: 144, vsync: false, particles: "decreased", clouds: "fast", entityShadows: true, biomeBlend: 2, mipmap: 2, smoothLighting: true, entityDistance: 1, fov: 70, guiScale: 0, bobbing: true, brightness: 0.5 },
  pretty: { name: "Schön", renderDistance: 20, simulationDistance: 10, graphics: "fabulous", maxFps: 144, vsync: true, particles: "all", clouds: "fancy", entityShadows: true, biomeBlend: 5, mipmap: 4, smoothLighting: true, entityDistance: 1.5, fov: 75, guiScale: 0, bobbing: true, brightness: 0.6 },
  pvp: { name: "PvP", renderDistance: 8, simulationDistance: 6, graphics: "fast", maxFps: 260, vsync: false, particles: "decreased", clouds: "off", entityShadows: false, biomeBlend: 0, mipmap: 0, smoothLighting: true, entityDistance: 1, fov: 85, guiScale: 0, bobbing: false, brightness: 0.5 },
};

const clamp = (v: unknown, lo: number, hi: number, d: number, int = true) => {
  if (typeof v !== "number" || !Number.isFinite(v)) return d;
  const x = Math.min(hi, Math.max(lo, v));
  return int ? Math.round(x) : Math.round(x * 100) / 100;
};
const one = <T extends string>(l: readonly T[], v: unknown, d: T) => (l.includes(v as T) ? (v as T) : d);
const bool = (v: unknown, d: boolean) => (typeof v === "boolean" ? v : d);

export function normalizePreset(raw: unknown, b: Preset = PRESETS.balanced): Preset {
  const o = (raw && typeof raw === "object" ? raw : {}) as Record<string, unknown>;
  return {
    name: typeof o.name === "string" ? o.name.trim().slice(0, 40) : b.name,
    renderDistance: clamp(o.renderDistance, 2, 32, b.renderDistance), simulationDistance: clamp(o.simulationDistance, 5, 32, b.simulationDistance),
    graphics: one(["fast", "fancy", "fabulous"], o.graphics, b.graphics), maxFps: clamp(o.maxFps, 10, 260, b.maxFps), vsync: bool(o.vsync, b.vsync),
    particles: one(["all", "decreased", "minimal"], o.particles, b.particles), clouds: one(["off", "fast", "fancy"], o.clouds, b.clouds),
    entityShadows: bool(o.entityShadows, b.entityShadows), biomeBlend: clamp(o.biomeBlend, 0, 7, b.biomeBlend), mipmap: clamp(o.mipmap, 0, 4, b.mipmap),
    smoothLighting: bool(o.smoothLighting, b.smoothLighting), entityDistance: clamp(o.entityDistance, 0.5, 5, b.entityDistance, false),
    fov: clamp(o.fov, 30, 110, b.fov), guiScale: clamp(o.guiScale, 0, 4, b.guiScale), bobbing: bool(o.bobbing, b.bobbing), brightness: clamp(o.brightness, 0, 1, b.brightness, false),
  };
}

/** Rough FPS cost 0 (light) … 100 (heavy), only to show the direction in the preview. */
export function heaviness(p: Preset) {
  const g = { fast: 0, fancy: 12, fabulous: 28 }[p.graphics];
  return Math.round(Math.min(100, (p.renderDistance - 2) * 1.9 + (p.simulationDistance - 5) * 0.6 + g + { all: 6, decreased: 3, minimal: 0 }[p.particles] + { off: 0, fast: 2, fancy: 5 }[p.clouds] + (p.entityShadows ? 3 : 0) + p.biomeBlend + p.mipmap + (p.smoothLighting ? 3 : 0) + (p.entityDistance - 0.5) * 4));
}

/** Keyword reading without the AI. */
export function applyPresetRequest(cur: Preset, text: string): Preset {
  const t = " " + text.toLowerCase() + " ";
  const has = (...w: string[]) => w.some((x) => t.includes(x));
  let p = cur;
  if (has("fps", "schwach", "laptop", "lag", "ruckel", "performance", "leistung")) p = { ...PRESETS.fps, name: cur.name || PRESETS.fps.name };
  else if (has("pvp", "kampf", "bedwars", "skywars")) p = { ...PRESETS.pvp, name: cur.name || PRESETS.pvp.name };
  else if (has("schön", "schoen", "screenshot", "pretty", "beautiful", "hübsch", "grafik max")) p = { ...PRESETS.pretty, name: cur.name || PRESETS.pretty.name };
  else if (has("ausgewogen", "normal", "balanced", "mittel")) p = { ...PRESETS.balanced, name: cur.name || PRESETS.balanced.name };
  const n = t.match(/(\d{1,2})\s*(chunks|chunk|sichtweite|render)/);
  if (n) p = { ...p, renderDistance: +n[1] };
  const f = t.match(/fov\s*(\d{2,3})|(\d{2,3})\s*fov/);
  if (f) p = { ...p, fov: +(f[1] ?? f[2]) };
  if (has("ohne wolken", "keine wolken", "no clouds")) p = { ...p, clouds: "off" };
  if (has("ohne wackeln", "kein bobbing", "ohne bobbing", "no bobbing")) p = { ...p, bobbing: false };
  if (has("vsync an", "mit vsync")) p = { ...p, vsync: true };
  if (has("ohne vsync", "vsync aus")) p = { ...p, vsync: false };
  return normalizePreset(p, cur);
}
