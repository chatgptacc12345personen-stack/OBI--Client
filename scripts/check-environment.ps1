$ErrorActionPreference = 'Stop'
$tools = @('node', 'npm', 'cargo', 'rustc', 'java', 'git')
foreach ($tool in $tools) {
    $command = Get-Command $tool -ErrorAction SilentlyContinue
    if ($command) { Write-Output "$tool : $($command.Source)" }
    else { Write-Warning "$tool fehlt im PATH. Nach Installation ein neues Terminal öffnen." }
}
$vswhere = Join-Path ${env:ProgramFiles(x86)} 'Microsoft Visual Studio/Installer/vswhere.exe'
if (Test-Path -LiteralPath $vswhere) {
    $compiler = & $vswhere -latest -products '*' -requires Microsoft.VisualStudio.Component.VC.Tools.x86.x64 -find 'VC/Tools/MSVC/**/bin/Hostx64/x64/cl.exe'
    if ($compiler) { Write-Output "MSVC: $compiler" } else { Write-Warning 'Visual C++ Workload fehlt.' }
} else { Write-Warning 'Visual Studio Build Tools fehlen. Desktopentwicklung mit C++ und Windows SDK installieren.' }
