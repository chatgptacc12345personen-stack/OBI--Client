import { useEffect, useRef, useState } from "react";
import { Check, Info, LoaderCircle, X } from "lucide-react";
import logo from "../../../assets/branding/onyx.svg";
import { explain } from "./errors";
import * as api from "./api";

// Mirrors onyx_authentication::STAGES (after the browser step).
const STAGES: [string, string, string][] = [
  ["browser", "Im Browser anmelden", "Sign in in your browser"],
  ["microsoft", "Microsoft-Konto bestätigen", "Confirm Microsoft account"],
  ["xbox", "Xbox Live", "Xbox Live"],
  ["xsts", "Xbox-Berechtigung", "Xbox authorization"],
  ["minecraft", "Minecraft-Zugang & Besitz", "Minecraft access & ownership"],
  ["profile", "Minecraft-Profil laden", "Load Minecraft profile"],
];

export function AccountDialog({
  status,
  onUpdate,
  onClose,
  en,
}: {
  status: api.AuthStatus;
  onUpdate: (s: api.AuthStatus) => void;
  onClose: () => void;
  en: boolean;
}) {
  const [busy, setBusy] = useState(false);
  const [stage, setStage] = useState<string | null>(null);
  const [failedAt, setFailedAt] = useState<string | null>(null);
  const [done, setDone] = useState(false);
  const [error, setError] = useState("");
  const t = (de: string, english: string) => (en ? english : de);
  const busyRef = useRef(false);
  busyRef.current = busy;
  const dialogRef = useRef<HTMLElement>(null);

  // Closing the dialog only cancels a sign-in that is still waiting for the browser.
  useEffect(
    () => () => {
      if (busyRef.current) void api.cancelSignIn();
    },
    [],
  );
  useEffect(() => {
    const origin = document.activeElement as HTMLElement | null;
    const key = (e: KeyboardEvent) => {
      const dialog = dialogRef.current;
      if (e.key === "Escape" && !busyRef.current) onClose();
      if (e.key === "Tab" && dialog) {
        const items = Array.from(
          dialog.querySelectorAll<HTMLElement>("button:not(:disabled),a[href],input:not(:disabled)"),
        );
        const first = items[0],
          last = items[items.length - 1];
        if (e.shiftKey && document.activeElement === first) {
          e.preventDefault();
          last?.focus();
        } else if (!e.shiftKey && document.activeElement === last) {
          e.preventDefault();
          first?.focus();
        }
      }
    };
    document.addEventListener("keydown", key);
    return () => {
      document.removeEventListener("keydown", key);
      origin?.focus();
    };
  }, []);

  async function action(kind: "login" | "restore" | "logout") {
    setError("");
    setFailedAt(null);
    setDone(false);
    setBusy(true);
    let current: string | null = kind === "login" ? "browser" : null;
    setStage(current);
    try {
      if (kind === "logout") {
        await api.signOut();
        onUpdate({ ...status, account: null });
      } else {
        const account =
          kind === "login"
            ? await api.signIn((s) => {
                current = s;
                setStage(s);
              })
            : await api.restoreAccount();
        onUpdate({ ...status, account });
        if (!account) setError(t("Keine gespeicherte Anmeldung vorhanden.", "No saved sign-in found."));
        else {
          setDone(true);
          setTimeout(onClose, 1400);
        }
      }
    } catch (e) {
      setFailedAt(current);
      setError(explain(e, en ? "en" : "de"));
    } finally {
      setBusy(false);
    }
  }

  const index = stage ? STAGES.findIndex(([k]) => k === stage) : -1;
  const showSteps = stage !== null;

  return (
    <div className="overlay" onClick={() => !busy && onClose()}>
      <section
        ref={dialogRef}
        className="dialog account-dialog"
        role="dialog"
        aria-modal="true"
        aria-labelledby="auth-title"
        onClick={(e) => e.stopPropagation()}
      >
        <img src={logo} width="48" alt="OBI" />
        <h2 id="auth-title">{t("Dein Minecraft-Konto", "Your Minecraft account")}</h2>
        {!status.configured ? (
          <>
            <p>
              {api.desktop
                ? t(
                    "Die Anmeldung ist in diesem Build nicht eingerichtet (keine Microsoft-App-ID).",
                    "Sign-in is not configured in this build (no Microsoft app ID).",
                  )
                : t(
                    "Die Browser-Vorschau kann keine Microsoft-Anmeldung durchführen. Verwende dafür die Desktop-App.",
                    "Browser preview cannot sign in with Microsoft. Use the desktop app.",
                  )}
            </p>
            <button className="primary" disabled>
              <span className="microsoft-mark" aria-hidden="true" />
              {t("Mit Microsoft anmelden", "Sign in with Microsoft")}
            </button>
            <div className="auth-block">
              <Info size={20} />
              {t("Kein Konto verbunden. Kein Spielstart möglich.", "No account connected. Launch unavailable.")}
            </div>
          </>
        ) : (
          <>
            <p>
              {status.account
                ? t(`Verbunden als ${status.account.name}.`, `Connected as ${status.account.name}.`)
                : t(
                    "Die Anmeldung läuft in deinem Browser bei Microsoft. OBI sieht dein Passwort nie.",
                    "Sign-in happens with Microsoft in your browser. OBI never sees your password.",
                  )}
            </p>
            {showSteps && (
              <ol className="auth-steps" aria-live="polite">
                {STAGES.map(([key, de, eng], i) => {
                  const state =
                    failedAt === key
                      ? "failed"
                      : done || i < index
                        ? "done"
                        : i === index && busy
                          ? "active"
                          : "todo";
                  return (
                    <li key={key} className={state}>
                      <span className="step-icon" aria-hidden="true">
                        {state === "done" ? (
                          <Check size={13} strokeWidth={3} />
                        ) : state === "active" ? (
                          <LoaderCircle size={14} />
                        ) : state === "failed" ? (
                          <X size={13} strokeWidth={3} />
                        ) : null}
                      </span>
                      {t(de, eng)}
                      {key === "browser" && state === "active" && (
                        <small>{t("Danach zurück zu OBI wechseln", "Then return to OBI")}</small>
                      )}
                    </li>
                  );
                })}
              </ol>
            )}
            {done && (
              <div className="auth-block success" role="status">
                <Check size={18} />
                {t("Angemeldet. Viel Spaß!", "Signed in. Have fun!")}
              </div>
            )}
            {!busy && !done && (
              <div className="account-actions">
                <button className="primary" onClick={() => void action("login")}>
                  <span className="microsoft-mark" aria-hidden="true" />
                  {status.account
                    ? t("Konto wechseln", "Switch account")
                    : error
                      ? t("Erneut anmelden", "Sign in again")
                      : t("Mit Microsoft anmelden", "Sign in with Microsoft")}
                </button>
                {!status.account && (
                  <button onClick={() => void action("restore")}>
                    {t("Gespeicherte Anmeldung laden", "Restore saved sign-in")}
                  </button>
                )}
                {status.account && (
                  <button onClick={() => void action("logout")}>{t("Abmelden", "Sign out")}</button>
                )}
              </div>
            )}
          </>
        )}
        {error && (
          <div className="message error" role="alert">
            {error}
          </div>
        )}
        <p className="subtle">
          {t(
            "Refresh-Tokens bleiben im Windows-Anmeldeinformationsmanager. Profile enthalten keine Zugangsdaten.",
            "Refresh tokens stay in Windows Credential Manager. Profiles contain no credentials.",
          )}
        </p>
        <button
          autoFocus
          onClick={() => {
            if (busy) void api.cancelSignIn();
            else onClose();
          }}
        >
          {busy ? t("Anmeldung abbrechen", "Cancel sign-in") : t("Schließen", "Close")}
        </button>
      </section>
    </div>
  );
}
