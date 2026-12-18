// Dev helper: exports a few Studio designs exactly like the launcher does (Vite dev server must run on
// 127.0.0.1:1420) into <data>/designs, so `cargo run --example apply-designs` can build the game pack
// for the mod's client gametest. Usage: node scripts/make-test-designs.cjs <dataDir>
const { chromium } = require("playwright");
const fs = require("fs");
const path = require("path");

(async () => {
  const data = path.resolve(process.argv[2] || "target/test-designs");
  const dir = path.join(data, "designs");
  fs.mkdirSync(dir, { recursive: true });
  const browser = await chromium.launch();
  const page = await browser.newPage();
  await page.goto("http://127.0.0.1:1420/");
  const out = await page.evaluate(async () => {
    const ts = await import("/src/studio/toolSpec.ts");
    const tx = await import("/src/studio/toolExport.ts");
    const sk = await import("/src/studio/skin.ts");
    const b64 = (u) => { let s = ""; for (const c of u) s += String.fromCharCode(c); return btoa(s); };
    const tools = [
      ["test-karambit", "blade", "lila zu türkis fade karambit rückwärts gezahnt"],
      ["test-pickaxe", "pickaxe", "spitzhacke silber gebraucht"],
      ["test-bow", "bow", "galaxie bogen"],
      ["test-butterfly", "blade", "regenbogen butterfly"],
      ["test-katana", "blade", "katana silber poliert runen leuchtend blau"],
      ["test-knife", "blade", "messer gezahnt kampfspuren"],
      ["test-axe", "axe", "axt stahl gebraucht"],
      ["test-tomahawk", "axe", "tomahawk schwarz"],
    ];
    const res = { tools: [], skin: null };
    for (const [id, slot, text] of tools) {
      const base = ts.defaultTool(slot);
      const spec = { ...ts.applyToolRequest(base, ts.readToolRequest(text, base)), name: id };
      const ex = await tx.exportTool(spec);
      res.tools.push({ id, design: { id, kind: "tool", name: id, spec, mc: { mesh: true, triangles: ex.triangles }, updated: Date.now() },
        png: b64(ex.png), glow: ex.glow ? b64(ex.glow) : null, mesh: ex.mesh });
    }
    // own free-form model exactly as the OBI AI answered "banane als schwert" (2026-12-06), through the
    // same merge the Studio uses for AI answers
    {
      const d = await import("/src/studio/design.ts");
      const BANANA = { model: "katana", colors: { main: "yellow", second: "gold", handle: "brown", accent: "brown", glow: "yellow" }, name: "Bananenschwert",
        free: { materials: [{ color: "#f2d43a", color2: "#e8b92a", shine: "satin", glow: false }, { color: "#6b4a1e", color2: null, shine: "matte", glow: false }, { color: "#fff080", color2: null, shine: "satin", glow: false }],
          parts: [{ shape: "tube", mat: 0, at: [0, -0.12, 0], size: [0.085, 0.055, 0.09], rot: [0, 0, 0], path: [[0, 0, 0], [0.055, 0.28, 0], [0.07, 0.58, 0], [0.025, 0.84, 0], [-0.07, 1.02, 0]] },
            { shape: "cylinder", mat: 1, at: [0, -0.23, 0], size: [0.045, 0.18, 0.045], rot: [0, 0, 0], path: null },
            { shape: "sphere", mat: 1, at: [-0.07, 0.86, 0], size: [0.045, 0.055, 0.045], rot: [0, 0, 0], path: null },
            { shape: "sphere", mat: 2, at: [0.044, 0.23, 0.044], size: [0.018, 0.035, 0.012], rot: [0, 0, -20], path: null },
            { shape: "sphere", mat: 2, at: [0.065, 0.48, 0.035], size: [0.016, 0.03, 0.012], rot: [0, 0, 15], path: null }] } };
      const base = { ...ts.defaultTool("blade"), name: "test-banana" };
      const { spec } = d.merge(base, BANANA, "banane als schwert");
      const s2 = { ...spec, name: "test-banana" };
      const ex = await tx.exportTool(s2);
      res.tools.push({ id: "test-banana", design: { id: "test-banana", kind: "tool", name: "test-banana", spec: s2, mc: { mesh: true, triangles: ex.triangles }, updated: Date.now() },
        png: b64(ex.png), glow: ex.glow ? b64(ex.glow) : null, mesh: ex.mesh });
      res.bananaFree = !!s2.free;
    }
    // cape with an own motif, shaped like the OBI AI's answer for "schwarzes cape mit lila blitz"
    {
      const vs = await import("/src/studio/visuals.ts");
      const art = ["....33....", "...3223...", "...32.....", "..322.....", "..32233...", "...32223..", "....3223..", ".....32...",
        "....322...", "....32....", "...322....", "...32.....", "..322.....", "..32......", ".32.......", "33........"];
      const v = vs.normalizeVisuals({ ...vs.defaultVisuals(), cape: { style: "gradient", a: "black", b: "purple", art, palette: ["111111", "9b4dff", "e8d5ff", "5a1fa8"], on: true } });
      const files = await vs.visualsFiles(v);
      res.cape = files.cape ? b64(files.cape) : null;
      res.capeArt = !!v.cape.art;
    }
    const skin = sk.applySkinRequest(sk.defaultSkin("knight"), "ritter rot gold");
    res.skin = { spec: skin, png: b64(await sk.skinPng(sk.paintSkin(skin))), slim: skin.arms === "slim" };
    return res;
  });
  await browser.close();
  for (const t of out.tools) {
    fs.writeFileSync(path.join(dir, `${t.id}.json`), JSON.stringify(t.design));
    fs.writeFileSync(path.join(dir, `${t.id}.png`), Buffer.from(t.png, "base64"));
    if (t.glow) fs.writeFileSync(path.join(dir, `${t.id}.glow.png`), Buffer.from(t.glow, "base64"));
    fs.writeFileSync(path.join(dir, `${t.id}.mesh.json`), t.mesh);
  }
  fs.writeFileSync(path.join(dir, "active.json"), JSON.stringify({ swords: {}, sky: null,
    tools: { iron_sword: "test-karambit", diamond_sword: "test-knife", diamond_pickaxe: "test-pickaxe", bow: "test-bow", golden_sword: "test-butterfly", netherite_sword: "test-katana", iron_axe: "test-axe", golden_axe: "test-tomahawk", stone_sword: "test-banana" } }, null, 2));
  if (out.cape) fs.writeFileSync(path.join(data, "test-cape.png"), Buffer.from(out.cape, "base64"));
  console.log("banana free model:", out.bananaFree, "· cape own motif:", out.capeArt);
  fs.writeFileSync(path.join(dir, "skin.settings.json"), JSON.stringify({ on: true, current: out.skin.spec, saved: [] }));
  fs.writeFileSync(path.join(dir, "skin.png"), Buffer.from(out.skin.png, "base64"));
  fs.writeFileSync(path.join(dir, "skin.game.json"), JSON.stringify({ on: true, slim: out.skin.slim }));
  console.log("wrote", out.tools.map((t) => t.id).join(", "), "+ skin to", dir);
})().catch((e) => { console.error(e); process.exit(1); });
