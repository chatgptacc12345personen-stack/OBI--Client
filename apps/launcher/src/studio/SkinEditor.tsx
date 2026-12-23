// Studio / Designs "Skin": pick a base model, then change colors, pattern, emblem and finish by
// chat (local AI or keywords) or buttons. OBI paints a real 64x64 skin; the 3D preview shows it.
// "Im Spiel tragen" puts it on your own player through the OBI Cosmetics mod (only you see it).
import { useEffect, useMemo, useRef, useState } from "react";
import { Box, Brush, Dices, Download, Gamepad2, Layers, Power, RotateCcw, Save, Send, Trash2, Wand2 } from "lucide-react";
import More, { Step } from "./More";
import PixelEditor, { Img } from "./PixelEditor";
import * as api from "../api";
import { COLORS, ColorName } from "./colors";
import { fixTypos } from "./typos";
import SkinPreview3D from "./SkinPreview3D";
import {
  applySkinRequest, Base, baseLabel, COLOR_PARTS, defaultSkin, normalizeSkin, paintSkin, randomSkin, SKIN_BASES, SKIN_PRESETS, SKIN_EMBLEMS,
  SKIN_FINISH, SKIN_HAIR, SKIN_LABEL as L, SKIN_PATTERNS, SKIN_TONES, SkinSpec, skinForAi, skinPng, skinSummary, pixelsToB64, TONE_NAMES,
} from "./skin";
import PictureAttach, { pastePicture, pictureWish, useSeesPictures } from "./PictureAttach";
import { askAi, usePicture } from "./aiTalk";
import { aiErrorText, QuotaLine, useCredits } from "./credits";

type T = (de: string, en: string) => string;
const SWATCH: ColorName[] = ["white", "silver", "gray", "black", "brown", "red", "crimson", "orange", "gold", "yellow", "lime", "green", "emerald", "teal", "cyan", "sky", "blue", "navy", "violet", "purple", "magenta", "pink"];
const EXAMPLES: [string, string][] = [
  ["ritter rot gold", "red gold knight"],
  ["hoodie schwarz mit blitz", "black hoodie with bolt"],
  ["was mit feuer", "something with fire"],
  ["astronaut mit lila streifen", "astronaut with purple stripes"],
  ["blaue haare, hose weiß", "blue hair, white pants"],
];
interface Stored { on: boolean; current: SkinSpec; saved: SkinSpec[] }

function Chips<K extends string>({ list, value, label, onPick }: { list: readonly K[]; value: K; label: (k: K) => string; onPick: (k: K) => void }) {
  return (
    <div className="material-row">
      {list.map((k) => (
        <button key={k} className={value === k ? "chosen" : ""} aria-pressed={value === k} onClick={() => onPick(k)}>{label(k)}</button>
      ))}
    </div>
  );
}

/** Small flat front view of a base model, painted with its default look. */
function BaseThumb({ base, slim, spec }: { base: Base; slim: boolean; spec?: SkinSpec }) {
  const ref = useRef<HTMLCanvasElement>(null);
  useEffect(() => {
    const px = paintSkin(spec ?? { ...defaultSkin(base), arms: slim ? "slim" : "wide" });
    const x = ref.current!.getContext("2d")!;
    const img = new ImageData(new Uint8ClampedArray(px), 64, 64);
    const tmp = document.createElement("canvas");
    tmp.width = tmp.height = 64;
    tmp.getContext("2d")!.putImageData(img, 0, 0);
    x.clearRect(0, 0, 16, 32);
    x.imageSmoothingEnabled = false;
    const a = slim ? 3 : 4;
    // front faces: head, body, arms, legs, then the outer layer on top
    const parts: [number, number, number, number, number, number][] = [
      [8, 8, 8, 8, 4, 0], [20, 20, 8, 12, 4, 8], [44, 20, a, 12, 4 - a, 8], [36, 52, a, 12, 12, 8], [4, 20, 4, 12, 4, 20], [20, 52, 4, 12, 8, 20],
      [40, 8, 8, 8, 4, 0], [20, 36, 8, 12, 4, 8], [44, 36, a, 12, 4 - a, 8], [52, 52, a, 12, 12, 8], [4, 36, 4, 12, 4, 20], [4, 52, 4, 12, 8, 20],
    ];
    for (const [sx, sy, w, h, dx, dy] of parts) x.drawImage(tmp, sx, sy, w, h, dx, dy, w, h);
  }, [base, slim, spec]);
  return <canvas ref={ref} width={16} height={32} className="skin-thumb" aria-hidden="true" />;
}

const PRESET_SPECS = SKIN_PRESETS.map((p) => ({ ...p, spec: normalizeSkin(p.spec) }));

export default function SkinEditor({ t, aiEnabled = true }: { t: T; aiEnabled?: boolean }) {
  const de = t("de", "en") === "de";
  const [s, setS] = useState<SkinSpec>(() => defaultSkin());
  const [history, setHistory] = useState<SkinSpec[]>([]);
  const [saved, setSaved] = useState<SkinSpec[]>([]);
  const [on, setOn] = useState(false);
  const [part, setPart] = useState<(typeof COLOR_PARTS)[number]>("top");
  const [outer, setOuter] = useState(true);
  const [voxels, setVoxels] = useState(() => localStorage.getItem("obi-skin-3d") !== "0");
  const [layerMod, setLayerMod] = useState<"" | "busy" | "on">("");
  useEffect(() => {
    void api.loadConfig().then((cfg) => {
      const p = cfg.profiles.find((x) => x.id === cfg.activeProfile);
      return p && p.loader === "fabric" ? api.modList(p.id, "mod") : [];
    }).then((l) => { if (l.some((m) => m.projectId === "zV5r3pPn" && m.enabled !== false)) setLayerMod("on"); }).catch(() => {});
  }, []);
  const [input, setInput] = useState("");
  const [status, setStatus] = useState("");
  const [busy, setBusy] = useState(false);
  const [ai, setAi] = useState<api.AiStatus | null>(null);
  const pixels = useMemo(() => paintSkin(s), [s]);
  const flat = useRef<HTMLCanvasElement>(null);
  const [pixelEdit, setPixelEdit] = useState(false);
  const toImg = (px: Uint8ClampedArray): Img => {
    const out = new Int32Array(64 * 64);
    for (let i = 0; i < out.length; i++) out[i] = (px[i * 4 + 3] << 24) | (px[i * 4] << 16) | (px[i * 4 + 1] << 8) | px[i * 4 + 2];
    return { w: 64, h: 64, px: out };
  };
  const ownPixels = (im: Img) => {
    const px = new Uint8ClampedArray(64 * 64 * 4);
    im.px.forEach((p, i) => { px[i * 4] = (p >> 16) & 255; px[i * 4 + 1] = (p >> 8) & 255; px[i * 4 + 2] = p & 255; px[i * 4 + 3] = p >>> 24; });
    change({ ...s, pixels: pixelsToB64(px) });
    setPixelEdit(false);
    setStatus(t("Deine Pixel sind drin. Mit „Im Spiel tragen“ trägst du den Skin. Ein neuer Look aus Knöpfen oder Chat ersetzt die Pixel wieder.", "Your pixels are in. With \"Wear in game\" you wear the skin. A new look from the buttons or the chat replaces the pixels again."));
  };

  useEffect(() => {
    api.skinGet().then((raw) => {
      const o = (raw ?? {}) as Partial<Stored>;
      if (o.current) setS(normalizeSkin(o.current));
      if (Array.isArray(o.saved)) setSaved(o.saved.slice(0, 24).map((x) => normalizeSkin(x)));
      setOn(o.on === true);
    }).catch(() => {});
    api.aiStatus().then(setAi).catch(() => setAi(null));
  }, []);
  useEffect(() => {
    const x = flat.current?.getContext("2d");
    if (x) x.putImageData(new ImageData(new Uint8ClampedArray(pixels), 64, 64), 0, 0);
  }, [pixels]);

  const aiReady = api.desktop && aiEnabled && !!ai?.ready;
  const { quota, refresh: refreshQuota } = useCredits();
  const sees = useSeesPictures("skin", aiReady);
  const { pic, remembered } = usePicture();
  const freshPic = sees && !!pic && !remembered;
  const change = (next: SkinSpec) => {
    setHistory((h) => [...h.slice(-30), s]);
    setS(next);
  };
  const set = (f: (d: SkinSpec) => void) => {
    const d = normalizeSkin(JSON.parse(JSON.stringify(s)), s);
    delete d.pixels; // a new look replaces pixels painted by hand
    f(d);
    change(normalizeSkin(d, d));
  };
  const store = async (next: Stored, png: Uint8Array | null) => {
    await api.skinSave(next, png, next.current.arms === "slim");
    setSaved(next.saved);
    setOn(next.on);
  };

  const send = async (raw?: string) => {
    const text = (raw ?? input).trim() || (freshPic ? pictureWish(t) : "");
    if (!text || busy) return;
    setInput("");
    setBusy(true);
    if (!aiReady) {
      setBusy(false);
      setStatus(!api.desktop
        ? t("In der Browser-Vorschau gibt es keine KI. Im OBI-Launcher malt die KI hier deinen Skin.", "There is no AI in the browser preview. In the OBI launcher the AI paints your skin here.")
        : t("Die OBI-KI ist gerade nicht erreichbar, darum habe ich nichts geändert.", "The OBI AI can't be reached right now, so nothing changed."));
      return;
    }
    let r: Record<string, unknown>;
    try {
      r = (await askAi("skin", fixTypos(text), skinForAi(s), sees, () => setStatus(t("Male das Bild, das dauert etwa 15 Sekunden …", "Painting the picture, this takes about 15 seconds …")))).raw;
    } catch (e) {
      setBusy(false);
      refreshQuota();
      setStatus(aiErrorText(e, t, quota));
      return;
    }
    refreshQuota();
    const { pixels: _own, ...now } = s; // a new look from the AI replaces pixels painted by hand
    const next = normalizeSkin(r, now as SkinSpec);
    setBusy(false);
    change(next);
    const reply = typeof r.reply === "string" && r.reply.trim() ? r.reply.trim() + " " : "";
    setStatus(reply + t("Gebaut: ", "Built: ") + skinSummary(next, de) + (next.paint ? t(" Mit eigenen Pixeln der KI.", " With the AI's own pixels.") : ""));
  };

  const wear = async () => {
    setBusy(true);
    try {
      const name = s.name.trim() || baseLabel(s.base, de);
      const cur = { ...s, name };
      const list = [cur, ...saved.filter((x) => x.name !== name)].slice(0, 24);
      await store({ on: true, current: cur, saved: list }, await skinPng(paintSkin(cur)));
      setS(cur);
      setStatus(t("Gespeichert. Ab dem nächsten Spielstart trägst du diesen Skin (Minecraft 1.21.6 bis 26.4). Nur du siehst ihn.", "Saved. You wear this skin from the next game start (Minecraft 1.21.6 to 26.4). Only you see it."));
    } catch (e) {
      setStatus(t("Speichern fehlgeschlagen: ", "Saving failed: ") + String(e).slice(0, 120));
    } finally { setBusy(false); }
  };
  // In game the 3D layer comes from the free mod "3D Skin Layers" (Modrinth, checked by hash) in the active Fabric profile.
  const LAYER_MOD = "zV5r3pPn";
  const installLayers = async () => {
    setLayerMod("busy");
    try {
      const cfg = await api.loadConfig();
      const p = cfg.profiles.find((x) => x.id === cfg.activeProfile) || cfg.profiles[0];
      if (!p || p.loader !== "fabric") {
        setLayerMod("");
        setStatus(t("Für den 3D-Layer im Spiel brauchst du ein Fabric-Profil. Stell dein aktives Profil auf Fabric.", "For the 3D layer in game you need a Fabric profile. Switch your active profile to Fabric."));
        return;
      }
      await api.modInstall(p.id, LAYER_MOD, "mod");
      setLayerMod("on");
      setStatus(t(`3D-Layer ist im Profil „${p.name}“ installiert. Ab dem nächsten Start stehen die Pixel der 2. Schicht im Spiel ab.`, `3D layer installed in profile "${p.name}". From the next start the 2nd-layer pixels stand out in game.`));
    } catch (e) {
      setLayerMod("");
      setStatus(t("3D-Layer konnte nicht installiert werden: ", "Could not install the 3D layer: ") + String(e).slice(0, 140));
    }
  };
  const off = async () => {
    setBusy(true);
    try {
      await store({ on: false, current: s, saved }, null);
      setStatus(t("OBI-Skin aus. Im Spiel siehst du wieder deinen normalen Minecraft-Skin.", "OBI skin off. In game you see your normal Minecraft skin again."));
    } catch (e) {
      setStatus(t("Speichern fehlgeschlagen: ", "Saving failed: ") + String(e).slice(0, 120));
    } finally { setBusy(false); }
  };
  const remove = async (name: string) => {
    const list = saved.filter((x) => x.name !== name);
    try { await store({ on, current: s, saved: list }, on ? await skinPng(pixels) : null); } catch { /* list stays */ }
  };
  const download = async () => {
    const png = await skinPng(pixels);
    const a = document.createElement("a");
    a.href = URL.createObjectURL(new Blob([png.slice().buffer], { type: "image/png" }));
    a.download = (s.name.trim() || "obi-skin").replace(/[^\w\- ]+/g, "") + ".png";
    a.click();
    setTimeout(() => URL.revokeObjectURL(a.href), 2000);
    setStatus(t("PNG gespeichert. Auf minecraft.net kannst du sie offiziell als Skin hochladen, dann sehen sie alle.", "PNG saved. Upload it officially on minecraft.net and everyone sees it."));
  };
  const lab = (k: string) => (L[k] ? L[k][de ? 0 : 1] : k);

  return (
    <div className="design-editor skin-editor">
      <section className="design-chat glass" aria-label={t("Skin gestalten", "Design your skin")}>
        <Step n={1}>{t("Beschreib es oder wähl etwas aus", "Describe it or pick something")}</Step>
        <div className="chat-log">
        <div className="chat-examples">
          {EXAMPLES.slice(0, 3).map(([d, e]) => <button key={d} className="quiet-button" onClick={() => void send(de ? d : e)}><Wand2 size={13} />{de ? d : e}</button>)}
        </div></div>
        {sees && <PictureAttach t={t} disabled={busy} />}
        <form className="chat-input" onSubmit={(e) => { e.preventDefault(); void send(); }}>
          <input value={input} maxLength={200} onPaste={sees ? pastePicture : undefined} onChange={(e) => setInput(e.target.value)} placeholder={t("z. B. „ninja lila mit mond“", "e.g. \"purple ninja with moon\"")} />
          <button className="launch" disabled={busy || (!input.trim() && !freshPic)} aria-label={t("Senden", "Send")}><Send size={15} /></button>
        </form>
        <QuotaLine t={t} />
        {!aiReady && <small className="muted chat-status">{!api.desktop ? t("Browser-Vorschau: ohne KI.", "Browser preview: no AI.") : t("KI aus oder nicht erreichbar.", "AI off or not reachable.")}</small>}

        <div className="visuals-controls">
          <h3>{t("Fertige Looks", "Ready looks")}</h3>
          <div className="skin-bases" role="group" aria-label={t("Fertige Looks", "Ready looks")}>
            {PRESET_SPECS.map(({ id, name, spec }) => (
              <button key={id} className={"skin-base" + (s.name === spec.name && s.base === spec.base ? " chosen" : "")} onClick={() => change(spec)}>
                <BaseThumb base={spec.base} slim={spec.arms === "slim"} spec={spec} />
                <span>{name[de ? 0 : 1]}</span>
              </button>
            ))}
          </div>
          {saved.length > 0 && <>
            <h3>{t("Meine Skins", "My skins")}</h3>
            <div className="skin-saved">
              {saved.map((x) => (
                <div key={x.name} className="saved-row">
                  <button className="quiet-button" onClick={() => change(x)}>{x.name}</button>
                  <button className="quiet-button icon" aria-label={t("Löschen", "Delete") + " " + x.name} onClick={() => void remove(x.name)}><Trash2 size={13} /></button>
                </div>
              ))}
            </div>
          </>}
          <More label={t("Selbst zusammenstellen", "Build it yourself")}>
          <h3>{t("Grundmodell", "Base model")}</h3>
          <div className="skin-bases" role="radiogroup" aria-label={t("Grundmodell", "Base model")}>
            {SKIN_BASES.map((b) => (
              <button key={b} role="radio" aria-checked={s.base === b} className={"skin-base" + (s.base === b ? " chosen" : "")}
                onClick={() => change({ ...defaultSkin(b), name: s.name, arms: s.arms, tone: s.tone })}>
                <BaseThumb base={b} slim={s.arms === "slim"} />
                <span>{baseLabel(b, de)}</span>
              </button>
            ))}
          </div>

          <h3>{t("Körper", "Body")}</h3>
          <Chips list={["wide", "slim"] as const} value={s.arms} label={(k) => (k === "wide" ? t("Breite Arme", "Wide arms") : t("Schmale Arme", "Slim arms"))} onPick={(k) => set((d) => { d.arms = k; })} />
          <div className="color-row" role="group" aria-label={t("Hautton", "Skin tone")}>
            {TONE_NAMES.map((k) => (
              <button key={k} className={"swatch" + (s.tone === k ? " chosen" : "")} style={{ background: SKIN_TONES[k] }} title={lab(k)} aria-label={lab(k)} aria-pressed={s.tone === k} onClick={() => set((d) => { d.tone = k; })} />
            ))}
          </div>
          <Chips list={SKIN_HAIR} value={s.hair} label={(k) => t("Haare: ", "Hair: ") + lab(k)} onPick={(k) => set((d) => { d.hair = k; })} />

          <h3>{t("Farben", "Colors")}</h3>
          <Chips list={COLOR_PARTS} value={part} label={lab} onPick={setPart} />
          <div className="color-row" role="group" aria-label={lab(part)}>
            {SWATCH.map((c) => (
              <button key={c} className={"swatch" + (s.colors[part] === c ? " chosen" : "")} style={{ background: COLORS[c] }} aria-label={c} aria-pressed={s.colors[part] === c} onClick={() => set((d) => { d.colors[part] = c; })} />
            ))}
          </div>

          <h3>{t("Muster", "Pattern")}</h3>
          <Chips list={SKIN_PATTERNS} value={s.pattern} label={lab} onPick={(k) => set((d) => { d.pattern = k; })} />
          <h3>{t("Zeichen auf der Brust", "Chest emblem")}</h3>
          <Chips list={SKIN_EMBLEMS} value={s.emblem} label={lab} onPick={(k) => set((d) => { d.emblem = k; })} />
          <h3>{t("Oberfläche", "Finish")}</h3>
          <Chips list={SKIN_FINISH} value={s.finish} label={lab} onPick={(k) => set((d) => { d.finish = k; })} />
          <p className="area-note">{t("Minecraft-Skins sind Bilder ohne Animation: „Leuchtlinien“ und „Glanz“ sind helle Farbtöne, kein echtes Leuchten.", "Minecraft skins are still images: \"glow lines\" and \"shine\" are bright colors, not real light.")}</p>

          </More>
        </div>
      </section>

      <section className="design-stage glass">
        <div className="preview-top">
          <span><Step n={2}>{t("Ansehen", "Look at it")}</Step></span>
          <span className={on ? "skin-live" : ""}>{on ? t("Im Spiel aktiv", "Active in game") : t("Nicht im Spiel", "Not in game")}</span>
        </div>
        <div className="skin-stage">
          <SkinPreview3D pixels={pixels} slim={s.arms === "slim"} outer={outer} voxels={voxels} label={t("3D-Vorschau deines Skins", "3D preview of your skin")} />
          <figure className="skin-flat">
            <canvas ref={flat} width={64} height={64} aria-label={t("Skin-Datei 64×64", "Skin file 64×64")} />
            <figcaption>64 × 64 PNG</figcaption>
          </figure>
        </div>
        <div className="design-actions use-row">
          <Step n={3} />
          <button className="launch" disabled={busy} onClick={() => void wear()}>{on ? <Save size={15} /> : <Gamepad2 size={15} />}{on ? t("Änderung speichern", "Save changes") : t("Im Spiel nutzen", "Use in game")}</button>
          <button className="quiet-button" disabled={!history.length} onClick={() => { const h = [...history]; const p = h.pop(); if (p) { setS(p); setHistory(h); } }}><RotateCcw size={14} />{t("Zurück", "Undo")}</button>
          <button className="quiet-button" onClick={() => change(randomSkin(s))}><Dices size={14} />{t("Überrasch mich", "Surprise me")}</button>
          {on && <button className="quiet-button" disabled={busy} onClick={() => void off()}><Power size={14} />{t("Im Spiel aus", "Off in game")}</button>}
        </div>
        <label className="skin-name">
          {t("Name", "Name")}
          <input value={s.name} maxLength={24} placeholder={baseLabel(s.base, de)} onChange={(e) => setS({ ...s, name: e.target.value })} />
        </label>
        <p className="design-summary">{skinSummary(s, de)}</p>
        <details className="tool-more stage-more">
          <summary>{t("Mehr: 3D-Layer, selbst pixeln, PNG", "More: 3D layer, paint pixels, PNG")}</summary>
          <div className="design-actions">
          <button className="quiet-button" aria-pressed={outer} onClick={() => setOuter(!outer)}><Layers size={14} />{outer ? t("2. Schicht an", "2nd layer on") : t("2. Schicht aus", "2nd layer off")}</button>
          <button className="quiet-button" aria-pressed={voxels} disabled={!outer} onClick={() => { localStorage.setItem("obi-skin-3d", voxels ? "0" : "1"); setVoxels(!voxels); }}><Box size={14} />{voxels ? t("3D-Layer an", "3D layer on") : t("3D-Layer aus", "3D layer off")}</button>
          <button className="quiet-button" disabled={layerMod !== ""} onClick={() => void installLayers()}><Gamepad2 size={14} />{layerMod === "on" ? t("3D-Layer im Spiel aktiv", "3D layer active in game") : layerMod === "busy" ? t("Installiere …", "Installing …") : t("3D-Layer im Spiel", "3D layer in game")}</button>
          <button className="quiet-button" onClick={() => setPixelEdit(true)}><Brush size={14} />{t("Selbst pixeln", "Paint pixels")}</button>
            <button className="quiet-button" onClick={() => void download()}><Download size={14} />PNG</button>
          </div>
        </details>
        <p className="area-note" role="status">
          {status || t("Nur Optik und nur bei dir: andere Spieler sehen weiter deinen normalen Skin.", "Visual only and only for you: other players keep seeing your normal skin.")}
        </p>
      </section>
      {pixelEdit && <PixelEditor t={t} title={t("Skin selbst pixeln", "Paint your skin")} layers={[{ label: "Skin", img: toImg(pixels), original: toImg(paintSkin({ ...s, pixels: undefined })) }]} onClose={() => setPixelEdit(false)} onSave={(l) => ownPixels(l[0])} />}
    </div>
  );
}
