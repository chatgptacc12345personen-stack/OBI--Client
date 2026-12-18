// Studio AI editor: chat on the left, rotatable 3D preview on the right.
// The local model writes a design plan, OBI code builds a smooth 3D model from it. Users can also
// import a real 3D model file (.glb/.obj/…). Without the AI, keyword reading still works.
import { useEffect, useRef, useState } from "react";
import { Check, Plus, Send, Trash2, Undo2, Gamepad2, Wand2, Upload, RotateCw, FlipVertical2, Sparkles, Eye, Rotate3d, ImagePlus, X, Play } from "lucide-react";
import * as api from "../api";
import { aiErrorNote, aiErrorText, PremiumLock, QuotaLine, usePremium } from "./premium";
import Preview3D, { CustomModel, PlayAnim, SKY_TIMES, SkyTime } from "./Preview3D";
import { fixTypos, forAi, fresh, Kind, merge, newId, normalizeAny, Spec, summary } from "./design";
import { Item, ITEMS, ITEM_LABEL, normalizeSword, withItem } from "./swordSpec";
import { normalizeSky, SKY_PRESETS, skyForGame, skyPalette, SkyFigure, SkySpec } from "./sky";
import { Pixels, PHOTO_ACCEPT, photoGridText, photoToSky, readPhoto, toBase64 } from "./skyPhoto";
import { exportCustom, exportSword, MAX_TRIANGLES } from "./swordExport";
import { IMPORT_ACCEPT, importModel, ImportError, rotate } from "./modelImport";
import { exportTool } from "./toolExport";
import { SLOT_ITEMS, SLOT_LABEL, SLOTS, Slot, ToolSpec, withModel } from "./toolSpec";
import { SlotRow, TargetRow, ToolPanel } from "./ToolControls";
import { setPreviewSkin } from "./toolPreview";
import { normalizeSkin, paintSkin } from "./skin";

import PictureAttach, { pastePicture, pictureWish, useSeesPictures } from "./PictureAttach";
import { askAi, usePicture } from "./aiTalk";
import SkyPatterns from "./SkyPatterns";
import { Attached, cutFigure, cutOf, figureSky, scale } from "./picture";

type Msg = { from: "you" | "onyx"; text: string; note?: string; image?: string };
type T = (de: string, en: string) => string;

// Short, sloppy prompts on purpose: the AI is trained to make something good out of them.
const EXAMPLES: Record<Kind, [string, string][]> = {
  tool: [
    ["karambit fade lila zu blau", "karambit fade purple to blue"],
    ["butterfly regenbogen", "butterfly rainbow"],
    ["katana schwarz mit roten neon linien", "black katana with red neon lines"],
    ["spitzhacke galaxy leuchtend", "glowing galaxy pickaxe"],
    ["banane als schwert", "banana as a sword"],
  ],
  sword: [
    ["was cooles mit feuer", "something cool with fire"],
    ["eis schwert", "ice sword"],
    ["wie ein samurai", "like a samurai"],
    ["böses dunkles ding", "evil dark thing"],
  ],
  sky: [
    ["himmel nur gelb", "only yellow sky"],
    ["blaues energienetz", "blue energy net"],
    ["ein drache am himmel", "a dragon in the sky"],
    ["chill abends", "chill evening"],
    ["überrasch mich", "surprise me"],
  ],
};

const isCustom = (x: unknown): x is CustomModel => {
  const m = x as CustomModel;
  return !!m && Array.isArray(m.pos) && Array.isArray(m.idx) && Array.isArray(m.uv) && Array.isArray(m.nrm) && typeof m.texture === "string";
};

export default function DesignEditor({ t, kind, ai, aiEnabled }: { t: T; kind: Kind; ai: api.AiStatus | null; aiEnabled: boolean }) {
  const de = t("de", "en") === "de";
  const [spec, setSpec] = useState<Spec>(() => fresh(kind));
  const [custom, setCustom] = useState<CustomModel | null>(null);
  const [history, setHistory] = useState<{ spec: Spec; custom: CustomModel | null }[]>([]);
  const [id, setId] = useState<string | null>(null);
  const [msgs, setMsgs] = useState<Msg[]>([]);
  const [input, setInput] = useState("");
  const [busy, setBusy] = useState(false);
  const [saved, setSaved] = useState<api.StoredDesign[]>([]);
  const [active, setActive] = useState<api.ActiveDesigns>({ swords: {}, sky: null, tools: {} });
  // the Minecraft arm in the tool preview wears your OBI skin (if one is saved)
  const [skinVer, setSkinVer] = useState(0);
  useEffect(() => {
    api.skinGet().then((raw) => {
      const o = raw as { on?: boolean; current?: unknown } | null;
      if (!o?.on || !o.current) return;
      const s = normalizeSkin(o.current);
      setPreviewSkin(paintSkin(s), s.arms === "slim");
      setSkinVer((v) => v + 1);
    }).catch(() => {});
  }, []);
  const [view, setView] = useState<"free" | "hand">("hand");
  const [pull, setPull] = useState(0);
  const [play, setPlay] = useState<PlayAnim | null>(null);
  const [slow, setSlow] = useState(false);
  const playAnim = (what: PlayAnim["what"]) => { setView("hand"); setTimeout(() => setPlay((p) => ({ what, slow, n: (p?.n ?? 0) + 1 })), 60); };
  const [targets, setTargets] = useState<string[]>(SLOT_ITEMS.blade.slice());
  const [status, setStatus] = useState("");
  const log = useRef<HTMLDivElement>(null);
  const file = useRef<HTMLInputElement>(null);
  const photoFile = useRef<HTMLInputElement>(null);
  const [skyTime, setSkyTime] = useState<SkyTime>("noon");
  const [photoSrc, setPhotoSrc] = useState<{ px: Pixels; name: string } | null>(null);

  const aiReady = api.desktop && aiEnabled && !!ai?.ready;
  const { premium, quota, refresh: refreshQuota } = usePremium();
  const sees = useSeesPictures(kind, aiReady);
  const { pic, remembered } = usePicture();
  const [painting, setPainting] = useState(false);
  const [motion, setMotion] = useState(0);
  const freshPic = sees && !!pic && !remembered;
  const reload = () => {
    api.designList().then((l) => setSaved(l.filter((d) => d.kind === kind).sort((a, b) => b.updated - a.updated))).catch(() => {});
    api.designActive().then(setActive).catch(() => {});
  };
  useEffect(() => {
    setSpec(fresh(kind));
    setCustom(null);
    setPhotoSrc(null);
    setHistory([]);
    setId(null);
    setStatus("");
    setMsgs([{
      from: "onyx",
      text: kind === "tool"
        ? t("Wähl oben das Werkzeug und darunter das Grundmodell, oder sag einfach, was du willst: „Karambit fade lila zu blau“, „Axt mit Holzgriff, matt“. Die Fake-Hand hält es so, wie du es im Spiel siehst.", "Pick the tool on top and the base model below it, or just say what you want: \"karambit fade purple to blue\", \"axe with wooden handle, matte\". The fake hand holds it the way you'll see it in game.")
        : kind === "sword"
        ? t("Sag mir einfach grob, was du willst, auch nur zwei Wörter reichen. Ich baue ein echtes 3D-Schwert daraus. Danach kannst du Stück für Stück ändern, oder oben ein eigenes 3D-Modell laden.", "Just tell me roughly what you want, two words are enough. I'll build a real 3D sword. Then change it step by step, or load your own 3D model above.")
        : t("Sag mir grob, wie dein Himmel aussehen soll, zum Beispiel „chill abends“ oder „nur gelb“.", "Tell me roughly how your sky should look, e.g. \"chill evening\" or \"only yellow\"."),
    }]);
    reload();
  }, [kind]);
  useEffect(() => { log.current?.scrollTo({ top: log.current.scrollHeight }); }, [msgs]);

  const change = (s: Spec, c: CustomModel | null = custom) => {
    setHistory((h) => [...h.slice(-30), { spec, custom }]);
    if (s.kind === "tool" && spec.kind === "tool" && s.slot !== spec.slot) { setTargets(SLOT_ITEMS[s.slot].slice()); setPull(0); }
    setSpec(s);
    setCustom(c);
  };
  const say = (text: string, note?: string, image?: string) => setMsgs((m) => [...m, { from: "onyx", text, note, image }]);

  const send = async (raw?: string) => {
    const text = (raw ?? input).trim() || (freshPic ? pictureWish(t) : "");
    if (!text || busy) return;
    setInput("");
    setMsgs((m) => [...m, { from: "you", text, image: freshPic ? pic?.url : undefined }]);
    setBusy(true);
    if (!aiReady) {
      setBusy(false);
      say(!api.desktop
        ? t("In der Browser-Vorschau gibt es keine KI. Im OBI-Launcher baut die KI hier dein Design.", "There is no AI in the browser preview. In the OBI launcher the AI builds your design here.")
        : t("Die OBI-KI ist gerade nicht erreichbar, darum habe ich nichts geändert. Prüf deine Internetverbindung oder versuch es gleich nochmal.", "The OBI AI can't be reached right now, so nothing changed. Check your connection or try again in a moment."),
        ai?.error || undefined);
      return;
    }
    let a: Awaited<ReturnType<typeof askAi>>;
    try {
      a = await askAi(kind, fixTypos(text), forAi(spec), sees, () => setPainting(true));
    } catch (e) {
      setBusy(false);
      setPainting(false);
      refreshQuota();
      say(aiErrorText(e, t, quota), aiErrorNote(e));
      return;
    }
    refreshQuota();
    setPainting(false);
    const aiRaw = a.raw;
    const next = spec.kind === "sky" ? pictureSky(spec, aiRaw, a.pic, !!a.painted) : merge(spec, aiRaw, text).spec;
    setBusy(false);
    if (custom) setCustom(null);
    change(next, null);
    // bright skies show northern lights, milky way and nebulae only at night (like in the game)
    if (next.kind === "sky" && (next.aurora !== "none" || next.milkyway || next.nebula) && !skyPalette(next).dark) setSkyTime("night");
    const reply = typeof aiRaw?.reply === "string" && aiRaw.reply.trim() ? aiRaw.reply.trim() : t("Gebaut: ", "Built: ") + summary(next, de);
    const looked = typeof aiRaw?.looked === "string" ? t(`Im Web nachgeschlagen: „${aiRaw.looked}“. `, `Looked up on the web: "${aiRaw.looked}". `) : "";
    say(reply, looked + summary(next, de), a.painted?.url);
  };

  /**
   * The AI's sky: the figure from the picture into it, the picture as panorama, only its colours, everything
   * as it is (keep) or without figure and panorama (none). A changed picture takes the place of the old one.
   */
  const pictureSky = (now: SkySpec, raw: Record<string, unknown>, image: Attached | undefined, painted: boolean): SkySpec => {
    const cut = cutOf(raw.cut), base = normalizeSky(raw, now);
    const use = raw.use === "keep" && painted ? (now.figure ? "figure" : now.photo ? "panorama" : "keep") : raw.use;
    if (use === "none") return normalizeSky({ ...base, photo: null, figure: null }, base);
    if (use === "keep" && base.figure) return normalizeSky({ ...base, figure: { ...base.figure, size: raw.size, copies: raw.copies } }, base);
    if (use === "keep" || !image) return base;
    if (use === "figure" && cut) {
      const f = figureSky(cutFigure(image.pic, cut));
      return normalizeSky({ ...base, photo: null, figure: { name: image.name, w: f.width, h: f.height, rgba: toBase64(new Uint8Array(f.data.buffer)), size: raw.size, copies: raw.copies } }, base);
    }
    if (use === "panorama") {
      const w = Math.min(320, image.pic.width), px = scale(image.pic, w, Math.max(2, Math.round((image.pic.height * w) / image.pic.width)));
      setPhotoSrc({ px, name: image.name });
      const { tint: _t, horizon: _h, ...rest } = base;
      return { ...rest, photo: photoToSky(px, image.name), clouds: false };
    }
    return normalizeSky({ ...base, photo: null }, base);
  };
  const setFigure = (f: Partial<SkyFigure> | null) => {
    if (spec.kind !== "sky" || !spec.figure) return;
    if (!f) { const { figure: _, ...rest } = spec; change(rest as SkySpec); }
    else setSpec({ ...spec, figure: { ...spec.figure, ...f } });
  };

  /** The old way: the photo pixels themselves as a panorama around you. */
  const photoPanorama = (px: Pixels, name: string, base: SkySpec) => {
    const photo = photoToSky(px, name);
    const { tint: _t, horizon: _h, ...rest } = base;
    change({ ...rest, photo, clouds: false, name: base.name || name });
    const ground = Math.round(photo.horizon * 100);
    say(t(`Foto „${name}“ direkt als Panorama. ${ground ? `Unten ${ground} % des Fotos habe ich als Boden erkannt und weggelassen.` : "Das ganze Foto ist Himmel."} Mit dem Regler unter der Vorschau kannst du die Grenze verschieben.`,
      `Photo "${name}" used directly as a panorama. ${ground ? `I took the bottom ${ground}% as ground and left it out.` : "The whole photo is sky."} Move the border with the slider below the preview.`),
      t("Lokal berechnet, das Foto verlässt deinen PC nicht.", "Computed locally, the photo never leaves your PC."));
  };

  const onPhoto = async (f: File | undefined) => {
    if (!f || busy || spec.kind !== "sky") return;
    setBusy(true);
    try {
      const px = await readPhoto(f);
      const name = f.name.replace(/\.[^.]+$/, "").slice(0, 40);
      setPhotoSrc({ px, name });
      const { photo: _p, ...base } = spec;
      if (!aiReady) {
        photoPanorama(px, name, base as SkySpec);
        return;
      }
      // the AI rebuilds the photo as a real OBI sky (gradient, northern lights, stars …). It only gets a
      // small grid of average colors, never the photo itself.
      setMsgs((m) => [...m, { from: "you", text: t(`Foto „${name}“ nachbauen`, `Rebuild photo "${name}"`) }]);
      try {
        const raw = await api.aiDesign("sky", photoGridText(px), forAi(base as SkySpec));
        const next = normalizeSky({ ...(raw as object), photo: null }, { ...(base as SkySpec), name: (base as SkySpec).name || name });
        change(next);
        if (next.aurora !== "none" || next.milkyway || next.nebula || skyPalette(next).dark) setSkyTime("night");
        say(t("Von der KI nachgebaut: ", "Rebuilt by the AI: ") + summary(next, de),
          t("Die KI hat nur ein Raster aus 72 Durchschnittsfarben gesehen, nicht dein Foto. Gefällt es nicht? „Foto als Panorama“ nutzt die echten Pixel.", "The AI only saw a grid of 72 average colors, not your photo. Don't like it? \"Photo as panorama\" uses the real pixels."));
      } catch (e) {
        photoPanorama(px, name, base as SkySpec);
        say(t("Die KI war gerade nicht erreichbar, deshalb das Foto direkt als Panorama.", "The AI wasn't reachable, so the photo is used directly as a panorama."), String(e).slice(0, 80));
      }
    } catch (e) {
      const why = e instanceof Error ? e.message : "";
      say(why === "size" ? t("Das Foto ist zu groß (max. 40 MB).", "Photo too large (max 40 MB).") : t("Dieses Bild konnte ich nicht lesen. Geht: JPG, PNG, WebP.", "Couldn't read that image. Works: JPG, PNG, WebP."));
    } finally {
      setBusy(false);
      if (photoFile.current) photoFile.current.value = "";
    }
  };
  const setPhotoHorizon = (h: number) => {
    if (spec.kind !== "sky" || !photoSrc) return;
    setSpec({ ...spec, photo: photoToSky(photoSrc.px, photoSrc.name, h) });
  };
  const dropPhoto = () => { if (spec.kind === "sky") { const { photo: _, ...rest } = spec; change({ ...rest, clouds: true } as SkySpec); setPhotoSrc(null); } };

  const onFile = async (f: File | undefined) => {
    if (!f || busy) return;
    setBusy(true);
    try {
      const m = await importModel(f);
      change(spec, m);
      if (!spec.name) setSpec((s) => ({ ...s, name: m.name }));
      say(t(`Modell „${m.name}“ geladen (${Math.round(m.idx.length / 3).toLocaleString("de-DE")} Dreiecke). Wenn es schief liegt: unten mit den Dreh-Knöpfen ausrichten, die Spitze soll nach oben rechts zeigen.`, `Loaded "${m.name}" (${Math.round(m.idx.length / 3)} triangles). If it's tilted, use the turn buttons below; the tip should point up-right.`));
    } catch (e) {
      const why = e instanceof ImportError ? e.message : "";
      say(why.startsWith("triangles")
        ? t(`Das Modell ist zu detailliert (${why.split(":")[1]} Dreiecke, höchstens ${MAX_TRIANGLES.toLocaleString("de-DE")}). Nimm eine „low poly“-Version, sonst kostet es FPS.`, `Too detailed (${why.split(":")[1]} triangles, max ${MAX_TRIANGLES}). Use a "low poly" version, otherwise it costs FPS.`)
        : why === "format" ? t("Diese Datei kenne ich nicht. Geht: .glb, .gltf, .obj, .fbx, .stl (am besten .glb).", "Unknown file. Supported: .glb, .gltf, .obj, .fbx, .stl (best: .glb).")
        : why === "size" ? t("Die Datei ist zu groß (max. 60 MB).", "File too large (max 60 MB).")
        : t("Die Datei konnte nicht gelesen werden. Am besten klappt .glb mit eingebauten Texturen.", "Couldn't read that file. Works best: .glb with embedded textures.") + (why ? "" : ` (${String(e).slice(0, 80)})`));
    } finally {
      setBusy(false);
      if (file.current) file.current.value = "";
    }
  };

  const undo = () => { const h = [...history]; const prev = h.pop(); if (prev) { setSpec(prev.spec); setCustom(prev.custom); setHistory(h); } };
  const reset = () => { change(fresh(kind), null); setId(null); setStatus(""); setPhotoSrc(null); };

  const save = async (activate = false) => {
    const name = spec.name.trim() || custom?.name || (kind === "sword" ? t("Mein Schwert", "My sword") : kind === "tool" ? t("Mein Design", "My design") : t("Mein Himmel", "My sky"));
    const s = { ...spec, name } as Spec;
    const did = id ?? newId();
    setStatus(t("Speichere …", "Saving …"));
    try {
      if (s.kind === "tool") {
        const ex = await exportTool(s);
        await api.designSave({ id: did, kind, name, spec: s, mc: { mesh: true, triangles: ex.triangles }, updated: Date.now() }, { png: ex.png, glow: ex.glow, mesh: ex.mesh });
      } else if (s.kind === "sword") {
        const ex = custom ? await exportCustom(custom) : await exportSword(s);
        await api.designSave({ id: did, kind, name, spec: s, mc: { mesh: true, triangles: ex.triangles }, custom: custom ?? undefined, updated: Date.now() }, { png: ex.png, glow: ex.glow, mesh: ex.mesh });
      } else {
        await api.designSave({ id: did, kind, name, spec: s, mc: { sky: skyForGame(s) }, updated: Date.now() });
      }
      setSpec(s);
      setId(did);
      if (activate) {
        const a: api.ActiveDesigns = { swords: { ...active.swords }, sky: active.sky, tools: { ...(active.tools ?? {}) } };
        if (s.kind === "tool") {
          // this design takes the chosen items of its slot; items of the slot it no longer covers are freed
          for (const [item, v] of Object.entries(a.tools!)) if (v === did && !targets.includes(item)) delete a.tools![item];
          for (const item of targets) a.tools![item] = did;
        } else if (s.kind === "sword") a.swords[s.item] = did; else a.sky = did;
        await api.designSetActive(a);
      }
      setStatus(activate
        ? t("Gespeichert und für das Spiel ausgewählt. Wird beim nächsten Spielstart übernommen.", "Saved and selected for the game. Applied on the next game start.")
        : did === active.sky || Object.values(active.tools ?? {}).includes(did) || Object.values(active.swords).includes(did)
          ? t("Gespeichert. Im Spiel ab dem nächsten Start.", "Saved. In the game from the next start.")
          : s.kind === "sky"
            ? t("Gespeichert, aber noch nicht eingeschaltet. Drücke „Im Spiel nutzen“ oder wähle ihn im Spiel im OBI-Menü unter Himmel.", "Saved, but not switched on yet. Press \"Use in game\" or pick it in the game in the OBI menu under Sky.")
            : t("Gespeichert, aber noch nicht eingeschaltet. Drücke „Im Spiel nutzen“.", "Saved, but not switched on yet. Press \"Use in game\"."));
      reload();
    } catch (e) {
      setStatus(t("Speichern fehlgeschlagen: ", "Saving failed: ") + String(e));
    }
  };
  const open = (d: api.StoredDesign) => {
    const s = normalizeAny(kind, d.spec);
    change(s, kind === "sword" && isCustom(d.custom) ? d.custom : null);
    if (s.kind === "tool") {
      const mine = Object.entries(active.tools ?? {}).filter(([, v]) => v === d.id).map(([k]) => k);
      setTargets(mine.length ? mine : SLOT_ITEMS[s.slot].slice());
    }
    setId(d.id);
    setStatus("");
    setPhotoSrc(null);
  };
  const remove = async (d: api.StoredDesign) => {
    await api.designDelete(d.id);
    const a: api.ActiveDesigns = { swords: Object.fromEntries(Object.entries(active.swords).filter(([, v]) => v !== d.id)), sky: active.sky === d.id ? null : active.sky, tools: Object.fromEntries(Object.entries(active.tools ?? {}).filter(([, v]) => v !== d.id)) };
    await api.designSetActive(a);
    if (id === d.id) setId(null);
    reload();
  };
  /** One click in the list of saved skies: this one in the game, or none. */
  const toggleSky = async (d: api.StoredDesign) => {
    const on = active.sky === d.id;
    await api.designSetActive({ swords: { ...active.swords }, sky: on ? null : d.id, tools: { ...(active.tools ?? {}) } });
    setStatus(on ? t("Im Spiel wieder der normale Himmel.", "Back to the normal sky in game.") : t(`„${d.name}“ ist im Spiel ab dem nächsten Start.`, `"${d.name}" is in the game from the next start.`));
    reload();
  };
  const deactivate = async () => {
    const a: api.ActiveDesigns = { swords: { ...active.swords }, sky: active.sky, tools: Object.fromEntries(Object.entries(active.tools ?? {}).filter(([, v]) => v !== id)) };
    if (spec.kind === "sword") delete a.swords[spec.item]; else if (spec.kind === "sky") a.sky = null;
    await api.designSetActive(a);
    setStatus(t("Im Spiel wieder Standard.", "Back to default in game."));
    reload();
  };
  // the tool editor lists only the designs of the tool picked in the strip
  const shown = spec.kind === "tool" ? saved.filter((d) => (normalizeAny("tool", d.spec) as ToolSpec).slot === spec.slot) : saved;
  const isActive = id && (spec.kind === "tool" ? Object.values(active.tools ?? {}).includes(id) : spec.kind === "sword" ? active.swords[spec.item] === id : active.sky === id);

  return (
    <div className={"design-editor" + (kind === "sky" ? " sky-mode" : "")}>
        {spec.kind === "tool" && (
          <nav className="loadout tool-strip" aria-label={t("Dein Set im Spiel: ein Design pro Werkzeug", "Your in-game set: one design per tool")}>
            <div>
              {SLOTS.map((sl) => {
                const ids = new Set(SLOT_ITEMS[sl].map((it) => active.tools?.[it]).filter(Boolean) as string[]);
                const names = saved.filter((d) => ids.has(d.id)).map((d) => d.name);
                const locked = !premium && sl !== "blade";
                const cur = spec.slot === sl;
                return (
                  <button key={sl} className={(cur ? "chosen " : "") + (names.length ? "set" : "")} aria-pressed={cur} disabled={locked}
                    title={locked ? t("Mit Premium", "With Premium") : undefined}
                    onClick={() => {
                      const own = saved.find((d) => ids.has(d.id));
                      if (own) open(own);
                      else { change(withModel(fresh("tool") as ToolSpec, sl as Slot), null); setId(null); setStatus(""); }
                    }}>
                    <strong>{SLOT_LABEL[sl][de ? 0 : 1]}</strong>
                    <small>{names.length ? names.join(", ") : locked ? t("Premium", "Premium") : t("Standard", "Default")}</small>
                  </button>
                );
              })}
            </div>
          </nav>
        )}
      <section className="design-chat glass" aria-label={t("KI-Chat", "AI chat")}>
        {spec.kind === "tool" && premium && <SlotRow spec={spec} onChange={(s) => change(s)} t={t} />}
        {spec.kind === "sword" && (
          <div className="material-row" role="group" aria-label={t("Welches Schwert im Spiel", "Which sword in game")}>
            {ITEMS.map((m) => (
              <button key={m} className={spec.item === m ? "chosen" : ""} aria-pressed={spec.item === m}
                onClick={() => change(withItem(spec, m as Item))}>
                {ITEM_LABEL[m][de ? 0 : 1]}
              </button>
            ))}
            <button className="import-button" onClick={() => file.current?.click()} disabled={busy} title={t("Eigenes 3D-Modell laden (.glb, .obj, .fbx, .stl)", "Load your own 3D model (.glb, .obj, .fbx, .stl)")}>
              <Upload size={13} />{t("3D-Modell laden", "Load 3D model")}
            </button>
            <input ref={file} type="file" accept={IMPORT_ACCEPT} hidden onChange={(e) => void onFile(e.target.files?.[0])} />
          </div>
        )}
        {spec.kind === "sky" && (
          <div className="material-row" role="group" aria-label={t("Himmel aus Foto", "Sky from photo")}>
            <button className="import-button" onClick={() => photoFile.current?.click()} disabled={busy} title={t("Die KI baut den Himmel aus deinem Foto nach (JPG, PNG, WebP). Das Foto bleibt auf deinem PC, die KI bekommt nur ein kleines Farbraster.", "The AI rebuilds the sky from your photo (JPG, PNG, WebP). The photo stays on your PC, the AI only gets a small color grid.")}>
              <ImagePlus size={13} />{t("Himmel aus Foto", "Sky from photo")}
            </button>
            {photoSrc && !spec.photo && <button className="quiet-button" onClick={() => photoPanorama(photoSrc.px, photoSrc.name, spec)} disabled={busy}><ImagePlus size={13} />{t("Foto als Panorama", "Photo as panorama")}</button>}
            {spec.figure && <button className="quiet-button" onClick={() => setFigure(null)}><X size={13} />{t("Figur weg", "Remove figure")}</button>}
            {spec.photo && <button className="quiet-button" onClick={dropPhoto}><X size={13} />{t("Foto weg", "Remove photo")}</button>}
            <input ref={photoFile} type="file" accept={PHOTO_ACCEPT} hidden onChange={(e) => void onPhoto(e.target.files?.[0])} />
          </div>
        )}
        <div className="chat-log" ref={log} aria-live="polite">
          {msgs.map((m, i) => (
            <div key={i} className={"chat-msg " + m.from}>
              {m.image && <img src={m.image} alt="" />}
              <span>{m.text}</span>
              {m.note && <small>{m.note}</small>}
            </div>
          ))}
          {busy && <div className="chat-msg onyx"><span>{painting ? t("Male das Bild, das dauert etwa 15 Sekunden …", "Painting the picture, this takes about 15 seconds …") : t("Baue …", "Building …")}</span></div>}
          {msgs.length <= 1 && (
            <div className="chat-examples">
              {EXAMPLES[kind].map(([d, e]) => (
                <button key={d} className="quiet-button" onClick={() => send(de ? d : e)}><Wand2 size={13} />{de ? d : e}</button>
              ))}
            </div>
          )}
        </div>
        {sees && <PictureAttach t={t} disabled={busy} />}
        <form className="chat-input" onSubmit={(e) => { e.preventDefault(); void send(); }}>
          <input value={input} maxLength={300} onPaste={sees ? pastePicture : undefined} onChange={(e) => setInput(e.target.value)}
            placeholder={kind === "tool" ? t("z. B. „fade pink zu gold“ oder „rückwärts halten“", "e.g. \"fade pink to gold\" or \"reverse grip\"") : kind === "sword" ? t("z. B. „drache“ oder „klinge länger“", "e.g. \"dragon\" or \"longer blade\"") : t("z. B. „lila nacht mit nordlicht“", "e.g. \"purple night with aurora\"")} />
          <button className="launch" disabled={busy || (!input.trim() && !freshPic)} aria-label={t("Senden", "Send")}><Send size={15} /></button>
        </form>
        <small className="muted chat-status">
          {aiReady
            ? t("OBI-KI · plant das Design, OBI baut das 3D-Modell", "OBI AI · plans the design, OBI builds the 3D model")
            : !api.desktop
              ? t("Browser-Vorschau: ohne KI.", "Browser preview: no AI.")
              : t("KI aus oder nicht erreichbar.", "AI off or not reachable.")}
        </small>
        <QuotaLine t={t} />
      </section>

      <section className="design-stage glass">
        <div className="preview-top">
          <span>{isActive && <b className="live-badge">{t("Im Spiel aktiv", "Active in game")}</b>}{t("3D-Vorschau · ziehen zum Drehen, Mausrad zum Zoomen", "3D preview · drag to rotate, wheel to zoom")}</span>
          <span>{spec.kind === "tool" ? (view === "hand" ? t("So siehst du es im Spiel", "How you see it in game") : t("Frei drehen", "Free view")) : spec.kind === "sword" ? (custom ? t("Eigenes Modell · ", "Own model · ") : "") + ITEM_LABEL[spec.item][de ? 0 : 1] : t("Himmel", "Sky")}</span>
        </div>
        <Preview3D spec={spec} custom={spec.kind === "sword" ? custom : null} label={custom ? custom.name : summary(spec, de)} view={view} pull={pull} skinKey={skinVer} time={SKY_TIMES[skyTime]} play={play} motion={motion} />
        {spec.kind === "tool" && (
          <div className="design-actions turn-row" role="group" aria-label={t("Ansicht", "View")}>
            <button className={"quiet-button" + (view === "hand" ? " chosen" : "")} aria-pressed={view === "hand"} onClick={() => setView("hand")}><Eye size={14} />{t("Ego-Sicht mit Hand", "First person with hand")}</button>
            <button className={"quiet-button" + (view === "free" ? " chosen" : "")} aria-pressed={view === "free"} onClick={() => setView("free")}><Rotate3d size={14} />{t("Frei drehen", "Free view")}</button>
            {spec.slot !== "bow" && <>
              <button className="quiet-button" onClick={() => playAnim("swing")} title={t("Spielt den Schlag so ab, wie er im Spiel aussieht", "Plays the swing as it looks in game")}><Play size={14} />{t("Schlag", "Swing")}</button>
              <button className="quiet-button" onClick={() => playAnim("inspect")} disabled={spec.inspect === "none"} title={t("Spielt die Inspect-Animation (Taste im Spiel)", "Plays the inspect animation (key in game)")}><Play size={14} />Inspect</button>
              <label className="check-inline"><input type="checkbox" checked={slow} onChange={(e) => setSlow(e.target.checked)} />{t("Zeitlupe", "Slow motion")}</label>
            </>}
            {spec.slot === "bow" && (
              <label className="tool-pick pull-pick"><span>{t("Spannen", "Draw")}</span>
                <input type="range" min={0} max={3} step={1} value={[0, 0.35, 0.7, 1].indexOf(pull)} onChange={(e) => setPull([0, 0.35, 0.7, 1][Number(e.target.value)])} />
              </label>
            )}
          </div>
        )}
        {spec.kind === "sky" && (
          <div className="design-actions turn-row sky-time" role="group" aria-label={t("Tageszeit in der Vorschau", "Time of day in preview")}>
            {(["noon", "night"] as SkyTime[]).map((k) => {
              const on = (skyTime === "night") === (k === "night");
              return <button key={k} className={"quiet-button" + (on ? " chosen" : "")} aria-pressed={on} onClick={() => setSkyTime(k)}>{k === "noon" ? t("Tag", "Day") : t("Nacht", "Night")}</button>;
            })}
            {spec.figure && (
              <label className="sky-horizon">
                {t("Größe der Figur", "Size of the figure")}
                <input type="range" min={20} max={80} step={1} value={spec.figure.size} onChange={(e) => setFigure({ size: +e.target.value })} />
                <button type="button" className={"quiet-button" + (spec.figure.copies > 1 ? " chosen" : "")} aria-pressed={spec.figure.copies > 1} onClick={() => setFigure({ copies: spec.figure!.copies > 1 ? 1 : 4 })}>{t("In jede Richtung", "Every direction")}</button>
              </label>
            )}
            {spec.photo && photoSrc && premium && (
              <label className="sky-horizon">
                {t("Boden im Foto", "Ground in photo")}
                <input type="range" min={0} max={0.7} step={0.01} value={spec.photo.horizon} onChange={(e) => setPhotoHorizon(+e.target.value)} />
                <span>{Math.round(spec.photo.horizon * 100)} %</span>
              </label>
            )}
          </div>
        )}
        {spec.kind === "sky" && <PremiumLock t={t}><SkyPatterns t={t} layers={spec.layers ?? []} onChange={(layers) => setSpec({ ...spec, layers: layers.length ? layers : undefined })} onMotion={() => setMotion((m) => m + 1)} /></PremiumLock>}
        {spec.kind === "tool" && spec.free && (
          <div className="design-actions turn-row" role="group" aria-label={t("Eigenes Modell", "Own model")}>
            <small className="muted">{t("Eigenes KI-Modell: Farben, Glanz und Form änderst du im Chat („länger“, „mehr grün“, „mit Schokolade“). Gehalten wird es wie das gewählte Grundmodell.", "Own AI model: change colors, shine and shape in the chat (\"longer\", \"more green\"). It is held like the chosen base model.")}</small>
            {premium && <button className="quiet-button" onClick={() => { const { free: _f, ...rest } = spec; change(rest); }}><Sparkles size={14} />{t("Zurück zum Grundmodell", "Back to base model")}</button>}
          </div>
        )}
        {spec.kind === "tool" && !spec.free && <PremiumLock t={t}><ToolPanel spec={spec} onChange={(s) => change(s)} t={t} /></PremiumLock>}
        {spec.kind === "tool" && <TargetRow slot={spec.slot} targets={targets} onChange={setTargets} t={t} />}
        {custom && (
          <div className="design-actions turn-row" role="group" aria-label={t("Modell ausrichten", "Align model")}>
            <button className="quiet-button" onClick={() => change(spec, rotate(custom, "y", 90))}><RotateCw size={14} />{t("Seite drehen", "Turn side")}</button>
            <button className="quiet-button" onClick={() => change(spec, rotate(custom, "x", 180))}><FlipVertical2 size={14} />{t("Spitze umdrehen", "Flip tip")}</button>
            <button className="quiet-button" onClick={() => change(spec, null)}><Sparkles size={14} />{t("Zurück zum gebauten Schwert", "Back to built sword")}</button>
          </div>
        )}
        <p className="design-summary">{custom ? t(`Eigenes 3D-Modell „${custom.name}“, ${Math.round(custom.idx.length / 3).toLocaleString("de-DE")} Dreiecke.`, `Own 3D model "${custom.name}", ${Math.round(custom.idx.length / 3)} triangles.`) : summary(spec, de)}</p>
        <div className="design-actions">
          <input aria-label={t("Name", "Name")} value={spec.name} maxLength={40} placeholder={t("Name", "Name")}
            onChange={(e) => setSpec({ ...spec, name: e.target.value } as Spec)} />
          <button className="quiet-button" disabled={!history.length} onClick={undo}><Undo2 size={14} />{t("Zurück", "Undo")}</button>
          <button className="quiet-button" onClick={reset}><Plus size={14} />{t("Neu", "New")}</button>
          <button className="quiet-button" onClick={() => save(false)}><Check size={14} />{t("Speichern", "Save")}</button>
          {isActive
            ? <button className="quiet-button" onClick={deactivate}><Gamepad2 size={14} />{t("Im Spiel aus", "Off in game")}</button>
            : <button className="launch" onClick={() => save(true)}><Gamepad2 size={15} />{t("Im Spiel nutzen", "Use in game")}</button>}
        </div>
        <p className="area-note" role="status">
          {status || (spec.kind === "tool"
            ? t("Im Spiel ersetzt das Modell nur bei dir das Item in der Hand, die Fake-Hand siehst nur du in der Ego-Sicht (Minecraft 1.21.6 bis 26.4). Andere sehen das normale Item. Reine Optik, ändert nichts am Spiel.", "In game the model replaces the held item only for you, and the fake hand shows only in your first-person view (Minecraft 1.21.6 to 26.4). Others see the normal item. Purely visual.")
            : spec.kind === "sword"
            ? t("Im Spiel ersetzt das 3D-Modell nur bei dir das Schwert in der Hand (Minecraft 1.21.6 bis 26.4). Andere sehen das normale Schwert.", "In game the 3D model replaces the sword in your hand, only for you (Minecraft 1.21.6 to 26.4). Others see the normal sword.")
            : t("Der Himmel wird nur bei dir angezeigt (Minecraft 1.21.6 bis 26.4). Die Vorschau zeigt ihn wie im Spiel: Sonne und Mond auf ihrer echten Bahn, Sichtfeld 70°.", "The sky is shown only for you (Minecraft 1.21.6 to 26.4). The preview shows it like in game: sun and moon on their real path, 70° field of view."))}
        </p>
      </section>

        {spec.kind === "sky" && (
          <section className="sky-preset-col glass" aria-label={t("Fertige Himmel", "Finished skies")}>
            <h3>{t("Fertige Himmel", "Finished skies")}</h3>
            <div className="sky-presets" role="group">
            {SKY_PRESETS.map((p) => {
              const s = p.spec(), pal = skyPalette(s), name = de ? p.de : p.en;
              const on = spec.name === name && spec.mood === s.mood;
              return (
                <button key={p.id} data-sky={p.id} className={on ? "chosen" : ""} aria-pressed={on}
                  onClick={() => { setPhotoSrc(null); change({ ...s, name }); setSkyTime(pal.dark ? "night" : "evening"); }}>
                  <img className="sky-swatch" src={`skies/${p.id}.webp`} alt="" loading="lazy" draggable={false} style={{ background: `linear-gradient(${pal.zenith}, ${pal.mid} 55%, ${pal.horizon})` }} />
                  <span className="sky-name">{name}</span>
                </button>
              );
            })}
            </div>
          </section>
        )}
      {shown.length > 0 && (
        <section className="saved-drafts design-saved">
          <h2>{kind === "sword" ? t("Deine Schwerter", "Your swords") : spec.kind === "tool" ? t("Deine Designs", "Your designs") + " · " + SLOT_LABEL[spec.slot][de ? 0 : 1] : t("Deine Himmel", "Your skies")}</h2>
          <div>
            {shown.map((d) => {
              const on = kind === "tool" ? Object.values(active.tools ?? {}).includes(d.id) : kind === "sword" ? Object.values(active.swords).includes(d.id) : active.sky === d.id;
              return (
                <div key={d.id} className={"glass saved-design" + (d.id === id ? " current" : "")}>
                  <button onClick={() => open(d)}>
                    <strong>{d.name}</strong>
                    <small>{on ? t("im Spiel aktiv", "active in game") : isCustom(d.custom) ? t("eigenes 3D-Modell", "own 3D model") : summary(normalizeAny(kind, d.spec), de).slice(0, 48)}</small>
                  </button>
                  {kind === "sky" && (
                    <button className="icon-only" aria-pressed={on} title={on ? t("Im Spiel aus", "Off in game") : t("Im Spiel nutzen", "Use in game")}
                      aria-label={(on ? t("Im Spiel aus: ", "Off in game: ") : t("Im Spiel nutzen: ", "Use in game: ")) + d.name} onClick={() => toggleSky(d)}>{on ? <Check size={14} /> : <Gamepad2 size={14} />}</button>
                  )}
                  <button className="icon-only" aria-label={t("Löschen", "Delete")} onClick={() => remove(d)}><Trash2 size={14} /></button>
                </div>
              );
            })}
          </div>
        </section>
      )}
    </div>
  );
}
