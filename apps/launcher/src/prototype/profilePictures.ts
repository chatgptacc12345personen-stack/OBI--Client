// Your own background picture per profile. It is made small and stays on this PC (localStorage).
import { useSyncExternalStore } from "react";

const KEY = "obi-profile-pictures";
const SIZE = 960; // twice as wide as a profile card
const MAX_FILE = 40 * 1024 * 1024;
export type Pictures = Record<string, string>;

/** What is stored, checked: only small pictures that came from savePicture. */
export function readPictures(raw: string | null): Pictures {
  try {
    const o = JSON.parse(raw || "{}");
    return Object.fromEntries(Object.entries(o && typeof o === "object" ? o : {}).filter(([, v]) => typeof v === "string" && /^data:image\/(webp|jpeg|png);base64,/.test(v))) as Pictures;
  } catch { return {}; }
}

let pictures: Pictures | null = null;
const listeners = new Set<() => void>();
const current = () => (pictures ??= readPictures(typeof localStorage === "undefined" ? null : localStorage.getItem(KEY)));

/** Throws "full" when there is no room left; the old pictures stay then. */
function store(next: Pictures) {
  try { localStorage.setItem(KEY, JSON.stringify(next)); } catch { throw new Error("full"); }
  pictures = next;
  listeners.forEach((f) => f());
}

export function removePicture(id: string) {
  const { [id]: gone, ...rest } = current();
  if (gone) store(rest);
}

/** A duplicated profile looks like the one it came from. */
export function copyPicture(from: string, to: string) {
  const p = current()[from];
  if (p) try { store({ ...current(), [to]: p }); } catch { /* no room: it gets one of OBI's pictures */ }
}

/** Throws "size", "format" or "full". */
export async function savePicture(id: string, file: File) {
  if (file.size > MAX_FILE) throw new Error("size");
  const bmp = await createImageBitmap(file).catch(() => { throw new Error("format"); });
  const s = Math.min(1, SIZE / bmp.width, SIZE / bmp.height), c = document.createElement("canvas");
  c.width = Math.max(1, Math.round(bmp.width * s));
  c.height = Math.max(1, Math.round(bmp.height * s));
  const g = c.getContext("2d")!;
  g.imageSmoothingQuality = "high";
  g.drawImage(bmp, 0, 0, c.width, c.height);
  bmp.close();
  store({ ...current(), [id]: c.toDataURL("image/webp", 0.82) });
}

export const usePictures = () => useSyncExternalStore((f) => { listeners.add(f); return () => { listeners.delete(f); }; }, current);