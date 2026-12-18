// What every page needs: the language and the menu on small screens.
const saved = () => { try { return localStorage.getItem("obi-lang"); } catch { return null; } };
export const lang = (saved() ?? (navigator.language || "de")).startsWith("de") ? "de" : "en";
export const tr = (de, en) => (lang === "de" ? de : en);
export const euro = (cents) => new Intl.NumberFormat(lang === "de" ? "de-DE" : "en-IE", { style: "currency", currency: "EUR" }).format(cents / 100);
export const num = (n) => new Intl.NumberFormat(lang === "de" ? "de-DE" : "en-IE").format(n);

document.documentElement.lang = lang;
if (lang === "en") {
  for (const e of document.querySelectorAll("[data-en]")) e.innerHTML = e.dataset.en;
  for (const e of document.querySelectorAll("[data-en-label]")) e.setAttribute("aria-label", e.dataset.enLabel);
  for (const e of document.querySelectorAll("[data-en-hint]")) e.placeholder = e.dataset.enHint;
  const title = document.querySelector("title[data-en]");
  if (title) document.title = title.dataset.en;
}
for (const b of document.querySelectorAll(".lang")) {
  b.textContent = lang === "de" ? "EN" : "DE";
  b.setAttribute("aria-label", lang === "de" ? "Switch to English" : "Auf Deutsch umstellen");
  b.addEventListener("click", () => {
    try { localStorage.setItem("obi-lang", lang === "de" ? "en" : "de"); } catch { /* then it stays as the browser says */ }
    location.reload();
  });
}
const nav = document.querySelector(".nav"), menu = document.querySelector(".menu-button");
menu?.addEventListener("click", () => menu.setAttribute("aria-expanded", String(nav.classList.toggle("open"))));
addEventListener("keydown", (e) => e.key === "Escape" && nav?.classList.contains("open") && menu.click());

// ---------------------------------------------------------------- the shop server
export const API = (() => { try { return sessionStorage.getItem("obi-api"); } catch { return null; } })() ?? "https://obi-social.obiclient.workers.dev/shop/public/";
/** null when the server says no or does not answer; {error} tells why. */
export async function ask(path, body) {
  try {
    const r = await fetch(API + path, body ? { method: "POST", headers: { "content-type": "application/json" }, body: JSON.stringify(body) } : undefined);
    return await r.json();
  } catch {
    return { error: "offline" };
  }
}

// ---------------------------------------------------------------- motion
export const calm = matchMedia("(prefers-reduced-motion: reduce)").matches;
const root = document.documentElement;
// big headlines come word by word
for (const h of document.querySelectorAll("h1, h2.say")) {
  if (calm) break;
  let i = 0;
  const cut = (node) => {
    for (const n of [...node.childNodes]) {
      if (n.nodeType === 1) { if (n.tagName !== "BR") cut(n); continue; }
      if (n.nodeType !== 3) continue;
      n.replaceWith(...n.data.split(/(\s+)/).filter(Boolean).map((w) => {
        if (/^\s+$/.test(w)) return document.createTextNode(" ");
        const s = document.createElement("span"), in_ = document.createElement("span");
        s.className = "word";
        in_.style.setProperty("--i", i++);
        in_.textContent = w;
        s.append(in_);
        return s;
      }));
    }
  };
  cut(h);
}
// things come in when they are seen. What is hidden until then is only hidden with this script.
root.classList.add("moves");
const seen = new IntersectionObserver((es) => { for (const e of es) if (e.isIntersecting) { e.target.classList.add("in"); seen.unobserve(e.target); } }, { rootMargin: "0px 0px -12% 0px" });
export const watch = (el) => seen.observe(el);
document.querySelectorAll("h1, h2, .rise, .drop").forEach(watch);
// tiles lean towards the pointer
if (!calm && matchMedia("(hover: hover)").matches) {
  let on = null;
  addEventListener("pointermove", (e) => {
    const t = e.target.closest?.(".tilt");
    if (on && on !== t) { on.style.removeProperty("--rx"); on.style.removeProperty("--ry"); }
    on = t;
    if (!t) return;
    const r = t.getBoundingClientRect(), x = (e.clientX - r.left) / r.width, y = (e.clientY - r.top) / r.height, k = Math.min(1, 320 / r.width);
    t.style.setProperty("--rx", ((0.5 - y) * 12 * k).toFixed(2) + "deg");
    t.style.setProperty("--ry", ((x - 0.5) * 14 * k).toFixed(2) + "deg");
    t.style.setProperty("--mx", (x * 100).toFixed(1) + "%");
    t.style.setProperty("--my", (y * 100).toFixed(1) + "%");
  }, { passive: true });
  document.addEventListener("pointerleave", () => { on?.style.removeProperty("--rx"); on?.style.removeProperty("--ry"); });
}
/** Five stars as text, for eyes and for screen readers. */
export function starsOf(n) {
  const s = document.createElement("span");
  s.className = "stars";
  s.setAttribute("role", "img");
  s.setAttribute("aria-label", tr(`${n} von 5 Sternen`, `${n} of 5 stars`));
  s.style.setProperty("--n", n);
  return s;
}
export function reviewCard(r) {
  const a = document.createElement("article"), p = document.createElement("p"), b = document.createElement("strong");
  a.className = "review tilt";
  p.textContent = r.text;
  b.textContent = r.name;
  const d = document.createElement("time");
  d.textContent = new Date(r.at).toLocaleDateString(lang === "de" ? "de-DE" : "en-IE", { month: "long", year: "numeric" });
  a.append(starsOf(r.stars), p, b, d);
  return a;
}

// one more download today (the server only keeps the number per day); the download itself never waits for it
document.querySelector("[data-download]")?.addEventListener("click", () => {
  try { navigator.sendBeacon(API.replace("/shop/public/", "/api/get")); } catch { /* not counted */ }
});