// Turns raw backend/network errors into a short explanation plus what to do next.
// Unknown errors are passed through unchanged so no detail is lost.
type Lang = "de" | "en";
type Rule = [RegExp, string, string];

const rules: Rule[] = [
  [/Mods require a (mod loader|Fabric) profile/i,
    "Mods brauchen einen Modloader. Stelle das Profil auf Fabric, Quilt, NeoForge oder Forge um.",
    "Mods need a mod loader. Switch the profile to Fabric, Quilt, NeoForge or Forge."],
  [/not hosted on Modrinth|Unsupported modpack format|Modpack has no/i,
    "Dieses Modpack lässt sich nicht sicher installieren: Es enthält Dateien außerhalb von Modrinth oder ein unbekanntes Format.",
    "This modpack cannot be installed safely: it contains files outside Modrinth or an unknown format."],
  [/Shaders require Iris/i,
    "Shader brauchen Iris, und das gibt es nur für Fabric, Quilt und NeoForge. Wähle ein passendes Profil.",
    "Shaders need Iris, which only exists for Fabric, Quilt and NeoForge. Choose a matching profile."],
  [/No (Fabric|Quilt|NeoForge|Forge|minecraft|iris) build for Minecraft/i,
    "Dafür gibt es keine passende Version für diese Minecraft-Version und diesen Modloader. Wähle etwas anderes oder eine andere Version.",
    "There is no build of this for this Minecraft version and mod loader. Choose something else or another version."],
  [/installer (failed|has no valid checksum)|Loader library missing|Loader parent version mismatch/i,
    "Die Installation des Modloaders ist fehlgeschlagen. Versuche es erneut; Details stehen im Ordner „installers“ des OBI-Datenordners.",
    "Installing the mod loader failed. Try again; details are in the “installers” folder of the OBI data folder."],
  [/Not a mod \(|Not a Fabric mod|Not a \.jar archive|Not a valid \.jar|Only \.jar files/i,
    "Diese Datei ist kein Mod. Angenommen werden .jar-Dateien für Fabric, Quilt, NeoForge oder Forge.",
    "This file is not a mod. Accepted are .jar files for Fabric, Quilt, NeoForge or Forge."],
  [/Modrinth: too many requests/i,
    "Modrinth bremst gerade zu viele Anfragen. Warte eine Minute und versuche es erneut.",
    "Modrinth is rate-limiting requests. Wait a minute and try again."],
  [/Modrinth: HTTP 5\d\d/i,
    "Modrinth ist gerade nicht erreichbar. Versuche es später erneut.",
    "Modrinth is unavailable right now. Try again later."],
  [/Mods require the desktop application/i,
    "Mods gehen nur in der Desktop-App.",
    "Mods require the desktop app."],
  [/Sign in with a Minecraft Java account first|Verified Minecraft session required/i,
    "Melde dich zuerst mit deinem Microsoft-Konto an, dann kannst du Minecraft starten.",
    "Sign in with your Microsoft account first, then you can launch Minecraft."],
  [/Invalid app registration/i,
    "Microsoft-Anmeldung und Xbox haben geklappt, aber Mojang hat die OBI-App noch nicht für die Minecraft-API freigeschaltet. Der Entwickler muss die App-ID über das offizielle Formular aka.ms/mce-reviewappid zur Prüfung einreichen. Bis zur Freigabe ist kein Login möglich.",
    "Microsoft and Xbox sign-in worked, but Mojang has not yet approved the OBI app for the Minecraft API. The developer must submit the app ID through the official form aka.ms/mce-reviewappid. Sign-in is impossible until approval."],
  [/XErr 2148916233/i,
    "Dieses Microsoft-Konto hat noch kein Xbox-Profil. Melde dich einmal auf xbox.com an, um es anzulegen, und versuche es dann erneut.",
    "This Microsoft account has no Xbox profile yet. Sign in once at xbox.com to create one, then try again."],
  [/XErr 2148916238/i,
    "Kinderkonten müssen von einem Erwachsenen zu einer Microsoft-Familie hinzugefügt werden.",
    "Child accounts must be added to a Microsoft family by an adult."],
  [/ownership could not be verified/i,
    "Dieses Konto besitzt Minecraft: Java Edition nicht. Melde dich mit dem Konto an, mit dem Minecraft gekauft wurde.",
    "This account does not own Minecraft: Java Edition. Sign in with the account that bought Minecraft."],
  [/Minecraft Services: HTTP 403|Access denied\. Check app approval/i,
    "Minecraft hat die Anmeldung abgelehnt. Entweder ist die OBI-App bei Mojang noch nicht für die Minecraft-API freigeschaltet, oder dieses Konto besitzt Minecraft Java nicht.",
    "Minecraft rejected the sign-in. Either the OBI app is not yet approved for the Minecraft API by Mojang, or this account does not own Minecraft Java."],
  [/Xbox XSTS: HTTP 401/i,
    "Xbox Live hat das Konto abgelehnt. Prüfe auf xbox.com, ob ein Xbox-Profil existiert und das Konto nicht als Kinderkonto eingeschränkt ist.",
    "Xbox Live rejected the account. Check on xbox.com that an Xbox profile exists and the account is not a restricted child account."],
  [/HTTP 401|Sign-in expired/i,
    "Die Anmeldung ist abgelaufen. Melde dich erneut an.",
    "Your sign-in has expired. Please sign in again."],
  [/HTTP 429|Too many sign-in attempts/i,
    "Zu viele Versuche in kurzer Zeit. Warte ein paar Minuten und versuche es erneut.",
    "Too many attempts in a short time. Wait a few minutes and try again."],
  [/Sign-in cancelled|Anmeldung abgebrochen/i,
    "Anmeldung abgebrochen.",
    "Sign-in cancelled."],
  [/Choose a Minecraft version|Version auswählen/i,
    "Wähle im Profil zuerst eine Minecraft-Version.",
    "Choose a Minecraft version in your profile first."],
  [/integrity check failed|integrity failed|SHA-1/i,
    "Eine heruntergeladene Datei war beschädigt und wurde verworfen. Starte die Installation erneut; bereits geprüfte Dateien werden wiederverwendet.",
    "A downloaded file was corrupted and was discarded. Start the installation again; verified files are reused."],
  [/Download failed: HTTP 5\d\d/i,
    "Der Mojang- bzw. Fabric-Server antwortet gerade nicht. Versuche es in ein paar Minuten erneut.",
    "The Mojang or Fabric server is not responding right now. Try again in a few minutes."],
  [/error sending request|dns|connect|timed out|NetworkError|Failed to fetch|HTTP 0/i,
    "Keine Verbindung zu den Download-Servern. Prüfe deine Internetverbindung oder Firewall und versuche es erneut.",
    "Cannot reach the download servers. Check your internet connection or firewall and try again."],
  [/Java \d+ not found|Java executable not found|Java version check failed/i,
    "Die passende Java-Version fehlt. OBI lädt sie beim nächsten Installieren automatisch von Mojang; alternativ eine 64-Bit-Java-Installation passender Version einrichten.",
    "The matching Java version is missing. OBI downloads it from Mojang on the next install; alternatively install a matching 64-bit Java."],
  [/Legacy asset layouts|Legacy version launch format/i,
    "Diese sehr alte Minecraft-Version wird noch nicht unterstützt. Wähle Version 1.13 oder neuer.",
    "This very old Minecraft version is not supported yet. Choose version 1.13 or newer."],
  [/Fabric parent version mismatch|Fabric.*(not found|HTTP 404)/i,
    "Für diese Minecraft-Version gibt es (noch) keinen passenden Fabric-Loader. Wähle eine andere Version oder Vanilla.",
    "There is no matching Fabric loader for this Minecraft version (yet). Choose another version or Vanilla."],
  [/no mod update to take back|nothing to take back/i,
    "Es gibt nichts mehr zurückzunehmen.",
    "There is nothing left to take back."],
  [/Mods could not be replaced/i,
    "Die Mod-Dateien ließen sich nicht austauschen. Schließe Minecraft und andere Programme, die den Mods-Ordner nutzen, und versuche es erneut.",
    "The mod files could not be replaced. Close Minecraft and other programs that use the mods folder, then try again."],
  [/already running/i,
    "Es läuft bereits eine Installation oder ein Spiel. Warte, bis es fertig ist.",
    "An installation or game is already running. Wait until it finishes."],
  [/Use a local absolute game directory/i,
    "Das Spielverzeichnis muss ein vollständiger lokaler Pfad sein, z. B. C:\\Spiele\\Minecraft.",
    "The game directory must be a full local path, for example C:\\Games\\Minecraft."],
  [/os error 112|No space left/i,
    "Auf dem Laufwerk ist nicht genug Speicherplatz frei.",
    "There is not enough free space on the drive."],
  [/os error 5\b|Access is denied|Zugriff verweigert/i,
    "Windows verweigert den Zugriff auf den Ordner. Wähle ein Spielverzeichnis in deinem Benutzerordner.",
    "Windows denied access to the folder. Choose a game directory inside your user folder."],
  [/exit code/i,
    "Minecraft wurde mit einem Fehler beendet. Details findest du unter Einstellungen › Logs anzeigen.",
    "Minecraft exited with an error. See Settings › View logs for details."],
  [/Downloads require the desktop application/i,
    "Downloads und Spielstart funktionieren nur in der Desktop-App, nicht in der Browser-Vorschau.",
    "Downloads and launching only work in the desktop app, not in the browser preview."],
];

export function explain(raw: unknown, lang: Lang): string {
  const text = String(raw instanceof Error ? raw.message : raw).replace(/^Error:\s*/, "");
  const hit = rules.find(([re]) => re.test(text));
  if (!hit) return text;
  const friendly = lang === "de" ? hit[1] : hit[2];
  return friendly === text ? text : `${friendly}\n\nDetails: ${text}`;
}

const phases: Record<string, [string, string]> = {
  Manifest: ["Versionsdaten laden", "Loading version data"],
  "Minecraft files": ["Spieldateien herunterladen", "Downloading game files"],
  Mods: ["Mods prüfen und aktualisieren", "Checking and updating mods"],
  Verified: ["Dateien prüfen", "Verifying files"],
};

export function phaseLabel(phase: string, lang: Lang): string {
  const known = phases[phase];
  if (known) return lang === "de" ? known[0] : known[1];
  const java = /^Java (\d+)$/.exec(phase);
  if (java) return lang === "de" ? `Java ${java[1]} installieren` : `Installing Java ${java[1]}`;
  const loader = /^((?:Fabric|Quilt|NeoForge|Forge) .+)$/.exec(phase);
  if (loader) return lang === "de" ? `${loader[1]} installieren` : `Installing ${loader[1]}`;
  return phase;
}
