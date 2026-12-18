// Pictures for the boosted Discord server (level 1): invite background, animated icon, emojis, stickers.
// node scripts/discord-boost-bilder.cjs  → assets/branding/discord. Needs ffmpeg for the GIF.
const { chromium } = require("@playwright/test");
const fs = require("fs"), path = require("path"), os = require("os");
const { execFileSync } = require("child_process");
const R = path.join(__dirname, "..").replace(/\\/g, "/") + "/", OUT = R + "assets/branding/discord/";
for (const d of ["", "emoji", "sticker"]) fs.mkdirSync(OUT + d, { recursive: true });
const b64 = (p) => fs.readFileSync(p).toString("base64");
const pic = (p) => `data:image/${{ jpg: "jpeg" }[p.split(".").pop()] || p.split(".").pop()};base64,${b64(R + p)}`;
const LOGO = pic("apps/launcher/src-tauri/icons/icon.png");
const GUI = "mods/onyx-cosmetics/src/main/resources/assets/obi/textures/gui/icon/";
const party = (n) => pic(`apps/website/site/img/party-${n}.webp`);
const css = `@font-face{font-family:U;src:url(data:font/woff2;base64,${b64(R + "node_modules/@fontsource-variable/unbounded/files/unbounded-latin-wght-normal.woff2")}) format("woff2");font-weight:200 900}
*{box-sizing:border-box;margin:0}html,body{width:100vw;height:100vh;overflow:hidden;background:transparent;font-family:U;color:#fff}body>*{position:absolute}`;
const TILE = `<div style="inset:4px;clip-path:polygon(20% 0,87% 0,100% 20%,100% 78%,80% 100%,13% 100%,0 80%,0 22%);background:linear-gradient(135deg,#b79bff,#7c4dff 48%,#4c2a8c)"></div>`;

// text tiles, tiles with an icon from the game menu, heads of the four players [centre x, centre y, size] in parts of the picture
const WORDS = { gg: "GG", w: "W", l: "L", ez: "EZ", og: "OG", fps: "FPS" };
const ICONS = { premium: "crown", wings: "wings", cape: "cape", crosshair: "crosshair", star: "star", pet: "paw", chat: "chat", shirt: "shirt", market: "market", play: "play", wait: "clock", locked: "lock", sword: "blade", bow: "bow", party: "friends", halo: "halo", eyes: "eye", night: "moon" };
const HEADS = { king: [2, 0.5, 0.185, 0.32], ocean: [1, 0.49, 0.2, 0.3], phoenix: [3, 0.49, 0.25, 0.3], unicorn: [4, 0.505, 0.17, 0.32] };
const STICKERS = { king: [2, "GG"], ocean: [1, "SPLASH"], phoenix: [3, "ON FIRE"], unicorn: [4, "MAGIC"] };

(async () => {
  const b = await chromium.launch();
  const shot = async (w, h, body, file, o = {}) => {
    const p = await b.newPage({ viewport: { width: w, height: h } });
    await p.setContent(`<style>${css}</style>${body}`, { waitUntil: "load" });
    await p.evaluate(() => document.fonts.ready);
    if (file) { await p.screenshot({ path: OUT + file, omitBackground: true, ...o }); await p.close(); }
    return p;
  };
  for (const [k, t] of Object.entries(WORDS)) await shot(128, 128, `${TILE}<div style="inset:0;display:grid;place-items:center;font-weight:900;font-size:${[0, 78, 50, 36][t.length]}px">${t}</div>`, `emoji/obi_${k}.png`);
  for (const [k, f] of Object.entries(ICONS)) await shot(128, 128, `${TILE}<img src="${pic(GUI + f + ".png")}" style="left:24px;top:24px;width:80px;height:80px">`, `emoji/obi_${k}.png`);
  await shot(128, 128, `<img src="${LOGO}" style="inset:0;width:128px;height:128px">`, "emoji/obi_logo.png");
  for (const [k, [n, x, y, s]] of Object.entries(HEADS)) {
    const W = 128 / s;
    await shot(128, 128, `<img src="${party(n)}" style="width:${W}px;left:${64 - x * W}px;top:${64 - y * W}px;image-rendering:pixelated">`, `emoji/obi_${k}.png`);
  }
  for (const [k, [n, t]] of Object.entries(STICKERS)) await shot(320, 320, `<img src="${party(n)}" style="width:${n === 2 ? 340 : 310}px;left:${n === 2 ? -10 : 5}px;top:${n === 2 ? -12 : 0}px"><div style="left:0;right:0;bottom:10px;text-align:center;font-weight:900;font-size:${t.length > 5 ? 44 : 64}px;line-height:1;-webkit-text-stroke:12px #2a1458;paint-order:stroke fill">${t}</div>`, `sticker/${k}.png`);
  // the invite window covers the middle on phones and the left side on computers: the players stand on the right
  await shot(1920, 1080, `<div style="inset:0;background:url(${pic("apps/launcher/src/prototype/assets/hold-amethyst.jpg")}) 50% 50%/cover"></div>
    <div style="inset:0;background:linear-gradient(90deg,rgb(10 8 16/.75),rgb(10 8 16/.1) 60%),linear-gradient(0deg,rgb(10 8 16/.8),transparent 45%)"></div>
    ${[[1, 590, 260, 760], [4, 1290, 250, 760], [3, 900, 190, 860], [2, 1195, 460, 640]].map(([n, x, y, w]) => `<img src="${party(n)}" style="left:${x}px;top:${y}px;width:${w}px;filter:drop-shadow(0 18px 40px rgb(0 0 0/.7))">`).join("")}
    <img src="${LOGO}" style="left:90px;top:80px;width:150px;filter:drop-shadow(0 0 50px rgb(155 123 255/.7))"><div style="left:270px;top:112px;font-weight:800;font-size:84px;line-height:1">OBI</div>`, "invite.jpg", { type: "jpeg", quality: 88, omitBackground: false });
  // server icon: the known logo, light runs over it once, then it rests
  const N = 44, dir = fs.mkdtempSync(path.join(os.tmpdir(), "obi-icon-"));
  const p = await shot(384, 384, `<div style="inset:0;background:radial-gradient(45% 45% at 80% 15%,#463488,transparent),radial-gradient(40% 40% at 10% 95%,#35265f,transparent),#080610"></div>
    <img id="g" src="${LOGO}" style="left:66px;top:66px;width:252px"><div id="s" style="left:66px;top:66px;width:252px;height:252px;-webkit-mask:url(${LOGO}) 0 0/100% 100%;mask:url(${LOGO}) 0 0/100% 100%"></div>`);
  for (let i = 0; i < N; i++) {
    await p.evaluate(([t]) => {
      const q = Math.min(1, t / 0.6), glow = Math.sin(Math.PI * q);
      document.getElementById("g").style.filter = `drop-shadow(0 0 ${22 + glow * 22}px rgb(155 123 255 / ${0.45 + glow * 0.4}))`;
      const x = -60 + 220 * q;
      document.getElementById("s").style.background = `linear-gradient(115deg, transparent ${x - 22}%, rgb(255 255 255 / .85) ${x}%, transparent ${x + 22}%)`;
    }, [i / N]);
    await p.screenshot({ path: path.join(dir, String(i).padStart(3, "0") + ".png") });
  }
  await b.close();
  execFileSync("ffmpeg", ["-y", "-loglevel", "error", "-framerate", "20", "-i", path.join(dir, "%03d.png"), "-vf", "split[a][b];[a]palettegen=max_colors=200[p];[b][p]paletteuse=dither=bayer:bayer_scale=3", "-loop", "0", OUT + "icon.gif"]);
  fs.rmSync(dir, { recursive: true });
})().catch((e) => { console.error(e); process.exit(1); });
