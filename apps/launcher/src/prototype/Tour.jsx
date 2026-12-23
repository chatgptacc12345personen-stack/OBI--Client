import React, { useEffect, useLayoutEffect, useRef, useState } from "react";
import { ArrowLeft, ArrowRight, Check, Compass } from "lucide-react";

const SEEN = "obi-tour";
export const tourSeen = () => localStorage.getItem(SEEN) === "1";

/**
 * Where each step points: page, element, title and text. "tap" is what the pointer clicks on, "demo" a small moving
 * picture in the box. Without an element the box stands in the middle.
 */
export const STEPS = [
  { page: "Home", title: ["Kurze Tour durch OBI?", "A short tour of OBI?"], text: ["In zwei Minuten zeige ich dir, wo was ist und wo du klickst. Du kannst jederzeit aufhören und die Tour später in den Einstellungen starten.", "In two minutes I show you where things are and where to click. You can stop any time and start the tour later in the settings."] },
  { page: "Home", at: ".launch-card .profile", tap: ".launch-card .profile", title: ["Zuerst: dein Profil", "First: your profile"], text: ["Klick hier und wähle, womit du spielst. Darunter stehen Minecraft-Version, Modloader und Arbeitsspeicher.", "Click here and pick what you play with. Below it you see the Minecraft version, mod loader and memory."] },
  { page: "Home", at: ".launch-card", tap: ".launch-card .launch", title: ["Dann: spielen", "Then: play"], text: ["Ein Klick auf den großen Knopf startet Minecraft. Beim ersten Mal lädt OBI alles Nötige von selbst, das dauert ein paar Minuten.", "One click on the big button starts Minecraft. The first time OBI downloads what it needs by itself, which takes a few minutes."] },
  { page: "Profile", at: ".profile-toolbar", tap: ".profile-toolbar button", title: ["Neue Profile", "New profiles"], text: ["Ein Profil ist ein eigenes Minecraft mit eigener Version, eigenen Mods und Welten. So kommt sich nichts in die Quere.", "A profile is its own Minecraft with its own version, mods and worlds, so nothing gets in each other's way."] },
  { page: "Profile", at: ".profile-grid .profile-tile", tap: ".profile-tile .native-actions .quiet-button", title: ["Profil ändern", "Change a profile"], text: ["Ein Klick auf das Bild wählt das Profil aus. Unter „Bearbeiten“ änderst du Name, Arbeitsspeicher und Bild oder löschst es.", "A click on the picture selects the profile. “Edit” is for its name, memory and picture, or to delete it."] },
  { page: "Mods", at: ".kind-switch", tap: ".kind-switch button:nth-child(2)", title: ["Mods und Pakete", "Mods and packs"], text: ["Hier wählst du, was du suchst: Mods, Ressourcenpakete oder Shader. Der Pfeil an einem Eintrag lädt ihn herunter.", "Choose what you are looking for: mods, resource packs or shaders. The arrow on an entry downloads it."] },
  { page: "Mods", at: ".library-top", tap: ".library-top .tabs button:nth-child(2)", title: ["Was schon drin ist", "What you already have"], text: ["Unter „Installiert“ schaltest du Mods aus und wieder an oder löschst sie. Rechts siehst du, für welches Profil das gilt.", "Under “Installed” you switch mods off and on again or delete them. On the right you see which profile this is for."] },
  { page: "AI Studio", at: ".studio-areas", tap: ".studio-areas button:nth-child(2)", title: ["AI Studio: was willst du gestalten?", "AI Studio: what do you want to design?"], text: ["Waffen, Items, Himmel, Skin und mehr. Jeder Bereich funktioniert gleich, in drei Schritten.", "Weapons, items, sky, skin and more. Every area works the same way, in three steps."] },
  { page: "AI Studio", at: ".design-chat", demo: "wish", title: ["1. Wünschen oder auswählen", "1. Wish or pick"], text: ["Schreib in ein paar Wörtern, was du willst, oder nimm darunter etwas Fertiges.", "Write what you want in a few words, or pick something ready-made below."] },
  { page: "AI Studio", at: ".design-stage", tap: ".design-stage .use-row button", title: ["2. Ansehen, 3. Im Spiel nutzen", "2. Look at it, 3. Use in game"], text: ["Hier siehst du dein Design. Gefällt es dir, drück „Im Spiel nutzen“. Beim nächsten Spielstart ist es da.", "Here you see your design. If you like it, press “Use in game”. It is there the next time you start the game."] },
  { page: "Designs", at: ".look-panel", tap: ".look-styles button:nth-child(2)", title: ["So sieht dein OBI aus", "How your OBI looks"], text: ["Welt, Stil und Farbe. Klick einfach etwas an, es ändert sich sofort. Du kannst jederzeit zurück.", "World, style and color. Just click something, it changes right away. You can always go back."] },
  { page: "Community", at: ".rail [data-nav='Community']", tap: ".rail [data-nav='Community']", title: ["Community", "Community"], text: ["Freunde hinzufügen und mit anderen OBI-Spielern schreiben.", "Add friends and chat with other OBI players."] },
  { page: "Home", at: ".plan-button", tap: ".plan-button", demo: "key", title: ["Schlüssel einlösen", "Redeem a key"], text: ["Etwas gekauft? Kopiere deinen Schlüssel, klick hier und füge ihn ein. Darunter stehen auch deine Credits.", "Bought something? Copy your key, click here and paste it. Your credits are there too."] },
  { page: "Home", at: ".rail .lang:not(.plan-button)", tap: ".rail .lang:not(.plan-button)", title: ["Deutsch oder Englisch", "German or English"], text: ["Ein Klick wechselt die Sprache, überall in OBI.", "One click switches the language, everywhere in OBI."] },
  { page: "Einstellungen", at: ".settings-grid", title: ["Einstellungen", "Settings"], text: ["Animationen, Glaseffekt, KI und Updates. Diese Tour kannst du hier noch einmal starten.", "Animations, glass effect, AI and updates. You can start this tour again here."] },
  { page: "Home", demo: "shift", title: ["Und im Spiel?", "And in the game?"], text: ["Drück in einer Welt die rechte Umschalttaste, dann öffnet sich das OBI-Menü. Viel Spaß!", "Press the right Shift key in a world and the OBI menu opens. Have fun!"] },
];

/** Small moving pictures. They run three times and then stand still. */
function Demo({ kind, t }) {
  if (kind === "wish") return (
    <div className="tour-demo demo-wish" aria-hidden="true">
      <span className="demo-input"><b>{t("Schwert aus Eis", "Sword made of ice")}</b></span>
      <svg viewBox="0 0 48 48" width="46" height="46"><path d="M40 6 20 26l-4-4L36 2h4zM14 24l10 10-3 3-4-4-8 8-3-3 8-8-4-4z" /></svg>
    </div>
  );
  if (kind === "key") return (
    <div className="tour-demo demo-key" aria-hidden="true">
      <span className="demo-input"><b>XXXX-XXXX-XXXX</b></span>
      <span className="demo-ok"><Check size={18} /></span>
    </div>
  );
  return (
    <div className="tour-demo demo-shift" aria-hidden="true">
      <kbd>⇧ {t("Umschalt rechts", "Right Shift")}</kbd>
      <span className="demo-menu"><b>OBI</b><i /><i /><i /></span>
    </div>
  );
}

const GAP = 14, EDGE = 12;

/** Explains OBI with small text boxes right where things are. */
export default function Tour({ t, page, go, onClose, from = 0, motion = true, onLanguage }) {
  const steps = STEPS;
  const [i, setI] = useState(from);
  const [hole, setHole] = useState(null);
  const [pos, setPos] = useState(null);
  const [tap, setTap] = useState(null);
  const box = useRef(null);
  const next = useRef(null);
  const step = steps[i], last = i === steps.length - 1;
  const close = () => {
    localStorage.setItem(SEEN, "1");
    if (i > 0) go("Home");
    onClose();
  };
  const move = (d) => (i + d >= steps.length ? close() : setI(Math.max(0, i + d)));

  useEffect(() => {
    const origin = document.activeElement;
    return () => origin?.focus?.();
  }, []);
  useEffect(() => {
    if (page !== step.page) go(step.page);
    next.current?.focus({ preventScroll: true });
  }, [i]);
  useEffect(() => {
    const key = (e) => {
      if (e.key === "Escape") close();
      else if (e.key === "ArrowRight") move(1);
      else if (e.key === "ArrowLeft") move(-1);
      else if (e.key === "Tab") {
        // the page behind the tour cannot be used meanwhile
        const all = [...box.current.querySelectorAll("button")], at = all.indexOf(document.activeElement);
        all[(at + (e.shiftKey ? -1 : 1) + all.length) % all.length].focus();
      } else return;
      e.preventDefault();
    };
    document.addEventListener("keydown", key);
    return () => document.removeEventListener("keydown", key);
  }, [i]);

  // The page may still be loading (the studio loads its editors late), so look again a few times a second.
  useLayoutEffect(() => {
    let shown = null;
    const look = () => {
      const el = step.at && [...document.querySelectorAll(step.at)].find((x) => x.offsetParent);
      const b = box.current?.getBoundingClientRect();
      if (!b) return;
      const W = window.innerWidth, H = window.innerHeight;
      if (!el) {
        setHole(null);
        setTap(null);
        setPos({ left: (W - b.width) / 2, top: (H - b.height) / 2 });
        return;
      }
      if (shown !== el) { shown = el; el.scrollIntoView({ block: "nearest" }); }
      const r = el.getBoundingClientRect();
      const top = Math.max(EDGE, r.top - 6), left = Math.max(EDGE, r.left - 6);
      const bottom = Math.min(H - EDGE, r.bottom + 6), right = Math.min(W - EDGE, r.right + 6);
      setHole((h) => (h && h.top === top && h.left === left && h.width === right - left && h.height === bottom - top ? h : { top, left, width: right - left, height: bottom - top }));
      const target = step.tap && [...document.querySelectorAll(step.tap)].find((x) => x.offsetParent);
      const q = target?.getBoundingClientRect();
      const spot = q && q.top >= 0 && q.bottom <= H ? { left: Math.round(q.left + Math.min(q.width * 0.6, q.width - 8)), top: Math.round(q.top + q.height * 0.6) } : null;
      setTap((o) => (o?.left === spot?.left && o?.top === spot?.top ? o : spot));
      const midY = Math.min(H - b.height - EDGE, Math.max(EDGE, top)), midX = Math.min(W - b.width - EDGE, Math.max(EDGE, left));
      const p = bottom + GAP + b.height < H ? { left: midX, top: bottom + GAP }
        : right + GAP + b.width < W ? { left: right + GAP, top: midY }
        : left - GAP - b.width > 0 ? { left: left - GAP - b.width, top: midY }
        : top - GAP - b.height > 0 ? { left: midX, top: top - GAP - b.height }
        : { left: right - b.width - GAP, top: bottom - b.height - GAP };
      setPos((o) => (o && o.left === p.left && o.top === p.top ? o : p));
    };
    look();
    const timer = setInterval(look, 200);
    window.addEventListener("resize", look);
    return () => {
      clearInterval(timer);
      window.removeEventListener("resize", look);
    };
  }, [i, page]);

  return (
    <div className={"tour" + (hole ? "" : " no-hole") + (motion ? " moves" : "")}>
      {hole && <div className="tour-hole" style={hole} aria-hidden="true" />}
      {tap && (
        <div className="tour-tap" style={tap} aria-hidden="true">
          <i key={i} />
          <svg viewBox="0 0 24 24" width="26" height="26"><path d="M4 2v17l4.6-4.2 3 6.8 3-1.3-3-6.7H18z" /></svg>
        </div>
      )}
      <section ref={box} className="tour-box" role="dialog" aria-modal="true" aria-labelledby="tour-title" aria-describedby="tour-text" style={pos ?? { visibility: "hidden" }}>
        {i > 0 && <div className="tour-bar" aria-hidden="true"><i style={{ transform: `scaleX(${i / (steps.length - 1)})` }} /></div>}
        <div className="tour-say" key={i}>
        <h2 id="tour-title">{i === 0 && <Compass size={18} />}{t(...step.title)}</h2>
        <p id="tour-text">{t(...step.text)}</p>
        {step.demo && <Demo kind={step.demo} t={t} />}
        {i === 0 && onLanguage && (
          <div className="tour-lang" role="group" aria-label={t("Sprache", "Language")}>
            {[["de", "Deutsch"], ["en", "English"]].map(([id, name]) => (
              <button key={id} className={"quiet-button" + (t("de", "en") === id ? " chosen" : "")} aria-pressed={t("de", "en") === id} onClick={() => onLanguage(id)}>{name}</button>
            ))}
          </div>
        )}
        </div>
        <div className="tour-foot">
          {i > 0 && <small>{i} / {steps.length - 1}</small>}
          {!last && <button className="link-button" onClick={close}>{i ? t("Beenden", "End tour") : t("Nein, danke", "No, thanks")}</button>}
          {i > 1 && <button className="quiet-button" aria-label={t("Zurück", "Back")} onClick={() => move(-1)}><ArrowLeft size={14} /></button>}
          <button ref={next} className="primary" onClick={() => move(1)}>
            {i === 0 ? t("Tour starten", "Start tour") : last ? t("Fertig", "Done") : t("Weiter", "Next")}{!last && <ArrowRight size={14} />}
          </button>
        </div>
      </section>
    </div>
  );
}
