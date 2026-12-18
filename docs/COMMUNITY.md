# Community-Chat

Der Bereich „Community“ im OBI-Launcher ist ein echter Chat. Er läuft über einen kleinen OBI-Server, den jeder selbst starten kann (`services/community-server`). Alle Launcher, die dieselbe Server-Adresse eintragen, schreiben miteinander. Es gibt keinen zentralen OBI-Server und keine Telemetrie.

## Server starten (Windows, Node.js 20 oder neuer)

```powershell
cd services\community-server
$env:OBI_COMMUNITY_ADMIN_KEY = "ein-langes-geheimes-passwort"   # optional, für Admin-Befehle
node server.mjs --config config.example.json
```

- `config.example.json` lauscht auf allen Netzwerkkarten (`0.0.0.0`, Port 8787). Ohne `--config` lauscht der Server nur auf `127.0.0.1`, also nur am eigenen PC.
- Freunde im selben WLAN tragen im Launcher die lokale IP ein, z. B. `192.168.1.20:8787` (IP mit `ipconfig` nachsehen). Die Windows-Firewall fragt beim ersten Start; „Private Netzwerke“ erlauben.
- Für Freunde außerhalb des eigenen Netzes braucht der Server einen Rechner mit fester Adresse (z. B. kleiner VPS) und am besten HTTPS über einen Reverse-Proxy (Caddy/nginx). Dann in der Config `"trustProxy": true` setzen, damit das Ratenlimit die echte IP sieht. **Bisher ist nichts davon öffentlich eingerichtet.**
- Daten (Nachrichten, Namen, Meldungen) liegen in `obi-community-data.json` neben der Config. Pro Kanal bleiben die letzten 500 Nachrichten.

## Regeln und Moderation

| Funktion | Wie |
|---|---|
| Regeln | Stehen in der Config (`rules.de`, `rules.en`). Wer beitritt, muss sie bestätigen. Wird `rules.version` erhöht, müssen alle sie neu bestätigen, bevor sie wieder schreiben können. |
| Wortfilter | `moderation.blockedWords`. Erkennt Großschreibung, Umlaute, Leetspeak (`w1chs3r`), gedehnte Buchstaben (`wiiichser`) und Leerzeichen-Tricks (`h u r e`). Gesperrte Nachrichten werden gar nicht erst gespeichert. |
| Links, Caps, Spam | Links standardmäßig verboten (`allowLinks`), Nachrichten fast nur in Großbuchstaben, 10× dasselbe Zeichen und Wiederholungen innerhalb von 30 s werden abgelehnt. Max. 500 Zeichen, 8 Zeilen. |
| Ratenlimit | 5 Nachrichten pro 10 s pro Nutzer, 10 Beitritte pro Stunde pro IP, 10 Meldungen pro Stunde. |
| Melden | Fahne an jeder fremden Nachricht. Ab 3 Meldungen verschiedener Nutzer wird die Nachricht automatisch ausgeblendet (`autoHideReports`). |
| Stummschalten (für mich) | Lautsprecher-Knopf: blendet die Person nur auf dem eigenen PC aus. Aufheben in der linken Leiste. |
| Admin | Mit `OBI_COMMUNITY_ADMIN_KEY` (Header `X-Admin-Key`): Meldungen ansehen, Nachrichten aus-/einblenden, Nutzer stummschalten oder ausschließen. |

Admin-Beispiele (PowerShell):

```powershell
$h = @{ "X-Admin-Key" = $env:OBI_COMMUNITY_ADMIN_KEY }
Invoke-RestMethod http://127.0.0.1:8787/api/admin/reports -Headers $h
# Nutzer per Tag (die 4 Zeichen hinter dem #, besser mehr) 60 Minuten stummschalten
Invoke-RestMethod http://127.0.0.1:8787/api/admin/mute -Method Post -Headers $h -ContentType application/json -Body '{"user":"60cc","minutes":60}'
Invoke-RestMethod http://127.0.0.1:8787/api/admin/ban  -Method Post -Headers $h -ContentType application/json -Body '{"user":"60cc"}'
Invoke-RestMethod http://127.0.0.1:8787/api/admin/hide -Method Post -Headers $h -ContentType application/json -Body '{"messageId":42}'
```

Ist ein Tag nicht eindeutig, antwortet der Server mit `not_found`; dann mehr Zeichen der Nutzer-ID angeben (stehen im Meldungs-Bericht).

## Grenzen (ehrlich)

- Namen sind **nicht** mit Minecraft-Konten verknüpft (der Login wartet noch auf die Microsoft-Freigabe). Jeder kann sich jeden freien Namen geben; das `#tag` unterscheidet gleiche Namen. Das steht so auch im Launcher.
- Keine Freundesliste, keine Direktnachrichten, keine Bilder. Im Launcher als „noch nicht angebunden“ gekennzeichnet.
- Der Launcher fragt alle 4 Sekunden nach neuen Nachrichten, aber nur solange die Community-Seite offen und das Fenster sichtbar ist. Neben dem Spiel läuft also nichts dauerhaft.
- Die Sitzung (zufälliger Schlüssel) und die eigene Stummschalt-Liste liegen nur lokal im Launcher.

## Technik

- Server: `services/community-server/server.mjs` (HTTP/JSON, keine Zusatzpakete), reine Filterlogik in `moderation.mjs`.
- Launcher: `apps/launcher/src/community.ts` (Client, Fehlertexte DE/EN), `src/prototype/Community.jsx` (Oberfläche). In der Desktop-App gehen alle Anfragen über den Rust-Befehl `community_request` (`src-tauri/src/community.rs`): nur `/api/…`-Pfade, nur die gespeicherte Server-Adresse, 10 s Timeout, max. 512 KB Antwort, keine Weiterleitungen. Dadurch bleibt die CSP der WebView unverändert.
- Neues Config-Feld `settings.communityServer` (TS-Typ, TS-Validierung, Rust-Struct mit `#[serde(default)]`).

API: `GET /api/info`, `POST /api/join {name, rulesVersion}`, `POST /api/accept-rules`, `GET /api/me`, `GET /api/messages?channel=&after=`, `POST /api/messages {channel, text}`, `POST /api/report {messageId, reason}`, Admin: `GET /api/admin/reports`, `POST /api/admin/{hide,mute,ban}`. Fehler kommen als `{ "error": "<code>", … }`.
