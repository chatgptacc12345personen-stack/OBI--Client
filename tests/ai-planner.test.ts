import { describe as suite, expect, it } from "vitest";
import { colorHits, describe, gate, validate } from "../apps/launcher/src/ai/planner";

const prev = (area: string, changes: object) => ({ status: "preview", area, changes, message: "" });

suite("Studio AI gate", () => {
  it("accepts a grounded palette, name and compact proposal", () => {
    const r = gate(prev("HUD", { palette: "Glacier", compact: true, name: "Nordwind" }), "HUD blau, kompakt, nenn es Nordwind", "HUD");
    expect(r.reasons).toEqual([]);
    expect(r.proposal.status).toBe("preview");
  });
  it("tolerates small typos in colour words", () => {
    expect(colorHits("mach es bluea")).toContain("Glacier");
    expect(colorHits("make it purpel")).toContain("Amethyst");
    expect(colorHits("Smaragdgrün")).toContain("Emerald");
  });
  it("downgrades ungrounded, off-palette and hex colours to clarify", () => {
    expect(gate(prev("HUD", { palette: "Rose Quartz" }), "Mach das HUD rot.", "HUD").proposal.status).toBe("clarify");
    expect(gate(prev("HUD", { palette: "Graphite" }), "#3366CC bitte", "HUD").proposal.status).toBe("clarify");
    expect(gate(prev("HUD", { palette: "Amethyst" }), "surprise me", "HUD").proposal.status).toBe("clarify");
  });
  it("rejects names the user never wrote and requests for two areas", () => {
    expect(gate(prev("HUD", { name: "Blackstone" }), "make it compact", "HUD").proposal.changes).toEqual({});
    expect(gate(prev("HUD", { palette: "Glacier" }), "HUD blau und Skin grün", "HUD").proposal.status).toBe("clarify");
  });
  it("blocks compact outside Client Preset/HUD and unknown fields", () => {
    expect(gate(prev("Skin", { compact: true }), "Skin kompakt", "Skin").proposal.status).toBe("unsupported");
    expect(validate(prev("HUD", { command: "whoami" }))).toContain("unknown field");
    expect(gate("not json", "x", "HUD").proposal.changes).toEqual({});
  });
  it("writes the user-facing text itself in the UI language", () => {
    const p = gate(prev("Client Preset", { palette: "Amber" }), "Gold bitte", "Client Preset").proposal;
    expect(describe(p, [], true)).toBe("Vorschlag für Client Preset: Palette Amber.");
    expect(describe({ ...p, status: "unsupported", area: "None", changes: {} }, [], false)).toMatch(/isn't possible/);
  });
});
