# Legt die Verknuepfung "OBI Zahlen" auf den Desktop: deine private Uebersicht mit Verkaeufen, Downloads und Spielern.
# Der Schluessel darin kann nur diese Summen lesen. Er entsteht aus dem Shop-Admin-Secret und wird nicht angezeigt.
$admin = (Get-Content "$env:USERPROFILE\.obi-admin\shop-admin.txt" -Raw).Trim()
$sha = [Security.Cryptography.SHA256]::Create()
$key = -join ($sha.ComputeHash([Text.Encoding]::UTF8.GetBytes("obi-stats:$admin")) | ForEach-Object { $_.ToString('x2') })
$file = Join-Path ([Environment]::GetFolderPath('Desktop')) 'OBI Zahlen.url'
[IO.File]::WriteAllText($file, "[InternetShortcut]`r`nURL=https://obi-social.obiclient.workers.dev/zahlen#$key`r`n")
Write-Host "Fertig: $file"