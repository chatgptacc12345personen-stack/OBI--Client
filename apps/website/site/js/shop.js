import { calm, euro, lang, num, tr } from "./site.js";
import { Stage } from "./stage.js";

const $ = (q) => document.querySelector(q);
const cat = await (await fetch(new URL("../data/catalog.json", import.meta.url))).json();
// [slot, id, German, English, tier]: "f" free, "p400" with Premium, "t900" for tokens
const all = cat.items.map(([slot, id, de, en, tier]) => ({ key: `${slot}/${id}`, slot, id, name: tr(de, en), find: `${de} ${en}`.toLowerCase(), tier }));
const by = new Map(all.map((x) => [x.key, x]));
const worth = (k) => Number(by.get(k).tier.slice(1) || 0);
const single = (x) => cat.sets[x.key].reduce((a, k) => a + worth(k), 0);
const price = (x) => (x.slot === "SET" ? Math.min(single(x), cat.bundleMax, Math.max(cat.bundleMin, Math.ceil((single(x) * cat.bundle) / 1000) * 10)) : worth(x.key));
const less = (x) => Math.floor(100 * (1 - price(x) / single(x)));
const cents = (n) => Math.round((n * cat.packs[0].cents) / cat.packs[0].tokens);
const slotName = (s) => { const x = cat.slots.find((y) => y[0] === s); return tr(x[1], x[2]); };
const pic = (x) => `pics/${x.key.toLowerCase().replace("/", "-")}.webp`;

// ---------------------------------------------------------------- what the figure wears

const look = new Map(); // place -> key
let set = null; // the outfit it wears as a whole
const isSet = (k) => set === k;
let stage = null;
try {
  stage = new Stage($("#figure"), { yaw: -22, high: 2.75, wide: 3.5, mid: 0.4 });
  window.shopStage = stage;
} catch {
  $(".look").classList.add("flat");
}
const back = (s) => s === "WINGS" || s === "CAPE" || s === "BACK";

function toggle(x) {
  if (x.slot === "SET") {
    const on = !isSet(x.key);
    look.clear();
    set = on ? x.key : null;
    if (on) for (const k of cat.sets[x.key]) look.set(by.get(k).slot, k);
    stage?.turn(-22);
  } else {
    set = null;
    if (look.get(x.slot) === x.key) look.delete(x.slot);
    else {
      look.set(x.slot, x.key);
      stage?.turn(back(x.slot) ? 158 : -22);
    }
  }
  changed();
}

function changed() {
  const keys = [...look.values()];
  stage?.wear(keys).then(() => $(".look").classList.remove("late"), () => ($("#note").textContent = tr("Das 3D-Modell ließ sich nicht laden.", "The 3D model could not be loaded.")));
  for (const c of grid.children) c.setAttribute("aria-pressed", String(c.dataset.key === set || keys.includes(c.dataset.key)));
  const list = $("#worn");
  list.replaceChildren(...keys.map((k) => {
    const x = by.get(k), li = document.createElement("li"), b = document.createElement("button");
    li.innerHTML = `<img src="${pic(x)}" alt="" width="58" height="46"><span></span><em></em>`;
    li.querySelector("span").textContent = x.name;
    li.querySelector("em").textContent = x.tier === "f" ? tr("Gratis", "Free") : x.tier[0] === "p" ? "Premium" : num(worth(k));
    b.type = "button";
    b.textContent = "×";
    b.setAttribute("aria-label", tr(`${x.name} ausziehen`, `Take off ${x.name}`));
    b.addEventListener("click", () => { set = null; look.delete(x.slot); changed(); });
    li.append(b);
    return li;
  }));
  const tokens = set ? price(by.get(set)) : keys.filter((k) => by.get(k).tier[0] === "t").reduce((a, k) => a + worth(k), 0);
  const premium = !set && keys.some((k) => by.get(k).tier[0] === "p");
  $("#title").textContent = set ? by.get(set).name : keys.length ? tr("Dein Look", "Your look") : tr("Zieh etwas an", "Put something on");
  $("#sum").textContent = !keys.length ? tr("Tippe links auf etwas, das dir gefällt.", "Pick anything you like.")
    : [tokens ? `${num(tokens)} Tokens, ${tr("etwa", "about")} ${euro(cents(tokens))}` : "", premium ? `${tokens ? tr("und", "and") + " " : ""}OBI Premium` : ""].filter(Boolean).join(" ") || tr("Kostet nichts", "Costs nothing");
  $("#buy").hidden = !tokens && !premium;
  $("#buy").href = "kauf.html?was=" + (tokens ? (cat.packs.find((p) => p.tokens >= tokens) ?? cat.packs.at(-1)).id : "premium");
  $("#clear").disabled = $("#share").disabled = !keys.length;
  $("#note").textContent = set && less(by.get(set)) > 0 ? tr(`Als ganzes Outfit ${less(by.get(set))} % billiger.`, `${less(by.get(set))} % off as a whole outfit.`) : "";
  remember();
}

function remember() {
  const l = set ? set : [...look.values()].join(",");
  history.replaceState(null, "", l ? "#look=" + l.toLowerCase() : view.slot ? "#" + view.slot.toLowerCase() : location.pathname);
}

// ---------------------------------------------------------------- the shelf

const grid = $("#grid"), view = { slot: "", tier: "", text: "", list: [], shown: 0 };

function card(x) {
  const b = document.createElement("button");
  b.type = "button";
  b.className = "card";
  b.dataset.key = x.key;
  b.setAttribute("aria-pressed", String(x.key === set || look.get(x.slot) === x.key));
  b.innerHTML = `<img src="${pic(x)}" alt="" width="464" height="368" loading="lazy" decoding="async"><strong></strong><span></span>`;
  b.querySelector("strong").textContent = x.name;
  const s = b.querySelector("span");
  const t = x.slot === "SET" ? "t" : x.tier[0];
  s.className = t === "f" ? "free" : t === "p" ? "premium" : "";
  s.textContent = t === "f" ? tr("Gratis", "Free") : t === "p" ? "Premium" : euro(cents(price(x)));
  b.addEventListener("click", () => {
    const on = !(x.key === set || look.get(x.slot) === x.key);
    toggle(x);
    if (on) fly(b.querySelector("img"));
  });
  return b;
}

/** The thing flies from its card to the figure. */
function fly(img) {
  const to = $("#figure").getBoundingClientRect(), from = img.getBoundingClientRect(), low = innerWidth < 981;
  if (calm || !to.width) return stage?.hop();
  const c = img.cloneNode();
  c.className = "fly";
  Object.assign(c.style, { left: from.left + "px", top: from.top + "px", width: from.width + "px", height: from.height + "px" });
  document.body.append(c);
  const x = (low ? innerWidth / 2 : to.left + to.width / 2) - from.left - from.width / 2, y = (low ? innerHeight - 50 : to.top + to.height / 2) - from.top - from.height / 2;
  c.animate([{ transform: "none", opacity: 1 }, { transform: `translate(${x * 0.55}px, ${y * 0.4 - 90}px) scale(1.15)`, opacity: 1, offset: 0.5 }, { transform: `translate(${x}px, ${y}px) scale(.35)`, opacity: 0 }], { duration: 520, easing: "cubic-bezier(.45,.05,.3,1)" }).finished.then(() => { c.remove(); stage?.hop(); handle.animate([{ scale: 1 }, { scale: 1.04 }, { scale: 1 }], { duration: 260 }); });
}

function more() {
  grid.append(...view.list.slice(view.shown, view.shown + 60).map(card));
  view.shown = Math.min(view.list.length, view.shown + 60);
  $("#end").hidden = view.shown >= view.list.length;
}

function show() {
  const words = view.text.toLowerCase().split(/\s+/).filter(Boolean);
  view.list = all.filter((x) => (!view.slot || x.slot === view.slot) && (!view.tier || (x.slot === "SET" ? "t" : x.tier[0]) === view.tier) && words.every((w) => x.find.includes(w) || slotName(x.slot).toLowerCase().includes(w)));
  view.shown = 0;
  grid.replaceChildren();
  more();
  $("#count").textContent = view.list.length ? tr(`${num(view.list.length)} Cosmetics`, `${num(view.list.length)} cosmetics`) : tr("Dazu gibt es nichts. Probier ein anderes Wort.", "Nothing found. Try another word.");
  for (const b of document.querySelectorAll("#slots button")) b.setAttribute("aria-pressed", String(b.dataset.slot === view.slot));
  for (const b of document.querySelectorAll("#tiers button")) b.setAttribute("aria-pressed", String(b.dataset.tier === view.tier));
}
new IntersectionObserver((e) => e.at(-1).isIntersecting && more(), { rootMargin: "900px" }).observe($("#end"));

const top = () => { const y = $(".shelf").getBoundingClientRect().top + scrollY - 60; if (scrollY > y) scrollTo({ top: y }); };
for (const [slot, de, en] of [["", "Alle", "All"], ...cat.slots]) {
  const b = document.createElement("button");
  b.type = "button";
  b.dataset.slot = slot;
  b.textContent = tr(de, en);
  b.addEventListener("click", () => { view.slot = slot; show(); top(); b.scrollIntoView({ inline: "center", block: "nearest", behavior: "smooth" }); if (!look.size) remember(); });
  $("#slots").append(b);
}
for (const b of document.querySelectorAll("#tiers button")) b.addEventListener("click", () => { view.tier = b.dataset.tier; show(); top(); });
$("#search").addEventListener("input", (e) => { view.text = e.target.value; show(); });
$("#clear").addEventListener("click", () => { look.clear(); set = null; changed(); });
$("#share").addEventListener("click", async () => {
  try {
    await navigator.clipboard.writeText(location.href);
    $("#note").textContent = tr("Link kopiert.", "Link copied.");
  } catch {
    $("#note").textContent = tr("Kopier den Link oben aus der Adresszeile.", "Copy the link from the address bar.");
  }
});
$("#skin").addEventListener("change", async (e) => {
  try {
    await stage.skin(e.target.files[0]);
    $("#note").textContent = tr("Dein Skin bleibt in deinem Browser.", "Your skin stays in your browser.");
  } catch {
    $("#note").textContent = tr("Das ist kein Minecraft-Skin (PNG, 64 × 64).", "That is not a Minecraft skin (PNG, 64 × 64).");
  }
  e.target.value = "";
});
// on a phone the figure is a sheet at the bottom
const sheet = $(".look"), handle = $("#handle");
handle.addEventListener("click", () => handle.setAttribute("aria-expanded", String(sheet.classList.toggle("open"))));
addEventListener("keydown", (e) => e.key === "Escape" && sheet.classList.contains("open") && handle.click());

// ---------------------------------------------------------------- start

const hash = decodeURIComponent(location.hash.slice(1)), want = /^look=(.+)$/.exec(hash);
const real = (k) => all.find((x) => x.key.toLowerCase() === k);
const first = cat.slots.find(([s]) => s.toLowerCase() === hash);
if (first) view.slot = first[0];
if (want) {
  for (const k of want[1].split(",")) {
    const x = real(k);
    if (x?.slot === "SET") { set = x.key; for (const p of cat.sets[x.key]) look.set(by.get(p).slot, p); }
    else if (x) look.set(x.slot, x.key);
  }
}
show();
changed();
document.documentElement.dataset.lang = lang;
