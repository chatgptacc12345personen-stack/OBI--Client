// The Items area: every item (end crystal, totem, obsidian, …) gets one look, from the templates or self-made.
import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { Step } from "./More";
import { Brush, Check, Dices, Layers, RotateCcw } from "lucide-react";
import * as api from "../api";
import AiChat, { useAiReady } from "./AiChat";
import { Attached, cutFigure, cutOf, faceItem, figureItem } from "./picture";
import { applyAi, cleanChoice, first, forAi, fromOwn, GROUPS, icon, ICON, iconTextures, Img, ItemChoice, ItemDesign, OWN, paint, PALETTES, Slot, SLOTS, stand, styleOf, STYLES, stylesOf, toOwn } from "./itemPaint";
import PixelEditor, { Layer } from "./PixelEditor";

type T = (de: string, en: string) => string;
type Textures = Record<string, Img>;

// pictures are painted one after the other between frames, so the page stays smooth
const queue: (() => void)[] = [];
let busy = false;
function later(job: () => void) {
  queue.push(job);
  if (busy) return;
  busy = true;
  const run = () => {
    const end = performance.now() + 9;
    while (queue.length && performance.now() < end) queue.shift()!();
    busy = queue.length > 0;
    if (busy) requestAnimationFrame(run);
  };
  requestAnimationFrame(run);
}

async function decode(b64: string): Promise<Img> {
  const im = new Image();
  im.src = "data:image/png;base64," + b64;
  await im.decode();
  const c = document.createElement("canvas");
  c.width = im.width;
  c.height = im.height;
  const g = c.getContext("2d", { willReadFrequently: true })!;
  g.drawImage(im, 0, 0);
  const d = g.getImageData(0, 0, c.width, c.height).data, px = new Int32Array(c.width * c.height);
  for (let i = 0; i < px.length; i++) px[i] = (d[i * 4 + 3] << 24) | (d[i * 4] << 16) | (d[i * 4 + 1] << 8) | d[i * 4 + 2];
  return { w: c.width, h: c.height, px };
}

/** The picture of an item in a design (null: as in Minecraft). */
function ItemIcon({ slot, design, tex }: { slot: Slot; design: ItemDesign | null; tex: Textures }) {
  const ref = useRef<HTMLCanvasElement>(null);
  const key = design ? design.style + design.c1 + design.c2 + (design.own ? JSON.stringify(design.own).length + Object.values(design.own).map((o) => o.px.slice(-48)).join("") : "") : "";
  useEffect(() => {
    let on = true;
    later(() => {
      const g = on && ref.current?.getContext("2d");
      if (!g) return;
      const parts: Record<number, Img> = {};
      for (const i of iconTextures(slot)) {
        const base = first(tex[slot.tex[i].path] ?? stand(slot.tex[i]), slot.tex[i]);
        // the Minecraft look has half the resolution: doubled, so that both fit the same picture
        parts[i] = design ? paint(base, slot.tex[i], { ...design, move: false }) : double(base);
      }
      const px = icon(slot, parts), img = g.createImageData(ICON, ICON);
      for (let i = 0; i < px.length; i++) {
        img.data[i * 4] = (px[i] >> 16) & 255;
        img.data[i * 4 + 1] = (px[i] >> 8) & 255;
        img.data[i * 4 + 2] = px[i] & 255;
        img.data[i * 4 + 3] = px[i] >>> 24;
      }
      g.putImageData(img, 0, 0);
    });
    return () => { on = false; };
  }, [slot, key, tex]); // eslint-disable-line react-hooks/exhaustive-deps
  return <canvas ref={ref} width={ICON} height={ICON} aria-hidden="true" />;
}

function double(i: Img): Img {
  const px = new Int32Array(i.w * i.h * 4);
  for (let y = 0; y < i.h * 2; y++) for (let x = 0; x < i.w * 2; x++) px[y * i.w * 2 + x] = i.px[(y >> 1) * i.w + (x >> 1)];
  return { w: i.w * 2, h: i.h * 2, px };
}

const same = (a: ItemDesign | null | undefined, b: ItemDesign) => !!a && a.style === b.style && a.c1 === b.c1 && a.c2 === b.c2 && !!a.move === !!b.move && JSON.stringify(a.own ?? null) === JSON.stringify(b.own ?? null);

export default function ItemDesigns({ t, profileId, aiEnabled = true }: { t: T; profileId?: string; aiEnabled?: boolean }) {
  const de = t("de", "en") === "de";
  const [choice, setChoice] = useState<ItemChoice>({});
  const [tex, setTex] = useState<Textures>({});
  const [group, setGroup] = useState("all");
  const [slot, setSlot] = useState<Slot>(SLOTS[0]);
  const [draft, setDraft] = useState<ItemDesign>({ style: "classic", c1: PALETTES[0].c1, c2: PALETTES[0].c2, move: true });
  const [note, setNote] = useState("");
  const [pixels, setPixels] = useState<Layer[] | null>(null);
  const aiReady = useAiReady(aiEnabled, "items");

  useEffect(() => {
    api.itemsGet().then((r) => {
      const c = cleanChoice(r.items);
      setChoice(c);
      if (c[SLOTS[0].id]) setDraft(c[SLOTS[0].id]);
    }).catch(() => {});
    const want = [...new Set(SLOTS.flatMap((s) => iconTextures(s).map((i) => s.tex[i].path)))];
    api.itemTextures(want).then(async (raw) => {
      const out: Textures = {};
      for (const [p, b] of Object.entries(raw)) try { out[p] = await decode(b); } catch { /* this one keeps its stand-in */ }
      setTex(out);
    }).catch(() => {});
  }, [profileId]);

  const open = (s: Slot) => {
    setSlot(s);
    setNote("");
    const c = choice[s.id];
    if (c) setDraft(c);
    else if (!stylesOf(s).some((x) => x.id === draft.style)) setDraft({ ...draft, style: "classic" });
  };
  const store = useCallback(async (next: ItemChoice, text: string) => {
    try {
      await api.itemsSave(next);
      setChoice(next);
      setNote(text);
    } catch {
      setNote(t("Das konnte nicht gespeichert werden.", "This could not be saved."));
    }
  }, [t]);

  // the pixel editor starts from your own pixels, else from the Minecraft look of every texture of the item
  const editPixels = async () => {
    let raw: Record<string, string> = {};
    try { raw = await api.itemTextures(slot.tex.map((x) => x.path)); } catch { /* stand-ins below */ }
    const own = choice[slot.id]?.style === OWN ? choice[slot.id].own ?? {} : {};
    const layers: Layer[] = [];
    for (const x of slot.tex) {
      let base: Img;
      try { base = raw[x.path] ? await decode(raw[x.path]) : stand(x); } catch { base = stand(x); }
      const mine = own[x.path];
      let original = first(base, x);
      // a picture from the AI is finer than the Minecraft texture: both are edited in the finer size
      while (mine && mine.w > original.w && mine.h > original.h) original = double(original);
      layers.push({ label: x.path.split("/").pop()!.replace(/_/g, " "), original, img: mine && mine.w === original.w && mine.h === original.h ? fromOwn(mine) : original });
    }
    setPixels(layers);
  };
  const savePixels = (imgs: Img[]) => {
    const own: Record<string, ReturnType<typeof toOwn>> = {};
    imgs.forEach((im, i) => { if (!pixels || im.px.some((p, k) => p !== pixels[i].original.px[k])) own[slot.tex[i].path] = toOwn(im); });
    setPixels(null);
    if (!Object.keys(own).length) return setNote(t("Nichts geändert.", "Nothing changed."));
    const d: ItemDesign = { style: OWN, c1: "000000", c2: "000000", move: false, own };
    setDraft(d);
    void store({ ...choice, [slot.id]: d }, t("Deine Pixel sind gespeichert. Du siehst sie beim nächsten Spielstart.", "Your pixels are saved. You see them the next time the game starts."));
  };

  const styles = useMemo(() => stylesOf(slot), [slot]);
  const isOwn = draft.style === OWN;
  const style = styleOf(draft.style) ?? STYLES[0];
  const moves = !!style.move && slot.tex.some((x) => x.atlas);
  const wanted: ItemDesign = { ...draft, move: moves && !!draft.move };
  const palette = PALETTES.find((p) => p.c1 === draft.c1 && p.c2 === draft.c2);
  const used = choice[slot.id];
  const inUse = same(used, wanted);
  const nextStart = t("Gespeichert. Du siehst es beim nächsten Spielstart.", "Saved. You see it the next time the game starts.");
  const name = (x: { de: string; en: string }) => (de ? x.de : x.en);

  const all = () => {
    const next: ItemChoice = {};
    for (const s of SLOTS) next[s.id] = { ...wanted, style: stylesOf(s).some((x) => x.id === wanted.style) ? wanted.style : "classic" };
    void store(next, nextStart);
  };
  // the AI may dress several items at once
  const wish = (_: string, ai: unknown, from?: Attached) => {
    const { next, touched } = applyAi(choice, ai, from && ((v) => {
      const cut = cutOf(v);
      return cut && { figure: figureItem(cutFigure(from.pic, cut)), face: faceItem(from.pic, cut) };
    }));
    const show = touched.includes(slot.id) ? slot : SLOTS.find((s) => s.id === touched[0]);
    if (!show) return null;
    setSlot(show);
    if (next[show.id]) setDraft(next[show.id]);
    void store(next, nextStart);
    return t(touched.length === 1 ? "1 Item geändert." : touched.length + " Items geändert.", touched.length === 1 ? "1 item changed." : touched.length + " items changed.");
  };
  const random = () => {
    const s = styles[Math.floor(Math.random() * styles.length)], p = PALETTES[Math.floor(Math.random() * PALETTES.length)];
    setDraft({ style: s.id, c1: p.c1, c2: p.c2, move: true });
  };

  return (
    <div className="items-area">
      <Step n={1}>{t("Item auswählen", "Pick an item")}</Step>
      <div className="tabs" role="tablist" aria-label="Items">
        {[{ id: "all", de: "Alle", en: "All" }, ...GROUPS].map((g) => (
          <button key={g.id} role="tab" aria-selected={group === g.id} className={group === g.id ? "chosen" : ""} onClick={() => setGroup(g.id)}>{name(g)}</button>
        ))}
      </div>
      <div className="items-slots">
        {SLOTS.filter((s) => group === "all" || s.group === group).map((s) => (
          <button key={s.id} className={"items-slot" + (s.id === slot.id ? " chosen" : "")} aria-pressed={s.id === slot.id} onClick={() => open(s)}>
            <ItemIcon slot={s} design={choice[s.id] ?? null} tex={tex} />
            <span>{name(s)}</span>
            {choice[s.id] && <i className="items-mark dot" />}
          </button>
        ))}
      </div>
      <div className="items-work">
        <div className="items-main">
          {(aiReady || !api.desktop) && <section className="items-chat design-chat glass" aria-label={t("KI für Items", "AI for items")}>
            <AiChat t={t} kind="items" aiReady={aiReady} current={() => ({ items: forAi(choice), selected: slot.id })}
              step={2} title={t("Look beschreiben oder unten auswählen", "Describe the look or pick one below")}
              examples={[["alle PvP-Sachen wie Feuer und Eis", "all PvP items like fire and ice"], ["Obsidian mit rotem Herz", "obsidian with a red heart"], ["mach mein ganzes Spiel galaktisch", "make my whole game galactic"]]}
              placeholder={t("z. B. „Kristall wie Lava“", "e.g. \"crystal like lava\"")} onWish={wish} />
          </section>}
          <h3>{t("Stil", "Style")}</h3>
          <div className="items-styles">
            {styles.map((s) => (
              <button key={s.id} className={!isOwn && s.id === style.id ? "chosen" : ""} aria-pressed={!isOwn && s.id === style.id} onClick={() => setDraft({ style: s.id, c1: isOwn ? PALETTES[0].c1 : draft.c1, c2: isOwn ? PALETTES[0].c2 : draft.c2, move: draft.move })}>{name(s)}</button>
            ))}
          </div>
          <h3>{t("Vorlagen", "Templates")} <small>{styles.length * PALETTES.length} {t("Looks für dieses Item", "looks for this item")}</small></h3>
          <div className="items-templates">
            {PALETTES.map((p) => {
              const d: ItemDesign = { style: isOwn ? "classic" : draft.style, c1: p.c1, c2: p.c2, move: draft.move }, sel = !isOwn && palette?.id === p.id;
              return (
                <button key={p.id} className={"items-template" + (sel ? " chosen" : "")} aria-pressed={sel} onClick={() => setDraft(d)}>
                  <ItemIcon slot={slot} design={d} tex={tex} />
                  <span>{name(p)}</span>
                  {used && used.style === d.style && used.c1 === d.c1 && used.c2 === d.c2 && <i className="items-mark dot" />}
                </button>
              );
            })}
          </div>
        </div>
        <aside className="items-side glass">
          <div className="items-preview"><ItemIcon slot={slot} design={wanted} tex={tex} /></div>
          <strong>{name(slot)}</strong>
          <small className="muted">{isOwn ? t("Selbst gepixelt", "Your own pixels") : <>{name(style)}, {palette ? name(palette) : t("eigene Farben", "your own colours")}</>}</small>
          <button className="quiet-button" onClick={() => void editPixels()}><Brush size={14} />{t("Selbst pixeln", "Paint pixels")}</button>
          {slot.group === "weapon" && <small className="muted">{t("Ein 3D-Design aus „Waffen“ hat in der Hand Vorrang.", "A 3D design from \"Weapons\" comes first in the hand.")}</small>}
          {!isOwn && <div className="items-colours">
            {(["c1", "c2"] as const).map((k, i) => (
              <label key={k}>
                <input type="color" value={"#" + draft[k]} onChange={(e) => setDraft({ ...draft, [k]: e.target.value.slice(1).toLowerCase() })} />
                <span>{t("Farbe", "Colour")} {i + 1}</span>
              </label>
            ))}
          </div>}
          {moves && !isOwn && (
            <button className="setting-row" role="switch" aria-checked={!!draft.move} onClick={() => setDraft({ ...draft, move: !draft.move })}>
              <span>{t("Bewegt sich im Spiel", "Moves in the game")}</span>
              <span className={"switch " + (draft.move ? "on" : "")}><i /></span>
            </button>
          )}
          <Step n={3}>{t("Ansehen und nutzen", "Look and use")}</Step>
          <button className="primary" disabled={inUse} onClick={() => void store({ ...choice, [slot.id]: wanted }, nextStart)}>
            <Check size={15} />
            {inUse ? t("Im Spiel aktiv", "Active in game") : t("Im Spiel nutzen", "Use in game")}
          </button>
          <div className="items-more">
            <button className="quiet-button" onClick={random}><Dices size={14} />{t("Zufall", "Surprise me")}</button>
            <button className="quiet-button" onClick={all}><Layers size={14} />{t("Für alle Items", "For all items")}</button>
            {used && (
              <button className="quiet-button" onClick={() => { const n = { ...choice }; delete n[slot.id]; void store(n, t("Dieses Item sieht wieder aus wie in Minecraft.", "This item looks like Minecraft again.")); }}><RotateCcw size={14} />{t("Minecraft-Look", "Minecraft look")}</button>
            )}
            {Object.keys(choice).length > 1 && (
              <button className="quiet-button" onClick={() => void store({}, t("Alle Items sehen wieder aus wie in Minecraft.", "All items look like Minecraft again."))}><RotateCcw size={14} />{t("Alle zurücksetzen", "Reset all")}</button>
            )}
          </div>
          <small className="muted" role="status">{note || t("Nur du siehst es, ab dem nächsten Spielstart.", "Only you see it, from the next game start.")}</small>
        </aside>
      </div>
      {pixels && <PixelEditor t={t} title={t("Selbst pixeln: ", "Paint pixels: ") + name(slot)} layers={pixels} onClose={() => setPixels(null)} onSave={savePixels} />}
    </div>
  );
}
