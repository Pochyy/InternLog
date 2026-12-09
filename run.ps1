#Requires -Version 5.1

$ErrorActionPreference = 'Stop'

$root = $PSScriptRoot
$backend = Join-Path $root 'backend'
$frontend = Join-Path $root 'frontend'
$backendEnv = Join-Path $backend '.env'
$backendEnvExample = Join-Path $backend '.env.example'

if (-not (Test-Path (Join-Path $frontend 'node_modules'))) {
  Write-Host 'Installing frontend dependencies...' -ForegroundColor Cyan
  Push-Location $frontend
  try {
    npm install
  } finally {
    Pop-Location
  }
}

if (-not (Test-Path $backendEnv)) {
  Copy-Item $backendEnvExample $backendEnv
  Write-Host 'Created backend/.env from backend/.env.example.' -ForegroundColor Yellow
  Write-Host 'Set JWT_SECRET and, for live AI/email/Google, the provider keys before using the app.' -ForegroundColor Yellow
}

Write-Host 'Starting InternLog Spring Boot backend and Vite frontend...' -ForegroundColor Green
Start-Process powershell -ArgumentList @(
  '-NoExit',
  '-Command',
  "Set-Location -LiteralPath '$backend'; .\mvnw.cmd spring-boot:run"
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
