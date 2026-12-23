param(
  [switch]$Postgres   # default = zero-setup local mode (no PostgreSQL needed) with demo data
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $MyInvocation.MyCommand.Path

if (-not $env:JAVA_HOME -and (Test-Path "C:\Program Files\Java\jdk-17")) {
  $env:JAVA_HOME = "C:\Program Files\Java\jdk-17"
}
$mvn = if (Get-Command mvn -ErrorAction SilentlyContinue) { "mvn" } else { Join-Path $root ".tools\apache-maven-3.9.9\bin\mvn.cmd" }
$profiles = if ($Postgres) { "dev" } else { "dev,local,demo" }

Write-Host "Starting backend (profiles: $profiles) ..." -ForegroundColor Green
Start-Process powershell -ArgumentList "-NoExit", "-Command", `
  "`$env:JAVA_HOME='$env:JAVA_HOME'; `$env:SPRING_PROFILES_ACTIVE='$profiles'; Set-Location '$root'; & '$mvn' '-Dmaven.repo.local=.tools\m2' -f backend\pom.xml spring-boot:run"

# Wait until the API really answers, so the UI never shows 'Request failed (500)' on a half-started server.
$up = $false
for ($i = 0; $i -lt 90; $i++) {
  Start-Sleep -Seconds 2
  try { Invoke-RestMethod -Uri "http://localhost:8080/api/meta" -TimeoutSec 2 | Out-Null; $up = $true; break } catch {}
}
if (-not $up) {
  Write-Host "Backend did not start. Read the backend window for the error (PostgreSQL down / wrong DB_PASSWORD / port 8080 busy)." -ForegroundColor Red
  exit 1
}
Write-Host "Backend is UP on http://localhost:8080" -ForegroundColor Green

Write-Host "Starting frontend on http://localhost:5173 ..." -ForegroundColor Green
Start-Process powershell -ArgumentList "-NoExit", "-Command", "Set-Location '$root\frontend'; npm run dev"
