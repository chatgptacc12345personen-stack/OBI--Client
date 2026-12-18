import { invoke, isTauri } from "@tauri-apps/api/core";
import { listen } from "@tauri-apps/api/event";
import { defaults, validate } from "../../../packages/configuration";
import type { Config, Version, Progress } from "../../../packages/shared-types";
import { gameChats } from "./community";
export const desktop = isTauri();
export interface Account {
  name: string;
  uuid: string;
  skin_data_url?: string | null;
}
export interface AuthStatus {
  configured: boolean;
  account: Account | null;
}
export const accountStatus = () =>
  desktop
    ? invoke<AuthStatus>("account_status")
    : Promise.resolve({ configured: false, account: null } as AuthStatus);
export async function signIn(onStage?: (stage: string) => void) {
  const unlisten = onStage
    ? await listen<string>("auth-stage", (e) => onStage(e.payload))
    : undefined;
  try {
    return await invoke<Account>("sign_in");
  } finally {
    unlisten?.();
  }
}
export const cancelSignIn = () =>
  desktop ? invoke<void>("cancel_sign_in") : Promise.resolve();
export const restoreAccount = () => invoke<Account | null>("restore_account");
export const signOut = () => invoke<void>("sign_out");
export async function launch(
  profileId: string,
  onProgress: (p: Progress) => void,
) {
  const unlisten = await listen<Progress>("install-progress", (e) =>
    onProgress(e.payload),
  );
  try {
    // your OBI chat session, so the chat in the in-game OBI menu can write too (read only without)
    let chats: ReturnType<typeof gameChats> = { chat: null, chats: [] };
    try {
      chats = gameChats();
    } catch {
      /* no chats: the game menu only reads */
    }
    return await invoke<string>("launch", { profileId, chat: chats.chat, chats: chats.chats });
  } finally {
    unlisten();
  }
}
export async function loadConfig(): Promise<Config> {
  const raw = desktop
    ? await invoke<Config | null>("load_config")
    : JSON.parse(localStorage.getItem("onyx.config") || "null");
  return raw ? validate(raw) : defaults();
}
export async function saveConfig(config: Config) {
  validate(config);
  if (desktop) await invoke("save_config", { config });
  else localStorage.setItem("onyx.config", JSON.stringify(config));
}
export async function versions(): Promise<Version[]> {
  if (desktop) return invoke("versions");
  const r = await fetch(
    "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json",
    { signal: AbortSignal.timeout(20000) },
  );
  if (!r.ok) throw Error(`Minecraft manifest: HTTP ${r.status}`);
  return (await r.json()).versions;
}
export async function install(
  profileId: string,
  onProgress: (p: Progress) => void,
) {
  if (!desktop) throw Error("Downloads require the desktop application.");
  const unlisten = await listen<Progress>("install-progress", (e) =>
    onProgress(e.payload),
  );
  try {
    return await invoke<string>("install", { profileId });
  } finally {
    unlisten();
  }
}
export const diagnostics = () =>
  desktop
    ? invoke<string>("diagnostics")
    : Promise.resolve(
        "Browser preview — native diagnostics available in desktop app.",
      );
export const logs = () =>
  desktop
    ? invoke<string>("read_logs")
    : Promise.resolve("Browser preview — no native logs.");

export interface NewsItem {
  title: string;
  version: string;
  kind: string;
  date: string;
  summary: string;
  image: string | null;
}
export const news = (): Promise<NewsItem[]> =>
  desktop ? invoke<NewsItem[]>("news") : Promise.resolve([]);
export interface Friend {
  id: string;
  name?: string;
  skin?: string | null;
}
export interface FriendsState {
  me: string;
  /** friends list of the Microsoft account: null = not known */
  ms: boolean | null;
  friends: (Friend & { obi: boolean; online: boolean; game: boolean; mode: string; server: string })[];
  pending: Friend[];
  requests: Friend[];
}
export const friendsOn = (): Promise<boolean> => (desktop ? invoke<boolean>("friends_on") : Promise.resolve(false));
export const friendsSet = (on: boolean) => invoke<void>("friends_set", { on });
export const friendsState = () => invoke<FriendsState>("friends_state");
export const friendsAct = (action: string, who: string) => invoke<void>("friends_act", { action, who });
export interface RoleEntry extends Friend { role: string }
/** Who has a role from the OBI team; with `who` gives ("beta") or takes ("") one first. Only for the inventor. */
export const roles = (who?: string, role?: string) => invoke<RoleEntry[]>("roles", { who: who ?? null, role: role ?? null });
/** Fires with "running" / "stopped" while Minecraft runs. */
export async function onGameStatus(cb: (s: string) => void) {
  if (!desktop) return () => {};
  return listen<string>("game-status", (e) => cb(e.payload));
}

/* ---------- Mods, resource packs, shaders (Modrinth) ---------- */
export type ModKind = "mod" | "resourcepack" | "shader" | "modpack";
export interface PackInfo {
  name: string;
  versionNumber: string;
  gameVersion: string;
  loader: string;
  loaderVersion: string;
  files: number;
}
export interface ModHit {
  projectId: string;
  slug: string;
  title: string;
  description: string;
  author: string;
  iconUrl: string | null;
  downloads: number;
  categories: string[];
  compatible?: boolean | null;
}
export interface ModPage {
  hits: ModHit[];
  offset: number;
  total: number;
}
export interface InstalledMod {
  projectId: string;
  versionId: string;
  title: string;
  versionNumber: string;
  fileName: string;
  iconUrl: string | null;
  requiredBy: string | null;
  /** false when switched off (file renamed to .disabled); missing = on */
  enabled?: boolean;
}
export interface ModQuery {
  query: string;
  gameVersion: string;
  category: string;
  sort: string;
  offset: number;
  kind: ModKind;
  loader: string;
}
const desktopOnly = () => Promise.reject(Error("Mods require the desktop application."));
export const modSearch = (query: ModQuery) =>
  desktop ? invoke<ModPage>("mod_search", { query }) : desktopOnly();
/** Curated essentials; `compatible` says whether a build exists for the version and loader. */
export const modEssentials = (gameVersion: string, loader: string) =>
  desktop ? invoke<ModHit[]>("mod_essentials", { gameVersion, loader }) : Promise.resolve([] as ModHit[]);
export const modProjects = (slugs: string[], gameVersion: string, loader: string) =>
  desktop ? invoke<ModHit[]>("mod_projects", { slugs, gameVersion, loader }) : Promise.resolve([] as ModHit[]);
export const modList = (profileId: string, kind: ModKind) =>
  desktop ? invoke<InstalledMod[]>("mod_list", { profileId, kind }) : Promise.resolve([] as InstalledMod[]);
export const modInstall = (profileId: string, projectId: string, kind: ModKind) =>
  desktop ? invoke<InstalledMod[]>("mod_install", { profileId, projectId, kind }) : desktopOnly();
export const modRemove = (profileId: string, kind: ModKind, fileName: string) =>
  desktop ? invoke<void>("mod_remove", { profileId, kind, fileName }) : desktopOnly();
/** Switches a mod or pack on or off: the file is renamed to "<name>.disabled" and back. */
export const modToggle = (profileId: string, kind: ModKind, fileName: string, enabled: boolean) =>
  desktop ? invoke<void>("mod_toggle", { profileId, kind, fileName, enabled }) : desktopOnly();
/** Installs a Modrinth modpack into a (new, empty) profile's game directory. */
export const modpackInstall = (profileId: string, projectId: string) =>
  desktop ? invoke<PackInfo>("modpack_install", { profileId, projectId }) : desktopOnly();
export async function modImport(profileId: string, file: File) {
  if (!desktop) return desktopOnly();
  const bytes = new Uint8Array(await file.arrayBuffer());
  return invoke<string>("mod_import", bytes, {
    headers: { "onyx-profile": encodeURIComponent(profileId), "onyx-file": encodeURIComponent(file.name) },
  });
}
// Studio AI over the OBI AI server (desktop only). The server holds the key; players only send their words.
export interface AiStatus {
  ready: boolean;
  kinds?: string[];
  /** the server can look at a picture sent with the wish */
  images?: boolean;
  /** the server can change a picture or paint a new one (OBI Premium) */
  paints?: boolean;
  model: string;
  error: string;
}
export const aiStatus = () =>
  desktop ? invoke<AiStatus>("ai_status") : Promise.resolve(null);
/** Premium state and free AI requests left (3 per two weeks without Premium). */
/** plan: free (3 requests / 14 days), premium (25 requests / 14 days), owner (no request limit). left/limit null = no limit. */
export interface AiQuota { plan?: "free" | "premium" | "owner"; premium: boolean; hasKey: boolean; keyRejected?: boolean; left: number | null; limit?: number | null; free: number; resetsAt: number | null }
export const aiQuota = () => (desktop ? invoke<AiQuota>("ai_quota") : Promise.resolve(null));
export const premiumSet = (key: string) => invoke<AiQuota>("premium_set", { key });
/** Pages of the OBI website the launcher may open in the browser. */
export type SitePage = "" | "premium.html" | "kauf.html?was=premium" | "updates.html" | "bewertungen.html" | "danke.html?beispiel";
export const SITE = "https://obi-client.obiclient.workers.dev";
export const openSite = (page: SitePage) => (desktop ? invoke<void>("open_site", { page }) : Promise.resolve(void window.open(`${SITE}/${page}`, "_blank", "noopener")));
export const aiPlan = (area: string, text: string) =>
  invoke<unknown>("ai_plan", { area, text });
export type AiKind = "sword" | "sky" | "skin" | "tool" | "crosshair" | "cape" | "sound" | "preset" | "effects" | "anim" | "outline" | "items";
/** An earlier wish of the conversation and what the AI answered. */
export interface AiSaid { you: string; did: string }
/** image: a small data URL of the picture in the conversation (studio/picture.ts), remembered: not attached just now. */
export interface AiTalk { image: string | null; remembered: boolean; earlier: AiSaid[] }
export const aiDesign = (kind: AiKind, text: string, current: unknown, talk?: AiTalk) =>
  invoke<unknown>("ai_design", { kind, text, current, talk: talk ?? null });
/** Changes a picture, or paints a new one without `image`. ratio = width / height of the result. */
export const aiPicture = (text: string, image: string | null, cutout: boolean, ratio: number) =>
  invoke<{ image: string }>("ai_picture", { text, image, cutout, ratio });

// Studio designs (swords, skies, tools). Desktop: files in the OBI data folder; browser preview: localStorage.
export interface StoredDesign { id: string; kind: "sword" | "sky" | "tool" | "sound"; name: string; spec: unknown; mc?: unknown; custom?: unknown; updated: number }
/** tools: vanilla item name (e.g. "diamond_sword", "bow") → tool design id. Wins over `swords`. */
export interface ActiveDesigns { swords: Record<string, string>; sky: string | null; tools?: Record<string, string> }
const LS = "onyx.designs.v1", LSA = "onyx.designs.active.v1";
const lsGet = <T,>(k: string, d: T): T => { try { return JSON.parse(localStorage.getItem(k) || "") as T; } catch { return d; } };
export const designList = (): Promise<StoredDesign[]> =>
  desktop ? invoke<StoredDesign[]>("design_list") : Promise.resolve(lsGet<StoredDesign[]>(LS, []));
/** Game files of a sword: mesh JSON for the OBI mod, its texture and (optional) glow texture. */
export interface DesignFiles { png?: Uint8Array; glow?: Uint8Array; mesh?: string }
export async function designSave(d: StoredDesign, files: DesignFiles = {}) {
  const bytes = (b?: Uint8Array) => (b ? Array.from(b) : null);
  if (desktop) return invoke<void>("design_save", { design: d, png: bytes(files.png), glow: bytes(files.glow), mesh: files.mesh ?? null });
  localStorage.setItem(LS, JSON.stringify([...lsGet<StoredDesign[]>(LS, []).filter((x) => x.id !== d.id), d]));
}
export async function designDelete(id: string) {
  if (desktop) return invoke<void>("design_delete", { id });
  localStorage.setItem(LS, JSON.stringify(lsGet<StoredDesign[]>(LS, []).filter((x) => x.id !== id)));
}
export const designActive = (): Promise<ActiveDesigns> =>
  desktop ? invoke<ActiveDesigns>("design_active") : Promise.resolve(lsGet<ActiveDesigns>(LSA, { swords: {}, sky: null, tools: {} }));
export async function designSetActive(a: ActiveDesigns) {
  if (desktop) return invoke<void>("design_set_active", { active: a });
  localStorage.setItem(LSA, JSON.stringify(a));
}

// Visual effects (crosshair, outline, swing, cape, glint): one settings object + two textures.
const LSV = "obi.visuals.v1";
export const visualsGet = (): Promise<unknown> =>
  desktop ? invoke<unknown>("visuals_get") : Promise.resolve(lsGet<unknown>(LSV, null));
export async function visualsSave(settings: unknown, game: unknown, files: { cape?: Uint8Array; glint?: Uint8Array }) {
  const bytes = (b?: Uint8Array) => (b ? Array.from(b) : null);
  if (desktop) return invoke<void>("visuals_save", { settings, game, cape: bytes(files.cape), glint: bytes(files.glint) });
  localStorage.setItem(LSV, JSON.stringify(settings));
}

// Own skin (client-side only): editor state + the 64x64 PNG. png = null switches the skin off.
const LSS = "obi.skin.v1";
export const skinGet = (): Promise<unknown> =>
  desktop ? invoke<unknown>("skin_get") : Promise.resolve(lsGet<unknown>(LSS, null));
export async function skinSave(settings: unknown, png: Uint8Array | null, slim: boolean) {
  if (desktop) return invoke<void>("skin_save", { settings, png: png ? Array.from(png) : null, slim });
  localStorage.setItem(LSS, JSON.stringify(settings));
}

// Graphics preset (Studio "Client Preset"): vanilla video settings written into options.txt at game start.
const LSP = "obi.preset.v1";
export const presetGet = (): Promise<unknown> =>
  desktop ? invoke<unknown>("preset_get") : Promise.resolve(lsGet<unknown>(LSP, null));
export async function presetSave(settings: unknown) {
  if (desktop) return invoke<void>("preset_save", { settings });
  localStorage.setItem(LSP, JSON.stringify(settings));
}

/** Live launcher and game output lines (also written to launcher.log). */
export async function onGameLog(cb: (line: string) => void) {
  if (!desktop) return () => {};
  return listen<string>("game-log", (e) => cb(e.payload));
}

/* ---------- Repair after a crash ---------- */
export type RepairFix =
  | { kind: "disableMod"; file: string; name: string }
  | { kind: "ram"; from: number; to: number }
  | { kind: "officialJava" };
export interface RepairFinding { cause: string; evidence: string; fix: RepairFix | null }
/** Known causes in the last start's output and the newest crash report. */
export const repairDiagnose = (profileId: string) =>
  desktop ? invoke<RepairFinding[]>("repair_diagnose", { profileId }) : Promise.resolve([] as RepairFinding[]);
/** Applies one fix, or takes it back with undo. */
export const repairApply = (profileId: string, fix: RepairFix, undo = false) =>
  desktop ? invoke<void>("repair_apply", { profileId, fix, undo }) : desktopOnly();

/* ---------- Import from other launchers ---------- */
export interface ImportContent { mods: number; resourcepacks: number; shaderpacks: number; options: boolean; servers: boolean; worlds: number; worldsMb: number; skipped: number; own: number }
export interface ImportCandidate { source: string; name: string; version: string; loader: string; gameDirectory: string; note: string; content: ImportContent }
export interface ImportCopied { mods: number; resourcepacks: number; shaderpacks: number; options: boolean; servers: boolean; config: boolean; worlds: number; skipped: number; own: number; switchedOff: number }
/** worlds: also copy the singleplayer worlds (the size is shown before). */
export const importProfileContent = (source: string, name: string, profileId: string, worlds = false) =>
  invoke<ImportCopied>("import_profile_content", { source, name, profileId, worlds });
/** Switches off what does not fit OBI in a profile imported earlier; returns how many mods. */
export const tidyImportedProfile = (profileId: string) => invoke<number>("tidy_imported_profile", { profileId });
export const scanImportProfiles = () =>
  desktop ? invoke<ImportCandidate[]>("scan_import_profiles") : Promise.resolve([] as ImportCandidate[]);
/** Title picture for the game's title screen (PNG made by studio/titleArt.ts). */
export interface TitleActor { png: Uint8Array; meta: Record<string, unknown>; /** film worlds: what stands in front of the player (PNG) */ front?: Uint8Array | null }
export const titleArtSave = (png: Uint8Array, actor?: TitleActor | null) =>
  desktop ? invoke<void>("title_art_save", { png: Array.from(png), actor: actor ? Array.from(actor.png) : null, actorMeta: actor?.meta ?? null, front: actor?.front ? Array.from(actor.front) : null }) : Promise.resolve();
/** The OBI skin you wear (Skin editor) as PNG bytes, or null. */
export const skinWorn = (): Promise<{ png: number[]; slim: boolean } | null> =>
  desktop ? invoke<{ png: number[]; slim: boolean } | null>("skin_worn") : Promise.resolve(null);
/** Item designs: what is chosen, and whether Premium is known to be active (by key or in the game). */
export const itemsGet = (): Promise<{ items: unknown; premium: boolean }> =>
  desktop ? invoke("items_get") : Promise.resolve({ items: JSON.parse(localStorage.getItem("obi.items") || "{}"), premium: false });
export const itemsSave = (items: unknown): Promise<void> =>
  desktop ? invoke("items_save", { items }) : Promise.resolve(localStorage.setItem("obi.items", JSON.stringify(items)));
/** Textures of the installed Minecraft as base64 PNGs, for the pictures. */
export const itemTextures = (paths: string[]): Promise<Record<string, string>> =>
  desktop ? invoke("item_textures", { paths }) : Promise.resolve({});
