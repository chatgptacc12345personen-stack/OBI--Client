// Builds the pictures of the OBI lobby and pause menu for the mod: line icons (white, tinted in the game)
// and the display font (Unbounded, SIL Open Font License) as bitmap atlases.
// Run from the repo root: node scripts/make-menu-assets.mjs <unbounded.woff2>   (font only rebuilt when given)
import fs from "node:fs";
import path from "node:path";
import { chromium } from "@playwright/test";

const res = path.join(process.cwd(), "mods/onyx-cosmetics/src/main/resources/assets/obi");
const S = 'fill="none" stroke="#fff" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"';
// a cog wheel with eight teeth
const gear = Array.from({ length: 8 }, (_, i) => [[-0.29, 7], [-0.19, 10], [0.19, 10], [0.29, 7]].map(([d, r]) => {
  const t = i * Math.PI / 4 + d;
  return `${(12 + r * Math.sin(t)).toFixed(2)} ${(12 - r * Math.cos(t)).toFixed(2)}`;
}).join("L")).join("L");
const icons = {
  gear: `<path fill="#fff" fill-rule="evenodd" stroke="#fff" stroke-width="1" stroke-linejoin="round" d="M${gear}zM12 8.300a3.700 3.700 0 1 0 0 7.400 3.700 3.700 0 0 0 0-7.400z"/>`,
  az: `<path ${S} stroke-width="2" d="M3 10.500 6.500 2.500 10 10.500M4.200 8h4.600M3.500 14h6L3.500 21.500h6M17.500 3.500v17M13.500 16.500l4 4 4-4"/>`,
  play: `<path ${S} d="M7 5l12 7-12 7z"/>`,
  triangle: `<path d="M9 6.2 L17.4 11.2 a1 1 0 0 1 0 1.7 L9 17.9 Z" fill="#fff" stroke="#fff" stroke-width="4.5" stroke-linejoin="round"/>`,
  loadout: `<path ${S} d="M5 19 19 5M14 5h5v5M5 14l5 5"/>`,
  shirt: `<path ${S} d="M8 4l4 3 4-3 4 4-3 3v9H7v-9L4 8z"/>`,
  market: `<path ${S} d="M4 9l2-5h12l2 5M4 9v11h16V9M4 9h16M10 14h4"/>`,
  friends: `<g ${S}><circle cx="9" cy="8" r="3.5"/><path d="M3 20a6 6 0 0 1 12 0M16 4.5a3.5 3.5 0 0 1 0 7M18 14a6 6 0 0 1 3 6"/></g>`,
  stats: `<path ${S} d="M5 20V12M10 20V6M15 20v-9M20 20V4"/>`,
  news: `<g ${S}><rect x="4" y="4" width="16" height="16" rx="3"/><path d="M8 9h8M8 13h8M8 17h5"/></g>`,
  mods: `<g ${S}><path d="M4 7h10M18 7h2M4 17h4M12 17h8"/><circle cx="16" cy="7" r="2"/><circle cx="10" cy="17" r="2"/></g>`,
  options: `<g ${S}><circle cx="12" cy="12" r="3"/><path d="M12 3v2M12 19v2M3 12h2M19 12h2M5.6 5.6l1.4 1.4M17 17l1.4 1.4M5.6 18.4 7 17M17 7l1.4-1.4"/></g>`,
  quit: `<path ${S} d="M12 4v8M7 6.8a7.5 7.5 0 1 0 10 0"/>`,
  exit: `<path ${S} d="M10 4H7a2 2 0 0 0-2 2v12a2 2 0 0 0 2 2h3M10 12h10M16 8l4 4-4 4"/>`,
  chat: `<path ${S} d="M5 5h14a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2h-7l-5 4v-4H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z"/>`,
  picture: `<g ${S}><rect x="3" y="5" width="18" height="14" rx="3"/><circle cx="9" cy="10" r="2"/><path d="m21 16-5-5-8 8"/></g>`,
  lock: `<rect x="5" y="10.5" width="14" height="10.5" rx="3" fill="#fff"/><path d="M8.2 10.5V8a3.8 3.8 0 0 1 7.6 0v2.5" fill="none" stroke="#fff" stroke-width="2.6"/>`,
  user: `<g ${S}><circle cx="12" cy="8" r="4"/><path d="M5 20a7 7 0 0 1 14 0"/></g>`,
  globe: `<g ${S}><circle cx="12" cy="12" r="8"/><path d="M4 12h16M12 4c3 3 3 13 0 16M12 4c-3 3-3 13 0 16"/></g>`,
  clock: `<g ${S}><circle cx="12" cy="12" r="8"/><path d="M12 8v4l3 2"/></g>`,
  pause: `<path ${S} stroke-width="2" d="M9 6v12M15 6v12"/>`,
  star: `<path ${S} d="m12 4 2.4 5 5.6.8-4 3.9 1 5.5-5-2.6-5 2.6 1-5.5-4-3.9 5.6-.8z"/>`,
  wifi: `<g ${S}><path d="M4 10a12 12 0 0 1 16 0M7 13.5a7.5 7.5 0 0 1 10 0"/><circle cx="12" cy="17.5" r="1.4" fill="#fff"/></g>`,
  blade: `<path ${S} d="M5 19 17 7l2-3-3 2L4 18z"/>`,
  pickaxe: `<path ${S} d="M4 8c4-4 12-4 16 0M12 6v14"/>`,
  axe: `<path ${S} d="M14 4h4v6c-3 0-4-2-4-6zM16 10 6 20"/>`,
  bow: `<path ${S} d="M6 4c8 4 8 12 0 16M6 4v16M6 12h14"/>`,
  shovel: `<path ${S} d="M14 4l6 6-5 2-3-3zM13 11 5 19"/>`,
  mace: `<path ${S} d="M13 5h6v6h-6zM14 10 5 19"/>`,
  spear: `<path ${S} d="M14 5l5-1-1 5-3 1zM15 9 4 20"/>`,
  chevron: `<path ${S} stroke-width="2" d="m6 9 6 6 6-6"/>`,
  arrow: `<path ${S} d="M5 12h14M13 6l6 6-6 6"/>`,
  plus: `<path ${S} d="M12 5v14M5 12h14"/>`,
  moon: `<g ${S}><path d="M20 14.5A8.5 8.5 0 1 1 10.5 4a6.8 6.8 0 0 0 9.500 10.500z"/><path d="M17 4v3M15.500 5.500h3"/></g>`,
  crosshair: `<g ${S}><circle cx="12" cy="12" r="7"/><path d="M12 2.500v5M12 16.500v5M2.500 12h5M16.500 12h5"/></g>`,
  cube: `<path ${S} d="M12 3l8 4.500v9L12 21l-8-4.500v-9zM4 7.500l8 4.500 8-4.500M12 12v9"/>`,
  eye: `<g ${S}><path d="M2.500 12S6 5.500 12 5.500 21.500 12 21.500 12 18 18.500 12 18.500 2.500 12 2.500 12z"/><circle cx="12" cy="12" r="3"/></g>`,
  backpack: `<path ${S} d="M6 10a6 6 0 0 1 12 0v9a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2zM9 4.700V3.500h6v1.200M9 21v-6h6v6M9.500 10h5"/>`,
  cape: `<path ${S} d="M8 3.500h8M8 3.500 4.500 19.500c1.500 1.300 2.500 1.300 3.750 0s2.500-1.300 3.750 0 2.500 1.300 3.750 0 2.250-1.300 3.750 0L16 3.500M10 8l-.8 7M14 8l.8 7"/>`,
  wings: `<path ${S} d="M12 8v11M12 10C10 5.500 6 4 2.500 5c0 4 1.500 6 4 6.800C5 13 5 15 6 16.500c2.500.5 4.500-.5 6-2.500M12 10c2-4.500 6-6 9.500-5 0 4-1.500 6-4 6.800 1.500 1.200 1.500 3.200.5 4.700-2.500.5-4.500-.5-6-2.500"/>`,
  crown: `<path ${S} d="M4 18.500 2.800 8l5 4L12 5l4.200 7 5-4L20 18.500z"/>`,
  ripple: `<g ${S}><ellipse cx="12" cy="16" rx="9.500" ry="4.500"/><ellipse cx="12" cy="16" rx="4.500" ry="2"/><path d="M12 11V3.500M9 6l3-2.800L15 6"/></g>`,
  steps: `<g ${S}><path d="M8 3.500c2 0 2.800 2.200 2.600 4.700L10 12H6.300L5.500 8.200C5.300 5.700 6 3.500 8 3.500zM6.500 14.500H10c.3 3-3.800 3-3.500 0zM16 7c2 0 2.800 2.200 2.600 4.500L18 15h-3.700l-.8-3.500C13.300 9.200 14 7 16 7zM14.500 17.500H18c.3 3-3.800 3-3.500 0z"/></g>`,
  layout: `<g ${S}><rect x="3" y="4" width="18" height="16" rx="3"/><path d="M8.500 4v16M12 9h5.500M12 13h3.500"/></g>`,
  search: `<g ${S} stroke-width="2"><circle cx="10.500" cy="10.500" r="6.500"/><path d="M15.500 15.500 21 21"/></g>`,
  sort: `<path ${S} d="M7 4v16M3.500 16.500 7 20l3.500-3.500M17 20V4M13.500 7.500 17 4l3.500 3.500"/>`,
  left: `<path ${S} d="M19 12H5M11 6l-6 6 6 6"/>`,
  reset: `<path ${S} stroke-width="2" d="M4.500 12a7.500 7.500 0 1 0 2.600-5.700M4 3.500v4.200h4.200"/>`,
  close: `<path ${S} d="M6 6l12 12M18 6 6 18"/>`,
};
const b = await chromium.launch();
const p = await b.newPage({ viewport: { width: 72, height: 72 } });
const out = path.join(res, "textures/gui/icon");
fs.mkdirSync(out, { recursive: true });
for (const [n, svg] of Object.entries(icons)) {
  await p.setContent(`<body style="margin:0;background:transparent"><svg xmlns="http://www.w3.org/2000/svg" width="72" height="72" viewBox="0 0 24 24">${svg}</svg></body>`);
  await p.screenshot({ path: path.join(out, n + ".png"), omitBackground: true });
}
// the grass block of the "Minecraft menu" button, drawn here (round)
await p.setContent(`<body style="margin:0;background:transparent"><svg width="72" height="72" viewBox="0 0 10 10" shape-rendering="crispEdges" style="border-radius:50%;display:block"><rect width="10" height="10" fill="#79553a"/><rect width="10" height="3" fill="#6aa84f"/><path d="M0 3h1v1H0zM3 3h2v1H3zM7 3h1v2H7z" fill="#6aa84f"/><path d="M2 1h1v1H2zM6 0h2v1H6z" fill="#86c463"/><path d="M2 6h1v1H2zM5 5h1v1H5zM7 8h2v1H7zM3 8h1v1H3z" fill="#5d3f2a"/></svg></body>`);
await p.screenshot({ path: path.join(out, "grass.png"), omitBackground: true });

const font = process.argv[2];
if (font) {
  const b64 = fs.readFileSync(font).toString("base64");
  const extra = "ÄÖÜäöüßéèêàâáçñíóúôûëïÉÈÀÇ·…–—„“”‘’«»€°×→←↑↓•✓";
  const chars = [];
  for (let c = 0x20; c < 0x7f; c++) chars.push(String.fromCharCode(c));
  for (const c of extra) chars.push(c);
  const COLS = 16, CW = 100, CH = 72, SIZE = 56, BASE = 54;
  const rows = [];
  for (let i = 0; i < chars.length; i += COLS) { const r = chars.slice(i, i + COLS); while (r.length < COLS) r.push("\u0000"); rows.push(r); }
  await p.setContent(`<style>@font-face{font-family:U;src:url(data:font/woff2;base64,${b64});font-weight:200 900}</style><span style="font-family:U">x</span>`);
  for (const [name, weight] of [["display", 700], ["display_light", 300]]) {
    const png = await p.evaluate(async ({ rows, CW, CH, SIZE, BASE, weight }) => {
      await document.fonts.load(`${weight} ${SIZE}px U`);
      const cv = document.createElement("canvas"); cv.width = rows[0].length * CW; cv.height = rows.length * CH;
      const g = cv.getContext("2d"); g.fillStyle = "#fff"; g.font = `${weight} ${SIZE}px U`;
      rows.forEach((row, r) => row.forEach((ch, c) => {
        if (ch === "\u0000" || ch === " ") return;
        const m = g.measureText(ch); g.save(); g.beginPath(); g.rect(c * CW, r * CH + 1, CW, CH - 2); g.clip(); g.fillText(ch, c * CW + 1 + Math.max(0, m.actualBoundingBoxLeft), r * CH + BASE); g.restore(); // nothing spills into the next cell
      }));
      return cv.toDataURL("image/png").split(",")[1];
    }, { rows, CW, CH, SIZE, BASE, weight });
    fs.writeFileSync(path.join(res, `textures/font/${name}.png`), Buffer.from(png, "base64"));
    fs.writeFileSync(path.join(res, `font/${name}.json`), JSON.stringify({ providers: [
      { type: "space", advances: { " ": 3.4, "‌": 0 } },
      { type: "bitmap", file: `obi:font/${name}.png`, height: 12, ascent: 9, chars: rows.map((r) => r.join("")) },
      { type: "reference", id: "minecraft:default" } ] }, null, 2));
  }
}
await b.close();
console.log("menu assets ok");
