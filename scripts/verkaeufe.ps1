# Personal access to orders. Keep the private link outside the synced desktop.
$ErrorActionPreference = 'Stop'
$folder = Join-Path $env:USERPROFILE '.obi-admin'
$admin = (Get-Content -LiteralPath (Join-Path $folder 'shop-admin.txt') -Raw).Trim()
if (!$admin) { throw 'Missing local shop configuration' }
$sha = [Security.Cryptography.SHA256]::Create()
$key = -join ($sha.ComputeHash([Text.Encoding]::UTF8.GetBytes("obi-orders:$admin")) | ForEach-Object { $_.ToString('x2') })
$base = 'https://obi-social.obiclient.workers.dev'
$result = Invoke-RestMethod -Uri "$base/api/stats" -Headers @{'x-obi-stats'=$key} -MaximumRedirection 0
if (!$result.orders) { throw 'Sales access unavailable' }
$file = Join-Path $folder 'obi-sales.url'
[IO.File]::WriteAllText($file, "[InternetShortcut]`r`nURL=$base/zahlen#$key`r`n")
$link = Join-Path ([Environment]::GetFolderPath('Desktop')) 'OBI Verkäufe.lnk'
$shortcut = (New-Object -ComObject WScript.Shell).CreateShortcut($link)
$shortcut.TargetPath = $file
$shortcut.Description = 'Private Bestellungen und Statistiken von OBI Client'
$shortcut.Save()
if (!(Test-Path -LiteralPath $link) -or !(Test-Path -LiteralPath $file)) { throw 'Shortcut missing' }
Write-Output 'Sales shortcut ready'
