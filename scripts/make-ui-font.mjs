// Builds the OBI menu font for the mod: a bitmap atlas of Instrument Sans (the launcher's UI font,
// SIL Open Font License, bundled via @fontsource-variable/instrument-sans) in two weights.
// Run from the repo root: node scripts/make-ui-font.mjs
import fs from "node:fs";
import path from "node:path";
import { chromium } from "@playwright/test";

const root = process.cwd();
const src = path.join(root, "node_modules/@fontsource-variable/instrument-sans");
const res = path.join(root, "mods/onyx-cosmetics/src/main/resources/assets/obi");
const files = ["files/instrument-sans-latin-wght-normal.woff2", "files/instrument-sans-latin-ext-wght-normal.woff2"];
const b64 = files.map((f) => fs.readFileSync(path.join(src, f)).toString("base64"));

const extra = "ÄÖÜäöüßéèêàâáçñíóúôûëïÉÈÀÇ·…–—„“”‘’«»€°×→←↑↓•✓";
const chars = [];
for (let c = 0x20; c < 0x7f; c++) chars.push(String.fromCharCode(c));
for (const c of extra) chars.push(c);
const COLS = 16, CW = 40, CH = 36, SIZE = 28, BASE = 28;
const rows = [];
for (let i = 0; i < chars.length; i += COLS) {
  const row = chars.slice(i, i + COLS);
  while (row.length < COLS) row.push("\u0000");
  rows.push(row);
}

const browser = await chromium.launch();
const page = await browser.newPage();
await page.setContent(`<html><head><style>
@font-face{font-family:IS;src:url(data:font/woff2;base64,${b64[0]}) format("woff2");font-weight:100 900;}
@font-face{font-family:IS;src:url(data:font/woff2;base64,${b64[1]}) format("woff2");font-weight:100 900;unicode-range:U+0100-024F,U+2000-27BF;}
</style></head><body><span style="font-family:IS">x</span></body></html>`);
await page.evaluate(() => document.fonts.ready);

for (const [name, weight] of [["ui", 450], ["ui_bold", 640]]) {
  const png = await page.evaluate(async ({ rows, CW, CH, SIZE, BASE, weight }) => {
    await document.fonts.load(`${weight} ${SIZE}px IS`);
    const cv = document.createElement("canvas");
    cv.width = rows[0].length * CW;
    cv.height = rows.length * CH;
    const g = cv.getContext("2d");
    g.fillStyle = "#fff";
    g.font = `${weight} ${SIZE}px IS`;
    g.textBaseline = "alphabetic";
    rows.forEach((row, r) => row.forEach((ch, c) => {
      if (ch === "\u0000" || ch === " ") return;
      // left side bearing removed, so the width Minecraft measures is the ink width
      const m = g.measureText(ch);
      g.fillText(ch, c * CW + 1 + Math.max(0, m.actualBoundingBoxLeft), r * CH + BASE);
    }));
    return cv.toDataURL("image/png").split(",")[1];
  }, { rows, CW, CH, SIZE, BASE, weight });
  fs.mkdirSync(path.join(res, "textures/font"), { recursive: true });
  fs.mkdirSync(path.join(res, "font"), { recursive: true });
  fs.writeFileSync(path.join(res, `textures/font/${name}.png`), Buffer.from(png, "base64"));
  // height 12 units for a 36 px cell (3 px per unit), baseline at 28 px = ascent 9; Ui draws it at
  // 0.75, so the 1-unit gap Minecraft puts between letters stays narrow
  const json = {
    providers: [
      { type: "space", advances: { " ": 3.4, "‌": 0 } },
      { type: "bitmap", file: `obi:font/${name}.png`, height: 12, ascent: 9, chars: rows.map((r) => r.join("")) },
      { type: "reference", id: "minecraft:default" },
    ],
  };
  fs.writeFileSync(path.join(res, `font/${name}.json`), JSON.stringify(json, null, 2));
}
fs.copyFileSync(path.join(src, "LICENSE"), path.join(res, "font/license_instrument_sans.txt"));
await browser.close();
console.log("font ok", chars.length, "chars");
