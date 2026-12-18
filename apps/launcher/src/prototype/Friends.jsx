import React, { useEffect, useState } from "react";
import { Check, UserPlus, UserRound, X } from "lucide-react";
import * as api from "../api";
import Avatar from "./Avatar";

const POLL_MS = 20_000;

/** What a friend is doing right now. */
export function doing(f, t) {
  if (!f.online) return t("Offline", "Offline");
  switch (f.mode) {
    case "single": return t("Spielt Einzelspieler", "Playing singleplayer");
    case "multi": return !f.server ? t("Auf einem Server", "On a server") : f.server === "LAN" ? t("Auf einem LAN-Server", "On a LAN server") : t("Auf ", "On ") + f.server;
    case "realm": return t("Auf einem Realm", "On a Realm");
    case "party": return t("In einer Party-Welt", "In a party world");
    case "launcher": return t("Im Launcher", "In the launcher");
    case "online": return t("Online in Minecraft", "Online in Minecraft");
    default: return t("In der Lobby", "In the lobby");
  }
}

/** Why a friend can't be asked into the party right now ("" = he can). */
export function whyNot(f, st, t) {
  const p = st.party;
  if (p?.members.includes(f.id)) return t("Ist schon in deiner Party.", "Is already in your party.");
  if (p && p.leader !== st.me) return explain("not_leader", t);
  if (p && p.members.length >= 4) return explain("party_full", t);
  if (!f.online) return t("Einladen geht, wenn dein Freund online ist.", "You can invite when your friend is online.");
  if (!f.obi) return t("Spielt ohne OBI oder hat Freunde dort noch ausgeschaltet.", "Plays without OBI or has friends switched off there.");
  if (!f.game) return t("Einladen geht, sobald das Spiel deines Freundes läuft.", "You can invite once your friend's game is running.");
  return st.playing ? "" : explain("start_first", t);
}

export function explain(e, t) {
  const s = String(e);
  if (/start_first/.test(s)) return t("Starte zuerst OBI. Wenn dein Spiel läuft, kannst du einladen.", "Start OBI first. Once your game runs you can invite.");
  if (/not_in_obi/.test(s)) return t("Dein Freund ist gerade nicht in OBI.", "Your friend is not in OBI right now.");
  if (/already_in/.test(s)) return t("Ist schon in deiner Party.", "Is already in your party.");
  if (/party_full/.test(s)) return t("Die Party ist voll.", "The party is full.");
  if (/not_leader/.test(s)) return t("Einladen darf nur, wer die Party leitet.", "Only the party leader can invite.");
  if (/not_friends/.test(s)) return t("Dein Freund hat Freunde in OBI noch nicht eingeschaltet.", "Your friend has not switched on friends in OBI yet.");
  if (/bad_name/.test(s)) return t("So heißt kein Minecraft-Spieler.", "That is not a Minecraft name.");
  if (/no_player/.test(s)) return t("Diesen Spieler gibt es nicht.", "There is no such player.");
  if (/self/.test(s)) return t("Das bist du selbst.", "That is you.");
  if (/too_many/.test(s)) return t("Deine Freundesliste ist voll.", "Your friends list is full.");
  if (/not_found/.test(s)) return t("Diese Anfrage geht gerade nicht.", "That request is not possible.");
  if (/rate_limited/.test(s)) return t("Zu viele Versuche, warte einen Moment.", "Too many tries, wait a moment.");
  if (/microsoft/.test(s)) return t("Microsoft hat das abgelehnt.", "Microsoft refused that.");
  if (/certificate/.test(s)) return t("Mojang hat dein Konto gerade nicht bestätigt. Versuch es gleich noch einmal.", "Mojang did not confirm your account just now. Try again in a moment.");
  return t("Der Freunde-Server ist gerade nicht erreichbar.", "The friends server can't be reached right now.");
}

/** Community, Friends: who is online and what they play, add, answer, remove. The same list as in the game. */
export default function Friends({ b, t }) {
  const signedIn = !!b?.auth?.account;
  const [on, setOn] = useState(null);
  const [st, setSt] = useState(null);
  const [error, setError] = useState("");
  const [note, setNote] = useState("");
  const [busy, setBusy] = useState(false);
  const [open, setOpen] = useState("");

  useEffect(() => {
    let live = true;
    api.friendsOn().then((v) => live && setOn(v)).catch(() => live && setOn(false));
    return () => { live = false; };
  }, []);

  // only while this page is open and the window is visible
  useEffect(() => {
    if (!on || !signedIn || !api.desktop) return;
    let live = true, timer;
    const tick = async () => {
      if (!document.hidden) {
        try {
          const r = await api.friendsState();
          if (live) { setSt(r); setError(""); }
        } catch (e) {
          if (live) setError(explain(e, t));
        }
      }
      if (live) timer = setTimeout(tick, POLL_MS);
    };
    void tick();
    return () => { live = false; clearTimeout(timer); };
  }, [on, signedIn]);

  async function toggle(v) {
    try {
      await api.friendsSet(v);
      setOn(v);
      if (!v) setSt(null);
    } catch (e) {
      setError(explain(e, t));
    }
  }
  async function act(action, who, done) {
    setBusy(true);
    setNote("");
    try {
      await api.friendsAct(action, who);
      setSt(await api.friendsState());
      setError("");
      if (done) setNote(done);
      return true;
    } catch (e) {
      setError(explain(e, t));
      return false;
    } finally {
      setBusy(false);
    }
  }
  async function add(e) {
    e.preventDefault();
    const form = e.currentTarget, name = form.elements.name.value.trim();
    if (name && (await act("add", name, t(`Anfrage an ${name} verschickt.`, `Request sent to ${name}.`)))) form.reset();
  }

  if (!api.desktop || !signedIn)
    return (
      <section className="glass fr-page fr-empty">
        <UserRound size={28} />
        <h2>{t("Freunde", "Friends")}</h2>
        <p>{api.desktop ? t("Melde dich mit deinem Minecraft-Konto an, dann siehst du hier deine Freunde.", "Sign in with your Minecraft account to see your friends here.") : t("Freunde gibt es nur in der Windows-App.", "Friends are only available in the Windows app.")}</p>
      </section>
    );
  if (on === null) return null;
  if (!on)
    return (
      <section className="glass fr-page fr-empty">
        <UserPlus size={28} />
        <h2>{t("Freunde und Party", "Friends and party")}</h2>
        <p>{t("Sieh, welche Microsoft-Freunde online sind und was sie spielen, und hol sie im Spiel in deine Party. Nur Freunde, die du bestätigt hast, sehen, auf welchem Server du bist.", "See which Microsoft friends are online and what they play, and bring them into your party in the game. Only friends you confirmed see which server you are on.")}</p>
        <button className="primary" onClick={() => toggle(true)}>{t("Einschalten", "Switch on")}</button>
        {error && <p className="cc-error" role="alert">{error}</p>}
      </section>
    );

  const rank = (f) => (f.game ? 0 : f.online ? 1 : 2);
  const nameOf = (f) => f.name || "Player-" + f.id.slice(0, 4);
  const friends = [...(st?.friends || [])].sort((x, y) => rank(x) - rank(y) || nameOf(x).localeCompare(nameOf(y)));
  const online = friends.filter((f) => f.online).length;
  const row = (f, text, buttons, cls = "") => (
    <li key={f.id} className={"fr-row " + cls}>
      <span className="fr-face"><Avatar account={{ name: nameOf(f), skin_data_url: f.skin }} /></span>
      <span className="fr-name"><strong>{nameOf(f)}</strong><small>{text}</small></span>
      <span className="fr-buttons">{buttons}</span>
    </li>
  );
  const friend = (f) => {
    const why = open === f.id ? whyNot(f, st, t) : "", remove = t(`${nameOf(f)} entfernen`, `Remove ${nameOf(f)}`);
    return (
      <li key={f.id} className={"fr-row " + (f.online ? "on" : "off") + (open === f.id ? " open" : "")}>
        <button className="fr-who" aria-expanded={open === f.id} onClick={() => setOpen(open === f.id ? "" : f.id)}>
          <span className="fr-face"><Avatar account={{ name: nameOf(f), skin_data_url: f.skin }} /></span>
          <span className="fr-name"><strong>{nameOf(f)}</strong><small>{doing(f, t)}</small></span>
        </button>
        <span className="fr-buttons">{button(<X size={16} />, remove, () => confirm(t(`${nameOf(f)} aus deinen Freunden entfernen?`, `Remove ${nameOf(f)} from your friends?`)) && act("remove", f.id))}</span>
        {open === f.id && (
          <div className="fr-more">
            {why ? <small>{why}</small> : (
              <button className="primary" disabled={busy} onClick={async () => { if (await act("invite", f.id, t(`Einladung an ${nameOf(f)} verschickt.`, `Invitation sent to ${nameOf(f)}.`))) setOpen(""); }}>
                <UserPlus size={16} />{t("In Party einladen", "Invite to party")}
              </button>
            )}
          </div>
        )}
      </li>
    );
  };
  const button = (icon, label, click, cls = "") => (
    <button className={"fr-button " + cls} title={label} aria-label={label} disabled={busy} onClick={click}>{icon}</button>
  );
  return (
    <section className="glass fr-page">
      <header className="fr-head">
        <h2>{t("Freunde", "Friends")}</h2>
        {st && <small>{t(`${online} von ${friends.length} online`, `${online} of ${friends.length} online`)}</small>}
        {st && st.ms !== false && <form onSubmit={add}>
          <input name="name" maxLength={16} aria-label={t("Spielername", "Player name")} placeholder={t("Spielername", "Player name")} autoComplete="off" spellCheck={false} />
          <button className="primary" type="submit" disabled={busy}><UserPlus size={16} />{t("Hinzufügen", "Add")}</button>
        </form>}
      </header>
      {(error || note) && <p className={error ? "cc-error" : "cc-status"} role={error ? "alert" : "status"} onClick={() => { setError(""); setNote(""); }}>{error || note}</p>}
      {!st && !error && <p className="muted" role="status">{t("Verbinde …", "Connecting …")}</p>}
      {st?.ms === false && (
        <div className="fr-ms">
          <span>{t("Deine Microsoft-Freunde sind in deinem Minecraft-Konto ausgeschaltet.", "Your Microsoft friends are switched off in your Minecraft account.")}</span>
          <button className="quiet-button" disabled={busy} onClick={() => act("msOn", "", t("Microsoft-Freunde sind an.", "Microsoft friends are on."))}>{t("Im Konto einschalten", "Switch on in the account")}</button>
        </div>
      )}
      {st && (
        <ul className="fr-list">
          {st.requests.map((f) => row(f, t("Möchte dein Freund sein", "Wants to be your friend"), <>{button(<Check size={16} />, t("Annehmen", "Accept"), () => act("add", f.id), "yes")}{button(<X size={16} />, t("Ablehnen", "Decline"), () => act("remove", f.id))}</>, "ask"))}
          {friends.map(friend)}
          {st.pending.map((f) => row(f, t("Anfrage verschickt", "Request sent"), button(<X size={16} />, t("Zurückziehen", "Withdraw"), () => act("remove", f.id)), "off"))}
          {!friends.length && !st.requests.length && !st.pending.length && st.ms !== false && <li className="muted">{t("Noch keine Microsoft-Freunde. Füge oben jemanden mit seinem Minecraft-Namen hinzu.", "No Microsoft friends yet. Add someone above by their Minecraft name.")}</li>}
        </ul>
      )}
      <footer className="fr-foot">
        <span>{t("Deine Freunde sind die aus deinem Microsoft-Konto. Klick auf einen Freund, um ihn in deine Party einzuladen.", "Your friends are those of your Microsoft account. Click a friend to invite them to your party.")}</span>
        <button onClick={() => toggle(false)}>{t("Ausschalten", "Switch off")}</button>
      </footer>
    </section>
  );
}
