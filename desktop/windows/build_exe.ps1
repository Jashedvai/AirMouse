$ErrorActionPreference = "Stop"

Write-Host "Building AirMouseReceiver.exe..." -ForegroundColor Cyan

if (-not (Get-Command cargo -ErrorAction SilentlyContinue)) {
    Write-Host "Rust (cargo) not found. Installing via winget..." -ForegroundColor Yellow
    winget install --id Rustlang.Rustup -e --accept-package-agreements --accept-source-agreements
    $env:Path = "$env:USERPROFILE\.cargo\bin;$env:Path"
}

Push-Location $PSScriptRoot
try {
    cargo build --release
    $builtExe = Join-Path $PSScriptRoot "target\release\AirMouseReceiver.exe"
    $outExe = Join-Path $PSScriptRoot "AirMouseReceiver.exe"
    Copy-Item -Path $builtExe -Destination $outExe -Force
    Write-Host "Success: $outExe" -ForegroundColor Green
    Write-Host "Run .\AirMouseReceiver.exe and scan/paste the pairing link in AirMouse Android." -ForegroundColor Gray
} finally {
    Pop-Location
}
