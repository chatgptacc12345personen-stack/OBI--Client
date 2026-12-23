# OBI-KI-Server auf Cloudflare Workers (kostenlos)

Gleiche API wie `services/ai-proxy` (`/health`, `/v1/design`, `/v1/plan`), aber online und gratis:
Cloudflare-Free-Plan mit 100.000 Anfragen pro Tag. Der OpenAI-Key ist ein Worker-Secret und verlässt
Cloudflare nie. Limits pro Spieler und IP sowie das Tagesbudget liegen in einem Durable Object
(SQLite, im Free-Plan enthalten). Prompts und Logik kommen aus `services/ai-proxy` (eine Quelle).

## Online stellen

```powershell
powershell -ExecutionPolicy Bypass -File scripts\deploy-ai-worker.ps1
```

Das Skript meldet dich bei Cloudflare an (Browser, kostenloses Konto), lädt den Worker hoch, legt den
Key aus `OBI_OPENAI_KEY` als Secret ab und schreibt die Worker-Adresse nach
`apps/launcher/src-tauri/ai-server.url`. Danach den Launcher neu bauen.

Limits ändern: Werte unter `[vars]` in `wrangler.toml`, dann erneut `npx wrangler deploy`.
Schlüssel mit eigenen Anfragen (Team, Tester, Käufe aus der Premium-Zeit): `scripts\premium-keys.ps1` erzeugt einen neuen Schlüssel auf deinem PC, merkt ihn in `%APPDATA%\OBI-admin\` und lädt die ganze Liste als Secret hoch (`OBI_PREMIUM_TOKENS`, mit `-Owner` als `OBI_OWNER_TOKENS` ohne Anfragelimit). Mit `-Key <schlüssel>` nimmt es einen vorhandenen Schlüssel.
Alle Spieler: 20 KI-Anfragen in 30 Tagen mit dem günstigen Modell, ohne Websuche. Danach, für Websuche und für Bilder kostet ein Wunsch 10, 25 oder 40 Credits (`CREDITS` in `../ai-proxy/core.mjs`). Die Credits bucht `obi-social` ab (Service-Binding `CREDITS`), deshalb **obi-social immer zuerst hochladen**. Ging der Wunsch schief, kommen sie zurück. Schlüssel: 25 Anfragen in 14 Tagen (`OBI_PREMIUM_PER_PERIOD`), Websuche oder Bild zählt als 3. Owner-Schlüssel: kein Anfragelimit, nur das Tagesbudget.
