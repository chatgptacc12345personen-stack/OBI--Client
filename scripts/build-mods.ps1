# Builds the OBI mod for every supported Minecraft version into apps/launcher/src-tauri/resources/mods.
#   .\scripts\build-mods.ps1            all versions
#   .\scripts\build-mods.ps1 26.4       only this one
param([string[]]$Only = @('1.15.2', '1.16.1', '1.16.5', '1.17', '1.17.1', '1.18.1', '1.18.2', '1.19.2', '1.19.3', '1.19.4', '1.20.1', '1.20.2', '1.20.4', '1.20.6', '1.21.1', '1.21.3', '1.21.4', '1.21.5', '1.21.8', '1.21.10', '1.21.11', '26.1', '26.2', '26.3', '26.4'))
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
# obi-1.20.1.jar runs in 1.20 and 1.20.1, obi-1.20.4.jar in 1.20.3 and 1.20.4, obi-1.21.1.jar in 1.21 and 1.21.1.
# obi-1.15.2.jar runs in 1.15 to 1.15.2, obi-1.16.1.jar in 1.16 and 1.16.1, obi-1.16.5.jar in 1.16.2 to 1.16.5.
# obi-1.21.8.jar runs in 1.21.6 to 1.21.8, obi-1.21.10.jar in 1.21.9 and 1.21.10.
# Java 21 for the 1.21 mods is the installed one, Java 25 lies in .build-tools
$java21 = $env:JAVA_HOME
$out = Join-Path $root 'apps\launcher\src-tauri\resources\mods'
New-Item -ItemType Directory -Force $out | Out-Null
$version = [regex]::Match((Get-Content -Raw "$root\mods\onyx-cosmetics\build.gradle"), "(?m)^version = '([^']+)'").Groups[1].Value
foreach ($mc in $Only) {
  $main = $mc -eq '1.21.11'; $old = $mc.StartsWith('1.')
  $dir = if ($main) { "$root\mods\onyx-cosmetics" } elseif ($old) { "$root\mods\obi-old" } else { "$root\mods\obi-26" }
  $env:JAVA_HOME = if ($old) { $java21 } else { "$root\.build-tools\jdk25\jdk-25.0.5.1+2" }
  $list = if ($main) { 'build --console=plain -q' } else { "assemble -Pmc=$mc --console=plain -q" }
  $log = "$dir\build-$mc.log"
  $p = Start-Process "$dir\gradlew.bat" -ArgumentList $list -WorkingDirectory $dir -NoNewWindow -PassThru -RedirectStandardOutput $log -RedirectStandardError "$log.err.log"
  $null = $p.Handle
  if (!$p.WaitForExit(900000)) { $p.Kill(); throw "$mc took too long" }
  if ($p.ExitCode -ne 0) { Get-Content $log, "$log.err.log" | Select-Object -First 40; throw "Mod for $mc failed" }
  $jar = if ($main) { "$dir\build\libs\obi-cosmetics-$version.jar" } else { "$dir\build\$mc\libs\obi-cosmetics-$mc-$version.jar" }
  Copy-Item -LiteralPath $jar "$out\obi-$mc.jar" -Force
  "$mc  $((Get-Item "$out\obi-$mc.jar").Length) bytes"
}