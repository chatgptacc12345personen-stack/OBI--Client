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
Premium-Schlüssel: `scripts\premium-keys.ps1` erzeugt einen neuen Schlüssel auf deinem PC, merkt ihn in `%APPDATA%\OBI-admin\` und lädt die ganze Liste als Secret hoch (`OBI_PREMIUM_TOKENS`, mit `-Owner` als `OBI_OWNER_TOKENS` ohne Anfragelimit). Mit `-Key <schlüssel>` nimmt es einen vorhandenen Schlüssel.
Premium: 25 KI-Anfragen pro 14 Tage und Schlüssel (`OBI_PREMIUM_PER_PERIOD`), eine Websuche oder ein gemaltes Bild zählt als 3. Ohne Premium: 3 Anfragen pro 14 Tage, keine Websuche. Owner-Schlüssel: kein Anfragelimit, nur das Tagesbudget.
