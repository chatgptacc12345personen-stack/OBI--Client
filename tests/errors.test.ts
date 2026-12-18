import { describe, it, expect } from "vitest";
import { explain, phaseLabel } from "../apps/launcher/src/errors";
describe("friendly errors", () => {
  it("explains missing Minecraft API approval and keeps details", () => {
    const text = explain("Minecraft Services: HTTP 403 — Access denied. Check app approval, Xbox account eligibility and Minecraft ownership.", "de");
    expect(text).toMatch(/nicht für die Minecraft-API freigeschaltet/);
    expect(text).toMatch(/Details: Minecraft Services: HTTP 403/);
  });
  it("explains network and integrity failures in English", () => {
    expect(explain(new Error("error sending request for url"), "en")).toMatch(/internet connection/);
    expect(explain("Download integrity check failed (SHA-1 or size mismatch)", "en")).toMatch(/corrupted/);
  });
  it("passes unknown errors through unchanged", () => {
    expect(explain("Something new", "de")).toBe("Something new");
  });
  it("localizes progress phases", () => {
    expect(phaseLabel("Minecraft files", "de")).toBe("Spieldateien herunterladen");
    expect(phaseLabel("Java 21", "en")).toBe("Installing Java 21");
    expect(phaseLabel("Fabric 0.20.1", "de")).toBe("Fabric 0.20.1 installieren");
  });
});
describe("sign-in diagnostics", () => {
  it("names the Mojang app approval when Minecraft rejects the app", () => {
    const raw = "Minecraft Services: HTTP 403 — Access denied. Check app approval, Xbox account eligibility and Minecraft ownership. [Invalid app registration, see https://aka.ms/AppRegInfo for more information]";
    expect(explain(raw, "de")).toMatch(/aka\.ms\/mce-reviewappid/);
  });
  it("explains missing Xbox profiles and ownership", () => {
    expect(explain("Xbox XSTS: HTTP 401 — x [XErr 2148916233: no Xbox profile for this account]", "de")).toMatch(/xbox\.com/);
    expect(explain("Minecraft Java ownership could not be verified", "en")).toMatch(/does not own/);
  });
});

describe("mod errors", () => {
  it("explains Fabric and Modrinth failures", () => {
    expect(explain("Mods require a Fabric profile", "de")).toMatch(/Modloader/);
    expect(explain("Shaders require Iris (Fabric, Quilt or NeoForge profile)", "de")).toMatch(/Iris/);
    expect(explain("NeoForge installer failed: boom", "en")).toMatch(/mod loader failed/);
    expect(explain("Not a mod (no fabric.mod.json, quilt.mod.json or mods.toml)", "de")).toMatch(/kein Mod/);
    expect(phaseLabel("NeoForge 21.1.268", "de")).toBe("NeoForge 21.1.268 installieren");
    expect(explain("No Fabric build for Minecraft 1.21.11 (Modrinth project AANobbMI)", "en")).toMatch(/no build/);
    expect(explain("Not a Fabric mod (fabric.mod.json missing)", "de")).toMatch(/kein Mod/);
    expect(explain("Modrinth: HTTP 503", "en")).toMatch(/unavailable/);
  });
});
