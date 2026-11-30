$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$base = "http://127.0.0.1:18080"
$path = Join-Path $root ".env"
$accountsPath = Join-Path $root ".env.demo-accounts"
function Read-Values($file) {
    $values = @{}
    foreach ($line in Get-Content -LiteralPath $file) {
        if ($line -match '^([A-Z_]+)=(.*)$') { $values[$Matches[1]] = $Matches[2] }
    }
    return $values
}
function New-Password {
    $bytes = New-Object byte[] 24
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
    [Convert]::ToBase64String($bytes)
}
function Api($method, $route, $body = $null, $token = $null) {
    $params = @{ Uri = "$base$route"; Method = $method; ErrorAction = "Stop" }
    if ($null -ne $body) { $params.ContentType = "application/json"; $params.Body = ($body | ConvertTo-Json -Depth 8 -Compress) }
    if ($token) { $params.Headers = @{ Authorization = "Bearer $token" } }
    $result = Invoke-RestMethod @params
    return $result
}
Push-Location $root
$temp = Join-Path ([System.IO.Path]::GetTempPath()) ("stockflow-art-" + [guid]::NewGuid().ToString("N"))
$client = $null
$admin = $null
try {
    if (-not (Test-Path $path)) { throw "Run scripts/init-docker.ps1 first." }
    $db = docker compose ps --status running -q backend
    if ($LASTEXITCODE -ne 0 -or -not $db) { throw "Start the Docker stack first." }
    $envValues = Read-Values $path
    $admin = Api POST "/api/auth/login" @{email=$envValues.STOCKFLOW_DOCKER_ADMIN_EMAIL;password=$envValues.STOCKFLOW_DOCKER_ADMIN_PASSWORD}
    if ($admin.account.role -ne "ADMIN") { throw "Docker administrator required." }
    $products = @(Api GET "/api/products")
    $demo = @($products | Where-Object { $_.sku -match '^DEMO-(00[1-9]|0[1-3][0-9]|040)$' })
    if ($demo.Count -ne 40) { throw "Expected 40 active demo products. Run seed-demo.ps1 first and restore any archived demo products." }
    $missing = @($demo | Where-Object { -not $_.hasImage })
    if ($missing.Count -gt 0) {
        & java "-Djava.awt.headless=true" (Join-Path $PSScriptRoot "DemoArtwork.java") $temp
        if ($LASTEXITCODE -ne 0) { throw "Could not generate PNG illustrations. Java 21 is required." }
        Add-Type -AssemblyName System.Net.Http
        $client = [System.Net.Http.HttpClient]::new()
        $client.DefaultRequestHeaders.Authorization = [System.Net.Http.Headers.AuthenticationHeaderValue]::new("Bearer", $admin.accessToken)
        foreach ($product in $missing) {
            $file = Join-Path $temp ($product.sku + ".png")
            $form = [System.Net.Http.MultipartFormDataContent]::new()
            try {
                $part = [System.Net.Http.ByteArrayContent]::new([System.IO.File]::ReadAllBytes($file))
                $part.Headers.ContentType = [System.Net.Http.Headers.MediaTypeHeaderValue]::new("image/png")
                $form.Add($part, "file", ($product.sku + ".png"))
                $response = $client.PostAsync("$base/api/products/$($product.id)/image", $form).GetAwaiter().GetResult()
                try {
                    if (-not $response.IsSuccessStatusCode) { throw "Image upload failed for $($product.sku): HTTP $([int]$response.StatusCode)" }
                } finally { $response.Dispose() }
                Write-Host "Uploaded illustration for $($product.sku)"
            } finally { $form.Dispose() }
        }
    }
    if (-not (Test-Path $accountsPath)) {
        $managerPassword = New-Password
        $customerPassword = New-Password
        $lines = @("DEMO_MANAGER_EMAIL=demo-manager@example.test", "DEMO_MANAGER_PASSWORD=$managerPassword",
                   "DEMO_CUSTOMER_EMAIL=demo-shopper@example.test", "DEMO_CUSTOMER_PASSWORD=$customerPassword")
        $stream = [System.IO.File]::Open($accountsPath, [System.IO.FileMode]::CreateNew)
        try {
            $writer = [System.IO.StreamWriter]::new($stream, [System.Text.UTF8Encoding]::new($false))
            try { $writer.WriteLine(($lines -join [Environment]::NewLine)) } finally { $writer.Dispose() }
        } finally { $stream.Dispose() }
    }
    $creds = Read-Values $accountsPath
    $employees = @(Api GET "/api/admin/employees" $null $admin.accessToken)
    if (-not ($employees | Where-Object { $_.email -eq $creds.DEMO_MANAGER_EMAIL })) {
        $null = Api POST "/api/admin/managers" @{email=$creds.DEMO_MANAGER_EMAIL;password=$creds.DEMO_MANAGER_PASSWORD} $admin.accessToken
    }
    $manager = Api POST "/api/auth/login" @{email=$creds.DEMO_MANAGER_EMAIL;password=$creds.DEMO_MANAGER_PASSWORD}
    if ($manager.account.role -ne "MANAGER") { throw "Unexpected demo manager role." }
    $null = Api POST "/api/auth/logout" $null $manager.accessToken
    try {
        $null = Api POST "/api/auth/register" @{firstName="Demo";lastName="Shopper";email=$creds.DEMO_CUSTOMER_EMAIL;password=$creds.DEMO_CUSTOMER_PASSWORD}
    } catch {
        if ($null -eq $_.Exception.Response -or [int]$_.Exception.Response.StatusCode -ne 409) { throw }
    }
    $customer = Api POST "/api/auth/login" @{email=$creds.DEMO_CUSTOMER_EMAIL;password=$creds.DEMO_CUSTOMER_PASSWORD}
    if ($customer.account.role -ne "CUSTOMER") { throw "Unexpected demo customer role." }
    $null = Api POST "/api/auth/logout" $null $customer.accessToken
    Write-Host "Demo setup complete: 40 product illustrations and verified manager/customer accounts."
    Write-Host "Open .env.demo-accounts privately to read the random login passwords. Do not share or commit it."
} finally {
    if ($null -ne $client) { $client.Dispose() }
    if ($null -ne $admin) { try { $null = Api POST "/api/auth/logout" $null $admin.accessToken } catch { } }
    if (Test-Path $temp) { Remove-Item -Recurse -Force -LiteralPath $temp }
    Pop-Location
}
