# Zeigt neue Bewertungen von der Webseite. j = veroeffentlichen, n = loeschen, Enter = spaeter.
$admin = (Get-Content "$env:USERPROFILE\.obi-admin\shop-admin.txt" -Raw).Trim()
$url = 'https://obi-social.obiclient.workers.dev/shop/admin'
function Send-Shop($path, $body) { Invoke-RestMethod "$url/$path" -Method Post -Headers @{ 'x-obi-admin' = $admin } -ContentType 'application/json; charset=utf-8' -Body ($body | ConvertTo-Json -Compress) }
$list = @((Send-Shop 'reviews' @{}).waiting)
Write-Host "$($list.Count) neue Bewertungen"
foreach ($r in $list) {
  Write-Host "`n$($r.name), $($r.stars) von 5 Sternen" -ForegroundColor Cyan
  Write-Host $r.text
  $a = Read-Host 'Veroeffentlichen? (j/n/Enter)'
  if ($a -eq 'j' -or $a -eq 'n') { $null = Send-Shop 'review' @{ n = $r.n; ok = ($a -eq 'j') } }
}
