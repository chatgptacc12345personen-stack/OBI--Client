import { describe, expect, it } from "vitest";
import { execFileSync } from "node:child_process";
import { mkdtempSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import {
  auroraMesh, daylight, fingerprint, moonDir, PHOTO_H, PHOTO_W, photoDomeMesh, planetsMesh, skyAngle, SKY_R, starToWorld,
  sunDir, worldToStarMatrix,
} from "../apps/launcher/src/studio/skyMath";

const javac = (() => { try { execFileSync("javac", ["-version"], { stdio: "ignore" }); return true; } catch { return false; } })();
const elev = (x: number, y: number, z: number) => (Math.asin(y / Math.hypot(x, y, z)) * 180) / Math.PI;

describe("sky geometry", () => {
  it("follows vanilla's day cycle: sun rises in the east, noon overhead, moon opposite", () => {
    const rise = sunDir(skyAngle(0)), noon = sunDir(skyAngle(6000)), set = sunDir(skyAngle(12000));
    expect(rise[0]).toBeGreaterThan(0.95); // east = +X
    expect(noon[1]).toBeCloseTo(1, 5);
    expect(set[0]).toBeLessThan(-0.95);
    const m = moonDir(skyAngle(6000));
    expect(m[1]).toBeCloseTo(-1, 5);
    expect(daylight(6000)).toBe(1);
    expect(daylight(18000)).toBe(0);
  });

  it("worldToStar is the inverse of starToWorld", () => {
    for (const a of [0, 0.13, 0.5, 0.81]) {
      const w = starToWorld([0.3, -0.4, 0.86], a), M = worldToStarMatrix(a);
      const s = [0, 1, 2].map((r) => M[r * 3] * w[0] + M[r * 3 + 1] * w[1] + M[r * 3 + 2] * w[2]);
      expect(s[0]).toBeCloseTo(0.3, 9); expect(s[1]).toBeCloseTo(-0.4, 9); expect(s[2]).toBeCloseTo(0.86, 9);
    }
  });

  it("northern lights sit in the north with real perspective: far parts lower, sharp lower edge", () => {
    const m = auroraMesh(0x00ff00, 0x8800ff, 0);
    let minE = 90, maxE = -90;
    for (let i = 0; i < m.a.length; i++) {
      const [x, y, z] = m.pos.slice(i * 3, i * 3 + 3);
      expect(z).toBeLessThan(0.01 * SKY_R); // north
      const e = elev(x, y, z);
      minE = Math.min(minE, e); maxE = Math.max(maxE, e);
    }
    expect(minE).toBeGreaterThan(5);
    expect(maxE).toBeLessThan(70);
    // lower edge transparent, just above it bright
    expect(Math.max(...m.a)).toBeGreaterThan(0.6);
  });

  it("northern lights can run from color A on the left to B on the right", () => {
    const m = auroraMesh(0xff0000, 0x0000ff, 0, true);
    let left = [0, 0], right = [0, 0];
    for (let i = 0; i < m.a.length; i++) {
      const x = m.pos[i * 3], c = m.rgb[i];
      const r = (c >> 16) & 255, b = c & 255;
      if (x < -0.5 * SKY_R) { left[0] += r; left[1] += b; }
      if (x > 0.5 * SKY_R) { right[0] += r; right[1] += b; }
    }
    expect(left[0]).toBeGreaterThan(left[1]); // west (left when looking north) = A
    expect(right[1]).toBeGreaterThan(right[0]); // east (right) = B
  });

  it("planets: the ring hides part of the disc and stays a flat ellipse", () => {
    const m = planetsMesh();
    expect(m.a.length % 3).toBe(0);
    expect(m.a.some((a) => a < 1)).toBe(true); // ring is translucent
    for (let i = 0; i < m.a.length; i++) expect(Math.hypot(m.pos[i * 3], m.pos[i * 3 + 1], m.pos[i * 3 + 2])).toBeCloseTo(SKY_R * 0.96, 3);
  });

  it("photo dome: one vertex color per photo pixel, closed around", () => {
    const rgb = Array.from({ length: PHOTO_W * PHOTO_H }, (_, i) => i & 0xffffff);
    const m = photoDomeMesh(rgb, 0x101010);
    expect(m.a.length).toBe(PHOTO_W * PHOTO_H * 6);
  });

  it.skipIf(!javac)("Java twin in the game mod builds exactly the same sky", () => {
    const dir = mkdtempSync(join(tmpdir(), "skymath-"));
    execFileSync("javac", ["-d", dir, "-cp", dir, "-sourcepath", dir, "mods/onyx-cosmetics/src/main/java/de/onyx/cosmetics/fx/SkyMath.java", "tests/java/SkyMathPrint.java"], { stdio: "pipe" });
    const java = JSON.parse(execFileSync("java", ["-cp", dir, "SkyMathPrint"], { encoding: "utf8" }));
    const ts = fingerprint();
    for (const key of Object.keys(ts)) {
      const a = ts[key], b = java[key] as number[];
      expect(b.length, key).toBe(a.length);
      if (key === "time") { a.forEach((x, i) => expect(b[i], key).toBeCloseTo(x, 4)); continue; }
      expect(b[0], key + " vertex count").toBe(a[0]);
      for (let i = 1; i < a.length; i += 5) {
        for (let k = 0; k < 3; k++) expect(Math.abs(b[i + k] - a[i + k]), `${key} pos ${i}`).toBeLessThan(2e-3);
        for (const s of [16, 8, 0]) expect(Math.abs(((b[i + 3] >> s) & 255) - ((a[i + 3] >> s) & 255)), `${key} color ${i}`).toBeLessThanOrEqual(1);
        expect(Math.abs(b[i + 4] - a[i + 4]), `${key} alpha ${i}`).toBeLessThan(2e-3);
      }
    }
  });
});

import { findHorizon, photoPixels, photoToSky } from "../apps/launcher/src/studio/skyPhoto";
import { applySkyRequest, defaultSky, normalizeSky, readSkyRequest, skyForGame, skyPalette } from "../apps/launcher/src/studio/sky";

/** Synthetic photo: blue gradient sky on top, busy "ground" (noise) in the bottom quarter. */
function fakePhoto(w = 160, h = 100, ground = 0.25) {
  const data = new Uint8ClampedArray(w * h * 4);
  let seed = 7;
  const rnd = () => ((seed = (seed * 16807) % 2147483647) / 2147483647);
  for (let y = 0; y < h; y++)
    for (let x = 0; x < w; x++) {
      const i = (y * w + x) * 4, sky = y < h * (1 - ground);
      const v = y / h;
      data.set(sky ? [40 + 150 * v, 90 + 120 * v, 200 + 40 * v, 255] : [60 + 120 * rnd(), 80 + 100 * rnd(), 30 + 60 * rnd(), 255], i);
    }
  return { data, width: w, height: h };
}

describe("sky from a photo", () => {
  it("finds where the sky ends", () => {
    expect(findHorizon(fakePhoto())).toBeGreaterThan(0.2);
    expect(findHorizon(fakePhoto())).toBeLessThan(0.3);
    expect(findHorizon(fakePhoto(160, 100, 0))).toBe(0);
  });
  it("builds a seamless panorama with the photo's colors", () => {
    const p = photoToSky(fakePhoto(), "Urlaub");
    const px = photoPixels(p);
    expect(px.length).toBe(PHOTO_W * PHOTO_H);
    // mirrored tiles: the first and last column meet without a seam
    for (let k = 0; k < PHOTO_H; k += 7) {
      const a = px[k * PHOTO_W], b = px[k * PHOTO_W + PHOTO_W - 1];
      for (const s of [16, 8, 0]) expect(Math.abs(((a >> s) & 255) - ((b >> s) & 255))).toBeLessThan(6);
    }
    const s = normalizeSky({ ...defaultSky(), photo: p });
    expect(s.photo?.palette[0]).toMatch(/^#[0-9a-f]{6}$/);
    expect(skyPalette(s).zenith).toBe(p.palette[0]);
    const g = skyForGame(s);
    expect(g.photo?.rgb.length).toBe(p.rgb.length);
    expect(normalizeSky({ ...s, photo: { ...p, rgb: "xx" } }, s).photo).toEqual(s.photo); // broken → keep old
    expect(normalizeSky({ ...s, photo: null }, s).photo).toBeUndefined();
  });
});

describe("more sky variety", () => {
  it("new moods and nebulae from words", () => {
    expect(applySkyRequest(defaultSky(), readSkyRequest("blutmond")).mood).toBe("blood_moon");
    const n = applySkyRequest(defaultSky(), readSkyRequest("weltall mit gasnebel lila und türkis"));
    expect(n.nebula).toBe(true);
    expect(skyForGame(n).nebula).toBe(true);
    expect(applySkyRequest(defaultSky(), readSkyRequest("morgenrot")).mood).toBe("dawn");
    expect(skyPalette({ ...defaultSky(), mood: "noir" }).dark).toBe(true);
  });
});
