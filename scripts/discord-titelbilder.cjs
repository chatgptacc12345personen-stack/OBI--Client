// Title pictures for the fixed Discord messages (apps/website/site/img/discord): node scripts/discord-titelbilder.cjs
const { chromium } = require("@playwright/test");
const fs = require("fs");
const R = __dirname.replace(/\\/g, "/") + "/../", OUT = R + "apps/website/site/img/discord/";
fs.mkdirSync(OUT, { recursive: true });
const b64 = (p) => fs.readFileSync(p).toString("base64");
const font = (f) => `url(data:font/woff2;base64,${b64(R + "node_modules/@fontsource-variable/" + f)}) format("woff2")`;
const png = (p) => `data:image/png;base64,${b64(p)}`;
const LOGO = png(R + "apps/launcher/src-tauri/icons/icon.png");

const css = `
@font-face { font-family: "Unbounded"; src: ${font("unbounded/files/unbounded-latin-wght-normal.woff2")}; font-weight: 200 900; }
@font-face { font-family: "Instrument"; src: ${font("instrument-sans/files/instrument-sans-latin-wght-normal.woff2")}; font-weight: 400 700; }
* { box-sizing: border-box; margin: 0; }
html, body { width: 100vw; height: 100vh; }
body { overflow: hidden; font-family: "Instrument", sans-serif; color: #f2eefa; background: #0a0810; position: relative; }
.bg { position: absolute; inset: 0; background:
  radial-gradient(70% 80% at 80% 15%, rgb(124 92 255 / 0.55) 0%, transparent 60%),
  radial-gradient(60% 70% at 10% 95%, rgb(74 52 135 / 0.7) 0%, transparent 60%), #0a0810; }
.grain { position: absolute; inset: 0; background: linear-gradient(180deg, rgb(10 8 16 / 0.2), rgb(10 8 16 / 0.75)); }
.logo { filter: drop-shadow(0 0 60px rgb(155 123 255 / 0.65)); }
.word { font-family: "Unbounded"; font-weight: 800; letter-spacing: -0.02em; line-height: 1; }
.word em { font-style: normal; font-weight: 300; color: #c9b2f5; letter-spacing: 0.08em; }
.grad { background: linear-gradient(90deg, #efe6ff, #9b7bff); -webkit-background-clip: text; color: transparent; }
.pill { display: inline-block; border: 2px solid rgb(201 178 245 / 0.55); border-radius: 999px; color: #e6dbfb; font-weight: 600; letter-spacing: 0.14em; text-transform: uppercase; }
.cta { display: inline-block; border-radius: 999px; background: linear-gradient(135deg, #c9b2f5, #7c5cff); color: #120d1c; font-weight: 700; }
.c { position: absolute; inset: 0; display: flex; flex-direction: column; align-items: center; justify-content: center; text-align: center; }
`;
const page = (body) => `<!doctype html><html><head><meta charset="utf-8"><style>${css}</style></head><body>${body}</body></html>`;

const W = (n) => `data:image/webp;base64,${b64(R + "apps/website/site/img/" + n + ".webp")}`;
// [file, scene, focus, small line, title]
const list = [
  ["en-welcome", "lobby-golden-hour", "50% 45%", "Great to have you here", "Welcome"],
  ["en-rules", "lobby-obsidian", "50% 45%", "Short and simple", "Rules"],
  ["en-info", "lobby-alpine", "50% 45%", "Everything at a glance", "Server info"],
  ["en-roles", "lobby-amethyst", "50% 45%", "What do you want to hear about?", "Your roles"],
  ["en-about", "menu", "50% 40%", "For Minecraft Java", "This is OBI"],
  ["en-download", "lobby-ocean", "50% 45%", "Free for Windows", "Download"],
  ["en-installation", "lobby-dunes", "50% 45%", "In five steps", "Installation"],
  ["en-updates", "lobby-amethyst", "50% 60%", "New in the client", "Updates"],
  ["en-support", "lobby-ocean", "50% 60%", "We are here to help", "Support"],
  ["en-tiktok", "party-1", "50% 40%", "Make videos, get tokens", "TikTok tokens"],
  ["en-partner", "party-2", "50% 40%", "3 months of Premium for free", "Become a partner"],
  ["en-partners", "party-3", "50% 40%", "On board", "Our partners"],
  ["en-start", "lobby-golden-hour", "50% 60%", "Here we go", "The new OBI Discord"],
];
(async () => {
  const b = await chromium.launch();
  for (const [file, img, pos, small, title] of process.argv[2] === "update" ? [] : list) {
    const p = await b.newPage({ viewport: { width: 1200, height: 340 } });
    const who = "party-" + (1 + list.findIndex((l) => l[0] === file) % 4);
    await p.setContent(page(`<div style="position:absolute;left:-230px;top:-330px;width:2300px;height:1294px;background:url(${W(img === "menu" ? "lobby-obsidian" : /^party/.test(img) ? { "party-1": "lobby-ocean", "party-2": "lobby-amethyst", "party-3": "lobby-golden-hour" }[img] : img)}) 0 0/cover;filter:blur(4px)"></div>
      <div style="position:absolute;inset:0;background:linear-gradient(90deg,rgb(10 8 16/.95) 0%,rgb(14 10 24/.78) 48%,rgb(20 12 40/.15) 100%)"></div>
      <img src="${W(who)}" style="position:absolute;right:${{ 1: -157, 2: -151, 3: -51, 4: -164 }[who.slice(-1)]}px;top:-4px;height:470px;filter:drop-shadow(0 10px 30px rgb(0 0 0/.6))">
      <div style="position:absolute;inset:0;display:flex;align-items:center;gap:40px;padding:0 56px"><img class="logo" src="${LOGO}" style="width:124px;height:124px">
      <div><div style="font-size:30px;font-weight:600;color:#d3c1f8">${small}</div><div class="word" style="font-size:${title.length > 14 ? 43 : title.length > 12 ? 58 : 68}px;margin-top:14px;line-height:1.1;white-space:nowrap">${title}</div></div></div>
      <div style="position:absolute;left:0;right:0;bottom:0;height:6px;background:linear-gradient(90deg,#c9b2f5,#7c5cff 60%,transparent)"></div>`), { waitUntil: "load" });    await p.evaluate(() => document.fonts.ready);
    await p.screenshot({ path: OUT + file + ".jpg", type: "jpeg", quality: 88 });
    await p.close();
  }
  // the launcher's update message (Windows message and dialog): no words except the name, so it fits both languages
  const p = await b.newPage({ viewport: { width: 1240, height: 620 }, deviceScaleFactor: 2 });
  await p.setContent(page(`<div style="position:absolute;left:-440px;top:-190px;width:2200px;height:1238px;background:url(${W("lobby-amethyst")}) 0 0/cover;filter:blur(8px)"></div>
    <div style="position:absolute;inset:0;background:linear-gradient(90deg,rgb(10 8 16/.9),rgb(14 10 24/.55) 55%,rgb(20 12 40/.1))"></div>
    <img src="${W("party-2")}" style="position:absolute;right:-150px;top:10px;height:760px;filter:drop-shadow(0 10px 40px rgb(0 0 0/.6))">
    <div style="position:absolute;left:76px;top:0;bottom:0;display:flex;flex-direction:column;justify-content:center;gap:34px"><img class="logo" src="${LOGO}" style="width:170px;height:170px"><div class="word" style="font-size:96px">UPDATE</div></div>
    <div style="position:absolute;left:0;right:0;bottom:0;height:10px;background:linear-gradient(90deg,#c9b2f5,#7c5cff 60%,transparent)"></div>`), { waitUntil: "load" });
  await p.evaluate(() => document.fonts.ready);
  await p.screenshot({ path: R + "assets/branding/update.jpg", type: "jpeg", quality: 86 });
  await b.close();
})().catch((e) => { console.error(e); process.exit(1); });