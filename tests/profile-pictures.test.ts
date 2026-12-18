import { describe, expect, it } from "vitest";
import { profileImages } from "../apps/launcher/src/prototype/profileImages.js";
import { readPictures } from "../apps/launcher/src/prototype/profilePictures";
import { KNOWN_MODS, PACKS } from "../apps/launcher/src/prototype/modPacks.js";
import { lighter } from "../apps/launcher/src/studio/SkyPatterns";

describe("own pictures of profiles", () => {
  const url = "data:image/webp;base64,AAAA";
  it("come before OBI's pictures and leave the other profiles theirs", () => {
    const list = [{ id: "a", name: "Survival" }, { id: "b", name: "PvP" }];
    const plain = profileImages(list), own = profileImages(list, { a: url });
    expect(own.a).toBe(url);
    expect(own.b).toBe(plain.b);
  });
  it("read only real pictures from storage", () => {
    expect(readPictures(JSON.stringify({ a: url, b: "https://example.com/x.png", c: 3 }))).toEqual({ a: url });
    expect(readPictures("{broken")).toEqual({});
    expect(readPictures(null)).toEqual({});
  });
});

it("Sodium Extra is in no pack any more (it crashes often)", () => {
  expect(KNOWN_MODS).not.toContain("sodium-extra");
  for (const p of PACKS) expect(p.mods).not.toContain("sodium-extra");
});

it("the second color of a sky pattern follows the first", () => {
  expect(lighter("#000000")).toBe("#a6a6a6");
  expect(lighter("#ffffff")).toBe("#ffffff");
});