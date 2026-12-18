import React, { useEffect, useState } from "react";
import { isTauri } from "@tauri-apps/api/core";
import { getCurrentWindow } from "@tauri-apps/api/window";
import { Minus, Square, Copy, X, Maximize2, Minimize2, ChevronDown } from "lucide-react";
import Avatar from "./Avatar";

/*
 * Custom title bar for the frameless window. The whole strip drags the window,
 * double-click maximizes (handled by Tauri), F11 toggles fullscreen.
 * The account chip lives here, top right, on every page and in full screen.
 */
export default function TitleBar({ t, account, onAccount }) {
  const desktop = isTauri();
  const [maximized, setMaximized] = useState(false);
  const [fullscreen, setFullscreen] = useState(false);

  useEffect(() => {
    if (!desktop) return;
    const win = getCurrentWindow();
    const sync = async () => {
      setMaximized(await win.isMaximized());
      setFullscreen(await win.isFullscreen());
    };
    void sync();
    const unlisten = win.onResized(() => void sync());
    const key = (e) => {
      if (e.key === "F11") {
        e.preventDefault();
        void toggleFullscreen();
      }
    };
    window.addEventListener("keydown", key);
    return () => {
      void unlisten.then((u) => u());
      window.removeEventListener("keydown", key);
    };
  }, []);

  async function toggleFullscreen() {
    const win = getCurrentWindow();
    const next = !(await win.isFullscreen());
    await win.setFullscreen(next);
    setFullscreen(next);
  }

  useEffect(() => {
    document.documentElement.classList.toggle("is-fullscreen", fullscreen);
  }, [fullscreen]);
  const chip = (
    <button
      className={"account-chip" + (account ? " is-signed-in" : "")}
      title={t("Konto ansehen", "View account")}
      aria-label={t("Konto ansehen", "View account")}
      onClick={onAccount}
    >
      <span className="avatar">
        <Avatar account={account} />
      </span>
      <span className="account-chip-name">{account?.name || t("Anmelden", "Sign in")}</span>
      <i className="account-chip-dot" aria-hidden="true" />
      <ChevronDown size={13} />
    </button>
  );
  if (!desktop)
    return (
      <div className="titlebar">
        <div className="titlebar-tools">{chip}</div>
      </div>
    );
  const win = getCurrentWindow();
  return (
    <div className="titlebar" data-tauri-drag-region>
      <div className="titlebar-tools" data-tauri-drag-region>{chip}</div>
      <div className="window-controls">
        <button
          className="wc"
          onClick={() => void toggleFullscreen()}
          aria-label={fullscreen ? t("Vollbild beenden", "Exit full screen") : t("Vollbild", "Full screen")}
          title={(fullscreen ? t("Vollbild beenden", "Exit full screen") : t("Vollbild", "Full screen")) + " (F11)"}
        >
          {fullscreen ? <Minimize2 size={13} /> : <Maximize2 size={13} />}
        </button>
        {!fullscreen && (
          <>
            <button className="wc" onClick={() => void win.minimize()} aria-label={t("Minimieren", "Minimize")} title={t("Minimieren", "Minimize")}>
              <Minus size={15} />
            </button>
            <button
              className="wc"
              onClick={() => void win.toggleMaximize()}
              aria-label={maximized ? t("Wiederherstellen", "Restore") : t("Maximieren", "Maximize")}
              title={maximized ? t("Wiederherstellen", "Restore") : t("Maximieren", "Maximize")}
            >
              {maximized ? <Copy size={12} style={{ transform: "scaleX(-1)" }} /> : <Square size={11} />}
            </button>
            <button className="wc close" onClick={() => void win.close()} aria-label={t("Schließen", "Close")} title={t("Schließen", "Close")}>
              <X size={15} />
            </button>
          </>
        )}
      </div>
    </div>
  );
}
