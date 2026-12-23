import { ask, reviewCard, starsOf, tr, watch } from "./site.js";

const $ = (s) => document.querySelector(s), list = $("#list"), note = $("#note");
const empty = [...list.children];
async function load() {
  const r = await ask("reviews");
  if (r.error) {
    note.textContent = tr("Bewertungen konnten nicht geladen werden.", "Could not load reviews.");
    return;
  }
  if (!r.list?.length) return;
  list.replaceChildren(...r.list.map(reviewCard), ...empty);
  list.querySelectorAll(".review").forEach((c) => { c.classList.add("rise"); watch(c); });
  const avg = $("#average");
  avg.hidden = false;
  avg.replaceChildren(starsOf(Math.round(r.stars * 10) / 10), document.createTextNode(tr(`${r.stars.toFixed(1).replace(".", ",")} aus ${r.n} ${r.n === 1 ? "Bewertung" : "Bewertungen"}`, `${r.stars.toFixed(1)} from ${r.n} ${r.n === 1 ? "review" : "reviews"}`)));
}
load();
const left = $("#left"), text = $("#text");
text.addEventListener("input", () => (left.textContent = text.value.length + " / 400"));
$("#form").addEventListener("submit", async (e) => {
  e.preventDefault();
  const f = new FormData(e.target), stars = Number(f.get("stars"));
  if (!stars) return (note.textContent = tr("Wähl zuerst die Sterne aus.", "Choose the stars first."));
  $("#send").disabled = true;
  const a = await ask("review", { name: f.get("name"), text: f.get("text"), stars, web: f.get("web") });
  $("#send").disabled = false;
  if (a.done) { e.target.reset(); left.textContent = "0 / 400"; await load(); }
  note.textContent = a.done ? tr("Danke! Deine Bewertung steht jetzt für alle sichtbar oben.", "Thank you! Your review is now up there for everybody to see.") : { rate_limited: tr("Du hast heute schon welche geschrieben. Morgen geht es wieder.", "You already wrote some today. Try again tomorrow."), bad_request: tr("Der Name braucht mindestens 2 und der Text mindestens 10 Zeichen.", "The name needs at least 2 and the text at least 10 letters.") }[a.error] ?? tr("Das ließ sich nicht abschicken. Versuch es später noch mal.", "That could not be sent. Try again later.");
});
