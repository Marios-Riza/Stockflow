$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$path = Join-Path $root ".env"
if (Test-Path $path) {
    Write-Host ".env already exists. Keeping existing credentials."
    return
}
function New-Secret([int]$bytes) {
    $buffer = New-Object byte[] $bytes
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($buffer) } finally { $rng.Dispose() }
    [Convert]::ToBase64String($buffer)
}
$db = New-Secret 24
$jwt = New-Secret 32
$admin = New-Secret 24
$lines = @(
    "STOCKFLOW_DOCKER_DB_PASSWORD=$db",
    "STOCKFLOW_DOCKER_JWT_SECRET=$jwt",
    "STOCKFLOW_DOCKER_ADMIN_EMAIL=admin@stockflow.local",
    "STOCKFLOW_DOCKER_ADMIN_PASSWORD=$admin",
    "STOCKFLOW_DOCKER_DOCS_ENABLED=true"
)
# CreateNew refuses to overwrite an existing credentials file.
$stream = [System.IO.File]::Open($path, [System.IO.FileMode]::CreateNew)
try {
    $writer = New-Object System.IO.StreamWriter($stream, [System.Text.UTF8Encoding]::new($false))
    try { $writer.WriteLine(($lines -join "`n")) } finally { $writer.Dispose() }
} finally { $stream.Dispose() }
Write-Host "Created local .env with random credentials. Open it privately to read STOCKFLOW_DOCKER_ADMIN_PASSWORD. Never commit or share the file."
