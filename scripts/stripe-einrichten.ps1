# Verbindet die OBI-Kasse mit deinem Stripe-Konto. Du fuegst den geheimen Schluessel selbst ein; er geht direkt zu
# Cloudflare und wird nirgends gespeichert. Den Schluessel findest du bei Stripe unter Entwickler > API-Schluessel
# ("Geheimer Schluessel", beginnt mit sk_live_ oder fuer Tests mit sk_test_). Ein eingeschraenkter Schluessel (rk_live_)
# mit Schreibrecht nur fuer "Checkout Sessions" reicht und ist sicherer.
$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '..\services\social-worker')
$sec = Read-Host 'Geheimer Stripe-Schluessel (sk_..., wird nicht angezeigt; Enter ohne Eingabe = alten behalten)' -AsSecureString
$key = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($sec)).Trim()
if (-not $key) { $key = 'sk_keep_'; $keep = $true } elseif ($key -notmatch '^(sk|rk)_(live|test)_[A-Za-z0-9]{20,}$') { Write-Host 'Das sieht nicht nach einem Stripe-Schluessel aus (sk_live_... oder rk_live_...). Nichts geaendert.' -ForegroundColor Red; exit 1 }
if ($key -like '*_test_*') { Write-Host 'Achtung: Das ist ein Test-Schluessel. Echte Kaeufe gehen damit nicht, nur Testkarten.' -ForegroundColor Yellow }
if (-not $keep) {
$f = [IO.Path]::GetTempFileName()
try {
  [IO.File]::WriteAllText($f, $key, (New-Object Text.UTF8Encoding $false))
  cmd /c "npx wrangler secret put STRIPE_SECRET < ""$f"""
  if ($LASTEXITCODE -ne 0) { throw 'Cloudflare hat den Schluessel nicht angenommen.' }
} finally { Remove-Item $f -Force }
}
$pk = (Read-Host 'Veroeffentlichbarer Schluessel (pk_test_... oder pk_live_..., damit die Zahlung direkt auf der OBI-Seite erscheint; leer lassen zum Ueberspringen)').Trim()
if ($pk) {
  if ($pk -notmatch '^pk_(live|test)_[A-Za-z0-9]{20,}$') { Write-Host 'Das sieht nicht nach einem veroeffentlichbaren Schluessel aus. Nur der geheime Schluessel wurde gespeichert.' -ForegroundColor Yellow }
  elseif (-not $keep -and (($pk -like '*_test_*') -ne ($key -like '*_test_*'))) { Write-Host 'Test- und Live-Schluessel gemischt. Der veroeffentlichbare Schluessel wurde nicht gespeichert.' -ForegroundColor Yellow }
  else {
    $f = [IO.Path]::GetTempFileName()
    try { [IO.File]::WriteAllText($f, $pk, (New-Object Text.UTF8Encoding $false)); cmd /c "npx wrangler secret put STRIPE_PUBLIC < ""$f"""; if ($LASTEXITCODE -ne 0) { throw 'Cloudflare hat den Schluessel nicht angenommen.' } } finally { Remove-Item $f -Force }
  }
}
Write-Host 'Fertig. Die Kasse auf der Webseite bezahlt jetzt ueber Stripe.' -ForegroundColor Green
