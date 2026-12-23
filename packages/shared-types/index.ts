export interface Profile {
  id: string;
  name: string;
  version: string;
  loader: "vanilla" | "fabric" | "quilt" | "neoforge" | "forge";
  ram: number;
  jvmArgs: string[];
  /** Per-profile game directory (saves, mods, options). Empty = ONYX default. */
  gameDirectory: string;
}
export interface Settings {
  language: "de" | "en";
  accent: string;
  animations: boolean;
  blur: boolean;
  gameDirectory: string;
  ram: number;
  launchBehavior: "keep" | "hide";
  /** Home background world (scene name). "" = default. */
  world: string;
  /** Optional local Studio AI: background download and on-demand use. */
  aiEnabled: boolean;
  /** Community chat server, e.g. "http://192.168.1.20:8787". "" = not set. */
  communityServer: string;
  /** Launcher look (layout, corners, surfaces). Independent of accent and world. */
  uiStyle: UiStyle;
  /** Bring the mods to the newest fitting version before a start. */
  modUpdates: boolean;
}
export const UI_STYLES = ["obsidian", "carbon", "nebula", "crystal", "block", "contrast"] as const;
export type UiStyle = (typeof UI_STYLES)[number];
export interface Config {
  schemaVersion: 1;
  activeProfile: string;
  profiles: Profile[];
  settings: Settings;
}
export interface Version {
  id: string;
  type: string;
  url: string;
  sha1: string;
}
export interface Progress {
  phase: string;
  completed: number;
  total: number;
}
