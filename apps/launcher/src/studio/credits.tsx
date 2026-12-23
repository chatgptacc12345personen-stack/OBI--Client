// Credits and the AI (user decisions 2026-12-18 and 2026-12-22): OBI Premium is gone. Everything can be set by hand, 20
// AI requests every 30 days are free, after that a wish costs credits. Credits are only taken when the player switched
// that on here, which also connects his Minecraft account to the OBI server. Balance and requests are counted by the
// servers; the launcher only shows them. The button lives bottom left above the language switch.
import { createContext, ReactNode, useCallback, useContext, useEffect, useRef, useState } from "react";
import { Gem, KeyRound } from "lucide-react";
import * as api from "../api";
import { explain } from "../errors";

type T = (de: string, en: string) => string;
export interface CreditsState {
  quota: api.AiQuota | null;
  refresh: () => void;
  open: boolean;
  setOpen: (v: boolean) => void;
}

const Ctx = createContext<CreditsState>({ quota: null, refresh: () => {}, open: false, setOpen: () => {} });
export const useCredits = () => useContext(Ctx);

export function CreditsProvider({ children }: { children: ReactNode }) {
  const [quota, setQuota] = useState<api.AiQuota | null>(null);
  const [open, setOpen] = useState(false);
  const refresh = useCallback(() => { api.aiQuota().then(setQuota).catch(() => {}); }, []);
  useEffect(refresh, [refresh]);
  return <Ctx.Provider value={{ quota, refresh, open, setOpen }}>{children}</Ctx.Provider>;
}

const day = (ms: number, de: boolean) => new Date(ms).toLocaleDateString(de ? "de-DE" : "en-GB", { day: "numeric", month: "long" });
const num = (n: number, de: boolean) => n.toLocaleString(de ? "de-DE" : "en-GB");
/** This key (OBI team, or from the time of OBI Premium) has its own requests and pays no credits. */
const hasKey = (q: api.AiQuota | null) => !!q?.premium;

/** Chat text for an AI error. The codes come from services/ai-worker. */
export function aiErrorText(e: unknown, t: T, quota: api.AiQuota | null): string {
  const de = t("de", "en") === "de", s = String(e);
  const back = quota?.resetsAt ? (de ? ` (neue ab ${day(quota.resetsAt, true)})` : ` (new ones on ${day(quota.resetsAt, false)})`) : "";
  if (s.includes("credits-needed"))
    return quota?.credits == null
      ? t("Dafür braucht die KI Credits, aber dein Konto ist gerade nicht verbunden. Schau unten links bei „Schlüssel einlösen“ nach.", "The AI needs credits for this, but your account is not connected right now. Have a look at “Redeem key”, bottom left.")
      : t(`Dafür reichen deine ${num(quota.credits, true)} Credits nicht. Mehr gibt es durchs Spielen im OBI Pass oder auf der Webseite (unten links).`, `Your ${num(quota.credits, false)} credits are not enough for this. Earn more by playing (OBI Pass) or get them on the website (bottom left).`);
  if (s.includes("free-used"))
    return t(`Deine ${quota?.free ?? 20} kostenlosen KI-Anfragen sind aufgebraucht${back}. Mit Credits geht es sofort weiter, das schaltest du unten links ein.`,
      `Your ${quota?.free ?? 20} free AI requests are used up${back}. With credits it continues right away; switch that on bottom left.`);
  if (s.includes("month-used"))
    return t(`Die KI-Anfragen deines Schlüssels sind aufgebraucht${back}.`, `The AI requests of your key are used up${back}.`);
  if (s.includes("credits-off") || s.includes("picture-premium"))
    return t(`Bilder verändern und neu malen kostet ${quota?.prices?.picture ?? 40} Credits. Das schaltest du unten links ein. Es wurde nichts geändert.`, `Changing and painting pictures costs ${quota?.prices?.picture ?? 40} credits. Switch that on bottom left. Nothing was changed.`);
  if (s.includes("picture-budget"))
    return t("Für heute sind alle Bild-Änderungen aufgebraucht. Morgen geht es weiter, alles andere kann die KI noch.", "All picture changes for today are used up. It continues tomorrow; the AI can still do everything else.");
  if (s.includes("picture-blocked"))
    return t("Diese Änderung am Bild macht die Bild-KI nicht. Beschreib es bitte anders.", "The picture AI does not make this change. Please describe it differently.");
  return t("Die KI hat gerade nicht geantwortet, darum habe ich nichts geändert.", "The AI didn't answer, so nothing changed.");
}

/** Small line under an error: the technical text, unless the chat text says it all. */
export const aiErrorNote = (e: unknown) => (/free-used|month-used|picture-|credits-/.test(String(e)) ? undefined : String(e).slice(0, 120));

/** Small line under a chat: what the next wish costs. */
export function QuotaLine({ t }: { t: T }) {
  const { quota: q } = useCredits();
  if (!api.desktop || !q) return null;
  const de = t("de", "en") === "de", when = q.resetsAt ? day(q.resetsAt, de) : "";
  if (hasKey(q)) return <small className="quota-line">{q.left == null ? t("KI-Anfragen: unbegrenzt", "AI requests: unlimited") : t(`Noch ${q.left} KI-Anfragen bis ${when}`, `${q.left} AI requests left until ${when}`)}</small>;
  if (q.left || !q.prices || !q.payOn || q.credits == null) return <small className="quota-line">{t(`Noch ${q.left ?? 0} von ${q.free} kostenlosen KI-Anfragen, neu ab ${when}`, `${q.left ?? 0} of ${q.free} free AI requests left, new on ${when}`)}</small>;
  return <small className="quota-line credits"><Gem size={12} />{t(`${num(q.credits, true)} Credits · eine KI-Anfrage kostet ${q.prices.normal}`, `${num(q.credits, false)} credits · one AI request costs ${q.prices.normal}`)}</small>;
}

const REDEEM: Record<string, [string, string]> = {
  bad_code: ["Diesen Code gibt es nicht. Schau ihn dir noch einmal genau an.", "There is no such code. Please check it again."],
  used_code: ["Dieser Code wurde schon eingelöst.", "This code has already been redeemed."],
  rate_limited: ["Zu viele Versuche. Warte bitte eine Stunde.", "Too many tries. Please wait an hour."],
  "Sign in": ["Melde dich zuerst mit deinem Minecraft-Konto an.", "Sign in with your Minecraft account first."],
};
const problem = (e: unknown, t: T) => {
  const hit = Object.entries(REDEEM).find(([k]) => String(e).includes(k));
  return hit ? t(...hit[1]) : t("Der OBI-Server hat nicht geantwortet. Versuch es gleich noch einmal.", "The OBI server didn't answer. Please try again in a moment.");
};

/** Bottom left above the language: free AI requests and credits; opens a small panel. */
export function CreditsButton({ t }: { t: T }) {
  const { quota: q, refresh, open, setOpen } = useCredits();
  const de = t("de", "en") === "de";
  const [code, setCode] = useState("");
  const [msg, setMsg] = useState("");
  const [busy, setBusy] = useState(false);
  const box = useRef<HTMLDivElement>(null);
  const [at, setAt] = useState<{ left: number; bottom: number } | null>(null);
  useEffect(() => {
    if (!open) return;
    refresh();
    // fixed position next to the button, so the rail's clipping never cuts the panel
    const r = box.current?.getBoundingClientRect();
    if (r) setAt({ left: Math.max(8, r.left), bottom: Math.max(8, window.innerHeight - r.top + 8) });
    const esc = (e: KeyboardEvent) => e.key === "Escape" && setOpen(false);
    const out = (e: MouseEvent) => box.current && !box.current.contains(e.target as Node) && setOpen(false);
    window.addEventListener("keydown", esc);
    window.addEventListener("mousedown", out);
    return () => { window.removeEventListener("keydown", esc); window.removeEventListener("mousedown", out); };
  }, [open, refresh, setOpen]);
  const run = async (f: () => Promise<string>) => {
    setBusy(true);
    setMsg("");
    try { setMsg(await f()); } catch (e) { setMsg(problem(e, t)); }
    setBusy(false);
    refresh();
  };
  const redeem = (k: string) => run(async () => {
    const r = await api.creditsRedeem(k);
    setCode("");
    if (r.credits != null) return t(`Eingelöst. Du hast jetzt ${num(r.credits, true)} Credits.`, `Redeemed. You have ${num(r.credits, false)} credits now.`);
    return r.key ? t("Schlüssel gespeichert.", "Key saved.") : t("Dieser Code ist nicht gültig.", "This code is not valid.");
  });
  const pay = (on: boolean) => run(async () => { await api.aiPaySet(on); return ""; });
  const detail = !api.desktop ? t("Vorschau", "preview") : !q ? t("offline", "offline")
    : q.credits != null ? num(q.credits, de) + " Credits"
    : hasKey(q) && q.left == null ? t("KI unbegrenzt", "AI unlimited") : t(`KI ${q.left ?? 0} frei`, `AI ${q.left ?? 0} free`);
  return (
    <div className="plan-wrap" ref={box}>
      <button className="lang plan-button" aria-expanded={open} aria-label={t("Schlüssel einlösen", "Redeem key")} title={t("Schlüssel einlösen, Credits und KI-Anfragen", "Redeem a key, credits and AI requests")} onClick={() => setOpen(!open)}>
        <KeyRound size={15} strokeWidth={1.75} />
        <span>{t("Schlüssel einlösen", "Redeem key")}<small>{detail}</small></span>
      </button>
      {open && (
        <div className="plan-pop" style={at ?? undefined} role="dialog" aria-label={t("Schlüssel einlösen", "Redeem key")}>
          <strong><KeyRound size={14} />{t("Schlüssel einlösen", "Redeem key")}</strong>
          {api.desktop && <>
            <form onSubmit={(e) => { e.preventDefault(); void redeem(code.trim()); }}>
              <input value={code} onChange={(e) => setCode(e.target.value)} placeholder="XXXX-XXXX-XXXX-XXXX-XXXX" maxLength={128} autoFocus spellCheck={false} aria-label={t("Schlüssel", "Key")} />
              <button className="primary" disabled={busy || !code.trim()}>{t("Einlösen", "Redeem")}</button>
            </form>
            {msg && <small role="status">{msg}</small>}
            <small className="muted">{t("OBI erkennt selbst, wofür dein Schlüssel ist.", "OBI finds out by itself what your key is for.")}</small>
          </>}
          <hr />
          <strong><Gem size={14} />{q?.credits != null ? t(`${num(q.credits, true)} Credits`, `${num(q.credits, false)} credits`) : "Credits"}</strong>
          {!api.desktop ? <p>{t("Dein Guthaben siehst du in der OBI-App.", "You see your balance in the OBI app.")}</p>
            : !q ? <p>{t("Der KI-Server ist gerade nicht erreichbar.", "The AI server can't be reached right now.")}</p>
            : hasKey(q) ? <p>{q.left == null ? t("Dein Schlüssel hat keine Grenze bei KI-Anfragen.", "Your key has no limit on AI requests.") : t(`Dein Schlüssel hat noch ${q.left} von ${q.limit} KI-Anfragen bis ${q.resetsAt ? day(q.resetsAt, true) : "?"}.`, `Your key has ${q.left} of ${q.limit} AI requests left until ${q.resetsAt ? day(q.resetsAt, false) : "?"}.`)}</p>
            : <p>{t(`${q.left ?? 0} von ${q.free} kostenlosen KI-Anfragen übrig${q.resetsAt ? `, neu ab ${day(q.resetsAt, true)}` : ""}.`, `${q.left ?? 0} of ${q.free} free AI requests left${q.resetsAt ? `, new on ${day(q.resetsAt, false)}` : ""}.`)}</p>}
          {q?.prices && !hasKey(q) && <>
            <button className="setting-row" role="switch" aria-checked={!!q.payOn} disabled={busy} onClick={() => void pay(!q.payOn)}>
              <span>{t("Credits für die KI benutzen", "Use credits for the AI")}</span>
              <span className={"switch " + (q.payOn ? "on" : "")}><i /></span>
            </button>
            <p>{t(`Erst wenn nichts Kostenloses mehr übrig ist: ${q.prices.normal} Credits pro Anfrage. Mit Websuche ${q.prices.web}, mit einem Bild ${q.prices.picture}. Klappt etwas nicht, kostet es nichts.`,
              `Only when nothing free is left: ${q.prices.normal} credits per request. With a web lookup ${q.prices.web}, with a picture ${q.prices.picture}. If it fails, it costs nothing.`)}</p>
            {!q.payOn ? <p className="muted">{t("Beim Einschalten verbindet OBI dein Minecraft-Konto mit dem OBI-Server, damit er dein Guthaben kennt.", "Switching it on connects your Minecraft account to the OBI server, so it knows your balance.")}</p>
              : q.credits == null && <p className="muted">{t("Dein Konto ist gerade nicht verbunden. Bist du im Launcher angemeldet?", "Your account is not connected right now. Are you signed in to the launcher?")}</p>}
          </>}
          {q?.keyRejected && <p className="muted">{t("Dein gespeicherter Schlüssel ist abgelaufen.", "Your saved key has run out.")}</p>}
          <div className="plan-links">
            <button className="quiet-button" onClick={() => void api.openSite("credits.html")}>{t("Credits holen", "Get credits")}</button>
            {q?.hasKey && <button className="link-button" onClick={() => void redeem("")}>{t("Schlüssel entfernen", "Remove key")}</button>}
          </div>
          <small className="muted">{t("Verdienen kannst du sie auch: durchs Spielen im OBI Pass.", "You can earn them too: by playing, in the OBI Pass.")}</small>
        </div>
      )}
    </div>
  );
}
