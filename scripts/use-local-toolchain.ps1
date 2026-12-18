# Dot-source this script. Changes apply only to the current process.
$onyxRoot = Split-Path -Parent $PSScriptRoot
$onyxTools = Join-Path $onyxRoot '.build-tools'
$onyxLlvm = Join-Path $onyxTools 'llvm/bin'
$onyxSysroot = Join-Path $onyxTools 'winsysroot'
$onyxCrt = Get-ChildItem -LiteralPath (Join-Path $onyxSysroot 'VC/Tools/MSVC') -Directory | Sort-Object Name -Descending | Select-Object -First 1
$onyxSdk = Get-ChildItem -LiteralPath (Join-Path $onyxSysroot 'Windows Kits/10/Include') -Directory | Sort-Object Name -Descending | Select-Object -First 1
if (!$onyxCrt -or !$onyxSdk -or !(Test-Path -LiteralPath (Join-Path $onyxLlvm 'lld-link.exe'))) { throw 'Local LLVM/SDK toolchain is incomplete. Run bootstrap-local-toolchain.mjs and xwin splat first.' }
$env:Path = "$onyxLlvm;$env:USERPROFILE/.cargo/bin;$env:Path"
$env:CC = Join-Path $onyxLlvm 'clang-cl.exe'
$env:CXX = $env:CC
$env:AR = Join-Path $onyxLlvm 'llvm-lib.exe'
$env:RC = Join-Path $onyxLlvm 'llvm-rc.exe'
$env:CARGO_TARGET_X86_64_PC_WINDOWS_MSVC_LINKER = Join-Path $onyxLlvm 'lld-link.exe'
$env:INCLUDE = (@((Join-Path $onyxCrt.FullName 'include')) + @('ucrt','shared','um','winrt').ForEach({Join-Path $onyxSdk.FullName $_})) -join ';'
$onyxSdkLib = Join-Path $onyxSysroot "Windows Kits/10/Lib/$($onyxSdk.Name)"
$env:LIB = @((Join-Path $onyxCrt.FullName 'lib/x64'),(Join-Path $onyxSdkLib 'ucrt/x64'),(Join-Path $onyxSdkLib 'um/x64')) -join ';'
$env:CARGO_TARGET_DIR = Join-Path $onyxRoot 'target'
$env:CARGO_BUILD_JOBS = '4'
