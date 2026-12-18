$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath (Split-Path -Parent $PSScriptRoot)
# Use the bundled LLVM/SDK toolchain when present (no Visual Studio needed).
if (Test-Path -LiteralPath (Join-Path $PWD '.build-tools/llvm/bin/lld-link.exe')) { . (Join-Path $PSScriptRoot 'use-local-toolchain.ps1') }
$cargoBin = Join-Path $env:USERPROFILE '.cargo/bin'
if (Test-Path -LiteralPath $cargoBin) { $env:Path = "$cargoBin;$env:Path" }
$env:CARGO_TARGET_DIR = Join-Path $PWD 'target'
$env:CARGO_BUILD_JOBS = '4'
if (!(Test-Path -LiteralPath 'node_modules')) { & npm ci; if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE } }
& npm test
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& cargo test --manifest-path services/game-launcher/Cargo.toml
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& cargo test --manifest-path services/authentication/Cargo.toml
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& npm run build
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& cargo test --manifest-path apps/launcher/src-tauri/Cargo.toml
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
# Updater signing key lives outside the repo (see docs/UPDATES.md).
$onyxKey = Join-Path $env:USERPROFILE '.onyx-signing/updater.key'
if (Test-Path -LiteralPath $onyxKey) {
  $env:TAURI_SIGNING_PRIVATE_KEY = Get-Content -Raw -LiteralPath $onyxKey
  $env:CI = 'true'
} else {
  Write-Warning "No updater key at $onyxKey - installer is built, update package is not."
}
& npm run tauri -w apps/launcher -- build --bundles nsis
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& "$PSScriptRoot/package-windows.ps1"
