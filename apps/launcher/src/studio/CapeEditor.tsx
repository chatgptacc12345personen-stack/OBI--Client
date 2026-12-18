// Studio area "Capes": your player in 3D wearing the cape (your OBI skin if saved). Styles, two colors
// and an own pixel motif on the outside (10 × 16), made by the AI or painted by hand. Shown only on
// this client by the OBI mod (same cape file as before in "Effekte").
import { useEffect, useMemo, useState } from "react";
import { Eraser, Gamepad2, Power, RotateCcw } from "lucide-react";
import * as api from "../api";
import { COLORS, ColorName } from "./colors";
import { PremiumLock } from "./premium";
import AiChat, { useAiReady } from "./AiChat";
import SkinPreview3D from "./SkinPreview3D";
import { defaultSkin, normalizeSkin, paintSkin } from "./skin";
import { applyVisualsRequest, CAPE_H, CAPE_W, CAPES, defaultVisuals, drawCape, normalizeVisuals, palette4, Visuals, visualsFiles, visualsForGame } from "./visuals";

type T = (de: string, en: string) => string;
const SWATCH: ColorName[] = ["white", "silver", "gray", "black", "red", "crimson", "orange", "gold", "yellow", "lime", "green", "emerald", "teal", "cyan", "sky", "blue", "navy", "violet", "purple", "magenta", "pink", "brown"];
const blank = () => Array.from({ length: CAPE_H }, () => ".".repeat(CAPE_W));

export default function CapeEditor({ t, aiEnabled }: { t: T; aiEnabled: boolean }) {
  const de = t("de", "en") === "de";
  const [v, setV] = useState<Visuals>(() => normalizeVisuals({ ...defaultVisuals(), cape: { ...defaultVisuals().cape, on: true } }));
  const [skin, setSkin] = useState<{ px: Uint8ClampedArray; slim: boolean }>(() => ({ px: paintSkin(defaultSkin()), slim: false }));
  const [ink, setInk] = useState("1");
  const [status, setStatus] = useState("");
  const [busy, setBusy] = useState(false);
  const aiReady = useAiReady(aiEnabled);
  useEffect(() => {
    api.visualsGet().then((s) => s && setV(normalizeVisuals(s))).catch(() => {});
    api.skinGet().then((raw) => {
      const o = raw as { on?: boolean; current?: unknown } | null;
      if (o?.on && o.current) { const s = normalizeSkin(o.current); setSkin({ px: paintSkin(s), slim: s.arms === "slim" }); }
    }).catch(() => {});
  }, []);
  const k = v.cape;
  const setK = (patch: Partial<Visuals["cape"]>) => setV((cur) => normalizeVisuals({ ...cur, cape: { ...cur.cape, ...patch } }));
  const tex = useMemo(() => drawCape(k), [JSON.stringify(k)]);
  const pal = k.palette ?? palette4(null, COLORS[k.a]);

  const onWish = (text: string, ai: unknown | null) => {
    let next: Visuals;
    if (ai && typeof ai === "object") next = normalizeVisuals({ ...v, cape: { ...(ai as object), on: true } });
    else next = applyVisualsRequest(v, /umhang|cape|mantel/i.test(text) ? text : "umhang " + text);
    if (JSON.stringify(next.cape) === JSON.stringify(v.cape)) return null;
    setV(next);
    return next.cape.art
      ? t("Cape mit eigenem Motiv gebaut. Dreh die Figur, um es von allen Seiten zu sehen. Unten kannst du Pixel nachmalen.", "Built a cape with an own motif. Turn the player to see it from every side. Repaint pixels below.")
      : t(`Cape: ${STY[next.cape.style][0]}, ${next.cape.a} → ${next.cape.b}.`, `Cape: ${STY[next.cape.style][1]}, ${next.cape.a} → ${next.cape.b}.`);
  };
  const paint = (x: number, y: number) => {
    const rows = (k.art ?? blank()).map((r) => [...r]);
    rows[y][x] = ink;
    const art = rows.map((r) => r.join(""));
    setK(art.some((r) => /[1-4]/.test(r)) ? { art, palette: pal } : { art: undefined, palette: undefined });
  };
  const save = async (on = true) => {
    setBusy(true);
    try {
      const cur = normalizeVisuals((await api.visualsGet().catch(() => null)) ?? defaultVisuals());
      const all = normalizeVisuals({ ...cur, cape: { ...v.cape, on } });
      await api.visualsSave(all, visualsForGame(all), await visualsFiles(all));
      setV(all);
      setStatus(on
        ? t("Gespeichert. Ab dem nächsten Spielstart trägst du das Cape (Minecraft 1.21.6 bis 26.4). Nur du siehst es.", "Saved. You wear the cape from the next game start (Minecraft 1.21.6 to 26.4). Only you see it.")
        : t("Cape im Spiel aus.", "Cape off in game."));
    } catch (e) {
      setStatus(t("Speichern fehlgeschlagen: ", "Saving failed: ") + String(e).slice(0, 120));
    } finally { setBusy(false); }
  };
  const STY: Record<string, [string, string]> = { gradient: ["Verlauf", "Gradient"], stars: ["Sterne", "Stars"], waves: ["Wellen", "Waves"], split: ["Zweifarbig", "Split"] };

  return (
    <div className="design-editor visuals-editor">
      <section className="design-chat glass" aria-label={t("Cape", "Cape")}>
        <AiChat t={t} kind="cape" aiReady={aiReady} current={() => ({ style: k.style, a: k.a, b: k.b, art: k.art ?? null, palette: k.palette ?? null, name: "" })}
          hello={t("Beschreib dein Cape: „schwarz mit goldenem Mond“, „Flammen von unten“, „Galaxie lila“. Die KI malt auch eigene Motive.", "Describe your cape: \"black with a golden moon\", \"flames from below\", \"purple galaxy\". The AI also paints own motifs.")}
          examples={[["schwarz mit goldenem Mond", "black with a golden moon"], ["Flammen von unten", "flames rising from the bottom"], ["Galaxie lila mit Sternen", "purple galaxy with stars"], ["Blitz auf Dunkelblau", "lightning on dark blue"]]}
          placeholder={t("z. B. „Drache in Rot“", "e.g. \"red dragon\"")} onWish={onWish} />
        <PremiumLock t={t}>
        <div className="visuals-controls">
          <h3>{t("Hintergrund", "Background")}</h3>
          <div className="material-row">
            {CAPES.map((s) => <button key={s} className={k.style === s ? "chosen" : ""} aria-pressed={k.style === s} onClick={() => setK({ style: s })}>{STY[s][de ? 0 : 1]}</button>)}
          </div>
          <label>{t("Farbe oben", "Top color")}<span className="color-row">{SWATCH.map((n) => <button key={n} className={"swatch" + (k.a === n ? " chosen" : "")} style={{ background: COLORS[n] }} aria-label={n} onClick={() => setK({ a: n })} />)}</span></label>
          <label>{t("Farbe unten", "Bottom color")}<span className="color-row">{SWATCH.map((n) => <button key={n} className={"swatch" + (k.b === n ? " chosen" : "")} style={{ background: COLORS[n] }} aria-label={n} onClick={() => setK({ b: n })} />)}</span></label>
          <h3>{t("Eigenes Motiv (Außenseite)", "Own motif (outside)")}</h3>
          <div className="pixel-tools" role="group" aria-label={t("Farbe zum Malen", "Paint color")}>
            {pal.map((h, i) => (
              <label key={i} className={"pixel-ink" + (ink === String(i + 1) ? " chosen" : "")}>
                <input type="radio" name="cape-ink" checked={ink === String(i + 1)} onChange={() => setInk(String(i + 1))} />
                <input type="color" value={h} aria-label={t(`Farbe ${i + 1}`, `Color ${i + 1}`)} onChange={(e) => setK({ art: k.art ?? undefined, palette: pal.map((p, j) => (j === i ? e.target.value : p)) })} />
              </label>
            ))}
            <button className={"quiet-button" + (ink === "." ? " chosen" : "")} onClick={() => setInk(".")}><Eraser size={13} />{t("Radierer", "Eraser")}</button>
            <button className="quiet-button" onClick={() => setK({ art: undefined, palette: undefined })}><RotateCcw size={13} />{t("Motiv weg", "Clear motif")}</button>
          </div>
          <div className="pixel-grid cape-art" style={{ gridTemplateColumns: `repeat(${CAPE_W}, 1fr)` }}>
            {(k.art ?? blank()).flatMap((row, y) => [...row].map((ch, x) => (
              <button key={`${x}-${y}`} aria-label={`${x + 1},${y + 1}`} style={{ background: ch === "." ? undefined : pal[+ch - 1] }} onClick={() => paint(x, y)} />
            )))}
          </div>
        </div>
        </PremiumLock>
      </section>
      <section className="design-stage glass">
        <div className="preview-top">
          <span>{t("3D-Vorschau · ziehen zum Drehen, Mausrad zum Zoomen", "3D preview · drag to rotate, wheel to zoom")}</span>
          <span>{t("Dein Spieler mit Cape", "Your player with the cape")}</span>
        </div>
        <SkinPreview3D pixels={skin.px} slim={skin.slim} outer cape={tex} yaw0={Math.PI - 0.5} label={t("Spieler mit Cape", "Player with cape")} />
        <div className="design-actions">
          <button className="launch" onClick={() => save(true)} disabled={busy}><Gamepad2 size={15} />{t("Im Spiel tragen", "Wear in game")}</button>
          {k.on && <button className="quiet-button" onClick={() => save(false)} disabled={busy}><Power size={14} />{t("Im Spiel aus", "Off in game")}</button>}
        </div>
        <p className="area-note" role="status">{status || t("Das Cape siehst nur du (clientseitig). Keine Logos anderer Clients oder Marken.", "Only you see the cape (client-side). No logos of other clients or brands.")}</p>
      </section>
    </div>
  );
}
