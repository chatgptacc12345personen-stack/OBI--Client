// Update release fields in the checked-in pages. Keep the website design and editorial copy intact.
import fs from "node:fs";

const SITE = new URL("../apps/website/site/", import.meta.url);
/** What visitors get; goes up with every release. */
// The newest published OBI, read from the update manifest (the same one the launcher updates from), so the download
// button always gives the newest version. scripts/publish-update.ps1 rebuilds and uploads the site after a release.
const RELEASES = "https://raw.githubusercontent.com/chatgptacc12345personen-stack/obi-releases/main/";
const latest = await fetch(RELEASES + "latest.json").then((r) => r.json());
const VERSION = latest.version, SETUP = latest.platforms["windows-x86_64"].url;
if (!/^\d+\.\d+\.\d+$/.test(VERSION) || SETUP !== RELEASES + "v" + VERSION + "/OBI-" + VERSION + "-Setup.exe") throw new Error("latest.json looks wrong");
/** SHA-256 of that installer, for the malware page: from the local copy if there is one, else downloaded once. */
const SHA256 = await (async () => {
  const { createHash } = await import("node:crypto");
  const local = [`../target/obi-releases/v${VERSION}/OBI-${VERSION}-Setup.exe`, `../artifacts/update-${VERSION}/OBI-${VERSION}-Setup.exe`].map((f) => new URL(f, import.meta.url)).find((u) => fs.existsSync(u));
  const bytes = local ? fs.readFileSync(local) : await fetch(SETUP).then(async r => {
    if (!r.ok) throw new Error("Cannot fetch release installer");
    return Buffer.from(await r.arrayBuffer());
  });
  return createHash("sha256").update(bytes).digest("hex");
})();
const esc = (s) => s.replace(/&/g, "&amp;").replace(/"/g, "&quot;");
const t = (tag, de, en, attr = "") => `<${tag}${attr ? " " + attr : ""} data-en="${esc(en)}">${de}</${tag.split(" ")[0]}>`;
const news = JSON.parse(fs.readFileSync(new URL("../mods/onyx-cosmetics/src/main/resources/assets/obi/news.json", import.meta.url), "utf8"))
  .filter((n) => n.version.localeCompare(VERSION, undefined, { numeric: true }) <= 0);
const day = (d) => { const [y, m, dd] = d.split("-"); return `${+dd}.${+m}.${y}`; };
const feed = fs.readFileSync(new URL("updates.html", SITE), "utf8");
const current = feed.match(/class="when"><b>([\d.]+)</)?.[1];
if (!current || current.localeCompare(VERSION, "en", { numeric: true }) > 0) throw new Error("Check release version");
const updates = news.filter(n => n.version.localeCompare(current, "en", {numeric: true}) > 0).map((n, i) => `<li class="update${i ? "" : " now"}">
      <div class="when"><b>${n.version}</b><span>${day(n.date)}</span>${i ? "" : t("em", "Aktuell", "Newest")}</div>
      <div>${t("h2", n.title.de, n.title.en)}${t("p", n.text.de, n.text.en)}</div>
    </li>`).join("\n    ");
for (const name of ["index.html", "credits.html", "malware.html", "updates.html"]) {
  const file = new URL(name, SITE);
  const old = fs.readFileSync(file, "utf8");
  let page = old.replace(/data-download href="[^"]+"/g, 'data-download href="' + SETUP + '"')
    .replace(/data-version>[\d.]+</g, "data-version>" + VERSION + "<");
  if (name === "malware.html") page = page.replace(/[a-f0-9]{64}/g, SHA256);
  if (name === "updates.html" && updates) {
    page = page.replace(/(newest version is |aktuell ist Version )[\d]+\.\d+\.\d+/g, "$1" + VERSION)
      .replace('class="update now"', 'class="update"')
      .replace('<em data-en="Newest">Aktuell</em>', "")
      .replace('<ol class="updates">', () => '<ol class="updates">\n    ' + updates);
  }
  if (old !== page) fs.writeFileSync(file, page);
}
