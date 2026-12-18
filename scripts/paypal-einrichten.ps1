# Verbindet die OBI-Webseite mit deinem PayPal-Geschaeftskonto. Du tippst Client-ID und Secret selbst ein; beides geht
# direkt zu Cloudflare und wird nirgends gespeichert. Voraussetzung: developer.paypal.com, Apps & Credentials, Live, Create App.
$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '..\services\social-worker')
$id = (Read-Host 'PayPal Client-ID').Trim()
$sec = Read-Host 'PayPal Secret (wird nicht angezeigt)' -AsSecureString
$secret = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($sec)).Trim()
if ($id.Length -lt 20 -or $secret.Length -lt 20) { Write-Host 'Das sieht nicht nach Client-ID und Secret aus. Nichts geaendert.' -ForegroundColor Red; exit 1 }
$f = [IO.Path]::GetTempFileName()
try {
  foreach ($x in @(@('PAYPAL_ID', $id), @('PAYPAL_SECRET', $secret))) {
    [IO.File]::WriteAllText($f, $x[1], (New-Object Text.UTF8Encoding $false))
    cmd /c "npx wrangler secret put $($x[0]) < ""$f"""
    if ($LASTEXITCODE -ne 0) { throw 'Cloudflare hat den Wert nicht angenommen.' }
  }
} finally { Remove-Item $f -Force }
Write-Host 'Fertig. Die Kaufknoepfe auf der Webseite sind jetzt offen.' -ForegroundColor Green
