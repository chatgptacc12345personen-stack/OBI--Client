// OBI sound designer: every sound is a small recipe (1–4 synth layers + crunch + echo) that OBI turns
// into audio itself. No recorded or downloaded sound files, so every result is your own. The AI only
// writes the recipe; the same recipe always gives the same sound (except the optional pitch jitter).

export const WAVES = ["sine", "triangle", "square", "saw", "noise"] as const;
export const FILTERS = ["none", "lowpass", "highpass", "bandpass"] as const;
export const EVENTS = ["hit", "crit", "swing", "bow", "pickup", "levelup", "click", "hover", "notify", "jump", "land", "break", "place", "kill"] as const;
export type SoundEvent = (typeof EVENTS)[number];

export interface SoundLayer {
  wave: (typeof WAVES)[number];
  freq: number; freqEnd: number; // Hz; noise: filter sweep
  start: number; attack: number; decay: number; // seconds
  volume: number; // 0..1
  filter: (typeof FILTERS)[number]; cutoff: number; resonance: number;
}
export interface SoundSpec { kind: "sound"; v: 1; name: string; event: SoundEvent; layers: SoundLayer[]; drive: number; echo: number; pitchJitter: number }

export const RATE = 44100;
export const MAX_SECONDS = 2;

const clamp = (v: unknown, lo: number, hi: number, d: number) => (typeof v === "number" && Number.isFinite(v) ? Math.min(hi, Math.max(lo, v)) : d);
const one = <T extends readonly string[]>(l: T, v: unknown, d: T[number]) => ((l as readonly unknown[]).includes(v) ? (v as T[number]) : d);

export const layer = (p: Partial<SoundLayer> = {}): SoundLayer => ({ wave: "sine", freq: 440, freqEnd: 440, start: 0, attack: 0.005, decay: 0.2, volume: 0.7, filter: "none", cutoff: 2000, resonance: 1, ...p });

export function normalizeLayer(raw: unknown): SoundLayer {
  const o = (raw && typeof raw === "object" ? raw : {}) as Record<string, unknown>;
  return {
    wave: one(WAVES, o.wave, "sine"),
    freq: clamp(o.freq, 20, 8000, 440), freqEnd: clamp(o.freqEnd ?? o.freq, 20, 8000, 440),
    start: clamp(o.start, 0, 0.5, 0), attack: clamp(o.attack, 0.001, 0.3, 0.005), decay: clamp(o.decay, 0.02, 1.5, 0.2),
    volume: clamp(o.volume, 0, 1, 0.7),
    filter: one(FILTERS, o.filter, "none"), cutoff: clamp(o.cutoff, 40, 12000, 2000), resonance: clamp(o.resonance, 0.1, 20, 1),
  };
}

export function normalizeSound(raw: unknown, base?: SoundSpec): SoundSpec {
  const o = (raw && typeof raw === "object" ? raw : {}) as Record<string, unknown>;
  const b = base ?? PRESETS.hit;
  const layers = Array.isArray(o.layers) && o.layers.length ? o.layers.slice(0, 4).map(normalizeLayer) : b.layers;
  return {
    kind: "sound", v: 1,
    name: typeof o.name === "string" ? o.name.trim().slice(0, 40) : b.name,
    event: one(EVENTS, o.event, b.event),
    layers,
    drive: clamp(o.drive, 0, 1, b.drive), echo: clamp(o.echo, 0, 1, b.echo), pitchJitter: clamp(o.pitchJitter, 0, 0.2, b.pitchJitter),
  };
}

/** Own starting sounds for every event (made here, not taken from anywhere). */
export const PRESETS: Record<string, SoundSpec> = {
  hit: { kind: "sound", v: 1, name: "Punch", event: "hit", drive: 0.25, echo: 0, pitchJitter: 0.06, layers: [layer({ wave: "noise", freq: 1800, freqEnd: 600, decay: 0.09, volume: 0.8, filter: "lowpass", cutoff: 1800 }), layer({ wave: "sine", freq: 150, freqEnd: 60, decay: 0.14, volume: 0.9 })] },
  swing: { kind: "sound", v: 1, name: "Swoosh", event: "swing", drive: 0, echo: 0, pitchJitter: 0.08, layers: [layer({ wave: "noise", freq: 600, freqEnd: 2600, attack: 0.04, decay: 0.2, volume: 0.6, filter: "bandpass", cutoff: 1200, resonance: 3 })] },
  levelup: { kind: "sound", v: 1, name: "Level up", event: "levelup", drive: 0, echo: 0.3, pitchJitter: 0, layers: [layer({ wave: "triangle", freq: 660, freqEnd: 660, decay: 0.18, volume: 0.6 }), layer({ wave: "triangle", freq: 880, freqEnd: 880, start: 0.09, decay: 0.18, volume: 0.6 }), layer({ wave: "sine", freq: 1320, freqEnd: 1320, start: 0.18, decay: 0.35, volume: 0.6 })] },
  click: { kind: "sound", v: 1, name: "Click", event: "click", drive: 0, echo: 0, pitchJitter: 0.02, layers: [layer({ wave: "sine", freq: 2400, freqEnd: 1800, attack: 0.001, decay: 0.03, volume: 0.5 })] },
  notify: { kind: "sound", v: 1, name: "Ping", event: "notify", drive: 0, echo: 0.25, pitchJitter: 0, layers: [layer({ wave: "sine", freq: 1046, freqEnd: 1046, decay: 0.3, volume: 0.6 }), layer({ wave: "sine", freq: 1568, freqEnd: 1568, start: 0.07, decay: 0.4, volume: 0.45 })] },
};

/** Total length in seconds (longest layer + echo tail), capped. */
export function soundLength(s: SoundSpec) {
  const body = Math.max(...s.layers.map((l) => l.start + l.attack + l.decay * 1.2));
  return Math.min(MAX_SECONDS, body + (s.echo > 0 ? 0.25 + s.echo * 0.35 : 0) + 0.02);
}

/** Deterministic noise, so a recipe always sounds the same. */
function noise(seed: number) { let x = seed >>> 0 || 1; return () => { x ^= x << 13; x ^= x >>> 17; x ^= x << 5; return ((x >>> 0) / 4294967296) * 2 - 1; }; }

/** One-pole/biquad filter state (RBJ cookbook), cutoff may move each sample. */
function biquad(type: SoundLayer["filter"], q: number) {
  let x1 = 0, x2 = 0, y1 = 0, y2 = 0;
  return (x: number, f: number) => {
    if (type === "none") return x;
    const w = (2 * Math.PI * Math.min(f, RATE * 0.45)) / RATE, c = Math.cos(w), al = Math.sin(w) / (2 * q);
    let b0, b1, b2;
    if (type === "lowpass") { b0 = (1 - c) / 2; b1 = 1 - c; b2 = (1 - c) / 2; }
    else if (type === "highpass") { b0 = (1 + c) / 2; b1 = -(1 + c); b2 = (1 + c) / 2; }
    else { b0 = al; b1 = 0; b2 = -al; }
    const a0 = 1 + al, a1 = -2 * c, a2 = 1 - al;
    const y = (b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2) / a0;
    x2 = x1; x1 = x; y2 = y1; y1 = y;
    return y;
  };
}

/** Recipe → mono samples (−1..1) at RATE. pitch = extra factor (jitter). */
export function render(s: SoundSpec, pitch = 1): Float32Array {
  const n = Math.round(soundLength(s) * RATE), out = new Float32Array(n);
  s.layers.forEach((l, li) => {
    const rnd = noise(1234 + li * 977);
    const filt = biquad(l.filter, l.resonance);
    const nf = l.wave === "noise" && l.filter === "none" ? biquad("bandpass", 1.2) : null; // noise sweeps through a soft band
    const s0 = Math.round(l.start * RATE), len = Math.round((l.attack + l.decay * 1.2) * RATE);
    let phase = 0;
    for (let i = 0; i < len && s0 + i < n; i++) {
      const t = i / RATE, k = Math.min(1, t / (l.attack + l.decay));
      const f = l.freq * Math.pow(l.freqEnd / l.freq, k) * pitch; // exponential sweep sounds natural
      phase += f / RATE;
      const p = phase - Math.floor(phase);
      let v = l.wave === "sine" ? Math.sin(2 * Math.PI * p) : l.wave === "triangle" ? 1 - 4 * Math.abs(p - 0.5) : l.wave === "square" ? (p < 0.5 ? 1 : -1) * 0.6 : l.wave === "saw" ? (2 * p - 1) * 0.6 : rnd();
      if (nf) v = nf(v, f) * 2.5;
      const cut = l.wave === "noise" && l.filter !== "none" ? l.cutoff * (f / (l.freq * pitch)) : l.cutoff;
      v = filt(v, cut);
      const env = t < l.attack ? t / l.attack : Math.exp((-(t - l.attack) * 5) / l.decay);
      out[s0 + i] += v * env * l.volume;
    }
  });
  if (s.drive > 0) { const g = 1 + s.drive * 8; for (let i = 0; i < n; i++) out[i] = Math.tanh(out[i] * g) / Math.tanh(g); }
  if (s.echo > 0) {
    const d = Math.round(0.11 * RATE), fb = 0.25 + s.echo * 0.4;
    for (let i = d; i < n; i++) out[i] += out[i - d] * fb * 0.6;
  }
  // normalize to a safe, even loudness (no clipping, never ear-piercing)
  let peak = 0;
  for (let i = 0; i < n; i++) peak = Math.max(peak, Math.abs(out[i]));
  if (peak > 0) { const g = 0.8 / peak; for (let i = 0; i < n; i++) out[i] *= g; }
  // short fade-out so the end never clicks
  const fade = Math.min(n, Math.round(0.01 * RATE));
  for (let i = 0; i < fade; i++) out[n - 1 - i] *= i / fade;
  return out;
}

/** 16-bit PCM WAV file. */
export function toWav(samples: Float32Array): Uint8Array<ArrayBuffer> {
  const b = new ArrayBuffer(44 + samples.length * 2), d = new DataView(b);
  const str = (o: number, s: string) => [...s].forEach((c, i) => d.setUint8(o + i, c.charCodeAt(0)));
  str(0, "RIFF"); d.setUint32(4, 36 + samples.length * 2, true); str(8, "WAVE"); str(12, "fmt ");
  d.setUint32(16, 16, true); d.setUint16(20, 1, true); d.setUint16(22, 1, true); d.setUint32(24, RATE, true); d.setUint32(28, RATE * 2, true); d.setUint16(32, 2, true); d.setUint16(34, 16, true);
  str(36, "data"); d.setUint32(40, samples.length * 2, true);
  for (let i = 0; i < samples.length; i++) d.setInt16(44 + i * 2, Math.round(Math.max(-1, Math.min(1, samples[i])) * 32767), true);
  return new Uint8Array(b);
}

/** Keyword reading without the AI ("tiefer", "kürzer", "mit echo", "level up"). */
export function applySoundRequest(cur: SoundSpec, text: string): SoundSpec {
  const t = " " + text.toLowerCase() + " ";
  const has = (...w: string[]) => w.some((x) => t.includes(x));
  let s = cur;
  if (has("level", "aufstieg", "erfolg", "win")) s = { ...PRESETS.levelup, name: cur.name };
  else if (has("klick", "click", "knopf", "button", "ui")) s = { ...PRESETS.click, name: cur.name };
  else if (has("ping", "benachricht", "notify", "nachricht")) s = { ...PRESETS.notify, name: cur.name };
  else if (has("swing", "schwung", "swoosh", "luft", "wusch")) s = { ...PRESETS.swing, name: cur.name };
  else if (has("schlag", "hit", "treffer", "punch", "boxen")) s = { ...PRESETS.hit, name: cur.name };
  const map = (f: (l: SoundLayer) => SoundLayer) => ({ ...s, layers: s.layers.map(f) });
  if (has("tiefer", "dunkler", "bass", "lower", "deeper")) s = map((l) => ({ ...l, freq: Math.max(20, l.freq * 0.7), freqEnd: Math.max(20, l.freqEnd * 0.7) }));
  if (has("höher", "heller", "higher", "brighter")) s = map((l) => ({ ...l, freq: Math.min(8000, l.freq * 1.35), freqEnd: Math.min(8000, l.freqEnd * 1.35) }));
  if (has("kürzer", "knackiger", "shorter", "snappier")) s = map((l) => ({ ...l, decay: Math.max(0.02, l.decay * 0.65) }));
  if (has("länger", "longer")) s = map((l) => ({ ...l, decay: Math.min(1.5, l.decay * 1.5) }));
  if (has("echo", "hall")) s = { ...s, echo: Math.min(1, s.echo + 0.4) };
  if (has("ohne echo", "kein echo", "no echo")) s = { ...s, echo: 0 };
  if (has("crunch", "verzerrt", "dreckig", "distort", "härter")) s = { ...s, drive: Math.min(1, s.drive + 0.35) };
  return normalizeSound(s, cur);
}
