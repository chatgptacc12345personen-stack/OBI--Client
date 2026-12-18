import { ask, euro, num, tr } from "./site.js";

const $ = (q) => document.querySelector(q), q = new URLSearchParams(location.search), note = $("#note"), go = $("#go"), agree = $("#agree");
const box = document.querySelector(`input[name=what][value="${CSS.escape(q.get("was") ?? "")}"]`) ?? document.querySelector("input[name=what]");
box.checked = true;
const INC = {
  premium: () => [tr("Alle Premium-Cosmetics", "All Premium cosmetics"), tr("Item-Designs für Kristall, Totem und mehr", "Item designs for crystal, totem and more"), tr("Alle Regler im Design-Studio", "Every control in the design studio"), tr("25 KI-Anfragen in zwei Wochen", "25 AI requests every two weeks")],
  tokens: () => [tr("Über 800 Cosmetics in der Garderobe", "Over 800 cosmetics in the wardrobe"), tr("Gekauftes gehört dir für immer", "What you buy is yours forever"), tr("Tokens verfallen nicht", "Tokens never expire")],
};
function chosen() {
  const i = document.querySelector("input[name=what]:checked"), prem = i.value === "premium", price = euro(+i.dataset.cents);
  $("#sum").textContent = $("#sub").textContent = $("#ticket-price").textContent = price;
  $("#ticket-kind").textContent = prem ? "Premium" : "Tokens";
  $("#ticket-name").textContent = prem ? "OBI Premium" : num(+i.dataset.tokens) + " Tokens";
  $("#ticket-what").textContent = prem ? tr("30 Tage voller Zugang, endet von selbst, kein Abo", "30 days of full access, ends by itself, no subscription") : tr("Für deine Garderobe, sie bleiben für immer", "For your wardrobe, yours forever");
  $("#billing").textContent = prem ? tr("Einmalig, 30 Tage", "Once, 30 days") : tr("Einmalig", "Once");
  $("#includes").replaceChildren(...INC[prem ? "premium" : "tokens"]().map((s) => Object.assign(document.createElement("li"), { textContent: s })));
  history.replaceState(null, "", "?was=" + i.value);
}
function method() {
  const card = document.querySelector("input[name=method]:checked").value === "card";
  $("#method-note").textContent = card ? tr("Bei PayPal wählst du „Mit Debit- oder Kreditkarte zahlen“. Ein PayPal-Konto brauchst du dafür nicht.", "At PayPal, choose “Pay with Debit or Credit Card”. You do not need a PayPal account.") : tr("Du wirst zu PayPal gebracht und kommst danach hierher zurück.", "You are taken to PayPal and then come back here.");
}
document.querySelectorAll("input[name=what]").forEach((i) => i.addEventListener("change", chosen));
document.querySelectorAll("input[name=method]").forEach((i) => i.addEventListener("change", method));
if (q.has("abbruch")) note.textContent = tr("Du hast abgebrochen. Es wurde nichts abgebucht.", "You cancelled. Nothing was charged.");
chosen();
method();
let open = false, via = "paypal", pk = "";
const ready = () => (go.disabled = !open || !agree.checked);
agree.addEventListener("change", ready);
const info = await ask("info");
open = info.pay === true;
if (info.via === "stripe") {
  via = "stripe";
  pk = /^pk_(test|live)_[A-Za-z0-9]{20,}$/.test(info.pk ?? "") ? info.pk : "";
  document.querySelector(".methods").hidden = true;
  document.querySelector(".paybox .muted").textContent = tr("Du bezahlst sicher bei Stripe mit Karte, PayPal, Apple Pay oder Google Pay. OBI sieht keine Konto- oder Kartendaten.", "You pay securely at Stripe with card, PayPal, Apple Pay or Google Pay. OBI never sees account or card details.");
  $("#method-note").textContent = pk ? tr("Die Zahlung erscheint gleich hier auf der Seite.", "The payment appears right here on this page.") : tr("Du wirst zur sicheren Stripe-Kasse gebracht und kommst danach hierher zurück.", "You are taken to the secure Stripe checkout and then come back here.");
}
if (!open) note.textContent = info.error === "offline" ? tr("Der Shop-Server antwortet gerade nicht.", "The shop server does not answer right now.") : tr("Bezahlen geht noch nicht. Es startet bald.", "Paying is not open yet. It starts soon.");
ready();
/** Stripe right here on the page, like a shop of our own. */
async function embedded(what) {
  note.textContent = tr("Die sichere Zahlung wird geladen …", "Loading the secure payment …");
  await new Promise((ok, bad) => { const s = Object.assign(document.createElement("script"), { src: "https://js.stripe.com/v3/", onload: ok, onerror: bad }); document.head.append(s); });
  const r = await ask("order", { what, agree: true, embed: true });
  if (!r.secret) throw new Error("no session");
  const checkout = await window.Stripe(pk).initEmbeddedCheckout({ fetchClientSecret: async () => r.secret });
  document.querySelectorAll(".paybox > :not(h1):not(#stripe-here):not(.legal)").forEach((e) => (e.hidden = true));
  document.querySelectorAll("input[name=what]").forEach((i) => (i.disabled = true));
  $("#stripe-here").hidden = false;
  checkout.mount("#stripe-here");
  note.textContent = "";
}
go.addEventListener("click", async () => {
  go.disabled = true;
  if (via === "stripe" && pk) {
    try { return await embedded(document.querySelector("input[name=what]:checked").value); }
    catch { note.textContent = tr("Die Zahlung konnte nicht geladen werden. Es wurde nichts abgebucht.", "The payment could not be loaded. Nothing was charged."); ready(); return; }
  }
  note.textContent = via === "stripe" ? tr("Du wirst zur Kasse gebracht …", "Taking you to checkout …") : tr("Du wirst zu PayPal gebracht …", "Taking you to PayPal …");
  const r = await ask("order", { what: document.querySelector("input[name=what]:checked").value, agree: agree.checked });
  if (r.url && (/^https:\/\/([a-z0-9-]+\.)*paypal\.com\//.test(r.url) || r.url.startsWith("https://checkout.stripe.com/"))) location.href = r.url;
  else { note.textContent = tr("Die Kasse antwortet gerade nicht. Es wurde nichts abgebucht.", "The checkout does not answer right now. Nothing was charged."); ready(); }
});
