// Pictures for the buttons of the finished skies: opens the Studio, picks every sky and saves what the
// preview really shows as apps/launcher/public/skies/<id>.webp. Run after changing SKY_PRESETS:
// node scripts/sky-thumbs.mjs   (needs `npm run dev` running on port 1420)
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { chromium } from "@playwright/test";

const OUT = path.join(path.dirname(fileURLToPath(import.meta.url)), "../apps/launcher/public/skies");
fs.rmSync(OUT, { recursive: true, force: true });
fs.mkdirSync(OUT, { recursive: true });
const b = await chromium.launch({ args: ["--use-angle=d3d11", "--enable-gpu"] });
const p = await b.newPage({ viewport: { width: 1600, height: 1000 }, reducedMotion: "reduce" });
await p.goto("http://127.0.0.1:1420");
await p.getByRole("navigation").getByRole("button", { name: "AI Studio", exact: true }).click();
await p.getByRole("button", { name: "Sky", exact: true }).click();
await p.waitForSelector(".sky-presets button");
for (const btn of await p.locator(".sky-presets button").all()) {
  const id = await btn.getAttribute("data-sky");
  await btn.click();
  await p.waitForTimeout(500);
  const shot = (await p.locator(".preview3d canvas").screenshot()).toString("base64");
  const webp = await p.evaluate(async (png) => {
    const i = new Image();
    i.src = "data:image/png;base64," + png;
    await i.decode();
    // the sky only: the upper part, without the ground
    const h = i.height * 0.8, w = Math.min(i.width, h * 2), c = document.createElement("canvas");
    c.width = 320; c.height = 160;
    const g = c.getContext("2d");
    g.imageSmoothingQuality = "high";
    g.drawImage(i, (i.width - w) / 2, 0, w, w / 2, 0, 0, 320, 160);
    return c.toDataURL("image/webp", 0.82).split(",")[1];
  }, shot);
  fs.writeFileSync(path.join(OUT, id + ".webp"), Buffer.from(webp, "base64"));
}
await b.close();
console.log(fs.readdirSync(OUT).length, "pictures");