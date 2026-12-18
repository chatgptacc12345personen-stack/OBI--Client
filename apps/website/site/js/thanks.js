import { ask, calm, num, tr } from "./site.js";

const $ = (s) => document.querySelector(s), q = new URLSearchParams(location.search), demo = q.has("beispiel");
const say = (title, text) => { $("#title").textContent = title; $("#text").textContent = text; };
function show(r) {
  say(demo ? tr("So sieht das nach dem Kauf aus.", "This is how it looks after buying.") : tr("Danke! Das ist dein Schlüssel.", "Thank you! This is your key."), demo ? tr("Das ist nur ein Beispiel. Dieser Schlüssel funktioniert nicht.", "This is only an example. This key does not work.") : tr("Schreib ihn dir auf oder mach ein Foto. Gib ihn niemandem, er gilt nur einmal.", "Write it down or take a picture. Give it to nobody, it works only once."));
  $("#key").textContent = r.code;
  $("#got").textContent = r.days ? tr(`OBI Premium für ${r.days} Tage`, `OBI Premium for ${r.days} days`) : num(r.tokens) + " Tokens";
  $("#only-premium").hidden = !r.days;
  $("#done").hidden = false;
  if (!calm) $(".keycard").animate([{ transform: "perspective(900px) rotateX(-70deg) translateY(60px)", opacity: 0 }, { transform: "none", opacity: 1 }], { duration: 900, easing: "cubic-bezier(.2,1.2,.3,1)" });
}
$("#copy").addEventListener("click", async () => {
  try { await navigator.clipboard.writeText($("#key").textContent); $("#copy").textContent = tr("Kopiert", "Copied"); } catch { getSelection().selectAllChildren($("#key")); }
});
async function finish() {
  say(tr("Einen Moment …", "One moment …"), tr("Wir prüfen, ob die Zahlung geklappt hat.", "We are checking whether the payment worked."));
  $("#again").hidden = true;
  const r = await ask("finish", q.has("session") ? { session: q.get("session"), k: q.get("k") } : { order: q.get("token"), k: q.get("k") });
  if (r.code) return show(r);
  say(tr("Das hat noch nicht geklappt.", "That did not work yet."), { pending: tr("Die Zahlung wird noch geprüft. Lass diese Seite offen oder speichere sie als Lesezeichen.", "The payment is still being checked. Keep this page open or bookmark it."), not_paid: tr("Die Zahlung ist nicht bestätigt. Es wurde nichts abgebucht.", "The payment is not confirmed. Nothing was charged."), not_found: tr("Zu dieser Seite gehört kein Kauf.", "There is no purchase for this page.") }[r.error] ?? tr("Der Server antwortet gerade nicht. Speichere diese Seite als Lesezeichen und versuch es gleich noch mal.", "The server does not answer right now. Bookmark this page and try again in a moment."));
  $("#again").hidden = r.error === "not_found";
}
$("#again").addEventListener("click", finish);
if (demo) show({ code: "OBI-XXXX-XXXX-XXXX-XXXX", days: 30, tokens: 0 });
else if ((q.has("token") || q.has("session")) && q.has("k")) finish();
else say(tr("Hier ist nichts.", "There is nothing here."), tr("Auf dieser Seite landest du nach einem Kauf.", "You get to this page after buying something."));
