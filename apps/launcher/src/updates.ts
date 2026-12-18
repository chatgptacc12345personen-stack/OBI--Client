// In-app updates via the official Tauri updater. Packages are signed with the
// OBI key; the app refuses anything that does not match the built-in public key.
import { useCallback, useEffect, useRef, useState } from "react";
import { invoke } from "@tauri-apps/api/core";
import { getVersion } from "@tauri-apps/api/app";
import { check, type Update } from "@tauri-apps/plugin-updater";
import { relaunch } from "@tauri-apps/plugin-process";
import { desktop, openSite } from "./api";

/** OBI also looks while it stays open, for example behind the game. */
const EVERY = 30 * 60_000;
const TOLD = "obi-update-told";
/** True exactly once per version: the big message must never nag. */
export function firstTime(version: string): boolean {
  if (localStorage.getItem(TOLD) === version) return false;
  localStorage.setItem(TOLD, version);
  return true;
}

export type UpdatePhase = "off" | "idle" | "checking" | "none" | "available" | "downloading" | "installing" | "error";
export interface UpdateState {
  phase: UpdatePhase;
  /** Version on offer. */
  next?: string;
  notes?: string;
  pct?: number | null;
  error?: string;
  /** The ZIP version cannot install by itself: the button opens the download page. */
  portable?: boolean;
}

export function useUpdater(en = false) {
  const [current, setCurrent] = useState("");
  const [state, setState] = useState<UpdateState>({ phase: desktop ? "idle" : "off" });
  const pending = useRef<Update | null>(null);
  const installing = useRef(false);
  const zip = useRef(false);
  /** The big message for a version nobody was told about yet. */
  const [news, setNews] = useState(false);
  const english = useRef(en);
  english.current = en;

  const find = useCallback(async (silent = false) => {
    if (installing.current) return;
    // the quiet check must not make a found update flicker away
    if (!silent) setState({ phase: "checking" });
    try {
      const update = await check({ timeout: 20000 });
      if (installing.current) return;
      pending.current = update;
      if (update && firstTime(update.version)) {
        setNews(true);
        // Windows message too: OBI is often hidden behind the game. It may be switched off in Windows.
        void invoke("update_alert", { version: update.version, en: english.current }).catch(() => {});
      }
      setState(update ? { phase: "available", next: update.version, notes: update.body, portable: zip.current } : { phase: "none" });
    } catch (e) {
      // A quiet background check should not alarm anyone (offline, no release yet).
      if (silent) return;
      setState({ phase: "error", error: String(e) });
    }
  }, []);

  const install = useCallback(async () => {
    const update = pending.current;
    if (!update || installing.current) return;
    if (zip.current) return void openSite("");
    installing.current = true;
    let total = 0;
    let done = 0;
    setState((s) => ({ ...s, phase: "downloading", pct: 0 }));
    try {
      await update.downloadAndInstall((event) => {
        if (event.event === "Started") total = event.data.contentLength ?? 0;
        else if (event.event === "Progress") {
          done += event.data.chunkLength;
          setState((s) => ({ ...s, phase: "downloading", pct: total ? Math.min(100, Math.round((done / total) * 100)) : null }));
        } else setState((s) => ({ ...s, phase: "installing" }));
      });
      // Windows hands over to the installer, which closes OBI and starts it again.
      await relaunch();
    } catch (e) {
      installing.current = false;
      setState((s) => ({ ...s, phase: "error", error: String(e) }));
    }
  }, []);

  useEffect(() => {
    if (!desktop) return;
    void getVersion().then(setCurrent);
    let timer = 0;
    let gone = false;
    void invoke<boolean>("portable")
      .then((portable) => {
        zip.current = portable;
        if (gone) return;
        timer = window.setInterval(() => void find(true), EVERY);
        return find(true);
      })
      .catch(() => setState({ phase: "off" }));
    return () => {
      gone = true;
      clearInterval(timer);
    };
  }, [find]);

  return { current, state, check: () => find(false), install, news, closeNews: () => setNews(false) };
}
export type Updater = ReturnType<typeof useUpdater>;
