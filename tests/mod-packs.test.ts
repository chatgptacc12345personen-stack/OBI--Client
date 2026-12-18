import { describe, expect, it } from "vitest";
import { CATEGORY_GROUPS, KNOWN_MODS, PACKS, groupInstalled, packMod } from "../apps/launcher/src/prototype/modPacks.js";

const SLUG = /^[a-z0-9_-]{1,64}$/;

describe("mod packs", () => {
  it("are well-formed, bilingual and small enough for one Modrinth request", () => {
    expect(PACKS.map((p) => p.id)).toEqual(["basic", "fps", "far", "chill", "smp", "pretty"]);
    for (const p of PACKS) {
      for (const field of [p.name, p.tagline, p.about]) {
        expect(field).toHaveLength(2);
        expect(field.every((s) => s.length > 0)).toBe(true);
      }
      expect(p.mods.length).toBeGreaterThan(4);
      expect(p.mods.length).toBeLessThanOrEqual(40); // MAX_PACK_PROJECTS in mods.rs
      expect(new Set(p.mods).size).toBe(p.mods.length);
      expect(p.mods[0]).toBe("fabric-api");
      for (const slug of p.mods) {
        expect(slug).toMatch(SLUG);
        expect(KNOWN_MODS).toContain(slug); // every mod has a title and a reason
      }
    }
  });

  it("keep their promises", () => {
    const fps = PACKS.find((p) => p.id === "fps")!.mods;
    for (const s of ["sodium", "lithium", "ferrite-core", "entityculling", "immediatelyfast"]) expect(fps).toContain(s);
    expect(fps).not.toContain("iris"); // shaders cost FPS
    const far = PACKS.find((p) => p.id === "far")!.mods;
    expect(far).toContain("distanthorizons");
    expect(far).toContain("sodium");
    expect(far).not.toContain("bobby"); // two far-terrain caches would fight
    expect(PACKS.find((p) => p.id === "smp")!.mods).not.toContain("xaeros-minimap"); // many servers forbid minimaps
  });

  it("explain each mod in the UI language", () => {
    expect(packMod("sodium", false).why).toMatch(/FPS/);
    expect(packMod("sodium", true).title).toBe("Sodium");
    expect(packMod("unknown-mod", true)).toEqual({ slug: "unknown-mod", title: "unknown-mod", why: "" });
  });

  it("group every Modrinth mod category exactly once", () => {
    const ids = CATEGORY_GROUPS.flatMap(([, , list]) => list);
    expect(new Set(ids).size).toBe(ids.length);
    expect(ids.sort()).toEqual(
      ["optimization", "utility", "library", "adventure", "decoration", "equipment", "game-mechanics", "magic", "mobs", "storage", "technology", "transportation", "worldgen", "food", "management", "social", "economy", "minigame", "cursed"].sort(),
    );
  });

  it("sort installed mods into chosen, dependencies and own files", () => {
    const g = groupInstalled([
      { title: "Sodium", projectId: "AANobbMI", requiredBy: null },
      { title: "Fabric API", projectId: "P7dR8mSH", requiredBy: "Sodium" },
      { title: "custom.jar", projectId: "", requiredBy: null },
      { title: "Lithium", projectId: "gvQqBUqZ", requiredBy: null },
    ]);
    expect(g.chosen.map((m) => m.title)).toEqual(["Lithium", "Sodium"]);
    expect(g.deps.map((m) => m.title)).toEqual(["Fabric API"]);
    expect(g.own.map((m) => m.title)).toEqual(["custom.jar"]);
  });
});
