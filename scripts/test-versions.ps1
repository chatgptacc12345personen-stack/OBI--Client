# Starts the real game with the OBI mod in every Minecraft version, one after the other, on the second monitor and without
# taking the keyboard. Each run walks through all OBI designs (VersionTest), measures FPS and stutter and keeps log and pictures.
#   .\scripts\test-versions.ps1                    all versions the launcher offers OBI for
#   .\scripts\test-versions.ps1 26.4,1.20.1        only these game versions
#   .\scripts\test-versions.ps1 26.4 -Extra dir    with the mods in dir (e.g. Sodium and Iris), -Shaders pack.zip with a shader pack
param([string]$Only = '', [string]$Extra = '', [string]$Shaders = '', [string]$Out = "$env:TEMP\obi-versions", [int]$X = -1040, [int]$Y = 100)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
# game version -> the jar (mc) it runs with
$games = [ordered]@{
  '26.4' = '26.4'; '26.3' = '26.3'; '26.2' = '26.2'; '26.1.2' = '26.1'; '1.21.11' = '1.21.11'; '1.21.10' = '1.21.10'; '1.21.9' = '1.21.10'
  '1.21.8' = '1.21.8'; '1.21.7' = '1.21.8'; '1.21.6' = '1.21.8'; '1.21.5' = '1.21.5'; '1.21.4' = '1.21.4'; '1.21.3' = '1.21.3'
  '1.21.1' = '1.21.1'; '1.21' = '1.21.1'; '1.20.6' = '1.20.6'; '1.20.4' = '1.20.4'; '1.20.3' = '1.20.4'; '1.20.2' = '1.20.2'; '1.20.1' = '1.20.1'
  '1.20' = '1.20.1'; '1.19.4' = '1.19.4'; '1.19.3' = '1.19.3'; '1.19.2' = '1.19.2'; '1.19.1' = '1.19.2'; '1.19' = '1.19.2'; '1.18.2' = '1.18.2'
  '1.18.1' = '1.18.1'; '1.18' = '1.18.1'; '1.17.1' = '1.17.1'; '1.17' = '1.17'; '1.16.5' = '1.16.5'; '1.16.4' = '1.16.5'; '1.16.3' = '1.16.5'
  '1.16.2' = '1.16.5'; '1.16.1' = '1.16.1'; '1.16' = '1.16.1'; '1.15.2' = '1.15.2'; '1.15.1' = '1.15.2'; '1.15' = '1.15.2'
}
Add-Type -Namespace Obi -Name Win -MemberDefinition '[DllImport("user32.dll")] public static extern bool SetWindowPos(IntPtr h, IntPtr a, int x, int y, int w, int ht, uint f);'
$java21 = $env:JAVA_HOME
# without Fabric's packet lockstep: it ends the test when the PC is busy for ten seconds
$env:JAVA_TOOL_OPTIONS = '-Dfabric.client.gametest.disableNetworkSynchronizer=true'
$env:ONYX_BENCH = '1'; $env:ONYX_NOFOCUS = '1'; $env:ONYX_ONLY = 'version'; $env:ONYX_SHADERS = $Shaders
$want = if ($Only) { $Only -split ',' } else { @($games.Keys) }
New-Item -ItemType Directory -Force $Out | Out-Null
foreach ($game in $want) {
  $mc = $games[$game]
  if (!$mc) { "$game  unknown"; continue }
  $old = $mc.StartsWith('1.')
  $dir = if ($mc -eq '1.21.11') { "$root\mods\onyx-cosmetics" } elseif ($old) { "$root\mods\obi-old" } else { "$root\mods\obi-26" }
  $env:JAVA_HOME = if ($old) { $java21 } else { "$root\.build-tools\jdk25\jdk-25.0.5.1+2" }
  # before 1.21.4 Fabric has no client game test: the own driver LegacyTest walks through the same VersionTest
  $task = if ($old -and [version]$game -lt [version]'1.21.4') { 'runLegacyTest' } else { 'runClientGameTest' }
  # 1.21.11 with other mods: the finished jar in a normal game (its dev game cannot load built mods)
  if ($mc -eq '1.21.11' -and $Extra) { $task = 'prodClient --rerun' }
  $to = "$Out\$game"
  if (Test-Path $to) { Remove-Item $to -Recurse -Force }
  New-Item -ItemType Directory $to | Out-Null
  $list = @($task, "-Pmc=$mc", '-Pnested', '--console=plain')
  if ($old -and $game -ne $mc) { $list += "-Pgame=$game" }
  if ($Extra) { $list += "`"-Pextra=$Extra`"" }
  $start = Get-Date
  $p = Start-Process "$dir\gradlew.bat" -ArgumentList $list -WorkingDirectory $dir -NoNewWindow -PassThru -RedirectStandardOutput "$to\log.txt" -RedirectStandardError "$to\err.txt"
  $null = $p.Handle; $moved = @{}
  while (!$p.HasExited) {
    # only the game this run started: a java process from after the start, with a Minecraft window
    Get-Process java, javaw -ErrorAction SilentlyContinue | Where-Object { $_.StartTime -gt $start -and $_.MainWindowHandle -ne 0 -and !$moved[$_.Id] -and $_.MainWindowTitle -like 'Minecraft*' } | ForEach-Object {
      [void][Obi.Win]::SetWindowPos($_.MainWindowHandle, [IntPtr]::Zero, $X, $Y, 0, 0, 0x15) # no resize, no order change, no focus
      $moved[$_.Id] = $true
    }
    if (((Get-Date) - $start).TotalMinutes -gt 20) { taskkill /T /F /PID $p.Id | Out-Null; Start-Sleep 2; 'FAILED timeout' | Add-Content "$to\err.txt"; break }
    Start-Sleep -Milliseconds 300
  }
  Get-ChildItem "$dir\build" -Recurse -Filter *.png -ErrorAction SilentlyContinue | Where-Object { $_.FullName -match '\\screenshots\\' -and $_.LastWriteTime -gt $start } | Copy-Item -Destination $to
  $pics = @(Get-ChildItem $to -Filter *.png).Count
  $text = @(Get-Content "$to\log.txt") + @(Get-Content "$to\err.txt")
  "== $game  exit $($p.ExitCode)  $pics pictures  $([int]((Get-Date) - $start).TotalSeconds) s"
  $text | Select-String 'OBI-BENCH' | ForEach-Object { '   ' + ($_.Line -replace '^.*\[OBI-BENCH\]\s*', '') }
  $text | Select-String 'OBI.*missing|OBI: could not|Missing resource obi|Unable to load|FAILED|Mixin apply.*failed|Exception in|error:' | Where-Object { $_ -notmatch 'Realms' } | Select-Object -First 5 | ForEach-Object { "   ! $($_.Line.Trim())" }
}
$env:JAVA_HOME = $java21; Remove-Item Env:JAVA_TOOL_OPTIONS
