// OBI Premium (user decisions 2026-12-06): without Premium a player gets 3 AI requests per two weeks
// and cannot set anything by hand; Premium (4,99 €/month) opens every manual control and the AI with a
// limit of 25 requests per two weeks (user decision 2026-12-15). The plan and the key live bottom left above the language switch; the Studio
// only shows a slim hint. The AI server counts the requests; the launcher only shows the state.
import { createContext, ReactNode, useCallback, useContext, useEffect, useRef, useState } from "react";
import { Crown, KeyRound, Lock } from "lucide-react";
import * as api from "../api";

type T = (de: string, en: string) => string;
export interface PremiumState {
  premium: boolean;
  quota: api.AiQuota | null;
  refresh: () => void;
  planOpen: boolean;
  setPlanOpen: (v: boolean) => void;
}

// The browser preview is for development only and shows everything.
const Ctx = createContext<PremiumState>({ premium: !api.desktop, quota: null, refresh: () => {}, planOpen: false, setPlanOpen: () => {} });
export const usePremium = () => useContext(Ctx);

export function PremiumProvider({ children }: { children: ReactNode }) {
  const [quota, setQuota] = useState<api.AiQuota | null>(null);
  const [planOpen, setPlanOpen] = useState(false);
  const refresh = useCallback(() => { api.aiQuota().then(setQuota).catch(() => {}); }, []);
  useEffect(refresh, [refresh]);
  return <Ctx.Provider value={{ premium: !api.desktop || !!quota?.premium, quota, refresh, planOpen, setPlanOpen }}>{children}</Ctx.Provider>;
}

const day = (ms: number, de: boolean) => new Date(ms).toLocaleDateString(de ? "de-DE" : "en-GB", { day: "numeric", month: "long" });

/** Chat text for an AI error ("free-used" = free requests gone, "month-used" = Premium requests used up). */
export function aiErrorText(e: unknown, t: T, quota: api.AiQuota | null): string {
  const de = t("de", "en") === "de";
  const back = quota?.resetsAt ? (de ? ` (wieder ab ${day(quota.resetsAt, true)})` : ` (back on ${day(quota.resetsAt, false)})`) : "";
  if (String(e).includes("free-used"))
    return t(`Deine ${quota?.free ?? 3} kostenlosen KI-Anfragen sind aufgebraucht${back}. Mit OBI Premium geht es sofort weiter (unten links).`,
      `Your ${quota?.free ?? 3} free AI requests are used up${back}. OBI Premium continues right away (bottom left).`);
  if (String(e).includes("month-used"))
    return t(`Deine Premium-Anfragen sind aufgebraucht${back}.`, `Your Premium requests are used up${back}.`);
  if (String(e).includes("picture-premium"))
    return t("Bilder verändern und neu malen gehört zu OBI Premium (unten links). Es wurde nichts geändert.", "Changing and painting pictures is part of OBI Premium (bottom left). Nothing was changed.");
  if (String(e).includes("picture-budget"))
    return t("Für heute sind alle Bild-Änderungen aufgebraucht. Morgen geht es weiter, alles andere kann die KI noch.", "All picture changes for today are used up. It continues tomorrow; the AI can still do everything else.");
  if (String(e).includes("picture-blocked"))
    return t("Diese Änderung am Bild macht die Bild-KI nicht. Beschreib es bitte anders.", "The picture AI does not make this change. Please describe it differently.");
  return t("Die KI hat gerade nicht geantwortet, darum habe ich nichts geändert.", "The AI didn't answer, so nothing changed.");
}

/** Small line under an error: the technical text, unless the chat text says it all. */
export const aiErrorNote = (e: unknown) => (/free-used|month-used|picture-/.test(String(e)) ? undefined : String(e).slice(0, 120));

/** Short plan text: "Free · 2/3", "Premium · 280/300", "Premium · unbegrenzt". */
function planText(q: api.AiQuota | null, t: T): { name: string; detail: string } {
  if (!api.desktop) return { name: t("Vorschau", "Preview"), detail: t("alles offen", "all open") };
  if (!q) return { name: t("Tarif", "Plan"), detail: t("offline", "offline") };
  if (q.plan === "owner" || (q.premium && q.left == null)) return { name: "Premium", detail: t("unbegrenzt", "unlimited") };
  if (q.premium) return { name: "Premium", detail: `${q.left ?? 0}/${q.limit ?? "?"}` };
  return { name: "Free", detail: `${q.left ?? 0}/${q.limit ?? q.free}` };
}

/** Small line under a chat: requests left. */
export function QuotaLine({ t }: { t: T }) {
  const { premium, quota } = usePremium();
  if (!api.desktop || !quota) return null;
  const de = t("de", "en") === "de";
  const when = quota.resetsAt ? day(quota.resetsAt, de) : "";
  if (premium && quota.left == null) return <small className="quota-line premium"><Crown size={12} />{t("Premium · unbegrenzt", "Premium · unlimited")}</small>;
  if (premium) return <small className="quota-line premium"><Crown size={12} />{t(`Premium · noch ${quota.left} KI-Anfragen bis ${when}`, `Premium · ${quota.left} AI requests left until ${when}`)}</small>;
  return <small className="quota-line">{t(`Noch ${quota.left ?? 0} von ${quota.free} kostenlosen KI-Anfragen, neu ab ${when}`, `${quota.left ?? 0} of ${quota.free} free AI requests left, new on ${when}`)}</small>;
}

/** Manual controls: open with Premium, otherwise one slim line that points to the plan bottom left. */
export function PremiumLock({ t, children }: { t: T; children: ReactNode }) {
  const { premium, setPlanOpen } = usePremium();
  if (premium) return <>{children}</>;
  return (
    <div className="premium-lock">
      <Lock size={13} />
      <span>{t("Selbst einstellen geht mit OBI Premium. Die KI baut es dir auch so.", "Setting it yourself needs OBI Premium. The AI builds it for you anyway.")}</span>
      <button className="link-button" onClick={() => setPlanOpen(true)}>{t("Tarif ansehen", "See plan")}</button>
      <button className="link-button" onClick={() => void api.openSite("premium.html")}>{t("Was ist Premium?", "What is Premium?")}</button>
    </div>
  );
}

/** Bottom left above the language: current plan; opens a small panel to redeem or remove a key. */
export function PlanButton({ t }: { t: T }) {
  const { quota, refresh, planOpen, setPlanOpen, premium } = usePremium();
  const [key, setKey] = useState("");
  const [msg, setMsg] = useState("");
  const box = useRef<HTMLDivElement>(null);
  const [at, setAt] = useState<{ left: number; bottom: number } | null>(null);
  const p = planText(quota, t);
  useEffect(() => {
    if (!planOpen) return;
    refresh();
    // fixed position next to the button, so the rail's clipping never cuts the panel
    const r = box.current?.getBoundingClientRect();
    if (r) setAt({ left: Math.max(8, r.left), bottom: Math.max(8, window.innerHeight - r.top + 8) });
    const esc = (e: KeyboardEvent) => e.key === "Escape" && setPlanOpen(false);
    const out = (e: MouseEvent) => box.current && !box.current.contains(e.target as Node) && setPlanOpen(false);
    window.addEventListener("keydown", esc);
    window.addEventListener("mousedown", out);
    return () => { window.removeEventListener("keydown", esc); window.removeEventListener("mousedown", out); };
  }, [planOpen, refresh, setPlanOpen]);
  const save = async (k: string) => {
    try {
      const q = await api.premiumSet(k.trim());
      refresh();
      setKey("");
      setMsg(!k.trim() ? t("Schlüssel entfernt.", "Key removed.") : q.premium ? t("Premium aktiv. Viel Spaß!", "Premium active. Have fun!") : t("Dieser Schlüssel ist nicht gültig.", "This key is not valid."));
    } catch (e) { setMsg(String(e).slice(0, 120)); }
  };
  const de = t("de", "en") === "de";
  return (
    <div className="plan-wrap" ref={box}>
      <button className={"lang plan-button" + (premium && api.desktop ? " premium" : "")} aria-expanded={planOpen} aria-label={t("Dein Tarif", "Your plan")}
        title={t("Tarif und Premium-Schlüssel", "Plan and Premium key")} onClick={() => setPlanOpen(!planOpen)}>
        <Crown size={15} strokeWidth={1.75} />
        <span>{p.name} <small>{p.detail}</small></span>
      </button>
      {planOpen && (
        <div className="plan-pop" style={at ?? undefined} role="dialog" aria-label={t("Dein Tarif", "Your plan")}>
          <strong><Crown size={14} />{premium && api.desktop ? "OBI Premium" : api.desktop ? "OBI Free" : t("Browser-Vorschau", "Browser preview")}</strong>
          {!api.desktop ? (
            <p>{t("Tarif und Schlüssel gibt es in der OBI-App.", "Plan and key are in the OBI app.")}</p>
          ) : !quota ? (
            <p>{t("Der KI-Server ist gerade nicht erreichbar.", "The AI server can't be reached right now.")}</p>
          ) : quota.premium ? (
            <p>{quota.left == null ? t("Unbegrenzte KI-Anfragen, alle Regler offen.", "Unlimited AI requests, every control open.")
              : t(`Noch ${quota.left} von ${quota.limit} KI-Anfragen bis ${quota.resetsAt ? day(quota.resetsAt, true) : "?"}. Alle Regler offen, die KI darf im Web nachschlagen.`,
                `${quota.left} of ${quota.limit} AI requests left until ${quota.resetsAt ? day(quota.resetsAt, false) : "?"}. Every control open, the AI may look things up on the web.`)}</p>
          ) : (
            <p>{t(`${quota.left ?? 0} von ${quota.free} kostenlosen KI-Anfragen übrig${quota.resetsAt ? `, neu ab ${day(quota.resetsAt, true)}` : ""}. Premium für 4,99 € im Monat: alles selbst einstellen, 25 KI-Anfragen in zwei Wochen, Websuche.`,
              `${quota.left ?? 0} of ${quota.free} free AI requests left${quota.resetsAt ? `, new on ${day(quota.resetsAt, de)}` : ""}. Premium for €4.99 a month: set everything yourself, 25 AI requests every two weeks, web lookups.`)}</p>
          )}
          {quota?.keyRejected && <p className="muted">{t("Dein gespeicherter Schlüssel wird nicht mehr angenommen.", "Your saved key is no longer accepted.")}</p>}
          {api.desktop && (
            <form onSubmit={(e) => { e.preventDefault(); void save(key); }}>
              <KeyRound size={14} />
              <input value={key} onChange={(e) => setKey(e.target.value)} placeholder={t("Premium-Schlüssel", "Premium key")} maxLength={128} aria-label={t("Premium-Schlüssel", "Premium key")} />
              <button className="quiet-button" disabled={!key.trim()}>{t("Einlösen", "Redeem")}</button>
            </form>
          )}
          {!(premium && api.desktop) && (
            <div className="plan-links">
              <button className="quiet-button" onClick={() => void api.openSite("kauf.html?was=premium")}>{t("Premium holen", "Get Premium")}</button>
              <button className="link-button" onClick={() => void api.openSite("premium.html")}>{t("Was ist Premium?", "What is Premium?")}</button>
            </div>
          )}
          {quota?.hasKey && <button className="link-button" onClick={() => void save("")}>{t("Schlüssel entfernen", "Remove key")}</button>}
          {msg && <small>{msg}</small>}
        </div>
      )}
    </div>
  );
}
