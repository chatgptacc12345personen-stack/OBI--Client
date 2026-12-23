// Prices of the wardrobe: which things are free and what the others cost in credits ("tokens" in the code).
// 1. in mods/onyx-cosmetics, with OBI_DUMP=<file>: gradlew test --rerun-tasks --tests *WardrobeTest*
// 2. node scripts/shop-catalog.mjs <file>
// Writes assets/obi/shop.json: the mod shows it, the server (services/social-worker) charges by it.
// Things that are in shop.json already keep their tier and price, so nothing changes by itself. New things always
// get "t" and a price; "p" marks what belonged to OBI Premium until December 2026 (prices: scripts/shop-credits.mjs).
import fs from "node:fs";

const OUT = new URL("../mods/onyx-cosmetics/src/main/resources/assets/obi/shop.json", import.meta.url);
/** A few simple things for everybody. */
const FREE = new Set(`WINGS/angel WINGS/bat HALO/classic HALO/copper HAT/cap HAT/beanie HAT/straw FACE/round FACE/freckles FACE/bandaid
NECK/silverchain NECK/scarfred CAPE/white CAPE/black BACK/backpack SHOULDER/fur HANDS/white HANDS/mittens FEET/sneakerwhite FEET/rubber
PET/chicken PET/toast AURA/leaves`.split(/\s+/));
/** Credits for rare, epic, legendary and mythic; 100 credits are about 1 euro. One thing costs 1 to 9.99 euros, a whole outfit 10 to 30 (less only if its pieces cost less). */
const PRICE = {
  WINGS: [550, 690, 840, 1000], HALO: [250, 350, 490, 640], HAT: [250, 350, 490, 640], FACE: [100, 180, 280, 420], NECK: [100, 180, 280, 420],
  CAPE: [350, 470, 620, 790], BACK: [250, 350, 480, 640], SHOULDER: [200, 290, 390, 520], HANDS: [100, 180, 280, 420], FEET: [100, 180, 280, 420],
  PET: [400, 540, 700, 890], AURA: [350, 470, 620, 790],
};
/** What people like best costs more. */
const LOVED = /rgb|galaxy|dragon|phoenix|lava|cyber|fire|flame|ender|void|demon|seraph|sixwings|holo|saiyan|crystal|blackhole|portal|aurora|king|diamond|lightning|neon|matrix|glitch|reaper|kitsune|oni|lasereyes|jetpack|unicorn|samurai|goldangel|nightangel|bloodmoon|rainbow|prism|disco|ufo|soul|frostfire|starring|infinity/;

const rows = fs.readFileSync(process.argv[2], "utf8").trim().split(/\r?\n/).map((l) => { const [slot, id, de, quads, pieces] = l.split("\t"); return { key: `${slot}/${id}`, slot, id, de, quads: +quads, pieces: (pieces || "").trim().split(" ").filter(Boolean) }; });
const old = JSON.parse(fs.readFileSync(OUT, "utf8"));
const items = {}, things = rows.filter((r) => r.slot !== "SET");
for (const f of FREE) if (!things.some((r) => r.key === f)) throw new Error("no " + f);
for (const slot of Object.keys(PRICE)) {
  const list = things.filter((r) => r.slot === slot && !FREE.has(r.key)), most = Math.max(...list.map((r) => Math.log(r.quads)));
  list.forEach((r) => (r.score = Math.log(r.quads) / most + (LOVED.test(r.id) ? 0.5 : 0)));
  list.sort((a, b) => b.score - a.score || a.id.localeCompare(b.id));
  list.forEach((r, i) => {
    const q = (i + 0.5) / list.length;
    r.tier = "t" + PRICE[slot][q < 0.08 ? 3 : q < 0.3 ? 2 : q < 0.65 ? 1 : 0];
  });
}
for (const r of things) items[r.key] = old.items[r.key] ?? (FREE.has(r.key) ? "f" : r.tier);
const sets = Object.fromEntries(rows.filter((r) => r.slot === "SET").map((r) => [r.key, r.pieces]));
const out = {
  // a whole outfit: percent of what its pieces cost one by one
  bundle: 80,
  // but at least and at most so many credits (and never more than the pieces)
  bundleMin: 1000, bundleMax: 3000,
  packs: [{ id: "t500", tokens: 500, cents: 499 }, { id: "t1050", tokens: 1050, cents: 999 }, { id: "t2200", tokens: 2200, cents: 1999 }, { id: "t5750", tokens: 5750, cents: 4999 }],
  items, sets,
};
fs.writeFileSync(OUT, JSON.stringify(out, null, 1) + "\n");
const n = (c) => Object.values(items).filter((x) => x[0] === c).length, v = Object.values(items).filter((x) => x !== "f").map((x) => +x.slice(1));
console.log(`free ${n("f")}, credits ${v.length} (${n("p")} of them were Premium), outfits ${Object.keys(sets).length}; average ${Math.round(v.reduce((a, b) => a + b, 0) / v.length)}, all ${v.reduce((a, b) => a + b, 0)}`);
