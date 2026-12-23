# OBI-KI-Server

Hält den OpenAI-Key auf dem Server. Der Launcher fragt nur hier an, Spieler sehen den Key nie und
können nur die festen OBI-Aufgaben nutzen (Design bauen, Studio-Vorschlag), keine freien Prompts.

## Start

```powershell
$env:OBI_OPENAI_KEY = "<key>"   # nur auf dem Server, nie ins Repo oder in den Installer
node server.mjs
```

Auf dem eigenen PC: `scripts/start-ai-server.ps1` liest den Key aus der Benutzer-Umgebungsvariable
`OBI_OPENAI_KEY`.

## Einstellungen (Umgebungsvariablen)

| Variable | Standard | Bedeutung |
| --- | --- | --- |
| `OBI_AI_MODEL` | `gpt-6-luna` | OpenAI-Modell |
| `OBI_AI_HOST` / `OBI_AI_PORT` | `127.0.0.1` / `8788` | Adresse; für Hosting hinter HTTPS-Proxy |
| `OBI_AI_PER_HOUR` / `OBI_AI_PER_DAY` | 30 / 150 | Anfragen pro Spieler |
| `OBI_AI_IP_PER_HOUR` / `OBI_AI_IP_PER_DAY` | 60 / 400 | Anfragen pro IP |
| `OBI_PREMIUM_TOKENS` | leer | Komma-Liste von Schlüsseln mit eigenen Anfragen (5× Limits, Websuche) |
| `OBI_PREMIUM_PER_PERIOD` | 25 | Anfragen pro Schlüssel und 14 Tage (Websuche oder Bild zählt 3) |
| `OBI_OWNER_TOKENS` | leer | Schlüssel ohne Anfragelimit (nur Tagesbudget), mind. 16 Zeichen |
| `OBI_AI_DAILY_USD` | 0.5 | Tagesbudget in US-Dollar, danach Pause bis morgen |
| `OBI_AI_TRUST_PROXY` | leer | `1`, wenn ein Reverse-Proxy `X-Forwarded-For` setzt |

## API

- `GET /health` → `{ ok, model, open }`
- `POST /v1/design` `{ kind: sword|sky|skin|tool, text, current }` → Design-JSON
- `POST /v1/plan` `{ area, text }` → Studio-Vorschlag

Header: `X-OBI-Client: <zufällige ID des Launchers>`, optional `Authorization: Bearer <Schlüssel>`. Credits gibt es nur im Worker (`X-OBI-Account`, `X-OBI-Pay`).

Kosten mit gpt-6-luna: etwa 0,0003 $ pro Anfrage (das große Wissen im System-Prompt wird von OpenAI
gecacht). Geloggt werden nur Zähler und Kosten, keine Texte der Spieler.
