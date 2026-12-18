import Friends from "./Friends";
import Roles from "./Roles";
import { desktop } from "../api";
import React, { useEffect, useMemo, useRef, useState } from "react";
import { Users, Hash, Send, Flag, VolumeX, Volume2, BadgeCheck, ScrollText, LogOut, UserRound, Plus, LogIn, Copy, Lock } from "lucide-react";
import {
  client,
  explainCommunity,
  loadSession,
  saveSession,
  loadMuted,
  saveMuted,
  mergeMessages,
  CommunityError,
  LOBBY,
  roomServer,
  roomCode,
  cleanCode,
  loadChats,
  saveChats,
  createChat,
  linkChat,
  roleName,
} from "../community";

const POLL_MS = 4000;
const REASONS = [
  ["Beleidigung", "Insult"],
  ["Spam", "Spam"],
  ["Unangemessen", "Inappropriate"],
];

/**
 * Community chat: the general chat everybody is in (can't be left, slow mode 15 s) and your own chats.
 * "Erstellen" makes a chat with a short 6-character code (name and slow mode up to 30 s set before),
 * "Beitreten" joins a friend's chat by its code. Rules, report and mute as before.
 */
export default function Community({ b, t }) {
  const [tab, setTab] = useState("chat");
  const [inventor, setInventor] = useState(() => loadSession(LOBBY)?.user?.role === "erfinder");
  const tabs = [["friends", t("Freunde", "Friends")], ["chat", "Chat"], ...(inventor && desktop ? [["roles", t("Rollen", "Roles")]] : [])];
  return (
    <>
      <div className="tabs" role="tablist" aria-label="Community">
        {tabs.map(([id, name]) => (
          <button key={id} role="tab" aria-selected={tab === id} className={tab === id ? "chosen" : ""} onClick={() => setTab(id)}>{name}</button>
        ))}
      </div>
      {tab === "friends" ? <Friends b={b} t={t} /> : tab === "roles" ? <Roles t={t} /> : <Chat b={b} t={t} onMe={(u) => u.verified && setInventor(u.role === "erfinder")} />}
    </>
  );
}

function Chat({ b, t, onMe }) {
  const lang = b?.config?.settings?.language === "en" ? "en" : "de";
  const own = b?.config?.settings?.communityServer || "";
  // no own server set: everyone meets in the public OBI Lobby
  const server = own || LOBBY;
  const api = useMemo(() => (server ? client(server) : null), [server]);
  const [info, setInfo] = useState(null);
  const [session, setSession] = useState(() => (server ? loadSession(server) : null));
  const [channel, setChannel] = useState("");
  const [messages, setMessages] = useState([]);
  const [error, setError] = useState("");
  const [status, setStatus] = useState("");
  const [muted, setMuted] = useState(loadMuted);
  const [showRules, setShowRules] = useState(false);
  const [mode, setMode] = useState(null); // null | "create" | "join"
  const [copied, setCopied] = useState(false);
  const [chats, setChats] = useState(loadChats);
  const [slow, setSlow] = useState(5);
  const code = roomCode(server);
  const isRoom = !!code;
  const open = async (url) => { setError(""); setStatus(""); if (await b.setting("communityServer", url)) setMode(null); };
  const remember = (c) => { const l = [c, ...loadChats().filter((x) => x.code !== c.code)]; saveChats(l); setChats(l); };
  const fail = (e) => {
    if (e instanceof CommunityError && e.code === "unauthorized") {
      saveSession(null, server);
      setSession(null);
    }
    if (e instanceof CommunityError && e.code === "rules_changed") setShowRules(true);
    setError(explainCommunity(e, lang));
  };

  // Server info (rules, channels).
  useEffect(() => {
    setInfo(null);
    setMessages([]);
    setSession(server ? loadSession(server) : null);
    if (!api) return;
    let live = true;
    api
      .info()
      .then((i) => {
        if (!live) return;
        setInfo(i);
        // an own chat opened by address (or from before 0.0.23) joins the list
        if (code && !loadChats().some((c) => c.code === code)) remember({ code, name: i.name });
        setChannel((c) => (i.channels.some((x) => x.id === c) ? c : i.channels[0]?.id || ""));
        setError("");
      })
      .catch((e) => live && fail(e));
    return () => {
      live = false;
    };
  }, [api]);

  // Your own name and role as the server has them now.
  const became = (user) => {
    const s = { ...loadSession(server), user };
    saveSession(s);
    setSession(s);
    onMe?.(user);
  };
  const token = session?.token;
  useEffect(() => {
    if (!api || !token) return;
    let live = true;
    api.me(token).then((r) => live && loadSession(server) && became(r.user)).catch(() => {});
    return () => { live = false; };
  }, [api, token]);
  const [linking, setLinking] = useState(false);
  async function link() {
    setLinking(true);
    try {
      became(await linkChat(server, token));
      setError("");
      setStatus(t("Verknüpft. Im Chat steht jetzt dein echter Minecraft-Name.", "Linked. The chat now shows your real Minecraft name."));
    } catch (err) {
      fail(err);
    } finally {
      setLinking(false);
    }
  }

  // Poll the open channel only while this page is open and the window is visible.
  const latest = useRef(0);
  useEffect(() => {
    if (!api || !info || !channel) return;
    let live = true,
      timer;
    latest.current = 0;
    setMessages([]);
    const tick = async () => {
      if (!document.hidden) {
        try {
          const r = await api.messages(channel, latest.current);
          if (!live) return;
          if (r.messages.length) {
            latest.current = r.messages[r.messages.length - 1].id;
            setMessages((m) => mergeMessages(m, r.messages));
          }
          setError((x) => (x === explainCommunity(new CommunityError("offline"), lang) ? "" : x));
        } catch (e) {
          if (live) fail(e);
        }
      }
      if (live) timer = setTimeout(tick, POLL_MS);
    };
    tick();
    return () => {
      live = false;
      clearTimeout(timer);
    };
  }, [api, info, channel]);

  const logRef = useRef(null);
  useEffect(() => {
    const el = logRef.current;
    if (el) el.scrollTop = el.scrollHeight;
  }, [messages.length, channel]);

  const rulesOk = session && info && session.rulesVersion === info.rules.version;
  const rules = info ? info.rules[lang] || info.rules.de : [];
  const channelName = (c) => (lang === "en" ? c.en : c.de) || c.id;
  const visible = messages.filter((m) => !muted.includes(m.user.id));

  async function create(e) {
    e.preventDefault();
    const name = String(new FormData(e.currentTarget).get("name") || "").trim();
    if (name.length < 2) {
      setError(t("Gib deinem Chat einen Namen (2–24 Zeichen).", "Give your chat a name (2–24 characters)."));
      return;
    }
    try {
      const c = await createChat(name, slow);
      remember(c);
      await open(roomServer(c.code));
      setStatus(t(`Chat erstellt. Code für deine Freunde: ${c.code.toUpperCase()}`, `Chat created. Code for your friends: ${c.code.toUpperCase()}`));
    } catch (err) {
      fail(err);
    }
  }
  async function joinCode(e) {
    e.preventDefault();
    const c = cleanCode(String(new FormData(e.currentTarget).get("code") || ""));
    if (c.length !== 6) {
      setError(t("Der Code hat 6 Zeichen, zum Beispiel K7M2QX.", "The code has 6 characters, for example K7M2QX."));
      return;
    }
    try {
      const i = await client(roomServer(c)).info();
      remember({ code: c, name: i.name });
      await open(roomServer(c));
    } catch (err) {
      setError(err instanceof CommunityError && err.code === "not_found" ? t("Zu diesem Code gibt es keinen Chat.", "There is no chat with this code.") : explainCommunity(err, lang));
    }
  }
  function leaveChat() {
    saveSession(null, server);
    const l = loadChats().filter((x) => x.code !== code);
    saveChats(l);
    setChats(l);
    void open("");
  }
  async function join(e) {
    e.preventDefault();
    const f = new FormData(e.currentTarget);
    if (!f.get("accept")) {
      setError(t("Bitte bestätige zuerst die Regeln.", "Please accept the rules first."));
      return;
    }
    try {
      const r = await api.join(String(f.get("name") || "").trim(), info.rules.version);
      const s = { server, token: r.token, user: r.user, rulesVersion: info.rules.version };
      saveSession(s);
      setSession(s);
      setError("");
    } catch (err) {
      fail(err);
    }
  }
  async function acceptAgain() {
    try {
      await api.acceptRules(session.token, info.rules.version);
      const s = { ...session, rulesVersion: info.rules.version };
      saveSession(s);
      setSession(s);
      setShowRules(false);
      setError("");
    } catch (err) {
      fail(err);
    }
  }
  async function send(e) {
    e.preventDefault();
    const form = e.currentTarget;
    const text = form.elements.text.value;
    if (!text.trim()) return;
    try {
      const r = await api.send(session.token, channel, text);
      form.reset();
      // Don't move the poll cursor: messages from others sent just before ours must still arrive.
      setMessages((m) => mergeMessages(m, [r.message]));
      setError("");
    } catch (err) {
      fail(err);
    }
  }
  async function report(m, reason) {
    try {
      const r = await api.report(session.token, m.id, reason);
      if (r.hidden) setMessages((list) => list.filter((x) => x.id !== m.id));
      setStatus(t("Danke, die Nachricht wurde gemeldet.", "Thanks, the message was reported."));
    } catch (err) {
      fail(err);
    }
  }
  function toggleMute(id) {
    const next = muted.includes(id) ? muted.filter((x) => x !== id) : [...muted, id];
    setMuted(next);
    saveMuted(next);
  }
  function leave() {
    saveSession(null, server);
    setSession(null);
  }

  const createForm = (
    <form className="cc-setup" onSubmit={create}>
      <Plus size={28} />
      <h2>{t("Eigenen Chat erstellen", "Create your own chat")}</h2>
      <p>{t("Du bekommst einen kurzen Code mit 6 Zeichen. Gib ihn deinen Freunden, sie treten mit „Beitreten“ bei.", "You get a short 6-character code. Give it to your friends, they join with \"Join\".")}</p>
      <label className="native-field">
        {t("Name des Chats", "Chat name")}
        <input name="name" maxLength={24} placeholder={t("z. B. Meine Crew", "e.g. My crew")} autoComplete="off" />
      </label>
      <label className="native-field">
        {t("Slow-Mode", "Slow mode")}: {slow ? t(`eine Nachricht alle ${slow} s`, `one message every ${slow} s`) : t("aus", "off")}
        <input type="range" min={0} max={30} step={1} value={slow} onChange={(e) => setSlow(+e.target.value)} aria-label={t("Slow-Mode in Sekunden", "Slow mode in seconds")} />
      </label>
      <p className="area-note">{t("Name und Slow-Mode lassen sich danach nicht mehr ändern.", "Name and slow mode can't be changed afterwards.")}</p>
      <div className="native-actions">
        <button className="primary" type="submit">{t("Erstellen", "Create")}</button>
        <button className="quiet-button" type="button" onClick={() => setMode(null)}>{t("Abbrechen", "Cancel")}</button>
      </div>
    </form>
  );
  const joinForm = (
    <form className="cc-setup" onSubmit={joinCode}>
      <LogIn size={28} />
      <h2>{t("Chat beitreten", "Join a chat")}</h2>
      <label className="native-field">
        {t("Code von deinem Freund", "Code from your friend")}
        <input name="code" maxLength={8} placeholder="K7M2QX" autoComplete="off" spellCheck={false} style={{ textTransform: "uppercase", letterSpacing: "0.2em" }} />
      </label>
      <div className="native-actions">
        <button className="primary" type="submit">{t("Beitreten", "Join")}</button>
        <button className="quiet-button" type="button" onClick={() => setMode(null)}>{t("Abbrechen", "Cancel")}</button>
      </div>
    </form>
  );

  const rulesList = (
    <ol className="cc-rules">
      {rules.map((r) => (
        <li key={r}>{r}</li>
      ))}
    </ol>
  );

  let main;
  if (mode === "create") main = createForm;
  else if (mode === "join") main = joinForm;
  else if (!info)
    main = (
      <div className="cc-setup">
        <p role="status">{error ? t("Keine Verbindung.", "No connection.") : t("Verbinde …", "Connecting …")}</p>
        {isRoom && <button className="quiet-button" onClick={() => void open("")}>{t("Zum allgemeinen Chat", "To the general chat")}</button>}
      </div>
    );
  else if (!session)
    main = (
      <form className="cc-setup" onSubmit={join}>
        <ScrollText size={28} />
        <h2>{t("Regeln von", "Rules of")} {info.name}</h2>
        {rulesList}
        <label className="native-field">
          {t("Dein Name im Chat", "Your chat name")}
          <input
            name="name"
            defaultValue={b?.auth?.account?.name || ""}
            placeholder="Steve_123"
            maxLength={16}
            pattern="[A-Za-z0-9_]{3,16}"
            required
            autoComplete="off"
          />
        </label>
        <label className="cc-check">
          <input type="checkbox" name="accept" />
          {t("Ich habe die Regeln gelesen und halte mich daran.", "I have read the rules and will follow them.")}
        </label>
        <p className="area-note">
          {t(
            "Den Namen kannst du nach dem Beitreten mit deinem Minecraft-Konto verknüpfen. Nur Namen mit Haken sind geprüft. Gib nie Passwörter oder private Daten weiter.",
            "After joining you can link the name to your Minecraft account. Only names with a tick are checked. Never share passwords or private data.",
          )}
        </p>
        <button className="primary" type="submit">
          {t("Beitreten", "Join")}
        </button>
      </form>
    );
  else if (!rulesOk || showRules)
    main = (
      <div className="cc-setup">
        <ScrollText size={28} />
        <h2>{t("Regeln", "Rules")}</h2>
        {rulesList}
        {!rulesOk ? (
          <button className="primary" onClick={acceptAgain}>
            {t("Neue Regeln akzeptieren", "Accept new rules")}
          </button>
        ) : (
          <button className="quiet-button" onClick={() => setShowRules(false)}>
            {t("Zurück zum Chat", "Back to chat")}
          </button>
        )}
      </div>
    );
  else
    main = (
      <>
        <header className="cc-head">
          <Hash size={16} />
          <strong>{channelName(info.channels.find((c) => c.id === channel) || { id: channel })}</strong>
          {messages.length > visible.length && (
            <small>
              {t(`${messages.length - visible.length} ausgeblendet`, `${messages.length - visible.length} hidden`)}
            </small>
          )}
        </header>
        <div className="cc-log" ref={logRef} role="log" aria-live="polite" aria-label={t("Nachrichten", "Messages")}>
          {!visible.length && <p className="muted">{t("Noch keine Nachrichten. Sag Hallo!", "No messages yet. Say hello!")}</p>}
          {visible.map((m) => (
            <ChatMessage key={m.id} m={m} own={m.user.id === session.user.id} t={t} lang={lang} onReport={report} onMute={toggleMute} />
          ))}
        </div>
        <form className="cc-compose" onSubmit={send}>
          <input
            name="text"
            aria-label={t("Nachricht", "Message")}
            placeholder={t("Nachricht an #", "Message #") + channelName(info.channels.find((c) => c.id === channel) || { id: channel })}
            maxLength={info.limits.maxLength}
            autoComplete="off"
          />
          <button className="primary" type="submit" aria-label={t("Senden", "Send")}>
            <Send size={16} />
          </button>
        </form>
      </>
    );

  return (
    <div className="cc-layout">
      <aside className="glass cc-side">
        <div className="cc-server">
          <Users size={18} />
          <div>
            <strong>{t("Chats", "Chats")}</strong>
            <small>{t("Allgemein ist für alle da", "General is for everyone")}</small>
          </div>
        </div>
        <nav className="cc-channels" aria-label={t("Chats", "Chats")}>
          <button className={!isRoom && server === LOBBY ? "chosen" : ""} aria-current={!isRoom ? "true" : undefined} onClick={() => void open("")}>
            <Hash size={14} />
            {t("Allgemein", "General")}
            <Lock size={12} className="cc-lock" aria-label={t("kann nicht verlassen werden", "can't be left")} />
          </button>
          {chats.map((c) => (
            <button key={c.code} className={c.code === code ? "chosen" : ""} aria-current={c.code === code ? "true" : undefined} onClick={() => void open(roomServer(c.code))}>
              <Users size={14} />
              {c.name}
              <small className="cc-code">{c.code.toUpperCase()}</small>
            </button>
          ))}
        </nav>
        {info && session && rulesOk && server !== LOBBY && !isRoom && info.channels.length > 1 && (
          <nav className="cc-channels" aria-label={t("Kanäle", "Channels")}>
            {info.channels.map((c) => (
              <button key={c.id} className={c.id === channel ? "chosen" : ""} aria-current={c.id === channel ? "true" : undefined} onClick={() => setChannel(c.id)}>
                <Hash size={14} />
                {channelName(c)}
              </button>
            ))}
          </nav>
        )}
        <div className="cc-chat-buttons">
          <button className={"quiet-button" + (mode === "create" ? " chosen" : "")} onClick={() => { setError(""); setMode("create"); }}><Plus size={14} />{t("Erstellen", "Create")}</button>
          <button className={"quiet-button" + (mode === "join" ? " chosen" : "")} onClick={() => { setError(""); setMode("join"); }}><LogIn size={14} />{t("Beitreten", "Join")}</button>
        </div>
        <div className="cc-side-actions">
          {isRoom && (
            <button className="quiet-button" onClick={() => { navigator.clipboard?.writeText(code.toUpperCase()); setCopied(true); setTimeout(() => setCopied(false), 1500); }}>
              <Copy size={14} />
              {copied ? t("Code kopiert", "Code copied") : t(`Code ${code.toUpperCase()} kopieren`, `Copy code ${code.toUpperCase()}`)}
            </button>
          )}
          {info && session && (
            <button className="quiet-button" onClick={() => setShowRules(true)}>
              <ScrollText size={14} />
              {t("Regeln", "Rules")}
            </button>
          )}
          {isRoom && (
            <button className="quiet-button" onClick={leaveChat}>
              <LogOut size={14} />
              {t("Chat verlassen", "Leave chat")}
            </button>
          )}
          {!isRoom && session && (
            <button className="quiet-button" onClick={leave}>
              <LogOut size={14} />
              {t("Abmelden", "Sign out")}
            </button>
          )}
        </div>
        {session && (
          <p className="cc-me">
            <UserRound size={14} />
            {session.user.name}
            <small>#{session.user.tag}</small>
            <Badges u={session.user} t={t} lang={lang} />
          </p>
        )}
        {session && !session.user.verified && desktop && b?.auth?.account && server.startsWith(LOBBY) && (
          <button className="quiet-button" disabled={linking} onClick={link} title={t("Zeigt deinen echten Minecraft-Namen und deine Rolle. Dein Konto bestätigt Mojang, dein Passwort sieht OBI nie.", "Shows your real Minecraft name and your role. Mojang confirms your account, OBI never sees your password.")}>
            <BadgeCheck size={14} />
            {linking ? t("Verknüpfe …", "Linking …") : t("Mit Minecraft-Konto verknüpfen", "Link Minecraft account")}
          </button>
        )}
        {!!muted.length && (
          <button className="discover-row" onClick={() => { setMuted([]); saveMuted([]); }}>
            {t(`${muted.length} stummgeschaltet · alle aufheben`, `${muted.length} muted · unmute all`)}
            <Volume2 size={14} />
          </button>
        )}
        <p className="area-note">
          {t("Kein zweites Discord: hier wird über OBI und Designs geredet. Der OBI-Bot schaltet Regelbrecher stumm (erst 30 Minuten, dann länger).", "Not a second Discord: this is for talking about OBI and designs. The OBI bot mutes rule breakers (30 minutes first, then longer).")}
        </p>
      </aside>
      <section className="glass cc-main">
        {(error || status) && (
          <p className={error ? "cc-error" : "cc-status"} role={error ? "alert" : "status"} onClick={() => { setError(""); setStatus(""); }}>
            {error || status}
          </p>
        )}
        {main}
      </section>
    </div>
  );
}

/** Tick for a checked Minecraft name, and the role the OBI team gave. */
function Badges({ u, t, lang }) {
  const role = roleName(u.role, lang);
  return (
    <>
      {u.verified && <BadgeCheck size={13} className="cc-checked" aria-label={t("Minecraft-Name geprüft", "Minecraft name checked")} />}
      {role && <span className={"cc-role " + u.role}>{role}</span>}
    </>
  );
}

function ChatMessage({ m, own, t, lang, onReport, onMute }) {
  const [menu, setMenu] = useState(false);
  const time = new Date(m.at).toLocaleTimeString(lang === "en" ? "en-GB" : "de-DE", { hour: "2-digit", minute: "2-digit" });
  return (
    <article className={"cc-msg" + (own ? " own" : "")}>
      <header>
        <strong>{m.user.name}</strong>
        <small>#{m.user.tag}</small>
        <Badges u={m.user} t={t} lang={lang} />
        <time>{time}</time>
        {!own && (
          <span className="cc-actions">
            <button aria-label={t(`${m.user.name} melden`, `Report ${m.user.name}`)} title={t("Melden", "Report")} onClick={() => setMenu(!menu)}>
              <Flag size={13} />
            </button>
            <button aria-label={t(`${m.user.name} stummschalten`, `Mute ${m.user.name}`)} title={t("Für mich stummschalten", "Mute for me")} onClick={() => onMute(m.user.id)}>
              <VolumeX size={13} />
            </button>
          </span>
        )}
      </header>
      <p>{m.text}</p>
      {menu && (
        <div className="cc-report" role="group" aria-label={t("Grund der Meldung", "Report reason")}>
          {REASONS.map(([de, en]) => (
            <button
              key={de}
              className="quiet-button"
              onClick={() => {
                setMenu(false);
                onReport(m, de);
              }}
            >
              {lang === "en" ? en : de}
            </button>
          ))}
        </div>
      )}
    </article>
  );
}
