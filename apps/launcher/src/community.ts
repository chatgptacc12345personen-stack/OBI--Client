// Community chat client. In the desktop app every request goes through the Rust
// command `community_request` (fixed API paths, server from the saved config);
// in the browser preview it uses fetch directly.
import { invoke, isTauri } from "@tauri-apps/api/core";
import { validServerUrl } from "../../../packages/configuration";

export interface Channel {
  id: string;
  de: string;
  en: string;
}
export interface Info {
  api: number;
  name: string;
  channels: Channel[];
  rules: { version: number; de: string[]; en: string[] };
  limits: { maxLength: number; messagesPerWindow: number; windowSeconds: number };
}
export interface ChatUser {
  id: string;
  name: string;
  tag: string;
  /** the name belongs to a Minecraft account */
  verified?: boolean;
  /** given by the OBI team: "erfinder" or "beta" */
  role?: string;
}
export const roleName = (role: string | undefined, lang: "de" | "en") =>
  role === "erfinder" ? (lang === "en" ? "Inventor" : "Erfinder") : role === "beta" ? (lang === "en" ? "Beta tester" : "Beta-Tester") : "";
export interface Message {
  id: number;
  channel: string;
  user: ChatUser;
  text: string;
  at: number;
}
export interface Session {
  server: string;
  token: string;
  user: ChatUser;
  rulesVersion: number;
}
export class CommunityError extends Error {
  constructor(
    public code: string,
    public data: Record<string, unknown> = {},
  ) {
    super(code);
  }
}

/** Turns user input like "192.168.1.20:8787/" into "http://192.168.1.20:8787". "" if invalid. */
export function normalizeServerUrl(input: string): string {
  let s = input.trim();
  if (!s) return "";
  if (!/^[a-z]+:\/\//i.test(s)) s = "http://" + s;
  s = s.replace(/\/+$/, "");
  const m = /^(https?):\/\/(.*)$/i.exec(s);
  if (!m) return "";
  const out = m[1].toLowerCase() + "://" + m[2];
  return out && validServerUrl(out) ? out : "";
}

type Transport = (method: "GET" | "POST", path: string, token?: string, body?: unknown) => Promise<{ status: number; body: any }>;

/** The public OBI Lobby; used when no own server is set. Own rooms: LOBBY + "/r/<code>". */
export const LOBBY = "https://obi-lobby.obiclient.workers.dev";
/** A short code for an own chat: 6 characters without look-alikes (no l, o, 0, 1). */
export const newCode = () => Array.from(crypto.getRandomValues(new Uint8Array(6)), (b) => "abcdefghijkmnpqrstuvwxyz23456789"[b % 32]).join("");
export const roomServer = (code: string) => LOBBY + "/r/" + code;
export const roomCode = (server: string) => (server.startsWith(LOBBY + "/r/") ? server.slice(LOBBY.length + 3) : "");
/** "AB C12-3" → "abc123"; "" if it can't be a code. */
export function cleanCode(input: string): string {
  const c = input.trim().toLowerCase().replace(/^.*\/r\//, "").replace(/[^a-z0-9]/g, "");
  return /^[a-z0-9]{4,24}$/.test(c) ? c : "";
}

/** Links your chat name with your Minecraft account (desktop app, OBI Lobby only). */
export async function linkChat(server: string, token: string): Promise<ChatUser> {
  let r: { status: number; body: any };
  try {
    r = await invoke("chat_link", { token, room: roomCode(server) || null });
  } catch (e) {
    throw new CommunityError("link", { detail: String(e) });
  }
  if (r.status !== 200) throw new CommunityError(r.body?.error === "unauthorized" ? "unauthorized" : "link");
  return r.body.user;
}

export function transport(server: string): Transport {
  if (isTauri())
    return (method, path, token, body) => invoke("community_request", { method, path, token: token ?? null, body: body ?? null, room: roomCode(server) || null });
  return async (method, path, token, body) => {
    const r = await fetch(server + path, {
      method,
      headers: {
        ...(body !== undefined ? { "content-type": "application/json" } : {}),
        ...(token ? { authorization: "Bearer " + token } : {}),
      },
      body: body !== undefined ? JSON.stringify(body) : undefined,
      signal: AbortSignal.timeout(10000),
    });
    return { status: r.status, body: await r.json().catch(() => ({ error: "not_obi" })) };
  };
}

export function client(server: string, send: Transport = transport(server)) {
  async function call<T>(method: "GET" | "POST", path: string, token?: string, body?: unknown): Promise<T> {
    let r;
    try {
      r = await send(method, path, token, body);
    } catch (e) {
      const detail = String(e);
      throw new CommunityError(
        detail.includes("no server set") ? "no_server" : detail.includes("no OBI server") ? "not_obi" : "offline",
        { detail },
      );
    }
    if (r.status >= 200 && r.status < 300) return r.body as T;
    const { error, ...rest } = r.body || {};
    throw new CommunityError(typeof error === "string" ? error : "server", rest);
  }
  return {
    info: () => call<Info & { code?: string; general?: boolean }>("GET", "/api/info"),
    create: (name: string, slow: number) => call<{ ok: true; code: string; name: string; slow: number }>("POST", "/api/create", undefined, { name, slow }),
    join: (name: string, rulesVersion: number) =>
      call<{ token: string; user: ChatUser }>("POST", "/api/join", undefined, { name, rulesVersion }),
    acceptRules: (token: string, rulesVersion: number) => call<{ ok: true }>("POST", "/api/accept-rules", token, { rulesVersion }),
    me: (token: string) => call<{ user: ChatUser; mutedUntil: number }>("GET", "/api/me", token),
    messages: (channel: string, after = 0) =>
      call<{ messages: Message[]; latest: number }>(
        "GET",
        `/api/messages?channel=${encodeURIComponent(channel)}${after ? "&after=" + after : ""}`,
      ),
    send: (token: string, channel: string, text: string) =>
      call<{ message: Message }>("POST", "/api/messages", token, { channel, text }),
    report: (token: string, messageId: number, reason: string) =>
      call<{ ok: true; hidden: boolean }>("POST", "/api/report", token, { messageId, reason }),
  };
}

/** Readable DE/EN text for an error code from the server or the bridge. */
export function explainCommunity(e: unknown, lang: "de" | "en"): string {
  const t = (de: string, en: string) => (lang === "en" ? en : de);
  if (!(e instanceof CommunityError)) return t("Unbekannter Fehler im Chat.", "Unknown chat error.");
  const d = e.data as any;
  switch (e.code) {
    case "offline":
      return t(
        "Der Community-Server ist nicht erreichbar. Prüfe die Adresse und ob der Server läuft.",
        "The community server can't be reached. Check the address and that the server is running.",
      );
    case "no_server":
      return t("Trage zuerst die Server-Adresse ein.", "Enter the server address first.");
    case "not_obi":
      return t("Unter dieser Adresse läuft kein OBI-Community-Server.", "There is no OBI community server at this address.");
    case "unauthorized":
      return t("Deine Chat-Sitzung ist abgelaufen. Tritt bitte neu bei.", "Your chat session expired. Please join again.");
    case "banned":
      return t("Du wurdest aus diesem Chat ausgeschlossen.", "You were banned from this chat.");
    case "muted":
      if (d.until > Date.now() + 30 * 86400_000) return t("Du bist in diesem Chat dauerhaft gesperrt.", "You are blocked in this chat for good.");
      return t(
        `Du bist bis ${new Date(d.until).toLocaleTimeString("de-DE", { hour: "2-digit", minute: "2-digit" })} Uhr stummgeschaltet.`,
        `You are muted until ${new Date(d.until).toLocaleTimeString("en-GB", { hour: "2-digit", minute: "2-digit" })}.`,
      );
    case "rules_changed":
      return t("Die Regeln wurden geändert. Bitte lies sie und bestätige sie neu.", "The rules changed. Please read and accept them again.");
    case "link":
      return t("Dein Minecraft-Konto konnte gerade nicht bestätigt werden. Versuch es gleich noch einmal.", "Your Minecraft account could not be confirmed just now. Try again in a moment.");
    case "taken":
      return t("Dieser Code ist schon vergeben. Versuch es nochmal.", "This code is already taken. Try again.");
    case "rate_limited":
      return t(`Langsam! Warte ${d.retryAfter ?? 5} Sekunden.`, `Slow down! Wait ${d.retryAfter ?? 5} seconds.`);
    case "rejected":
      return ((
        {
          name: t("Name: 3–16 Zeichen, nur Buchstaben, Zahlen und _. Keine Schimpfwörter.", "Name: 3–16 characters, letters, digits and _ only. No swear words."),
          blocked_word: t("Nicht gesendet: Die Nachricht enthält ein gesperrtes Wort.", "Not sent: the message contains a blocked word."),
          link: t("Nicht gesendet: Links sind in diesem Chat nicht erlaubt.", "Not sent: links aren't allowed in this chat."),
          caps: t("Nicht gesendet: Bitte nicht nur in Großbuchstaben schreiben.", "Not sent: please don't write in all caps."),
          spam: t("Nicht gesendet: Das sieht nach Spam aus.", "Not sent: that looks like spam."),
          duplicate: t("Nicht gesendet: Du hast das gerade schon geschrieben.", "Not sent: you just wrote that."),
          too_long: t("Nicht gesendet: Die Nachricht ist zu lang.", "Not sent: the message is too long."),
          too_many_lines: t("Nicht gesendet: zu viele Zeilen.", "Not sent: too many lines."),
          empty: t("Die Nachricht ist leer.", "The message is empty."),
          own_message: t("Eigene Nachrichten kannst du nicht melden.", "You can't report your own messages."),
        } as Record<string, string>
      )[d.reason] ?? t("Nicht gesendet: verstößt gegen die Regeln.", "Not sent: breaks the rules.")) +
        (d.banned ? t(" Der OBI-Bot hat dich wegen wiederholter Verstöße gesperrt.", " The OBI bot banned you for repeated rule breaks.")
          : d.mutedUntil ? t(` Der OBI-Bot hat dich bis ${new Date(d.mutedUntil).toLocaleString("de-DE", { day: "2-digit", month: "2-digit", hour: "2-digit", minute: "2-digit" })} Uhr stummgeschaltet.`, ` The OBI bot muted you until ${new Date(d.mutedUntil).toLocaleString("en-GB", { day: "2-digit", month: "2-digit", hour: "2-digit", minute: "2-digit" })}.`) : "");
    case "not_found":
      return t("Nicht gefunden.", "Not found.");
    default:
      return t("Der Server hat einen Fehler gemeldet.", "The server reported an error.");
  }
}

// Sessions (one per chat), your own chats and the personal mute list are stored on this device only.
const SESSION_KEY = "obi.community.session"; // before 0.0.23: one session
const SESSIONS_KEY = "obi.community.sessions";
const CHATS_KEY = "obi.community.chats";
const MUTED_KEY = "obi.community.muted";
function sessions(): Record<string, Session> {
  try {
    const m = JSON.parse(localStorage.getItem(SESSIONS_KEY) || "{}");
    return m && typeof m === "object" && !Array.isArray(m) ? m : {};
  } catch {
    return {};
  }
}
export function loadSession(server: string): Session | null {
  const s = sessions()[server];
  if (s && typeof s.token === "string") return s;
  try {
    const old = JSON.parse(localStorage.getItem(SESSION_KEY) || "null");
    return old && old.server === server && typeof old.token === "string" ? old : null;
  } catch {
    return null;
  }
}
export function saveSession(s: Session | null, server = s?.server) {
  if (!server) return;
  const m = sessions();
  if (s) m[server] = s;
  else delete m[server];
  localStorage.setItem(SESSIONS_KEY, JSON.stringify(m));
  try {
    if (!s && JSON.parse(localStorage.getItem(SESSION_KEY) || "null")?.server === server) localStorage.removeItem(SESSION_KEY);
  } catch {
    /* old entry unreadable: leave it */
  }
}
export interface OwnChat { code: string; name: string }
export function loadChats(): OwnChat[] {
  try {
    const v = JSON.parse(localStorage.getItem(CHATS_KEY) || "[]");
    return Array.isArray(v) ? v.filter((c) => c && cleanCode(String(c.code)) === c.code && typeof c.name === "string").slice(0, 20) : [];
  } catch {
    return [];
  }
}
export const saveChats = (l: OwnChat[]) => localStorage.setItem(CHATS_KEY, JSON.stringify(l.slice(0, 20)));
/** Creates an own chat with a fresh 6-character code (a taken code is retried). */
export async function createChat(name: string, slow: number, make = (code: string) => client(roomServer(code))): Promise<OwnChat> {
  for (let i = 0; ; i++) {
    const code = newCode();
    try {
      const r = await make(code).create(name, slow);
      return { code: r.code, name: r.name };
    } catch (e) {
      if (!(e instanceof CommunityError && e.code === "taken") || i >= 4) throw e;
    }
  }
}
/** Chats for the CHAT box in the game menu: the general chat first, then your own chats you joined. */
export function gameChats(): { chat: { server: string; token: string; name: string } | null; chats: { server: string; token: string; name: string }[] } {
  const lobby = loadSession(LOBBY) || loadSession("");
  const chats = loadChats().map((c) => ({ server: roomServer(c.code), token: loadSession(roomServer(c.code))?.token || "", name: c.name }));
  return { chat: lobby ? { server: lobby.server, token: lobby.token, name: "Allgemein" } : null, chats };
}
export function loadMuted(): string[] {
  try {
    const v = JSON.parse(localStorage.getItem(MUTED_KEY) || "[]");
    return Array.isArray(v) ? v.filter((x) => typeof x === "string").slice(0, 500) : [];
  } catch {
    return [];
  }
}
export const saveMuted = (ids: string[]) => localStorage.setItem(MUTED_KEY, JSON.stringify(ids));

/** Merge newly fetched messages, drop duplicates, keep the last `keep`. */
export function mergeMessages(old: Message[], incoming: Message[], keep = 200): Message[] {
  const seen = new Set(old.map((m) => m.id));
  const out = old.concat(incoming.filter((m) => !seen.has(m.id)));
  out.sort((a, b) => a.id - b.id);
  return out.slice(-keep);
}
