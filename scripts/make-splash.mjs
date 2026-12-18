// Pictures of the OBI loading screen at game start (fonts and shaders are not loaded yet there): the ring of light,
// the glow, the word mark and the few words as ready pictures. Run from the repo root: node scripts/make-splash.mjs
import fs from "node:fs";
import path from "node:path";
import { chromium } from "@playwright/test";

const out = path.join(process.cwd(), "mods/onyx-cosmetics/src/main/resources/assets/obi/textures/gui/splash");
fs.mkdirSync(out, { recursive: true });
const f64 = (p) => fs.readFileSync(p).toString("base64");
const U = f64("node_modules/@fontsource-variable/unbounded/files/unbounded-latin-wght-normal.woff2");
const I = f64("node_modules/@fontsource-variable/instrument-sans/files/instrument-sans-latin-wght-normal.woff2");
const b = await chromium.launch();
const p = await b.newPage({ deviceScaleFactor: 2, viewport: { width: 900, height: 400 } });
const css = `<style>@font-face{font-family:U;src:url(data:font/woff2;base64,${U});font-weight:200 900}@font-face{font-family:I;src:url(data:font/woff2;base64,${I});font-weight:400 700}body{margin:0;background:transparent;color:#fff}span{display:inline-block;white-space:pre}</style>`;
const sizes = {};
async function shot(name, html, pad = 4) {
  await p.setContent(`${css}<span id="x" style="padding:${pad}px">${html}</span>`);
  await p.evaluate(() => document.fonts.ready);
  const el = p.locator("#x");
  await el.screenshot({ path: path.join(out, name + ".png"), omitBackground: true });
  const r = await el.boundingBox();
  sizes[name] = [Math.round(r.width), Math.round(r.height)];
}
await shot("obi", `<span style="font:700 46px/60px U">OBI</span>`);
await shot("client", `<span style="font:300 33px/60px U">CLIENT</span>`);
await shot("load_de", `<span style="font:600 18px/30px I">Minecraft wird geladen</span>`);
await shot("load_en", `<span style="font:600 18px/30px I">Loading Minecraft</span>`);
await shot("digits", [..."0123456789%"].map((c) => `<span style="font:600 18px/30px I;width:${c === "%" ? 18 : 12}px;text-align:center">${c}</span>`).join(""));
let dots = "";
for (let i = 0; i < 40; i++) {
  const q = i / 40, a = 0.1 + 0.9 * q ** 3, r = 2.4 + 2.6 * q * q, an = (i * Math.PI * 2) / 40;
  dots += `<circle cx="${120 + 104 * Math.cos(an)}" cy="${120 + 104 * Math.sin(an)}" r="${r}" fill="#fff" fill-opacity="${a}"/>`;
}
await shot("ring", `<svg style="display:block" width="240" height="240">${dots}</svg>`, 0);
await shot("glow", `<svg style="display:block" width="256" height="256"><radialGradient id="g"><stop offset="0" stop-color="#fff"/><stop offset=".35" stop-color="#fff" stop-opacity=".55"/><stop offset=".7" stop-color="#fff" stop-opacity=".12"/><stop offset="1" stop-color="#fff" stop-opacity="0"/></radialGradient><circle cx="128" cy="128" r="128" fill="url(#g)"/></svg>`, 0);
await shot("dot", `<svg style="display:block" width="32" height="32"><circle cx="16" cy="16" r="15.5" fill="#fff"/></svg>`, 0);
console.log(sizes);
await b.close();
