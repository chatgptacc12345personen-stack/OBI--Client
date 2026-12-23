// Run by publish-update.ps1 before anything goes online: is this the white credits website with the prices of the game?
import fs from "node:fs";
const R = new URL("../", import.meta.url), SITE = new URL("apps/website/site/", R), json = (u) => JSON.parse(fs.readFileSync(u, "utf8"));
const bad = [];
for (const f of ["credits.html", "_redirects"]) if (!fs.existsSync(new URL(f, SITE))) bad.push(`${f} is missing`);
if (fs.existsSync(new URL("premium.html", SITE))) bad.push("the old premium.html is back");
const shop = json(new URL("mods/onyx-cosmetics/src/main/resources/assets/obi/shop.json", R)), cat = json(new URL("data/catalog.json", SITE));
const wrong = cat.items.filter(([slot, id, , , tier]) => slot !== "SET" && tier !== shop.items[`${slot}/${id}`]?.replace("p", "t")).length;
if (wrong) bad.push(`${wrong} prices differ from shop.json (node scripts/website-assets.mjs)`);
if (JSON.stringify(cat.packs) !== JSON.stringify(shop.packs)) bad.push("the credit packs differ from shop.json");
if (bad.length) { console.error("Website: " + bad.join("; ")); process.exit(1); }
console.log("Website check: ok");
