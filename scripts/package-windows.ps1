$ErrorActionPreference = 'Stop'
$onyxProject = Split-Path -Parent $PSScriptRoot
$onyxVersion = (Get-Content -Raw -LiteralPath (Join-Path $onyxProject 'apps/launcher/src-tauri/tauri.conf.json') | ConvertFrom-Json).version
$onyxExe = Join-Path $onyxProject 'target/release/OBI.exe'
if (!(Test-Path -LiteralPath $onyxExe)) { throw 'Build target/release/OBI.exe first.' }
$onyxArtifacts = Join-Path $onyxProject 'artifacts'
$onyxPortable = Join-Path $onyxArtifacts "OBI-$onyxVersion-portable"
New-Item -ItemType Directory -Force -Path $onyxArtifacts,$onyxPortable | Out-Null
Copy-Item -LiteralPath $onyxExe -Destination (Join-Path $onyxArtifacts 'OBI.exe')
Copy-Item -LiteralPath $onyxExe -Destination (Join-Path $onyxPortable 'OBI.exe')
Set-Content -LiteralPath (Join-Path $onyxPortable 'portable.flag') -Value 'ONYX portable data mode' -Encoding utf8
Set-Content -LiteralPath (Join-Path $onyxPortable 'README.txt') -Value @"
OBI Client $onyxVersion Foundation - Windows x64
Start OBI.exe. Microsoft Edge WebView2 Runtime is required.
Profiles/settings/game downloads use ONYX-data beside the executable.
Refresh tokens remain in Windows Credential Manager on this Windows account;
they are deliberately NOT transported with this portable folder.
Microsoft sign-in requires the owner's approved OBI OAuth app registration.
This development build is unsigned. No authentication bypass is included.
"@ -Encoding utf8
$installer = Get-ChildItem -LiteralPath (Join-Path $onyxProject 'target/release/bundle/nsis') -Filter '*setup.exe' -ErrorAction SilentlyContinue | Sort-Object LastWriteTime -Descending | Select-Object -First 1
if ($installer) { Copy-Item -LiteralPath $installer.FullName -Destination (Join-Path $onyxArtifacts "OBI-$onyxVersion-Setup.exe") }
$onyxZip = @((Join-Path $onyxPortable 'OBI.exe'),(Join-Path $onyxPortable 'portable.flag'),(Join-Path $onyxPortable 'README.txt'),(Join-Path $onyxPortable 'resources')) | Where-Object { Test-Path -LiteralPath $_ }
Compress-Archive -LiteralPath $onyxZip -DestinationPath (Join-Path $onyxArtifacts "OBI-$onyxVersion-portable.zip") -Force
Get-ChildItem -LiteralPath $onyxArtifacts -File | Where-Object Extension -in '.exe','.zip' | Get-FileHash -Algorithm SHA256 | ForEach-Object { "$($_.Hash)  $([System.IO.Path]::GetFileName($_.Path))" } | Set-Content -LiteralPath (Join-Path $onyxArtifacts 'SHA256SUMS.txt') -Encoding utf8
# Auto-update package: signed installer + latest.json for the release host.
# Files live in the public repo obi-releases (only installers, no code): v<version>/ + latest.json on main.
$onyxReleaseBase = "https://raw.githubusercontent.com/chatgptacc12345personen-stack/obi-releases/main/v$onyxVersion"
$onyxUpdate = Join-Path $onyxArtifacts "update-$onyxVersion"
if ($installer -and (Test-Path -LiteralPath "$($installer.FullName).sig")) {
  New-Item -ItemType Directory -Force -Path $onyxUpdate | Out-Null
  $setupName = "OBI-$onyxVersion-Setup.exe"
  Copy-Item -LiteralPath $installer.FullName -Destination (Join-Path $onyxUpdate $setupName)
  $manifest = [ordered]@{
    version = $onyxVersion
    notes = "OBI Client $onyxVersion"
    pub_date = (Get-Date).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ")
    platforms = [ordered]@{ "windows-x86_64" = [ordered]@{ signature = (Get-Content -Raw -LiteralPath "$($installer.FullName).sig").Trim(); url = "$onyxReleaseBase/$setupName" } }
  }
  [System.IO.File]::WriteAllText((Join-Path $onyxUpdate 'latest.json'), ($manifest | ConvertTo-Json -Depth 5), [System.Text.UTF8Encoding]::new($false))
  Write-Output "Update package: $onyxUpdate (upload both files to release v$onyxVersion)"
} else {
  Write-Output "No updater signature found; set up the signing key to build update packages."
}
Write-Output "Build artifacts: $onyxArtifacts"
