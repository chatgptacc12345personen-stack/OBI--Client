// Small chat box shared by the newer Studio areas (crosshair, cape, sound, client preset): the player
// types a wish, the OBI AI (server-side key) answers with a design, OBI code checks it. Without the AI
// nothing is guessed from keywords: the chat says so and the controls below still work.
import { useEffect, useRef, useState } from "react";
import { Send, Wand2 } from "lucide-react";
import * as api from "../api";
import { fixTypos } from "./typos";
import PictureAttach, { pastePicture, pictureWish, useSeesPictures } from "./PictureAttach";
import { askAi, usePicture } from "./aiTalk";
import type { Attached } from "./picture";
import { Step } from "./More";
import { aiErrorNote, aiErrorText, QuotaLine, useCredits } from "./credits";

type T = (de: string, en: string) => string;
type Msg = { from: "you" | "onyx"; text: string; note?: string; image?: string };
/** ai = raw AI answer (null without AI), pic = the attached picture → reply text, or null when nothing changed. */
export type Handle = (text: string, ai: unknown | null, pic?: Attached) => string | null;

export function useAiReady(aiEnabled: boolean, kind?: api.AiKind) {
  const [ready, setReady] = useState(false);
  useEffect(() => { if (api.desktop && aiEnabled) api.aiStatus().then((s) => setReady(!!s?.ready && (!kind || !!s.kinds?.includes(kind)))).catch(() => setReady(false)); }, [aiEnabled, kind]);
  return api.desktop && aiEnabled && ready;
}

export default function AiChat({ t, kind, current, title, step = 1, examples, placeholder, aiReady, onWish }: {
  t: T; kind: api.AiKind; current: () => unknown; title?: string; step?: number; examples: [string, string][]; placeholder: string; aiReady: boolean; onWish: Handle;
}) {
  const de = t("de", "en") === "de";
  const [msgs, setMsgs] = useState<Msg[]>([]);
  const [input, setInput] = useState("");
  const [busy, setBusy] = useState(false);
  const { quota, refresh } = useCredits();
  const sees = useSeesPictures(kind, aiReady);
  const { pic, remembered } = usePicture();
  const [painting, setPainting] = useState(false);
  const freshPic = sees && !!pic && !remembered;
  const log = useRef<HTMLDivElement>(null);
  useEffect(() => { log.current?.scrollTo({ top: log.current.scrollHeight }); }, [msgs]);

  const send = async (raw?: string) => {
    const text = (raw ?? input).trim() || (freshPic ? pictureWish(t) : "");
    if (!text || busy) return;
    setInput("");
    setMsgs((m) => [...m, { from: "you", text, image: freshPic ? pic?.url : undefined }]);
    setBusy(true);
    const stop = (text: string, note?: string, image?: string) => { setBusy(false); setPainting(false); setMsgs((m) => [...m, { from: "onyx", text, note, image }]); };
    if (!aiReady) {
      stop(!api.desktop
        ? t("In der Browser-Vorschau gibt es keine KI. Im OBI-Launcher baut die KI hier dein Design.", "There is no AI in the browser preview. In the OBI launcher the AI builds your design here.")
        : t("Die OBI-KI ist gerade nicht erreichbar, darum habe ich nichts geändert.", "The OBI AI can't be reached right now, so nothing changed."));
      return;
    }
    let a: Awaited<ReturnType<typeof askAi>>;
    try { a = await askAi(kind, fixTypos(text), current(), sees, () => setPainting(true)); }
    catch (e) { refresh(); stop(aiErrorText(e, t, quota), aiErrorNote(e)); return; }
    const ai = a.raw;
    refresh();
    const built = onWish(fixTypos(text), ai, a.pic);
    const said = typeof ai?.reply === "string" && ai.reply.trim() ? ai.reply.trim() : null;
    stop(said ?? built ?? t("Die KI hat nichts geändert. Beschreib es ruhig genauer.", "The AI didn't change anything. Try describing it in more detail."), said ? built ?? undefined : undefined, a.painted?.url);
  };

  return (
    <>
      <Step n={step}>{title ?? t("Beschreib es oder wähl etwas aus", "Describe it or pick something")}</Step>
      <div className="chat-log" ref={log} aria-live="polite">
        {msgs.map((m, i) => (
          <div key={i} className={"chat-msg " + m.from}>{m.image && <img src={m.image} alt="" />}<span>{m.text}</span>{m.note && <small>{m.note}</small>}</div>
        ))}
        {busy && <div className="chat-msg onyx"><span>{painting ? t("Male das Bild, das dauert etwa 15 Sekunden …", "Painting the picture, this takes about 15 seconds …") : t("Baue …", "Building …")}</span></div>}
        {!msgs.length && !busy && (
          <div className="chat-examples">
            {examples.slice(0, 3).map(([d, e]) => <button key={d} className="quiet-button" onClick={() => send(de ? d : e)}><Wand2 size={13} />{de ? d : e}</button>)}
          </div>
        )}
      </div>
      {sees && <PictureAttach t={t} disabled={busy} />}
      <form className="chat-input" onSubmit={(e) => { e.preventDefault(); void send(); }}>
        <input value={input} maxLength={300} onChange={(e) => setInput(e.target.value)} onPaste={sees ? pastePicture : undefined} placeholder={placeholder} />
        <button className="launch" disabled={busy || (!input.trim() && !freshPic)} aria-label={t("Senden", "Send")}><Send size={15} /></button>
      </form>
      {!aiReady && <small className="muted chat-status">{!api.desktop ? t("Browser-Vorschau: ohne KI.", "Browser preview: no AI.") : t("KI aus oder nicht erreichbar.", "AI off or not reachable.")}</small>}
      <QuotaLine t={t} />
    </>
  );
}
