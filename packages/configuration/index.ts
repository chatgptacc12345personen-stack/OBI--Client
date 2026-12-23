import type { Config, Profile, UiStyle } from "../shared-types";
import { UI_STYLES } from "../shared-types";
export const defaultSettings = () => ({
  language: "de" as const,
  accent: "#9F86F0",
  animations: true,
  blur: false,
  gameDirectory: "",
  ram: 4096,
  launchBehavior: "keep" as const,
  world: "",
  aiEnabled: true,
  communityServer: "",
  uiStyle: "obsidian" as UiStyle,
  modUpdates: true,
});
/** "" or an http(s) origin without path, user info or query (community server). */
export const validServerUrl = (u: unknown): boolean =>
  typeof u === "string" &&
  (u === "" ||
    (u.length <= 200 &&
      /^https?:\/\/[A-Za-z0-9.-]+(:[0-9]{1,5})?(\/r\/[a-z0-9]{4,24})?$/.test(u) &&
      !/\.\./.test(u)));
export const createProfile = (ram = 4096): Profile => ({
  id: crypto.randomUUID(),
  name: "Default",
  version: "",
  loader: "vanilla",
  ram,
  jvmArgs: [],
  gameDirectory: "",
});
export function defaults(): Config {
  const p = createProfile();
  return {
    schemaVersion: 1,
    activeProfile: p.id,
    profiles: [p],
    settings: defaultSettings(),
  };
}
/** "" or a local absolute Windows path without parent segments. */
export const validDirectory = (d: unknown): boolean =>
  typeof d === "string" &&
  (d === "" ||
    (d.length <= 260 &&
      /^[A-Za-z]:[\\/]/.test(d) &&
      !/[\0<>"|?*]/.test(d) &&
      !d.slice(2).includes(":") &&
      !d.split(/[\\/]/).includes("..")));
export function validate(c: Config): Config {
  if (
    !c ||
    typeof c !== "object" ||
    c.schemaVersion !== 1 ||
    !Array.isArray(c.profiles) ||
    !c.profiles.length ||
    c.profiles.length > 100
  )
    throw Error("Invalid configuration / Ungültige Konfiguration");
  const ids = new Set<string>();
  for (const p of c.profiles) {
    // Configs saved before per-profile directories existed: default to "".
    if (p && typeof p === "object" && p.gameDirectory === undefined) p.gameDirectory = "";
    if (
      !p ||
      typeof p !== "object" ||
      typeof p.id !== "string" ||
      !/^[a-zA-Z0-9-]{1,64}$/.test(p.id) ||
      ids.has(p.id) ||
      typeof p.name !== "string" ||
      !p.name.trim() ||
      p.name.length > 80 ||
      typeof p.version !== "string" ||
      (p.version !== "" && !/^[a-zA-Z0-9._ -]{1,100}$/.test(p.version)) ||
      !["vanilla", "fabric", "quilt", "neoforge", "forge"].includes(p.loader) ||
      !Number.isInteger(p.ram) ||
      p.ram < 1024 ||
      p.ram > 32768 ||
      !Array.isArray(p.jvmArgs) ||
      p.jvmArgs.length > 64 ||
      p.jvmArgs.some(
        (a) =>
          typeof a !== "string" ||
          a.length > 1024 ||
          !/^-(XX:|D)/.test(a) ||
          /[\r\n\0]/.test(a),
      ) ||
      !validDirectory(p.gameDirectory)
    )
      throw Error("Invalid profile / Ungültiges Profil");
    ids.add(p.id);
  }
  if (!ids.has(c.activeProfile)) throw Error("Active profile missing");
  const s = c.settings;
  if (s && typeof s === "object" && s.world === undefined) s.world = "";
  if (s && typeof s === "object" && s.aiEnabled === undefined) s.aiEnabled = true;
  if (s && typeof s === "object" && s.communityServer === undefined) s.communityServer = "";
  if (s && typeof s === "object" && s.uiStyle === undefined) s.uiStyle = "obsidian";
  if (s && typeof s === "object" && s.modUpdates === undefined) s.modUpdates = true;
  if (
    !s ||
    !["de", "en"].includes(s.language) ||
    !/^#[0-9a-fA-F]{6}$/.test(s.accent) ||
    typeof s.animations !== "boolean" ||
    typeof s.blur !== "boolean" ||
    typeof s.aiEnabled !== "boolean" ||
    typeof s.modUpdates !== "boolean" ||
    !validServerUrl(s.communityServer) ||
    !(UI_STYLES as readonly string[]).includes(s.uiStyle) ||
    !validDirectory(s.gameDirectory) ||
    typeof s.world !== "string" ||
    !/^[A-Za-z0-9 ]{0,40}$/.test(s.world) ||
    !Number.isInteger(s.ram) ||
    s.ram < 1024 ||
    s.ram > 32768 ||
    !["keep", "hide"].includes(s.launchBehavior)
  )
    throw Error("Invalid settings / Ungültige Einstellungen");
  return c;
}
export function removeProfile(c: Config, id: string): Config {
  if (c.profiles.length === 1) throw Error("At least one profile required");
  const profiles = c.profiles.filter((p) => p.id !== id);
  return validate({
    ...c,
    profiles,
    activeProfile: c.activeProfile === id ? profiles[0].id : c.activeProfile,
  });
}
