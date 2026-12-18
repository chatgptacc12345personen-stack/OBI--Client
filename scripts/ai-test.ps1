# Starts the ONYX launcher in dev mode with the local Studio AI (test build, not an installer).
# Usage: .\scripts\ai-test.ps1  [-AiDir C:\path\to\onyx-ai]
param([string]$AiDir = "$env:USERPROFILE\Documents\ONYX-AI-Lab\onyx-ai")
$ErrorActionPreference = 'Stop'
if (-not (Test-Path (Join-Path $AiDir 'onyx-ai.json'))) { throw "AI package not found: $AiDir" }
. "$PSScriptRoot\use-local-toolchain.ps1"
$env:ONYX_AI_DIR = $AiDir
Set-Location "$PSScriptRoot\..\apps\launcher"
npm run tauri dev
