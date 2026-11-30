$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
Push-Location $root
try {
    if (-not (Test-Path ".env")) { throw "Run scripts/init-docker.ps1 first." }
    $db = docker compose ps --status running -q db
    if ($LASTEXITCODE -ne 0 -or -not $db) { throw "Start the StockFlow Docker stack first." }
    Write-Host "Adding fictional demo records to the Docker database only."
    Get-Content -Raw -Encoding UTF8 (Join-Path $PSScriptRoot "seed-demo.sql") |
        docker compose exec -T db psql -X -v ON_ERROR_STOP=1 -U stockflow_user -d stockflow
    if ($LASTEXITCODE -ne 0) { throw "Demo seed failed. The transaction was rolled back." }
    Write-Host "Demo setup complete. Refresh http://localhost:8088."
} finally { Pop-Location }
