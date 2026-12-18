# Starts the OBI AI server on this PC with the key from the user environment (never stored in the repo).
$key = [Environment]::GetEnvironmentVariable("OBI_OPENAI_KEY", "User")
if (-not $key) { Write-Error "OBI_OPENAI_KEY fehlt (Benutzer-Umgebungsvariable)."; exit 1 }
$env:OBI_OPENAI_KEY = $key
node "$PSScriptRoot\..\services\ai-proxy\server.mjs"
