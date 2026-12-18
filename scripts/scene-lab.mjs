// Dev check of the scene actors: renders a world in actor-lab.html (dev server must run on 1420) and saves
// preview pictures of several moments plus the files the game reads. Usage:
// node scripts/scene-lab.mjs <World> <skin.png> <outDir> [ms,ms,...]
import { chromium } from "playwright";
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
const [world, skinFile, outDir, times] = process.argv.slice(2);
const slug = world.toLowerCase().replace(/\s+/g, "-");
const REST = 0;
// the film picture of a moment (same loop maths as ObiFilm.index), as a data URL
const film = fs.readFileSync(path.join(path.dirname(fileURLToPath(import.meta.url)), "../apps/launcher/src-tauri/resources/films", slug + ".obif"));
const hd = (i) => film.readInt32BE(4 + i * 4);
const [, , , fps, main, blend, loopFrom] = [0, 1, 2, 3, 4, 5, 6].map(hd);
const frameAt = (ms) => {
  let i = Math.max(0, Math.floor((ms * fps) / 1000));
  if (i >= main) { const loop = blend + (main - loopFrom), k = (i - main) % loop; i = k < blend ? main + k : loopFrom + (k - blend); }
  const off = film.readInt32BE(36 + i * 8), len = film.readInt32BE(40 + i * 8);
  return "data:image/jpeg;base64," + film.subarray(off, off + len).toString("base64");
};
fs.mkdirSync(outDir, { recursive: true });
const b = await chromium.launch({ args: ["--use-gl=angle", "--use-angle=swiftshader"] });
const p = await b.newPage({ viewport: { width: 1280, height: 720 } });
p.on("console", (m) => { if (m.type() === "error") console.log("page:", m.text()); });
await p.goto("http://127.0.0.1:1420/actor-lab.html");
const skin = "data:image/png;base64," + fs.readFileSync(skinFile).toString("base64");
const info = await p.evaluate(([w, s, st, r]) => window.lab.render(w, s, st, r), [world, skin, `/src/prototype/assets/hold-${slug}.jpg`, REST]);
console.log("ends at", info.end, "ms");
const at = times ? times.split(",").map(Number) : [];
for (const ms of at) {
  const d = await p.evaluate(([t, bg]) => window.lab.preview(t, bg), [ms, frameAt(ms)]);
  fs.writeFileSync(path.join(outDir, `${slug}-${ms}.jpg`), Buffer.from(d.split(",")[1], "base64"));
}
const f = await p.evaluate(() => window.lab.files());
fs.writeFileSync(path.join(outDir, "actor.png"), Buffer.from(f.sheet, "base64"));
if (f.front) fs.writeFileSync(path.join(outDir, "front.png"), Buffer.from(f.front, "base64"));
fs.writeFileSync(path.join(outDir, "actor.json"), JSON.stringify({ ...f.meta, world, accent: "8b5cf6" }));
await b.close();
