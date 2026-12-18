import { tr } from "./site.js";

const drop = document.querySelector("#check"), out = document.querySelector("#result"), real = drop.dataset.sha;
async function check(f) {
  if (!f) return;
  drop.dataset.state = "busy";
  out.textContent = tr("Wird geprüft …", "Checking …");
  const h = [...new Uint8Array(await crypto.subtle.digest("SHA-256", await f.arrayBuffer()))].map((b) => b.toString(16).padStart(2, "0")).join("");
  const ok = h === real;
  drop.dataset.state = ok ? "good" : "bad";
  out.textContent = ok ? tr("Echt. Das ist genau die Datei, die wir veröffentlicht haben.", "Genuine. This is exactly the file we published.") : tr("Das ist nicht unsere aktuelle Datei. Öffne sie nicht und lade OBI hier neu herunter.", "This is not our current file. Do not open it and download OBI from here again.");
}
document.querySelector("#file").addEventListener("change", (e) => check(e.target.files[0]));
drop.addEventListener("dragover", (e) => { e.preventDefault(); drop.dataset.state = "over"; });
drop.addEventListener("dragleave", () => delete drop.dataset.state);
drop.addEventListener("drop", (e) => { e.preventDefault(); check(e.dataTransfer.files[0]); });
