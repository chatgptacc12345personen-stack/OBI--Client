import React, { useEffect, useState } from "react";
import { UserPlus, X } from "lucide-react";
import * as api from "../api";
import { roleName } from "../community";
import Avatar from "./Avatar";
import { explain } from "./Friends";

/** Community, Roles: only the inventor sees this page, and the server only answers the inventor. Makes players beta testers. */
export default function Roles({ t }) {
  const lang = t("de", "en");
  const [list, setList] = useState(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [note, setNote] = useState("");
  async function run(who, role, done) {
    setBusy(true);
    setNote("");
    try {
      setList(await api.roles(who, role));
      setError("");
      if (done) setNote(done);
      return true;
    } catch (e) {
      setError(/forbidden/.test(String(e)) ? t("Rollen kann nur der Erfinder vergeben.", "Only the inventor can give roles.") : /bad_request/.test(String(e)) ? t("Dieser Spieler kann diese Rolle nicht bekommen.", "This player can't get this role.") : explain(e, t));
      return false;
    } finally {
      setBusy(false);
    }
  }
  useEffect(() => void run(), []);
  async function add(e) {
    e.preventDefault();
    const form = e.currentTarget, name = form.elements.name.value.trim();
    if (name && (await run(name, "beta", t(`${name} ist jetzt Beta-Tester.`, `${name} is a beta tester now.`)))) form.reset();
  }
  return (
    <section className="glass fr-page">
      <header className="fr-head">
        <h2>{t("Rollen", "Roles")}</h2>
        <form onSubmit={add}>
          <input name="name" maxLength={16} aria-label={t("Minecraft-Name", "Minecraft name")} placeholder={t("Minecraft-Name", "Minecraft name")} autoComplete="off" spellCheck={false} />
          <button className="primary" type="submit" disabled={busy}><UserPlus size={16} />{t("Zum Beta-Tester machen", "Make beta tester")}</button>
        </form>
      </header>
      {(error || note) && <p className={error ? "cc-error" : "cc-status"} role={error ? "alert" : "status"} onClick={() => { setError(""); setNote(""); }}>{error || note}</p>}
      {!list && !error && <p className="muted" role="status">{t("Verbinde …", "Connecting …")}</p>}
      {list && (
        <ul className="fr-list">
          {list.map((p) => {
            const name = p.name || p.id.slice(0, 8);
            return (
              <li key={p.id} className="fr-row">
                <span className="fr-face"><Avatar account={{ name, skin_data_url: p.skin }} /></span>
                <span className="fr-name"><strong>{name}</strong><small><span className={"cc-role " + p.role}>{roleName(p.role, lang)}</span></small></span>
                <span className="fr-buttons">
                  {p.role !== "erfinder" && (
                    <button className="fr-button" disabled={busy} title={t("Rolle wegnehmen", "Take role away")} aria-label={t(`${name} die Rolle wegnehmen`, `Take the role from ${name}`)} onClick={() => run(p.id, "", t(`${name} hat keine Rolle mehr.`, `${name} has no role any more.`))}><X size={16} /></button>
                  )}
                </span>
              </li>
            );
          })}
        </ul>
      )}
      <footer className="fr-foot">
        <span>{t("Die Rolle steht im OBI-Chat und in der Tab-Liste vor dem Namen, sichtbar für alle mit OBI. Im Chat erscheint sie, sobald der Spieler dort sein Minecraft-Konto verknüpft. Auf Discord vergibst du die Rolle extra.", "The role stands in the OBI chat and before the name in the player list, for everyone with OBI. In the chat it appears once the player links their Minecraft account there. On Discord you give the role separately.")}</span>
      </footer>
    </section>
  );
}