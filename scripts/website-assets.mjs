// Pictures and models of the website, made from the mod:
// 1. in mods/onyx-cosmetics, with OBI_WEB=<dir>: gradlew test --rerun-tasks --tests *WebExportTest*
// 2. scripts/run-gametest.ps1 -Only web (pictures of the game)
// 3. node scripts/website-assets.mjs <dir> <folder with the web-*.png>
import fs from "node:fs";
import path from "node:path";
import { createServer } from "node:http";
import { chromium } from "@playwright/test";

const [from, shots] = process.argv.slice(2), R = new URL("../", import.meta.url), SITE = new URL("apps/website/site/", R);
const dir = (n) => { const u = new URL(n + "/", SITE); fs.mkdirSync(u, { recursive: true }); return u; };
const pics = dir("pics"), models = dir("models"), img = dir("img"), data = dir("data"), fonts = dir("fonts");

// the list
const shop = JSON.parse(fs.readFileSync(new URL("mods/onyx-cosmetics/src/main/resources/assets/obi/shop.json", R), "utf8"));
const rows = fs.readFileSync(path.join(from, "names.tsv"), "utf8").trim().split("\n").map((l) => l.split("\t"));
const slots = [["SET", "Outfits", "Outfits"], ["WINGS", "Flügel", "Wings"], ["HALO", "Heiligenscheine", "Halos"], ["HAT", "Kopf", "Head"], ["FACE", "Gesicht", "Face"], ["NECK", "Hals", "Neck"], ["CAPE", "Umhänge", "Capes"], ["BACK", "Rücken", "Back"], ["SHOULDER", "Schultern", "Shoulders"], ["HANDS", "Hände", "Hands"], ["FEET", "Schuhe", "Shoes"], ["PET", "Begleiter", "Pets"], ["AURA", "Auren", "Auras"]];
// what once came with Premium ("p") is sold for credits like everything else
fs.writeFileSync(new URL("catalog.json", data), JSON.stringify({ bundle: shop.bundle, bundleMin: shop.bundleMin, bundleMax: shop.bundleMax, packs: shop.packs, slots, sets: shop.sets, items: rows.map(([s, id, de, en]) => [s, id, de, en, s === "SET" ? "t" : shop.items[`${s}/${id}`].replace("p", "t")]) }));
for (const f of fs.readdirSync(path.join(from, "models"))) fs.copyFileSync(path.join(from, "models", f), new URL(f, models));
fs.copyFileSync(new URL("assets/branding/onyx.svg", R), new URL("logo.svg", img));
for (const [f, to] of [["instrument-sans", "instrument-sans"], ["unbounded", "unbounded"]]) fs.copyFileSync(new URL(`node_modules/@fontsource-variable/${f}/files/${f}-latin-wght-normal.woff2`, R), new URL(to + ".woff2", fonts));

// pictures become webp in a browser
const types = { ".html": "text/html", ".js": "text/javascript", ".css": "text/css", ".json": "application/json", ".webp": "image/webp", ".svg": "image/svg+xml", ".woff2": "font/woff2", ".png": "image/png" };
const server = createServer((q, r) => {
  const u = decodeURIComponent(q.url.split("?")[0]), f = u.startsWith("/@/") ? u.slice(3) : new URL("." + (u === "/" ? "/index.html" : u), SITE);
  fs.readFile(f, (e, b) => (e ? r.writeHead(404).end() : r.writeHead(200, { "content-type": types[path.extname(u)] ?? "application/octet-stream" }).end(b)));
}).listen(0, "127.0.0.1");
await new Promise((ok) => server.once("listening", ok));
const base = `http://127.0.0.1:${server.address().port}`, browser = await chromium.launch(), page = await browser.newPage();
await page.goto(base + "/img/logo.svg");
const webp = async (src, to, w, crop, q = 0.86) => {
  const b64 = await page.evaluate(async ([src, w, crop, q]) => {
    const b = await createImageBitmap(await (await fetch(src)).blob()), [x, y, cw, ch] = crop ?? [0, 0, b.width, b.height];
    const c = new OffscreenCanvas(w, Math.round((ch * w) / cw)), g = c.getContext("2d");
    g.imageSmoothingQuality = "high";
    g.drawImage(b, x, y, cw, ch, 0, 0, c.width, c.height);
    const buf = new Uint8Array(await (await c.convertToBlob({ type: "image/webp", quality: q })).arrayBuffer());
    let s = "";
    for (let i = 0; i < buf.length; i += 8192) s += String.fromCharCode(...buf.subarray(i, i + 8192));
    return btoa(s);
  }, [base + "/@/" + src.replace(/\\/g, "/"), w, crop, q]);
  fs.writeFileSync(to, Buffer.from(b64, "base64"));
};
for (const f of fs.readdirSync(path.join(from, "pics"))) await webp(path.join(from, "pics", f), new URL(f.replace(".png", ".webp"), pics), 464, null, 0.8);
for (const f of fs.readdirSync(shots)) {
  const n = /web-(.+)\.png$/.exec(f)?.[1];
  if (!n || n === "wardrobe") continue;
  if (n === "menu") await webp(path.join(shots, f), new URL("menu.webp", img), 1800, [242, 118, 2080, 1204]);
  else await webp(path.join(shots, f), new URL(`lobby-${n}.webp`, img), 1920);
}

// four friends, drawn by the website's own figure
const p2 = await browser.newPage({ viewport: { width: 800, height: 700 } });
await p2.goto(base + "/img/logo.svg");
for (const [i, [set, yaw]] of [["ocean", 24], ["king", 10], ["inferno", -14], ["unicorn", 18]].entries()) {
  const b64 = await p2.evaluate(async ([base, set, yaw]) => {
    const { Stage } = await import(base + "/js/stage.js"), cat = await (await fetch(base + "/data/catalog.json")).json();
    const c = document.createElementNS("http://www.w3.org/1999/xhtml", "canvas");
    Object.defineProperties(c, { clientWidth: { value: 860 }, clientHeight: { value: 640 } });
    const s = new Stage(c, { yaw, high: 2.45, wide: 3.2, mid: 0.36, drag: false });
    await s.wear(cat.sets["SET/" + set]);
    const out = new OffscreenCanvas(860, 640);
    s.draw(1.1);
    out.getContext("2d").drawImage(c, 0, 0, 860, 640);
    const buf = new Uint8Array(await (await out.convertToBlob({ type: "image/webp", quality: 0.88 })).arrayBuffer());
    let t = "";
    for (let k = 0; k < buf.length; k += 8192) t += String.fromCharCode(...buf.subarray(k, k + 8192));
    return btoa(t);
  }, [base, set, yaw]);
  fs.writeFileSync(new URL(`party-${i + 1}.webp`, img), Buffer.from(b64, "base64"));
}
await browser.close();
server.close();
const size = (u) => Math.round(fs.readdirSync(u).reduce((a, f) => a + fs.statSync(new URL(f, u)).size, 0) / 1024);
console.log("KB:", { pics: size(pics), models: size(models), img: size(img), data: size(data) });
