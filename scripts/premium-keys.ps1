# Creates a key with its own AI requests (for the team and testers; players pay with credits) on this PC and uploads the whole key list to the AI Worker as a secret.
# The keys are kept only in %APPDATA%\OBI-admin (never in the repo or the installer).
#   .\scripts\premium-keys.ps1            new key (25 AI requests / 14 days)
#   .\scripts\premium-keys.ps1 -Owner     new owner key without request limits (for you)
#   .\scripts\premium-keys.ps1 -Owner -Key obi-own-...   add an existing key instead of a new one
#   .\scripts\premium-keys.ps1 -Limit 10/14   key with a smaller limit (here 10 AI requests / 14 days)
#   .\scripts\premium-keys.ps1 -Limit 100/14 -More   a key with more than the normal limit, on purpose
param([switch]$More, [switch]$Owner, [string]$Key = "", [string]$Limit = "")
if ($Limit -and ($Owner -or $Limit -notmatch '^[0-9]{1,5}/[0-9]{1,3}$')) { Write-Host "-Limit braucht die Form Anfragen/Tage, z. B. 10/14 (nicht mit -Owner)." -ForegroundColor Red; exit 1 }
$root = Split-Path $PSScriptRoot -Parent
$dir = Join-Path $env:APPDATA "OBI-admin"
New-Item -ItemType Directory -Force -Path $dir | Out-Null
$name = if ($Owner) { "OBI_OWNER_TOKENS" } elseif ($Limit) { "OBI_LIMITED_TOKENS" } else { "OBI_PREMIUM_TOKENS" }
$file = Join-Path $dir ($(if ($Owner) { "owner-keys.txt" } elseif ($Limit) { "limited-keys.txt" } else { "premium-keys.txt" }))
if (-not $Key) {
    $bytes = New-Object byte[] 24
    [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
    $hex = -join ($bytes | ForEach-Object { $_.ToString("x2") })
    $Key = $(if ($Owner) { "obi-own-" } else { "obi-pre-" }) + $hex
}
if ($Key -notmatch '^[A-Za-z0-9_-]{16,128}$') { Write-Host "Schlüssel ungültig (16-128 Zeichen, A-Z a-z 0-9 - _)." -ForegroundColor Red; exit 1 }
$keys = @()
if (Test-Path $file) { $keys = Get-Content $file | Where-Object { $_.Trim() } }
$entry = $(if ($Limit) { "$Key@$Limit" + $(if ($More) { "!" }) } else { $Key })
$keys = @($keys | Where-Object { ($_ -split "@")[0] -ne $Key }) + $entry
Set-Content -Path $file -Value $keys -Encoding ascii
Push-Location (Join-Path $root "services\ai-worker")
try {
    if (-not (Test-Path node_modules)) { npm install --no-audit --no-fund }
    ($keys -join ",") | cmd /c "npx wrangler secret put $name"
} finally { Pop-Location }
Write-Host "Schlüssel: $Key" -ForegroundColor Green
Write-Host "Im Launcher unten links auf Credits klicken und einlösen. Liste: $file"
