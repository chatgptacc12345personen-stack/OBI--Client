// The picture button of the AI chats: attach a picture once and keep talking about it. It stays (also in the
// other Studio areas) until the player removes it; a change by the AI can be taken back.
import { ClipboardEvent, useEffect, useRef, useState } from "react";
import { ImagePlus, Undo2, X } from "lucide-react";
import * as api from "../api";
import { rememberPicture, undoPicture, usePicture } from "./aiTalk";
import { PICTURE_ACCEPT, readPicture } from "./picture";

type T = (de: string, en: string) => string;
/** Kinds where a picture helps (a sound or a setting cannot look like one). */
const KINDS: api.AiKind[] = ["items", "sky", "skin", "tool", "sword", "cape", "crosshair"];

/** Can the AI server look at pictures for this kind? */
export function useSeesPictures(kind: api.AiKind, aiReady: boolean) {
  const [on, setOn] = useState(false);
  useEffect(() => {
    if (!aiReady || !KINDS.includes(kind)) return setOn(false);
    let live = true;
    api.aiStatus().then((s) => live && setOn(!!s?.images)).catch(() => {});
    return () => { live = false; };
  }, [kind, aiReady]);
  return on;
}

export const pictureWish = (t: T) => t("Mach etwas Passendes aus dem Bild.", "Make something that fits out of the picture.");

/** Ctrl+V in the text field attaches a copied picture. */
export const pastePicture = (e: ClipboardEvent) => {
  const f = [...e.clipboardData.files].find((x) => x.type.startsWith("image/"));
  if (!f) return;
  e.preventDefault();
  readPicture(f).then((p) => rememberPicture({ ...p, name: "" })).catch(() => {});
};

export default function PictureAttach({ t, disabled }: { t: T; disabled?: boolean }) {
  const { pic: value, changed, remembered } = usePicture();
  const file = useRef<HTMLInputElement>(null);
  const [error, setError] = useState("");
  const take = async (f: File | undefined) => {
    if (!f) return;
    setError("");
    try { rememberPicture(await readPicture(f)); }
    catch (e) { setError(e instanceof Error && e.message === "size" ? t("Das Bild ist zu groß.", "The picture is too large.") : t("Dieses Bild kann ich nicht lesen. Geht: JPG, PNG, WebP.", "I can't read this picture. Works: JPG, PNG, WebP.")); }
  };
  return (
    <div className="chat-picture">
      <button type="button" className="quiet-button" disabled={disabled} onClick={() => file.current?.click()}><ImagePlus size={14} />{value ? t("Anderes Bild", "Other picture") : t("Bild dazu", "Add a picture")}</button>
      {value && (
        <span className="chat-picture-chip">
          <img src={value.url} alt="" />
          <span>{value.name || t("Bild", "Picture")}</span>
          {changed && <button type="button" disabled={disabled} aria-label={t("Letzte Änderung am Bild zurücknehmen", "Take back the last change to the picture")} title={t("Letzte Änderung am Bild zurücknehmen", "Take back the last change to the picture")} onClick={undoPicture}><Undo2 size={13} /></button>}
          <button type="button" disabled={disabled} aria-label={t("Bild vergessen", "Forget picture")} title={t("Bild vergessen", "Forget picture")} onClick={() => rememberPicture(null)}><X size={13} /></button>
        </span>
      )}
      <input ref={file} type="file" accept={PICTURE_ACCEPT} hidden onChange={(e) => { void take(e.target.files?.[0]); e.target.value = ""; }} />
      {(error || value) && <small className="muted">{error || (remembered
        ? t("Ich merke mir das Bild. Schreib einfach, was anders werden soll.", "I remember the picture. Just write what should change.")
        : t("Eine kleine Kopie geht bei jedem Wunsch an die KI von OpenAI. OBI speichert sie nicht.", "A small copy goes to OpenAI's AI with every wish. OBI does not store it."))}</small>}
    </div>
  );
}