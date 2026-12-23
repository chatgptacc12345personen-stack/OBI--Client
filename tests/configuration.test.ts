import { describe, it, expect } from "vitest";
import {
  defaults,
  validate,
  removeProfile,
  createProfile,
} from "../packages/configuration";
describe("configuration", () => {
  it("rejects invalid Windows paths and embedded NUL arguments", () => {
    const c = defaults();
    c.settings.gameDirectory = "C:/safe/../escape";
    expect(() => validate(c)).toThrow();
    c.settings.gameDirectory = "C:/ONYX Games";
    c.profiles[0].jvmArgs = ["-Dtest=bad\0value"];
    expect(() => validate(c)).toThrow();
  });
  it("preserves profile isolation when duplicating", () => {
    const c = defaults();
    const copy = { ...c.profiles[0], id: crypto.randomUUID(), name: "Copy" };
    c.profiles.push(copy);
    expect(validate(c).profiles[0].id).not.toBe(copy.id);
  });
  it("round trips a portable config", () => {
    const c = defaults();
    expect(validate(JSON.parse(JSON.stringify(c)))).toEqual(c);
  });
  it("rejects unsafe profile IDs and duplicate IDs", () => {
    const c = defaults();
    c.profiles[0].id = "../escape";
    expect(() => validate(c)).toThrow();
    const d = defaults();
    d.profiles.push({ ...d.profiles[0] });
    expect(() => validate(d)).toThrow();
  });
  it("keeps an active profile after deletion", () => {
    const c = defaults();
    const other = createProfile();
    c.profiles.push(other);
    const next = removeProfile(c, c.activeProfile);
    expect(next.activeProfile).toBe(other.id);
    expect(next.profiles).toHaveLength(1);
  });
  it("does not delete the last profile", () => {
    const c = defaults();
    expect(() => removeProfile(c, c.activeProfile)).toThrow();
  });
  it("rejects invalid RAM and JVM agents", () => {
    const c = defaults();
    c.profiles[0].ram = 0;
    expect(() => validate(c)).toThrow();
    c.profiles[0].ram = 4096;
    c.profiles[0].jvmArgs = ["-javaagent:bad.jar"];
    expect(() => validate(c)).toThrow();
  });
  it("accepts per-profile game directories and migrates old profiles", () => {
    const c = defaults();
    c.profiles[0].gameDirectory = "D:\\Minecraft\\Survival";
    expect(validate(c).profiles[0].gameDirectory).toBe("D:\\Minecraft\\Survival");
    c.profiles[0].gameDirectory = "D:\\Minecraft\\..\\Windows";
    expect(() => validate(c)).toThrow();
    c.profiles[0].gameDirectory = "relative\\dir";
    expect(() => validate(c)).toThrow();
    const old = defaults() as unknown as { profiles: Record<string, unknown>[] };
    delete old.profiles[0].gameDirectory;
    expect(validate(old as never).profiles[0].gameDirectory).toBe("");
  });
  it("rejects malformed settings and future schemas", () => {
    const c = defaults();
    c.settings.accent = "red";
    expect(() => validate(c)).toThrow();
    const d = defaults();
    (d as { schemaVersion: number }).schemaVersion = 2;
    expect(() => validate(d)).toThrow();
  });
});
it("older configs get the Studio AI switched on and reject non-boolean values", () => {
  const c = JSON.parse(JSON.stringify(defaults()));
  delete c.settings.aiEnabled;
  expect(validate(c).settings.aiEnabled).toBe(true);
  c.settings.aiEnabled = "yes";
  expect(() => validate(c)).toThrow();
});
it("older configs get the Obsidian launcher style and reject unknown styles", () => {
  const c = JSON.parse(JSON.stringify(defaults()));
  delete c.settings.uiStyle;
  expect(validate(c).settings.uiStyle).toBe("obsidian");
  for (const s of ["carbon", "nebula", "crystal", "block", "contrast"]) {
    c.settings.uiStyle = s;
    expect(validate(c).settings.uiStyle).toBe(s);
  }
  c.settings.uiStyle = "hacked";
  expect(() => validate(c)).toThrow();
});
it("older configs get automatic mod updates and reject non-boolean values", () => {
  const c = JSON.parse(JSON.stringify(defaults()));
  delete c.settings.modUpdates;
  expect(validate(c).settings.modUpdates).toBe(true);
  c.settings.modUpdates = 1;
  expect(() => validate(c)).toThrow();
});
