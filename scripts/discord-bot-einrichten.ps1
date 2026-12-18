# Verbindet den OBI-Bot mit Discord. Den Token fuegst du selbst ein; er geht direkt zu Cloudflare und wird nirgends gespeichert.
#  1. Auf https://discord.com/developers/applications eine Anwendung erstellen (schon passiert: OBI Client Helper).
#  2. Links auf "Bot", dann "Token zuruecksetzen" und kopieren. Gib ihn niemandem, auch nicht im Chat.
#  3. Hier Enter druecken. Danach oeffnet sich die Einladung: OBI-Server auswaehlen und bestaetigen.
$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '..\services\discord-worker')
$url = 'https://obi-discord.obiclient.workers.dev'
$host.UI.RawUI.WindowTitle = 'OBI-Bot verbinden'
Write-Host "`nOBI-Bot verbinden`n" -ForegroundColor Magenta
Write-Host '1. Im Browser auf der Seite "Bot" auf "Token zuruecksetzen" klicken und bestaetigen.'
Write-Host '2. Den neuen Token dort mit "Kopieren" kopieren. Zeig ihn niemandem.'
Write-Host '3. Hier Enter druecken. Der Token wird aus der Zwischenablage genommen und nicht angezeigt.'
$token = ''
while ($token -notmatch '^[A-Za-z0-9_-]{20,}\.[A-Za-z0-9_-]{5,}\.[A-Za-z0-9_-]{20,}$') {
  if ($token) { Write-Host 'In der Zwischenablage ist noch kein Bot-Token. Bitte erst kopieren.' -ForegroundColor Yellow }
  Read-Host "`nEnter, wenn der Token kopiert ist" | Out-Null
  $token = "$(Get-Clipboard -Raw)".Trim()
  if (-not $token) { $token = '-' }
}
Set-Clipboard -Value ' '
if ($token -notmatch '^[A-Za-z0-9_-]{20,}\.[A-Za-z0-9_-]{5,}\.[A-Za-z0-9_-]{20,}$') { Write-Host 'Das sieht nicht nach einem Bot-Token aus. Nichts geaendert.' -ForegroundColor Red; exit 1 }
# Schluessel fuer die Verwaltung des Bots von diesem PC aus
$dir = Join-Path $env:USERPROFILE '.obi-admin'; $file = Join-Path $dir 'discord-admin.txt'
if (-not (Test-Path $file)) {
  New-Item -ItemType Directory -Force $dir | Out-Null
  $b = New-Object byte[] 32; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b)
  [IO.File]::WriteAllText($file, (-join ($b | ForEach-Object { $_.ToString('x2') })))
}
$admin = [IO.File]::ReadAllText($file).Trim()
function Set-Secret($name, $value) {
  $f = [IO.Path]::GetTempFileName()
  try {
    [IO.File]::WriteAllText($f, $value, (New-Object Text.UTF8Encoding $false))
    cmd /c "npx wrangler secret put $name < ""$f"""
    if ($LASTEXITCODE -ne 0) { throw "Cloudflare hat $name nicht angenommen." }
  } finally { Remove-Item $f -Force }
}
Set-Secret 'DISCORD_TOKEN' $token
Set-Secret 'ADMIN' $admin
$token = $null
$body = @{ url = "$url/discord" }
foreach ($p in @('avatar', 'profilbild.png'), @('banner', 'banner.png')) {
  $body[$p[0]] = 'data:image/png;base64,' + [Convert]::ToBase64String([IO.File]::ReadAllBytes((Join-Path $PSScriptRoot "..\services\discord-worker\images\$($p[1])")))
}
$app = $null
for ($i = 1; $i -le 6 -and -not $app; $i++) {
  Start-Sleep 5 # bis Cloudflare die neuen Schluessel ueberall kennt
  try { $app = (Invoke-RestMethod -Method Post "$url/admin/connect" -Headers @{ authorization = "Bearer $admin" } -ContentType 'application/json' -Body ($body | ConvertTo-Json)).app }
  catch { $err = if ($_.ErrorDetails) { $_.ErrorDetails.Message } else { $_.Exception.Message } }
}
if (-not $app) { Write-Host "Discord hat den Bot nicht angenommen: $err" -ForegroundColor Red; exit 1 }
# Rechte: Einladungen, Kanaele, Rollen, Server verwalten, Audit-Log, lesen, schreiben, Nachrichten verwalten. Kein Administrator.
Start-Process "https://discord.com/oauth2/authorize?client_id=$app&scope=bot%20applications.commands&permissions=268561649&guild_id=1582412630297944146"
Write-Host 'Fast fertig: Im Browser den OBI-Server bestaetigen. Schreib danach Claude "Bot ist drin", den Rest macht Claude.' -ForegroundColor Green