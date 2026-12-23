// One step in the history of the prices (2026-12-22): OBI Premium is gone, everything is sold for credits.
//   node scripts/shop-credits.mjs
// Reads the price list from before (commit BEFORE) and writes the new one, so running it again changes nothing.
// What used to belong to Premium keeps the letter "p" (Premium somebody paid for still opens it until it runs out) and
// gets many small price steps: about two thirds cost at most what one month of the OBI Pass gives (150 credits).
// What always cost credits stays as it is. Nothing gets dearer.
import fs from "node:fs";
import { execFileSync } from "node:child_process";

const BEFORE = "7c91103", FILE = "mods/onyx-cosmetics/src/main/resources/assets/obi/shop.json", R = new URL("../", import.meta.url);
const PASS = 150;
/** cheap steps from the plainest thing to the best, then the dear ones */
const SMALL = { cheap: [40, 60, 80], best: 100, dear: [120, 180, 250] }, MEDIUM = { cheap: [60, 80, 100, 120], best: 150, dear: [200, 300, 400] };
const BIG = { cheap: [80, 100, 120], best: 150, dear: [250, 350, 500] }, WINGS = { cheap: [120, 150], best: 150, dear: [300, 450, 600] };
const STEPS = { WINGS, HALO: MEDIUM, HAT: MEDIUM, BACK: MEDIUM, SHOULDER: MEDIUM, FACE: SMALL, NECK: SMALL, HANDS: SMALL, FEET: SMALL, CAPE: BIG, PET: BIG, AURA: BIG };
/** Really good things that one or two months of playing pay for, on purpose. */
const BEST = new Set(`WINGS/sakura WINGS/shadow WINGS/dragon HALO/lava HALO/glitch HALO/saturn HAT/samurai HAT/demonhorns HAT/hoodreaper HAT/wizard
FACE/kitsune FACE/vr NECK/eyeofender CAPE/soulflames CAPE/lava CAPE/night CAPE/diamond BACK/katanas BACK/tentacles SHOULDER/crystal
HANDS/cyber HANDS/dragonclaws FEET/rocket FEET/cloud PET/ghost PET/enderman PET/fox AURA/galaxy AURA/lavafloor AURA/crystalring`.split(/\s+/));
const DEAR = 0.35;

const cat = JSON.parse(execFileSync("git", ["show", `${BEFORE}:${FILE}`], { cwd: R, encoding: "utf8" }));
const price = (k) => Number(cat.items[k].slice(1)), was = { ...cat.items };
for (const k of BEST) if (was[k]?.[0] !== "p") throw new Error(k + " was not in Premium");
for (const [slot, s] of Object.entries(STEPS)) {
  const all = Object.keys(was).filter((k) => k.startsWith(slot + "/") && was[k][0] === "p").sort((a, b) => price(b) - price(a) || a.localeCompare(b));
  const rest = all.filter((k) => !BEST.has(k)), dear = rest.splice(0, Math.round(all.length * DEAR));
  // the first of a list is the best one: dearest step first
  const spread = (list, steps) => list.forEach((k, i) => set(k, steps[steps.length - 1 - Math.floor((i * steps.length) / list.length)]));
  spread(dear, s.dear);
  spread(rest, s.cheap);
  all.filter((k) => BEST.has(k)).forEach((k) => set(k, s.best));
}
function set(k, n) { cat.items[k] = "p" + Math.min(n, Number(was[k].slice(1))); }
delete cat.premiumCents;
fs.writeFileSync(new URL(FILE, R), JSON.stringify(cat, null, 1) + "\n");

const p = Object.keys(was).filter((k) => was[k][0] === "p").map(price), low = p.filter((x) => x <= PASS).length, steps = {};
for (const x of p) steps[x] = (steps[x] || 0) + 1;
console.log(`${p.length} former Premium things, ${low} (${Math.round((100 * low) / p.length)} %) for at most ${PASS} credits`, steps);
for (const slot of Object.keys(STEPS)) console.log(slot, Object.keys(was).filter((k) => k.startsWith(slot + "/") && was[k][0] === "p").sort((a, b) => price(a) - price(b)).map((k) => k.split("/")[1] + " " + price(k)).join(", "));
