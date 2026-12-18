// Writes the pages of the website (apps/website/site/*.html) from the frame and the contents below:
//   node scripts/website-pages.mjs
// Text is German; data-en holds the English one.
import fs from "node:fs";

const SITE = new URL("../apps/website/site/", import.meta.url);
/** What visitors get; goes up with every release. */
// The newest published OBI, read from the update manifest (the same one the launcher updates from), so the download
// button always gives the newest version. scripts/publish-update.ps1 rebuilds and uploads the site after a release.
const RELEASES = "https://raw.githubusercontent.com/chatgptacc12345personen-stack/obi-releases/main/";
const latest = await fetch(RELEASES + "latest.json").then((r) => r.json());
const VERSION = latest.version, SETUP = latest.platforms["windows-x86_64"].url;
if (!/^\d+\.\d+\.\d+$/.test(VERSION) || !SETUP.startsWith(RELEASES)) throw new Error("latest.json looks wrong");
/** SHA-256 of that installer, for the malware page: from the local copy if there is one, else downloaded once. */
const SHA256 = await (async () => {
  const { createHash } = await import("node:crypto");
  const local = [`../target/obi-releases/v${VERSION}/OBI-${VERSION}-Setup.exe`, `../artifacts/update-${VERSION}/OBI-${VERSION}-Setup.exe`].map((f) => new URL(f, import.meta.url)).find((u) => fs.existsSync(u));
  const bytes = local ? fs.readFileSync(local) : Buffer.from(await (await fetch(SETUP)).arrayBuffer());
  return createHash("sha256").update(bytes).digest("hex");
})();
/** The invitation to the Discord server; empty as long as there is none. */
const DISCORD = "https://discord.gg/fTryNxRzvh";
/** OBI on social media. */
const SOCIAL = [["Discord", DISCORD], ["TikTok", "https://www.tiktok.com/@obiclient"], ["YouTube", "https://www.youtube.com/@OBIClient"], ["Instagram", "https://www.instagram.com/obiclient"]];
const shop = JSON.parse(fs.readFileSync(new URL("../mods/onyx-cosmetics/src/main/resources/assets/obi/shop.json", import.meta.url), "utf8"));
const count = (c) => Object.values(shop.items).filter((x) => x[0] === c).length;
const ALL = Object.keys(shop.items).length + Object.keys(shop.sets).length, FREE = count("f"), PREMIUM = count("p");
const money = (c) => (c / 100).toFixed(2), eur = (c) => money(c).replace(".", ",") + " €", tok = (n) => String(n).replace(/\B(?=(\d{3})+$)/g, ".");
const esc = (s) => s.replace(/&/g, "&amp;").replace(/"/g, "&quot;");
/** An element in both languages. */
const t = (tag, de, en, attr = "") => `<${tag}${attr ? " " + attr : ""} data-en="${esc(en)}">${de}</${tag.split(" ")[0]}>`;
/** Every download button leads to the two versions first; only there the file is loaded. */
const download = (cls = "button") => t("a", "Für Windows laden", "Download for Windows", `class="${cls}" href="premium.html"`);
const discord = (cls = "") => DISCORD ? `<a class="${cls}" href="${DISCORD}" rel="noopener">Discord</a>` : t("span", "Discord (bald)", "Discord (soon)", `class="${cls} soon"`);

function page(name, { title, en, about, script, body }) {
  const at = (href) => (href === name ? ' aria-current="page"' : "");
  fs.writeFileSync(new URL(name, SITE), `<!doctype html>
<html lang="de">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
<title data-en="${esc(en)}">${title}</title>
<meta name="description" content="${about}">
<meta name="theme-color" content="#08070b">
<meta property="og:title" content="${title}">
<meta property="og:description" content="${about}">
<meta property="og:image" content="img/lobby-amethyst.webp">
<link rel="icon" href="img/logo.svg" type="image/svg+xml">
<link rel="preload" href="fonts/instrument-sans.woff2" as="font" type="font/woff2" crossorigin>
<link rel="stylesheet" href="css/site.css">
<script type="module" src="js/${script}.js"></script>
</head>
<body>
<header class="nav"><div class="wrap">
  <a class="logo" href="index.html" aria-label="OBI Client"><img src="img/logo.svg" alt="" width="26" height="26">OBI</a>
  <nav id="menu">
    <a href="cosmetics.html"${at("cosmetics.html")}>Cosmetics</a>
    <a href="premium.html"${at("premium.html")}>${t("span", "Premium und Tokens", "Premium and tokens")}</a>
    <a href="bewertungen.html"${at("bewertungen.html")}>${t("span", "Bewertungen", "Reviews")}</a>
    <a href="updates.html"${at("updates.html")}>${t("span", "Neu", "New")}</a>
    <a href="malware.html"${at("malware.html")}>Malware?</a>
    ${discord()}
  </nav>
  <div class="tools">
    <button class="lang" type="button">EN</button>
    ${t("a", "Laden", "Download", `class="button little" href="premium.html"`)}
    <button class="menu-button" type="button" aria-label="Menü" data-en-label="Menu" aria-expanded="false" aria-controls="menu"></button>
  </div>
</div></header>
${body}
<footer><div class="wrap">
  ${t("p", "OBI ist kein offizielles Minecraft-Produkt und wurde nicht von Mojang oder Microsoft genehmigt oder mit ihnen verbunden.", "OBI is not an official Minecraft product. It is not approved by or associated with Mojang or Microsoft.")}
  <nav>${t("a", "Malware?", "Malware?", 'href="malware.html"')}${t("a", "Impressum", "Legal notice", 'href="rechtliches.html#impressum"')}${t("a", "Datenschutz", "Privacy", 'href="rechtliches.html#datenschutz"')}</nav>
  <nav class="social">${SOCIAL.map(([n, u]) => `<a href="${u}" rel="noopener" target="_blank">${n}</a>`).join("")}</nav>
</div></footer>
</body>
</html>
`);
}

const news = JSON.parse(fs.readFileSync(new URL("../mods/onyx-cosmetics/src/main/resources/assets/obi/news.json", import.meta.url), "utf8"))
  .filter((n) => n.version.localeCompare(VERSION, undefined, { numeric: true }) <= 0);
const worlds = [["amethyst", "Amethyst"], ["dunes", "Dunes"], ["alpine", "Alpine"], ["golden-hour", "Golden Hour"], ["ocean", "Ocean"], ["obsidian", "Obsidian"]];
const outfits = [["galaxy", "Galaxie", "Galaxy", "#6a3df0"], ["frost", "Eiskönig", "Ice king", "#2f7fd6"], ["dragon", "Drache", "Dragon", "#1f9e58"], ["goldangel", "Goldengel", "Golden angel", "#c78a1f"], ["samurai", "Samurai", "Samurai", "#b3364a"]];

page("index.html", {
  title: "OBI Client für Minecraft", en: "OBI Client for Minecraft", script: "home",
  about: `OBI ist ein Client für Minecraft Java mit ${ALL} Cosmetics, eigener Lobby, Party mit Freunden und Mods für mehr FPS.`,
  body: `<main>
<section class="hero center">
  <div class="wrap">
    <a class="newpill" href="updates.html"><b>${VERSION}</b>${t("span", news[0].title.de, news[0].title.en)}<i aria-hidden="true">›</i></a>
    ${t("h1", `${ALL} Arten, <br>du zu sein.`, `${ALL} ways <br>to be you.`)}
    ${t("p", "OBI ist ein Client für Minecraft Java. Mit Flügeln, Umhängen und ganzen Outfits, einer eigenen Lobby und Mods für mehr FPS.", "OBI is a client for Minecraft Java. With wings, capes and whole outfits, a lobby of your own and mods for more FPS.", 'class="lead"')}
    <div class="row">${download()}${t("a", "Cosmetics ansehen", "See the cosmetics", 'class="button quiet" href="cosmetics.html"')}</div>
    ${t("p", `Kostenlos. Version ${VERSION}, Windows 10 und 11.`, `Free. Version ${VERSION}, Windows 10 and 11.`, 'class="small"')}
  </div>
  <div id="hero-box"><canvas id="hero" tabindex="0" role="img" aria-label="Spielfigur mit Outfit. Zum Drehen ziehen." data-en-label="Player wearing an outfit. Drag to turn."></canvas></div>
  <div class="wrap"><div class="pills" id="outfits-row"><span id="outfits">
    ${outfits.map(([id, de, en, glow], i) => `<button type="button" data-set="${id}" data-glow="${glow}" aria-pressed="${i === 0}" data-en="${en}">${de}</button>`).join("\n    ")}</span>
    ${t("button", "Zufall", "Shuffle", 'id="mix" type="button" aria-pressed="false"')}
  </div></div>
</section>

<section class="center"><div class="wrap">
  ${t("h2", "Eine Lobby, sechs Welten.", "One lobby, six worlds.")}
  ${t("p", "Dein Spieler wartet schon, wenn Minecraft startet. Du suchst dir aus, wo: unter Polarlichtern, in der Wüste oder unter Wasser.", "Your player is waiting when Minecraft starts. You choose where: under northern lights, in the desert or under water.", 'class="lead" style="margin-top:1.2rem"')}
  <div class="world-pics" id="world-pics">
    ${worlds.map(([k, n], i) => `<img ${i ? "data-src" : `class="on" loading="lazy" src`}="img/lobby-${k}.webp" alt="Die OBI-Lobby in der Welt ${n}" width="1920" height="1080">`).join("\n    ")}
  </div>
  <div class="pills" id="worlds">
    ${worlds.map(([, n], i) => `<button type="button" aria-pressed="${i === 0}">${n}</button>`).join("\n    ")}
  </div>
</div></section>

<section id="story" aria-label="Von Kopf bis Schuh"><div class="pin">
  ${t("h2", "Von Kopf bis Schuh.", "From head to shoe.")}
  <canvas id="story-figure" aria-hidden="true"></canvas>
  <ol>
    ${[["Schuhe", "Shoes"], ["Hände", "Hands"], ["Schultern", "Shoulders"], ["Flügel", "Wings"], ["Kopf", "Head"], ["Begleiter", "Pet"]].map(([de, en]) => t("li", de, en)).join("")}
  </ol>
</div></section>

<section class="day">
  <div class="wrap head">
    <div>${t("h2", "Such dir was aus.", "Take your pick.")}
    ${t("p", `${ALL} Cosmetics für 13 Stellen an dir. Alle bewegen sich, alle kannst du hier schon anprobieren.`, `${ALL} cosmetics for 13 places on you. All of them move, and you can try them all on right here.`, 'class="lead"')}</div>
    <div class="arrows"><button id="shelf-back" type="button" aria-label="Zurück" data-en-label="Back">‹</button><button id="shelf-on" type="button" aria-label="Weiter" data-en-label="Next">›</button></div>
  </div>
  <div class="shelf-row" id="shelf"></div>
</section>

<section class="day"><div class="wrap">
  ${t("h2", "Gemacht zum Spielen.", "Made for playing.")}
  <div class="tiles">
    <div class="tile wide party night">
      ${t("h3", "Eine Party für vier", "A party of four")}
      ${t("p", "Deine Freunde fallen zu dir in die Lobby und klatschen ab. Dann öffnet sich deine Einzelspielerwelt für alle, ganz ohne eigenen Server.", "Your friends drop into your lobby with a high five. Then your singleplayer world opens for everyone, no server needed.")}
      <div class="party-row" role="img" aria-label="Vier Spielfiguren mit verschiedenen Outfits">${[1, 2, 3, 4].map((i) => `<img class="drop" style="--i:${i}" src="img/party-${i}.webp" alt="" width="520" height="640" loading="lazy">`).join("")}</div>
    </div>
    <div class="tile">
      ${t("h3", "Mehr FPS mit einem Klick", "More FPS in one click")}
      ${t("p", "Der Launcher holt bekannte Mods von Modrinth, passend zu deiner Version.", "The launcher fetches well known mods from Modrinth that fit your version.")}
      <ul class="mods">
        <li>Sodium ${t("span", "zeichnet die Welt schneller", "draws the world faster")}</li>
        <li>Lithium ${t("span", "beschleunigt die Spiellogik", "speeds up the game logic")}</li>
        <li>FerriteCore ${t("span", "spart Arbeitsspeicher", "saves memory")}</li>
        <li>EntityCulling ${t("span", "lässt weg, was du nicht siehst", "skips what you cannot see")}</li>
      </ul>
    </div>
    <div class="tile">
      ${t("h3", "Sag, was du willst", "Just say what you want")}
      ${t("p", "Das AI Studio baut dir Schwerter, Himmel, Umhänge und Fadenkreuze aus einem Satz.", "The AI Studio builds swords, skies, capes and crosshairs from one sentence.")}
      <div class="ask" id="said"></div>
    </div>
    <div class="tile wide">
      ${t("h3", "Alles auch mitten im Spiel", "All of it while you play")}
      ${t("p", "Garderobe, Himmel, Designs und Mods liegen in einem Menü. Du musst dafür nicht aus der Welt.", "Wardrobe, skies, designs and mods share one menu. You never have to leave your world.")}
      <img class="shot" src="img/menu.webp" alt="Die Garderobe im OBI-Menü" width="1800" height="1050" loading="lazy" style="width:100%">
    </div>
  </div>
</div></section>

<section class="reviews-home"><div class="wrap head">
    <div>${t("h2", "Sag uns, wie du OBI findest.", "Tell us what you think.")}
    ${t("p", "Hier stehen nur Bewertungen von Besuchern. Schreib eine der ersten.", "Only reviews from visitors appear here. Write one of the first.", 'class="lead"')}</div>
    ${t("a", "Bewertung schreiben", "Write a review", 'class="button" href="bewertungen.html#schreiben"')}
  </div>
  <div class="shelf-row" id="reviews">${Array.from({ length: 12 }, () => `<a class="review free tilt" href="bewertungen.html#schreiben">${t("span", "Platz für deine Bewertung", "Room for your review")}</a>`).join("")}</div>
</section>

<section class="center"><div class="wrap narrow">
  ${t("h2", "Komm in den OBI-Discord.", "Join the OBI Discord.")}
  ${t("p", "Updates zuerst sehen, Clips teilen, Fragen stellen und Ideen für OBI einbringen.", "See updates first, share clips, ask questions and bring your ideas for OBI.", 'class="lead"')}
  <div class="row"><a class="button" href="${DISCORD}" rel="noopener" target="_blank">${t("span", "Discord beitreten", "Join Discord")}</a></div>
</div></section>

<section class="center last"><div class="wrap">
  <img class="tilt" src="img/logo.svg" alt="" width="84" height="84">
  ${t("h2", "Probier es aus.", "Give it a try.")}
  <div class="row">${download()}${t("a", "Premium ansehen", "See Premium", 'class="button quiet" href="premium.html"')}</div>
  ${t("p", "Du brauchst Minecraft Java Edition und dein Microsoft-Konto.", "You need Minecraft Java Edition and your Microsoft account.", 'class="small"')}
</div></section>
</main>`,
});

page("cosmetics.html", {
  title: "Cosmetics für OBI", en: "Cosmetics for OBI", script: "shop",
  about: `${ALL} Cosmetics für Minecraft in 3D anprobieren: Flügel, Umhänge, Heiligenscheine, Begleiter und ganze Outfits.`,
  body: `<main class="shop"><div class="wrap">
  <div class="columns">
    <section class="shelf" style="padding:0" aria-label="Cosmetics">
      <h1>Cosmetics</h1>
      ${t("p", "Such dir etwas aus, und deine Figur zieht es an. Kaufen kannst du es im Spiel in der Garderobe.", "Pick something and your figure puts it on. You buy it in the game, in the wardrobe.", 'class="lead"')}
      <div class="filters">
        <div id="slots"></div>
      </div>
      <div class="finder">
        <input id="search" type="search" placeholder="Suchen, zum Beispiel Drache" data-en-hint="Search, for example dragon" aria-label="Suchen" data-en-label="Search" autocomplete="off">
        <div class="pills" id="tiers">
          ${t("button", "Alle", "All", 'type="button" data-tier=""')}
          ${t("button", "Gratis", "Free", 'type="button" data-tier="f"')}
          <button type="button" data-tier="p">Premium</button>
          <button type="button" data-tier="t">Tokens</button>
        </div>
      </div>
      <p class="small" id="count" role="status"></p>
      <div id="grid"></div>
      <div id="end"></div>
    </section>
    <aside class="look late" aria-label="Deine Figur" data-en-label="Your figure">
      <button id="handle" type="button" aria-expanded="false">${t("b", "Deine Figur", "Your figure")}</button>
      <div class="stage">
        <canvas id="figure" tabindex="0" role="img" aria-label="Deine Figur in 3D. Zum Drehen ziehen." data-en-label="Your figure in 3D. Drag to turn."></canvas>
        <label class="own">${t("span", "Dein Skin", "Your skin")}<input id="skin" type="file" accept="image/png"></label>
      </div>
      <div class="details">
        <h2 id="title"></h2>
        <p id="sum"></p>
        <p id="note" role="status"></p>
        <ul id="worn"></ul>
        <div class="row">
          ${t("a", "Holen", "Get it", 'class="button" id="buy" href="kauf.html"')}
          ${t("button", "Teilen", "Share", 'class="button quiet" id="share" type="button"')}
          ${t("button", "Ausziehen", "Take off", 'class="button quiet" id="clear" type="button"')}
        </div>
      </div>
    </aside>
  </div>
</div></main>`,
});

page("premium.html", {
  title: "OBI Premium und Tokens", en: "OBI Premium and tokens", script: "site",
  about: `OBI Premium für ${eur(shop.premiumCents)} mit ${PREMIUM} Cosmetics und dem ganzen AI Studio. Alles andere gibt es einzeln für Tokens.`,
  body: `<main>
<section class="page"><div class="wrap">
  ${t("h1", "Welches OBI willst du?", "Which OBI do you want?")}
  ${t("p", "Du lädst immer denselben Client. Premium schaltest du danach mit einem Schlüssel frei.", "You always download the same client. Premium is unlocked with a key afterwards.", 'class="lead"')}
  <div class="plans">
    <div class="plan tilt rise">
      ${t("h3", "OBI", "OBI")}
      <p class="price">0 €</p>
      ${t("p", "Für immer", "Forever", 'class="small"')}
      <ul>
        ${t("li", `${FREE} Cosmetics`, `${FREE} cosmetics`)}
        ${t("li", "OBI Pass: Tokens durch Spielen verdienen", "OBI Pass: earn tokens by playing")}
        ${t("li", "Lobby mit sechs Welten", "Lobby with six worlds")}
        ${t("li", "Freunde und Party bis vier Spieler", "Friends and parties of up to four")}
        ${t("li", "Mod-Pakete für mehr FPS", "Mod packs for more FPS")}
        ${t("li", "3 KI-Anfragen in zwei Wochen", "3 AI requests every two weeks")}
      </ul>
      ${t("a", "Kostenlos laden", "Download for free", `class="button quiet" data-download href="${SETUP}"`)}
      ${t("p", `Version ${VERSION} für Windows. <a class="link" href="malware.html">Ist das sicher?</a>`, `Version ${VERSION} for Windows. <a class="link" href="malware.html">Is it safe?</a>`, 'class="small" style="margin-top:.9rem"')}
    </div>
    <div class="plan best tilt rise">
      <h3>OBI Premium</h3>
      <p class="price">${eur(shop.premiumCents)}</p>
      ${t("p", "Für 30 Tage, kein Abo", "For 30 days, no subscription", 'class="small"')}
      <ul>
        ${t("li", `${PREMIUM} Cosmetics dazu, solange du Premium hast`, `${PREMIUM} more cosmetics while you have Premium`)}
        ${t("li", "Jeder Regler im AI Studio", "Every control in the AI Studio")}
        ${t("li", "25 KI-Anfragen in zwei Wochen", "25 AI requests every two weeks")}
        ${t("li", "Die KI darf im Web nachschlagen", "The AI may look things up on the web")}
        ${t("li", "Alles aus OBI", "Everything in OBI")}
      </ul>
      ${t("a", "Premium holen", "Get Premium", 'class="button" href="kauf.html?was=premium"')}
      ${t("p", "Du bekommst einen Schlüssel zum Einlösen.", "You get a key to redeem.", 'class="small" style="margin-top:.9rem"')}
    </div>
  </div>
</div></section>

<section style="padding-top:0"><div class="wrap">
  ${t("h2", "Tokens für alles andere.", "Tokens for everything else.")}
  ${t("p", "Ein Cosmetic kostet 100 bis 1.000 Tokens, also etwa 1 bis 9,99 €. Ein ganzes Outfit kostet höchstens 3.000. Gekauftes gehört zu deinem Minecraft-Konto und bleibt.", "A cosmetic costs 100 to 1,000 tokens, so about €1 to €9.99. A whole outfit costs 3,000 at most. What you buy belongs to your Minecraft account and stays.", 'class="lead" style="margin-top:1.2rem"')}
  <div class="packs">
    ${shop.packs.map((p) => { const extra = Math.round((p.tokens / p.cents / (shop.packs[0].tokens / shop.packs[0].cents) - 1) * 100); return `<div class="pack"><strong>${tok(p.tokens)} Tokens${extra ? t("small", `${extra} % mehr fürs Geld`, `${extra} % more for your money`) : ""}</strong><span>${eur(p.cents)}</span>${t("a", "Kaufen", "Buy", `class="button quiet little" href="kauf.html?was=${p.id}"`)}</div>`; }).join("\n    ")}
  </div>
</div></section>

<section style="padding-top:0"><div class="wrap">
  ${t("h2", "Gut zu wissen", "Good to know")}
  <div class="questions">
    <details>${t("summary", "Wie löse ich einen Code ein?", "How do I redeem a code?")}${t("p", "Starte Minecraft mit OBI, klicke in der Lobby auf Markt, verbinde dein Konto und gib den Code ein. Die Tokens sind sofort da.", "Start Minecraft with OBI, open the Market in the lobby, connect your account and enter the code. The tokens arrive right away.")}</details>
    <details>${t("summary", "Kann ich Tokens auch verdienen?", "Can I earn tokens too?")}${t("p", "Ja, mit dem OBI Pass. Spielen und kleine Aufgaben bringen Punkte, und jedes der 30 Level gibt dir Tokens. Alle 30 Tage fängt er neu an.", "Yes, with the OBI Pass. Playing and small tasks bring points, and each of the 30 levels gives you tokens. It starts anew every 30 days.")}</details>
    <details>${t("summary", "Sehen andere meine Cosmetics?", "Do others see my cosmetics?")}${t("p", "Nein. Im Moment siehst nur du sie, in der Lobby, im Inventar und in der Welt.", "No. For now only you see them, in the lobby, in your inventory and in the world.")}</details>
    <details>${t("summary", "Was passiert, wenn mein Premium endet?", "What happens when my Premium ends?")}${t("p", "Die Cosmetics aus Premium sind dann wieder gesperrt. Was du mit Tokens gekauft hast, behältst du.", "The Premium cosmetics are locked again. What you bought with tokens is yours to keep.")}</details>
    <details>${t("summary", "Verschaffen mir Cosmetics einen Vorteil?", "Do cosmetics give me an advantage?")}${t("p", "Nein. Sie sehen nur gut aus.", "No. They only look good.")}</details>
  </div>
</div></section>
</main>`,
});

page("kauf.html", {
  title: "OBI kaufen", en: "Buy OBI", script: "buy", about: "OBI Premium oder Tokens kaufen.",
  body: `<main class="checkout">
  <section class="order">
    ${t("a", "‹ Zurück zum Shop", "‹ Back to the shop", 'class="back" href="premium.html"')}
    <div class="brandline"><img src="img/logo.svg" alt="" width="38" height="38"><strong>OBI CLIENT</strong></div>
    <div class="ticket" id="ticket"><span class="ticon"><img src="img/logo.svg" alt="" width="28" height="28"></span><div><em id="ticket-kind"></em><strong id="ticket-name"></strong><span id="ticket-what"></span></div><b id="ticket-price"></b></div>
    <fieldset class="choices">${t("legend", "Auswahl", "Choose")}
      <label><input type="radio" name="what" value="premium" data-cents="${shop.premiumCents}"><span>OBI Premium</span><b>${eur(shop.premiumCents)}</b></label>
      ${shop.packs.map((p) => `<label><input type="radio" name="what" value="${p.id}" data-cents="${p.cents}" data-tokens="${p.tokens}"><span>${tok(p.tokens)} Tokens</span><b>${eur(p.cents)}</b></label>`).join("\n      ")}
    </fieldset>
    <dl class="sums">${t("dt", "Zwischensumme", "Subtotal")}<dd id="sub"></dd>${t("dt", "Abrechnung", "Billing")}<dd id="billing"></dd></dl>
    <div class="total">${t("strong", "Gesamt", "Total")}<b id="sum"></b></div>
    ${t("p", "Enthalten", "Includes", 'class="inc-title"')}
    <ul class="inc" id="includes"></ul>
    <div class="trust">
      <span><svg viewBox="0 0 24 24"><path d="M12 3l8 3v6c0 5-3.5 8-8 9-4.5-1-8-4-8-9V6z"/></svg>${t("span", "Sichere Zahlung", "Secure payment")}</span>
      <span><svg viewBox="0 0 24 24"><path d="M13 2L4 14h7l-1 8 9-12h-7z"/></svg>${t("span", "Schlüssel sofort", "Instant key")}</span>
      <span><svg viewBox="0 0 24 24"><rect x="3" y="6" width="18" height="13" rx="2"/><path d="M3 10h18"/></svg>${t("span", "Verschlüsselt", "Encrypted")}</span>
    </div>
  </section>
  <section class="paying">
    <div class="paybox">
      <h1><svg viewBox="0 0 24 24"><rect x="5" y="11" width="14" height="10" rx="2"/><path d="M8 11V8a4 4 0 0 1 8 0v3"/></svg>${t("span", "Sichere Zahlung", "Secure payment")}</h1>
      ${t("p", "Du bezahlst bei PayPal. OBI sieht keine Konto- oder Kartendaten.", "You pay at PayPal. OBI never sees account or card details.", 'class="muted"')}
      <div class="methods">
        <label><input type="radio" name="method" value="paypal" checked><span class="pp">P</span>PayPal</label>
        <label><input type="radio" name="method" value="card"><svg viewBox="0 0 24 24"><rect x="3" y="6" width="18" height="13" rx="2"/><path d="M3 10h18"/></svg>${t("span", "Karte", "Card")}</label>
      </div>
      <p class="method-note" id="method-note"></p>
      <label class="agree"><input id="agree" type="checkbox">${t("span", "Ich will den Schlüssel sofort bekommen und weiß, dass ich den Kauf danach nicht mehr widerrufen kann. Ich bin volljährig, oder meine Eltern sind einverstanden.", "I want the key right away and know that I can no longer withdraw from the purchase after that. I am of age, or my parents agree.")}</label>
      <button class="paynow" id="go" type="button" disabled>${t("span", "Zahlungspflichtig bestellen", "Order and pay")}</button>
      <p class="small" id="note" role="status"></p>
      <div id="stripe-here" hidden></div>
      <div class="secure"><svg viewBox="0 0 24 24"><path d="M12 3l8 3v6c0 5-3.5 8-8 9-4.5-1-8-4-8-9V6z"/></svg><div>${t("strong", "So geht es weiter", "What happens next")}${t("span", "Nach dem Bezahlen siehst du sofort deinen Schlüssel und löst ihn im Spiel im Markt ein.", "Right after paying you see your key and redeem it in the game, in the market.")} ${t("a", "Anleitung", "How it works", 'href="danke.html?beispiel"')}</div></div>
      <nav class="legal">${t("a", "Rechtliches", "Legal", 'href="rechtliches.html"')}<span>·</span>${t("a", "Datenschutz", "Privacy", 'href="rechtliches.html#datenschutz"')}</nav>
    </div>
  </section>
</main>`,
});

page("danke.html", {
  title: "Dein Schlüssel", en: "Your key", script: "thanks", about: "Dein OBI-Schlüssel und wie du ihn einlöst.",
  body: `<main><section class="page"><div class="wrap">
  <h1 id="title" class="in" style="font-size:clamp(2.2rem,5vw,4rem)">…</h1>
  <p class="lead" id="text" role="status"></p>
  ${t("button", "Noch mal versuchen", "Try again", 'class="button" id="again" type="button" hidden style="margin-top:1.5rem"')}
  <div id="done" hidden>
    <div class="keycard"><span id="got"></span><code id="key"></code>${t("button", "Schlüssel kopieren", "Copy key", 'class="button quiet" id="copy" type="button"')}</div>
    ${t("h2", "So löst du ihn ein", "How to redeem it")}
    <ol class="steps">
      <li class="rise">${t("h3", "Minecraft mit OBI starten", "Start Minecraft with OBI")}${t("p", "Öffne den OBI-Launcher, melde dich mit deinem Microsoft-Konto an und klicke auf Spielen.", "Open the OBI launcher, sign in with your Microsoft account and click play.")}</li>
      <li class="rise">${t("h3", "Den Markt öffnen", "Open the market")}${t("p", "Klicke in der Lobby links auf Markt und dann auf „Konto verbinden“.", "In the lobby, click Market on the left, then “Connect account”.")}</li>
      <li class="rise">${t("h3", "Schlüssel einfügen", "Paste the key")}${t("p", "Füge ihn unten bei „Code einlösen“ mit Strg + V ein und klicke auf „Einlösen“. Fertig.", "Paste it at “Redeem a code” with Ctrl + V and click “Redeem”. Done.")}</li>
      <li class="rise" id="only-premium" hidden>${t("h3", "Premium im AI Studio", "Premium in the AI Studio")}${t("p", "Klicke im Launcher unten links auf deinen Tarif und gib denselben Schlüssel dort noch einmal ein.", "In the launcher, click your plan at the bottom left and enter the same key there again.")}</li>
    </ol>
  </div>
</div></section></main>`,
});

page("bewertungen.html", {
  title: "Bewertungen zu OBI", en: "OBI reviews", script: "reviews", about: "Was Spieler über den OBI Client sagen.",
  body: `<main>
<section class="page"><div class="wrap">
  ${t("h1", "Was sagst du zu OBI?", "What do you say about OBI?")}
  <p class="lead" id="average" hidden></p>
  <div class="reviews" id="list">${Array.from({ length: 12 }, () => `<a class="review free tilt" href="#schreiben">${t("span", "Platz für deine Bewertung", "Room for your review")}</a>`).join("")}</div>
</div></section>
<section class="day" id="schreiben"><div class="wrap narrow">
  ${t("h2", "Schreib deine Bewertung", "Write your review")}
  <form id="form">
    <fieldset class="pick"><legend class="hide">${t("span", "Sterne", "Stars")}</legend>${[5, 4, 3, 2, 1].map((i) => `<input type="radio" name="stars" id="s${i}" value="${i}"><label for="s${i}" aria-label="${i} von 5">★</label>`).join("")}</fieldset>
    <label>${t("span", "Dein Name", "Your name")}<input name="name" required minlength="2" maxlength="24" autocomplete="nickname"></label>
    <label>${t("span", "Deine Bewertung", "Your review")}<textarea name="text" id="text" required minlength="10" maxlength="400" rows="4"></textarea><small id="left">0 / 400</small></label>
    <input class="hide" name="web" tabindex="-1" autocomplete="off" aria-hidden="true">
    <button class="button" id="send" type="submit">${t("span", "Abschicken", "Send")}</button>
    <p id="note" role="status"></p>
    ${t("p", "Deine Bewertung steht sofort für alle sichtbar hier. Wir nehmen nur Spam und Beleidigungen raus, keine Bewertung, nur weil sie schlecht ist. Ob jemand OBI wirklich benutzt, prüfen wir nicht. Nimm einen Spitznamen, nicht deinen echten Namen.", "Your review shows up here for everybody right away. We only take down spam and insults, never a review because it is bad. We do not check whether somebody really uses OBI. Take a nickname, not your real name.", 'class="small"')}
  </form>
</div></section>
</main>`,
});

const day = (d) => { const [y, m, dd] = d.split("-"); return `${+dd}.${+m}.${y}`; };
page("updates.html", {
  title: "Neu in OBI", en: "What is new in OBI", script: "updates", about: "Alle Updates des OBI Clients: was neu ist und wann es kam.",
  body: `<main><section class="page"><div class="wrap">
  ${t("h1", "Neu in OBI.", "What is new.")}
  ${t("p", `Jedes Update kommt von selbst: OBI holt es beim nächsten Start. Gerade aktuell ist Version ${VERSION}.`, `Every update comes by itself: OBI fetches it on the next start. The newest version is ${VERSION}.`, 'class="lead"')}
  <ol class="updates">
    ${news.map((n, i) => `<li class="update${i ? "" : " now"}">
      <div class="when"><b>${n.version}</b><span>${day(n.date)}</span>${i ? "" : t("em", "Aktuell", "Newest")}</div>
      <div>${t("h2", n.title.de, n.title.en)}${t("p", n.text.de, n.text.en)}</div>
    </li>`).join("\n    ")}
  </ol>
  <div class="row" style="margin-top:3rem">${download()}</div>
</div></section></main>`,
});

page("malware.html", {
  title: "Ist OBI Malware?", en: "Is OBI malware?", script: "safe", about: "Warum Windows bei OBI warnt und wie du selbst prüfst, dass die Datei echt ist.",
  body: `<main>
<section class="page"><div class="wrap">
  ${t("h1", "Malware? Nein.", "Malware? No.")}
  ${t("p", "Und du musst uns das nicht glauben. Hier prüfst du es selbst.", "And you do not have to take our word for it. Check it yourself here.", 'class="lead"')}
  <label class="check" id="check" data-sha="${SHA256}">
    <input id="file" type="file" accept=".exe">
    ${t("strong", "Zieh deine OBI-Datei hier rein", "Drop your OBI file here")}
    <span id="result" role="status">${t("span", "Wir vergleichen sie mit der echten. Sie wird nicht hochgeladen.", "We compare it with the real one. It is not uploaded.")}</span>
  </label>
  <div class="row">${t("a", "Bei VirusTotal nachsehen", "Look it up on VirusTotal", `class="button quiet" rel="noopener" target="_blank" href="https://www.virustotal.com/gui/file/${SHA256}"`)}</div>
</div></section>
<section class="day"><div class="wrap">
  ${t("h2", "Warum Windows warnt", "Why Windows warns you")}
  ${t("p", "Windows zeigt bei neuen Programmen ohne gekauftes Zertifikat ein blaues Fenster. So ein Zertifikat kostet jedes Jahr Geld, und wir haben noch keins. Das Fenster heißt „unbekannt“, nicht „gefährlich“.", "Windows shows a blue window for new programs without a paid certificate. Such a certificate costs money every year and we do not have one yet. The window means “unknown”, not “dangerous”.", 'class="lead" style="margin-top:1.2rem"')}
  <div class="tiles">
    ${[["Dein Passwort sehen wir nie", "We never see your password", "Du meldest dich auf der echten Seite von Microsoft in deinem eigenen Browser an.", "You sign in on Microsoft's real page in your own browser."],
      ["Nur geprüfte Dateien", "Only checked files", "Minecraft kommt direkt von Mojang, Mods kommen von Modrinth. OBI vergleicht bei jeder Datei die Prüfsumme.", "Minecraft comes straight from Mojang, mods come from Modrinth. OBI compares the checksum of every file."],
      ["Keine Spione", "No spies", "OBI zählt nicht mit, was du machst. Freunde, Party und Shop brauchen unseren Server, und der bekommt nur deinen Minecraft-Namen und was dafür nötig ist. Für den OBI Pass sind das deine Spielminuten.", "OBI does not record what you do. Friends, party and shop need our server, and it only gets your Minecraft name and what they need. For the OBI Pass that is your minutes of play."],
      ["Sichere Updates", "Safe updates", "Jedes Update ist mit unserem Schlüssel unterschrieben. Stimmt die Unterschrift nicht, installiert OBI es nicht.", "Every update is signed with our key. If the signature is wrong, OBI does not install it."]].map(([a, b, c, d]) => `<div class="tile tilt rise">${t("h3", a, b)}${t("p", c, d)}</div>`).join("\n    ")}
  </div>
  ${t("p", "Die fertigen Downloads liegen öffentlich <a class='link' href='https://github.com/chatgptacc12345personen-stack/obi-releases'>auf GitHub</a>. Der Programmcode selbst ist noch nicht öffentlich.", "The finished downloads are public <a class='link' href='https://github.com/chatgptacc12345personen-stack/obi-releases'>on GitHub</a>. The source code itself is not public yet.", 'style="margin-top:2.5rem"')}
</div></section>
</main>`,
});

page("rechtliches.html", {
  title: "Rechtliches", en: "Legal", script: "site", about: "Impressum und Datenschutz des OBI Client.",
  body: `<main><section class="page legal"><div class="wrap">
  ${t("h1", "Rechtliches", "Legal")}
  ${t("h2", "Impressum", "Legal notice", 'id="impressum"')}
  ${t("p", "Die Angaben zum Betreiber folgen hier in Kürze. Verkauft wird auf dieser Seite noch nichts.", "The operator's details will follow here shortly. Nothing is sold on this site yet.")}
  ${t("h2", "Datenschutz", "Privacy", 'id="datenschutz"')}
  ${t("p", "Diese Seite setzt keine Cookies und zählt keine Besucher. Nur wie oft am Tag jemand auf Herunterladen klickt, zählen wir, ohne zu speichern, wer es war. Schriften, Bilder und 3D-Modelle kommen von derselben Adresse wie die Seite.", "This site sets no cookies and counts no visitors. We only count how often a day somebody clicks download, without storing who it was. Fonts, pictures and 3D models come from the same address as the site.")}
  ${t("p", "Deine Sprache merkt sich nur dein Browser. Ein Skin, den du hier anprobierst, verlässt deinen Computer nicht.", "Your language is remembered by your browser only. A skin you try on here never leaves your computer.")}
  ${t("p", "Eine Bewertung, die du abschickst, speichern wir mit dem Namen, den du angibst. Bei einem Kauf bekommt der Zahlungsdienst (Stripe oder PayPal) deine Zahlungsdaten, wir speichern nur die Bestellnummer, was du gekauft hast und den Schlüssel. Unser Server läuft bei Cloudflare.", "A review you send is stored with the name you give. When you buy something, the payment service (Stripe or PayPal) gets your payment details; we only store the order number, what you bought and the key. Our server runs at Cloudflare.")}
  ${t("p", "Wenn du im Launcher die KI benutzt, geht dein Text an die KI von OpenAI, und ein Bild nur dann, wenn du selbst eins anhängst; es geht dann bei jedem Wunsch mit, bis du es entfernst oder OBI schließt. Wir speichern weder den Text noch das Bild.", "When you use the AI in the launcher, your text goes to OpenAI's AI, and a picture only when you attach one yourself; it then goes along with every wish until you remove it or close OBI. We store neither the text nor the picture.")}
  ${t("p", "Damit andere OBI-Spieler deine Cosmetics sehen, merkt sich unser Server deine Minecraft-ID, deinen Minecraft-Namen und was du trägst. Das Spiel fragt dabei auch nach den Spielern in deiner Nähe, diese Liste speichern wir nicht.", "So that other OBI players can see your cosmetics, our server remembers your Minecraft id, your Minecraft name and what you wear. The game also asks about the players near you; we do not store that list.")}
  ${t("p", "Beim Herunterladen des Launchers wirst du mit GitHub verbunden.", "Downloading the launcher connects you to GitHub.")}
</div></section></main>`,
});
console.log("pages written", { ALL, FREE, PREMIUM });
