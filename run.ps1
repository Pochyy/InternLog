#Requires -Version 5.1

$ErrorActionPreference = 'Stop'

$root = $PSScriptRoot
$backend = Join-Path $root 'backend'
$frontend = Join-Path $root 'frontend'
$backendEnv = Join-Path $backend '.env'
$backendEnvExample = Join-Path $backend '.env.example'

if (-not (Test-Path (Join-Path $frontend 'node_modules'))) {
  throw 'Frontend dependencies are missing. Install them only after authorizing downloads.'
}

if (-not (Test-Path $backendEnv)) {
  throw 'Configure backend/.env yourself using .env.example and the migration runbook. Do not start against an existing database before authorization.'
}

Write-Warning 'Starting a backend can modify its configured database. Confirm that the database is isolated or its use has been explicitly authorized.'
if ((Read-Host 'Type START to confirm') -cne 'START') { return }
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
