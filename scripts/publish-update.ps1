# Publishes a built update (artifacts\update-<version>) to the public repo obi-releases, which holds
# only installers: v<version>\OBI-<version>-Setup.exe and latest.json on main. Installed OBI versions
# read latest.json and update themselves (signature checked against the key in tauri.conf.json).
# Usage: powershell -ExecutionPolicy Bypass -File scripts\publish-update.ps1 [-Version 0.0.11]
param([string]$Version)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
if (-not $Version) { $Version = (Get-Content -Raw (Join-Path $root 'apps\launcher\src-tauri\tauri.conf.json') | ConvertFrom-Json).version }
$src = Join-Path $root "artifacts\update-$Version"
$setup = "OBI-$Version-Setup.exe"
if (-not (Test-Path (Join-Path $src $setup)) -or -not (Test-Path (Join-Path $src 'latest.json'))) { throw "No update package in $src - run scripts\build-windows.ps1 first." }
# the website goes online at the end, from this same folder: an old one stops everything before anything is published
node (Join-Path $root 'scripts\website-check.mjs')
if ($LASTEXITCODE -ne 0) { throw 'This folder holds an old website. Publish from the merged branch.' }
$repo = Join-Path $root 'target\obi-releases'
$url = 'https://github.com/chatgptacc12345personen-stack/obi-releases.git'
if (-not (Test-Path (Join-Path $repo '.git'))) {
  git clone -q $url $repo
  if ($LASTEXITCODE -ne 0) { throw "Could not clone $url - does the public repo obi-releases exist?" }
} else {
  # an empty remote (first publish) has nothing to pull; git's message on stderr must not stop the script
  cmd /c "git -C `"$repo`" pull -q --ff-only 2>nul"
}
git -C $repo checkout -q -B main
# same neutral commit identity as the main repo (no personal data in the public repo)
git -C $repo config user.name (git -C $root config user.name)
git -C $repo config user.email (git -C $root config user.email)
New-Item -ItemType Directory -Force (Join-Path $repo "v$Version") | Out-Null
Copy-Item (Join-Path $src $setup) (Join-Path $repo "v$Version\$setup") -Force
Copy-Item (Join-Path $src 'latest.json') (Join-Path $repo 'latest.json') -Force
if (-not (Test-Path (Join-Path $repo 'README.md'))) {
  Set-Content -Encoding utf8 (Join-Path $repo 'README.md') "# OBI Client releases`n`nOnly signed installers and the update manifest (latest.json) for the OBI Client. No source code."
}
git -C $repo add -A
git -C $repo commit -q -m "OBI $Version"
git -C $repo push -q -u origin main
if ($LASTEXITCODE -ne 0) { throw 'Push failed.' }
Write-Host "Published OBI $Version. Installed versions update on their next start."
# the website download button and checksum follow the new latest.json; GitHub serves the old one for up to 5 minutes
$live = "https://raw.githubusercontent.com/chatgptacc12345personen-stack/obi-releases/main/latest.json"
for ($i = 0; $i -lt 40; $i++) {
  if ((Invoke-WebRequest -UseBasicParsing $live).Content -match "`"version`":\s*`"$([regex]::Escape($Version))`"") { break }
  Start-Sleep -Seconds 10
}
if ($i -eq 40) { throw "GitHub still serves the old latest.json. Run scripts\website-pages.mjs and deploy the website later." }
Push-Location $root
try {
  node scripts\website-pages.mjs
  if ($LASTEXITCODE -ne 0) { throw 'Website pages failed.' }
  Push-Location apps\website
  try { cmd /c "npx wrangler deploy 2>&1"; if ($LASTEXITCODE -ne 0) { throw 'Website upload failed.' } } finally { Pop-Location }
} finally { Pop-Location }
Write-Host "Website now offers OBI $Version."
