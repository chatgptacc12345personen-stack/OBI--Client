# Puts the OBI AI server online for free on Cloudflare Workers and builds its address into the launcher.
# Run it yourself in PowerShell: it opens the browser once for the Cloudflare login (free account).
# At the end Wrangler asks for the OpenAI key (hidden input): it goes straight into the Worker secret
# and is never written to a file, the repo or a log. -KeyFromEnv takes it from OBI_OPENAI_KEY instead.
# -NewAccount: log out first, so the browser login can pick another Cloudflare account.
param([switch]$NewAccount, [switch]$KeyFromEnv)
$root = Split-Path $PSScriptRoot -Parent
$worker = Join-Path $root "services\ai-worker"
Push-Location $worker
try {
    if (-not (Test-Path node_modules)) { npm install --no-audit --no-fund }
    Write-Host "1/3 Cloudflare-Anmeldung ..." -ForegroundColor Cyan
    if ($NewAccount) { cmd /c "npx wrangler logout" }
    $who = cmd /c "npx wrangler whoami 2>&1" | Out-String
    if ($who -notmatch "logged in") { cmd /c "npx wrangler login" }
    Write-Host "2/3 Worker hochladen ..." -ForegroundColor Cyan
    # first run interactive: a new account is asked for its workers.dev name (answer y, then e.g. obi-client)
    cmd /c "npx wrangler deploy"
    # second run (nothing changed, quick) only to read the address
    $out = cmd /c "npx wrangler deploy 2>&1" | Out-String
    $url = [regex]::Match($out, "https://[a-z0-9.-]+\.workers\.dev").Value
    if (-not $url) { Write-Host "Keine Worker-Adresse gefunden (siehe Ausgabe oben)." -ForegroundColor Red; exit 1 }
    Write-Host "3/3 OpenAI-Key als Secret hinterlegen: jetzt einfügen (bleibt unsichtbar) und Enter drücken." -ForegroundColor Cyan
    if ($KeyFromEnv) {
        $key = [Environment]::GetEnvironmentVariable("OBI_OPENAI_KEY", "User")
        if (-not $key) { Write-Host "OBI_OPENAI_KEY fehlt." -ForegroundColor Red; exit 1 }
        $key | cmd /c "npx wrangler secret put OBI_OPENAI_KEY"
    } else {
        cmd /c "npx wrangler secret put OBI_OPENAI_KEY"
    }
    Set-Content -Path (Join-Path $root "apps\launcher\src-tauri\ai-server.url") -Value $url -Encoding ascii
    Start-Sleep 3
    $h = Invoke-RestMethod "$url/health"
    Write-Host "Fertig: $url  (Modell $($h.model), bereit: $($h.ok))" -ForegroundColor Green
} finally { Pop-Location }
