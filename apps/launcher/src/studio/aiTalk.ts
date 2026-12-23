// What the AI chats remember while OBI is open: the attached picture (shared by all Studio areas, so it has to
// be attached only once), its earlier versions, and the last wishes with the AI's answers. Nothing of this is
// written to disk; closing OBI or the X next to the picture forgets it.
import { useSyncExternalStore } from "react";
import * as api from "../api";
import { Attached, Cut, hasClear, pictureFromUrl } from "./picture";

interface Memory { pic: Attached | null; past: Attached[]; used: boolean }
let memory: Memory = { pic: null, past: [], used: false };
const MAX_PAST = 5, MAX_TALK = 6;
let talk: (api.AiSaid & { kind: api.AiKind; withPicture: boolean })[] = [];
const listeners = new Set<() => void>();
const set = (m: Memory) => { memory = m; listeners.forEach((f) => f()); };
const subscribe = (f: () => void) => { listeners.add(f); return () => { listeners.delete(f); }; };

/** A new picture starts a new conversation about it; null forgets the picture. */
export function rememberPicture(pic: Attached | null) {
  if (pic !== memory.pic) talk = talk.filter((x) => !x.withPicture);
  set({ pic, past: [], used: false });
}
/** Back to the picture before the AI's last change. */
export function undoPicture() {
  const past = memory.past.slice(), pic = past.pop();
  if (pic) set({ pic, past, used: true });
}
export function usePicture() {
  const m = useSyncExternalStore(subscribe, () => memory);
  return { pic: m.pic, changed: m.past.length > 0, remembered: m.used };
}

/** Wishes that help to understand the next one: those of this area, and all about the remembered picture. */
export const earlierFor = (kind: api.AiKind, withPicture: boolean): api.AiSaid[] =>
  talk.filter((x) => x.kind === kind || (withPicture && x.withPicture)).slice(-MAX_TALK).map(({ you, did }) => ({ you, did }));

export interface Answer {
  raw: Record<string, unknown>;
  /** the picture the answer is about (already changed, when the player wanted that) */
  pic?: Attached;
  /** the AI changed or painted a picture for this wish */
  painted?: Attached;
}
const WHOLE: Cut = { box: [0, 0, 100, 100], outline: [] };
type Paint = { how: "edit" | "new"; prompt: string; cutout: boolean };
const paintOf = (v: unknown): Paint | null => {
  const p = v as Paint | null;
  return p && typeof p === "object" && typeof p.prompt === "string" && p.prompt.trim() ? { how: p.how === "edit" ? "edit" : "new", prompt: p.prompt.trim().slice(0, 600), cutout: p.cutout === true } : null;
};

/** After the picture was changed: where is the figure now? A cut-out one fills the picture, an edited one stands where it stood. */
export function placeAfterPaint(raw: Record<string, unknown>, how: Paint["how"], alone: boolean): Record<string, unknown> {
  if (how === "edit" && !alone) return raw;
  const out = { ...raw };
  if ("cut" in out || out.use === "figure" || out.use === "keep" || out.use === "panorama") out.cut = WHOLE;
  if (Array.isArray(out.changes)) out.changes = (out.changes as Record<string, unknown>[]).map((c) => (c?.picture === "cutout" || c?.picture === "fill" ? { ...c, cut: WHOLE } : c));
  return out;
}

/**
 * One wish: the AI plans with the picture and what was said before; when the picture itself has to change,
 * it is changed in a second step (onPaint tells the chat, because that takes about ten seconds).
 */
export async function askAi(kind: api.AiKind, text: string, current: unknown, sees: boolean, onPaint?: () => void): Promise<Answer> {
  const pic = sees ? memory.pic : null, remembered = memory.used;
  const raw = (await api.aiDesign(kind, text, current, { image: pic?.url ?? null, remembered: !!pic && remembered, earlier: earlierFor(kind, !!pic) })) as Record<string, unknown>;
  const paint = paintOf(raw?.redraw);
  let out: Answer = { raw, pic: pic ?? undefined };
  if (paint && (pic || paint.how === "new")) {
    onPaint?.();
    const from = paint.how === "edit" ? pic : null, ratio = from ? from.pic.width / from.pic.height : kind === "sky" && !paint.cutout ? 2 : 1;
    const r = await api.aiPicture(paint.prompt, from?.url ?? null, paint.cutout, ratio, typeof raw.part === "string" ? raw.part : null);
    const painted = await pictureFromUrl(r.image, from?.name || text.slice(0, 40));
    // the player exchanged or removed the picture meanwhile: theirs stays
    if (memory.pic === pic) set({ pic: painted, past: pic ? [...memory.past, pic].slice(-MAX_PAST) : [], used: true });
    out = { raw: placeAfterPaint(raw, paint.how, hasClear(painted.pic)), pic: painted, painted };
  } else if (pic && memory.pic === pic && !memory.used) set({ ...memory, used: true });
  talk = [...talk, { kind, you: text, did: typeof raw?.reply === "string" ? raw.reply : "", withPicture: !!out.pic }].slice(-24);
  return out;
}
