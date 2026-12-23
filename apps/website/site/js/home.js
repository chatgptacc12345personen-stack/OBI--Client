import { ask, calm, reviewCard, tr } from "./site.js";
import { Stage } from "./stage.js";

const cat = await (await fetch(new URL("../data/catalog.json", import.meta.url))).json();
const pieces = (id) => cat.sets["SET/" + id];

try {
  const hero = new Stage(document.querySelector("#hero"), { yaw: -22, high: 2.5, wide: 4, mid: 0.42 });
  window.heroStage = hero;
  const box = document.querySelector("#hero-box"), buttons = [...document.querySelectorAll("#outfits button")];
  const show = (b) => {
    buttons.forEach((x) => x.setAttribute("aria-pressed", String(x === b)));
    box.style.setProperty("--glow", b.dataset.glow);
    mix.setAttribute("aria-pressed", "false");
    const done = hero.wear(pieces(b.dataset.set));
    done.then(() => hero.hop(true), () => {});
    return done;
  };
  const mix = document.querySelector("#mix"), any = (l) => l[Math.floor(Math.random() * l.length)];
  mix.addEventListener("click", () => {
    buttons.forEach((x) => x.setAttribute("aria-pressed", "false"));
    mix.setAttribute("aria-pressed", "true");
    box.style.setProperty("--glow", `hsl(${Math.random() * 360} 70% 48%)`);
    const of = (s) => any(cat.items.filter((x) => x[0] === s)), list = [any(["WINGS", "CAPE", "BACK"]), any(["HAT", "HALO"]), "SHOULDER", "HANDS", "FEET", any(["PET", "AURA", "NECK"])];
    hero.wear(list.map(of).map((x) => x[0] + "/" + x[1])).then(() => hero.hop(true), () => {});
  });
  buttons.forEach((b) => b.addEventListener("click", () => show(b)));
  // scrolling on turns it
  if (!calm) {
    let was = scrollY;
    addEventListener("scroll", () => {
      if (hero.seen && scrollY < innerHeight * 1.3) hero.face((hero.goal ?? hero.yaw) + (scrollY - was) * 0.22);
      was = scrollY;
    }, { passive: true });
  }
  await show(buttons[0]);
  box.classList.add("ready");
} catch {
  document.querySelector("#hero-box").classList.add("flat");
}

// the worlds: one picture at a time
const worlds = [...document.querySelectorAll("#worlds button")], pics = [...document.querySelectorAll("#world-pics img")];
const frame = document.querySelector("#world-pics");
const tour = document.querySelector("#tour");
let currentWorld = 0, touring = !calm, inView = false, timer;
function scheduleWorld() {
  clearTimeout(timer);
  tour.textContent = touring ? tr("Diashow pausieren", "Pause slideshow") : tr("Diashow starten", "Start slideshow");
  if (touring && inView && !document.hidden)
    timer = setTimeout(() => showWorld((currentWorld + 1) % worlds.length), 5200);
}
new IntersectionObserver(([entry]) => {
  inView = entry.isIntersecting;
  scheduleWorld();
}, { threshold: .35 }).observe(frame);
document.addEventListener("visibilitychange", scheduleWorld);
tour.onclick = () => { touring = !touring; scheduleWorld(); };
worlds.forEach((b,i) => b.onclick = () => { touring = false; showWorld(i); });
function showWorld(i) {
  currentWorld = i;
  scheduleWorld();
  const b = worlds[i];
  const f = frame.getBoundingClientRect(), w = b.getBoundingClientRect();
  frame.style.setProperty("--x", ((w.left + w.width / 2 - f.left) / f.width) * 100 + "%");
  const p = pics[i];
  if (p.dataset.src) { p.src = p.dataset.src; delete p.dataset.src; }
  p.decode().catch(() => {}).then(() => {
    if (i !== currentWorld) return;
    worlds.forEach((x, k) => x.setAttribute("aria-pressed", String(k === i)));
    pics.forEach((x, k) => { x.classList.toggle("was", x.classList.contains("on") && k !== i); x.classList.toggle("on", k === i); });
  });
}

// the shelf of places
const shelf = document.querySelector("#shelf");
for (const [slot, id] of [["SET", "galaxy"], ["WINGS", "phoenix"], ["CAPE", "galaxy"], ["HALO", "sunburst"], ["HAT", "crown"], ["PET", "dragon"], ["AURA", "planets"], ["BACK", "katanas"], ["SHOULDER", "dragon"], ["HANDS", "flamefists"], ["FEET", "hermes"], ["FACE", "oni"], ["NECK", "diamond"]]) {
  const s = cat.slots.find((x) => x[0] === slot), n = cat.items.filter((x) => x[0] === slot).length;
  const a = document.createElement("a");
  a.href = "cosmetics.html#" + slot.toLowerCase();
  a.innerHTML = `<img src="pics/${slot.toLowerCase()}-${id}.webp" alt="" width="464" height="368" loading="lazy"><strong></strong><span></span>`;
  a.querySelector("strong").textContent = tr(s[1], s[2]);
  a.querySelector("span").textContent = tr(`${n} zur Wahl`, `${n} to choose from`);
  shelf.append(a);
}
for (const [id, by] of [["#shelf-back", -1], ["#shelf-on", 1]]) document.querySelector(id).addEventListener("click", () => shelf.scrollBy({ left: by * shelf.clientWidth * 0.8, behavior: "smooth" }));
const edge = () => {
  document.querySelector("#shelf-back").disabled = shelf.scrollLeft < 8;
  document.querySelector("#shelf-on").disabled = shelf.scrollLeft > shelf.scrollWidth - shelf.clientWidth - 8;
};
shelf.addEventListener("scroll", edge, { passive: true });
edge();

// from head to shoe: scrolling dresses the figure, piece by piece
const story = document.querySelector("#story"), lines = [...story.querySelectorAll("li")], LOOK = ["FEET/hermes", "HANDS/flamefists", "SHOULDER/dragon", "WINGS/phoenix", "HAT/crown", "PET/dragon"];
try {
  const fig = new Stage(document.querySelector("#story-figure"), { yaw: -22, high: 2.5, wide: 3.6, mid: 0.36 });
  window.storyStage = fig;
  let at = -1;
  const step = () => {
    const r = story.getBoundingClientRect(), room = r.height - innerHeight, p = Math.max(0, Math.min(1, -r.top / room));
    if (r.top > innerHeight * 1.5 || r.bottom < -innerHeight) return;
    const now = Math.min(LOOK.length - 1, Math.floor(p * LOOK.length * 0.999)), k = p * LOOK.length;
    // wings are seen from behind: there the figure turns around
    fig.face(-22 + 360 * p + (k > 3 && k < 4 ? 0 : 0));
    story.style.setProperty("--p", p);
    if (now === at) return;
    const more = now > at;
    at = now;
    lines.forEach((l, i) => { l.classList.toggle("on", i === now); l.classList.toggle("done", i < now); });
    fig.wear(LOOK.slice(0, now + 1)).then(() => more && fig.hop(), () => {});
  };
  addEventListener("scroll", step, { passive: true });
  step();
} catch {
  story.classList.add("flat");
}

// what you could say to the AI Studio, as if somebody typed it
const said = document.querySelector("#said"), ideas = tr(["Ein Schwert aus Eis, das leuchtet", "Ein Himmel mit zwei Monden", "Ein Umhang wie eine Galaxie", "Ein Fadenkreuz in Pink"], ["A glowing sword made of ice", "A sky with two moons", "A cape like a galaxy", "A pink crosshair"]);
said.textContent = ideas[0];
if (!calm) new IntersectionObserver((e, o) => {
  if (!e[0].isIntersecting) return;
  o.disconnect();
  let n = 0, c = 0, back = false;
  const type = () => {
    const s = ideas[n];
    c += back ? -1 : 1;
    said.textContent = s.slice(0, c) || "\u200b";
    if (!back && c === s.length) { if (n === ideas.length - 1) return said.classList.add("still"); back = true; return setTimeout(type, 1500); }
    if (back && c === 0) { back = false; n++; }
    setTimeout(type, back ? 14 : 38);
  };
  type();
}, { threshold: 0.6 }).observe(said);

// reviews, when there are any
const reviews = await ask("reviews");
if (reviews.list?.length) {
  const row = document.querySelector("#reviews");
  const cards = reviews.list.filter(r => !/premium/i.test(r.text)).slice(0, 12).map(reviewCard);
  row.replaceChildren(...cards, ...[...row.children].slice(cards.length));
}
