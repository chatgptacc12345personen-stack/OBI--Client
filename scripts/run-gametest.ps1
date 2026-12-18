# Runs the mod's client game tests quietly next to other games: window on the second monitor, no focus
# taken, game process at low priority. Usage: .\scripts\run-gametest.ps1 -Only round7 -Img "dir1;dir2"
param(
    [string]$Only = "round7",
    [string]$Img = "",
    [string]$WinPos = "-967,300"
)
$ErrorActionPreference = "Stop"
$mod = Join-Path $PSScriptRoot "..\mods\onyx-cosmetics" | Resolve-Path
$env:ONYX_ONLY = $Only
$env:ONYX_IMG = $Img
$env:ONYX_WINPOS = $WinPos
$env:ONYX_NOFOCUS = "1"
$out = Join-Path $env:TEMP "obi-gametest.out"
$err = Join-Path $env:TEMP "obi-gametest.err"
$p = Start-Process -FilePath (Join-Path $mod "gradlew.bat") -ArgumentList "runClientGameTest", "-q" -WorkingDirectory $mod `
    -NoNewWindow -PassThru -RedirectStandardOutput $out -RedirectStandardError $err
try {
    (Get-Process -Id $p.Id).PriorityClass = "BelowNormal"
} catch {}
while (-not $p.HasExited) {
    # the game itself runs in a java process started by Gradle: keep it below normal priority
    Get-CimInstance Win32_Process -Filter "Name='java.exe' or Name='javaw.exe'" |
        Where-Object { $_.CommandLine -match "clientGameTest|fabric.client.gametest" } |
        ForEach-Object {
            try {
                $gp = Get-Process -Id $_.ProcessId
                if ($gp.PriorityClass -ne "BelowNormal") { $gp.PriorityClass = "BelowNormal" }
            } catch {}
        }
    Start-Sleep -Milliseconds 1500
}
Remove-Item Env:ONYX_ONLY, Env:ONYX_IMG, Env:ONYX_WINPOS, Env:ONYX_NOFOCUS -ErrorAction SilentlyContinue
Get-Content $err | Select-String "Fehler|FAILED|Exception in" | Select-Object -First 10
Get-ChildItem (Join-Path $mod "build\run\clientGameTest\screenshots") | Select-Object -ExpandProperty Name
