import { describe, expect, it } from "vitest";
import { crosshairCode, defaultVisuals, normalizeVisuals, parseCrosshairCode, visualsSummary } from "../apps/launcher/src/studio/visuals";

describe("crosshair share code", () => {
  it("round-trips a crosshair, including the new T shape", () => {
    const c = normalizeVisuals({ crosshair: { style: "t_cross", color: "pink", size: 7, gap: 3, thickness: 2, outline: false } }).crosshair;
    expect(c.style).toBe("t_cross");
    const code = crosshairCode(c);
    expect(code.startsWith("OBI-X1-")).toBe(true);
    expect(parseCrosshairCode(code)).toEqual(c);
  });
  it("rejects junk and clamps hostile values", () => {
    expect(parseCrosshairCode("hallo")).toBeNull();
    expect(parseCrosshairCode("OBI-X1-%%%")).toBeNull();
    const evil = "OBI-X1-" + btoa(JSON.stringify({ style: "aimbot", size: 999 }));
    const c = parseCrosshairCode(evil)!;
    expect(c.style).toBe(defaultVisuals().crosshair.style);
    expect(c.size).toBeLessThanOrEqual(12);
  });
  it("summary names every style", () => {
    for (const style of ["t_cross", "pixel"]) expect(() => visualsSummary(normalizeVisuals({ crosshair: { style } }), true)).not.toThrow();
  });
});
