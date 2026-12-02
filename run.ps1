#Requires -Version 5.1

$ErrorActionPreference = 'Stop'

$root = $PSScriptRoot
$backend = Join-Path $root 'backend'
$frontend = Join-Path $root 'frontend'
$backendEnv = Join-Path $backend '.env'
$backendEnvExample = Join-Path $backend '.env.example'

function Ensure-Dependencies {
  param(
    [Parameter(Mandatory = $true)][string]$Path,
    [Parameter(Mandatory = $true)][string]$Name
  )

  if (-not (Test-Path (Join-Path $Path 'node_modules'))) {
    Write-Host "Installing $Name dependencies..." -ForegroundColor Cyan
    Push-Location $Path
    try {
      npm install
    } finally {
      Pop-Location
    }
  }
}

Ensure-Dependencies -Path $backend -Name 'backend'
Ensure-Dependencies -Path $frontend -Name 'frontend'

if (-not (Test-Path $backendEnv)) {
  Copy-Item $backendEnvExample $backendEnv
  Write-Host 'Created backend/.env from backend/.env.example.' -ForegroundColor Yellow
  Write-Host 'Set JWT_SECRET and, for live AI, GEMINI_API_KEY before using the app.' -ForegroundColor Yellow
}

Write-Host 'Starting InternLog backend and frontend...' -ForegroundColor Green
Start-Process powershell -ArgumentList @(
  '-NoExit',
  '-Command',
  "Set-Location -LiteralPath '$backend'; npm start"
)
Start-Process powershell -ArgumentList @(
  '-NoExit',
  '-Command',
  "Set-Location -LiteralPath '$frontend'; npm run dev"
)

Start-Sleep -Seconds 2

Write-Host ''
Write-Host 'InternLog is starting:' -ForegroundColor Green
Write-Host '  Frontend: http://localhost:5173'
Write-Host '  Backend:  http://localhost:5000'
Write-Host '  Health:   http://localhost:5000/api/health'
Write-Host ''
Write-Host 'For setup details, see docs/RUNNING.md.' -ForegroundColor Cyan
