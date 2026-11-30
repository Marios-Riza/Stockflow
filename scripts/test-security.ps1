param(
    [string]$BaseUrl = "http://localhost:8080",
    [string]$AdminEmail = "admin@stockflow.local"
)
$ErrorActionPreference = "Stop"
$secure = Read-Host "Administrator password" -AsSecureString
$adminPassword = [System.Net.NetworkCredential]::new("", $secure).Password
function CallApi($method, $path, $body = $null, $token = $null) {
    $params = @{ Uri = "$BaseUrl$path"; Method = $method; ErrorAction = "Stop" }
    if ($null -ne $body) { $params.ContentType = "application/json"; $params.Body = ($body | ConvertTo-Json -Depth 8 -Compress) }
    if ($token) { $params.Headers = @{ Authorization = "Bearer $token" } }
    Invoke-RestMethod @params
}
function Assert($condition, $message) {
    if (-not $condition) { throw "FAIL: $message" }
    Write-Host "PASS: $message"
}
function ExpectStatus($expected, [scriptblock]$action, $message) {
    try { $null = & $action }
    catch {
        $response = $_.Exception.Response
        if ($null -eq $response) { throw }
        if ([int]$response.StatusCode -ne $expected) { throw "FAIL: $message (expected $expected, got $([int]$response.StatusCode))" }
        Write-Host "PASS: $message"
        return
    }
    throw "FAIL: $message (expected HTTP $expected, request succeeded)"
}
function Login($email, $password) { CallApi POST "/api/auth/login" @{email=$email;password=$password} }
$tag = [guid]::NewGuid().ToString("N").Substring(0,12)
$pw = "Test-" + [guid]::NewGuid().ToString("N")
$newPw = "Changed-" + [guid]::NewGuid().ToString("N")
$emailA = "a-$tag@example.com"
$emailB = "b-$tag@example.com"
$managerEmail = "manager-$tag@example.com"

$null = CallApi GET "/api/products"
Write-Host "PASS: public product catalog"
ExpectStatus 401 { CallApi GET "/api/customers" } "anonymous customer list blocked"
$admin = Login $AdminEmail $adminPassword
$adminPassword = $null
Assert ($admin.account.role -eq "ADMIN") "administrator login"
$manager = CallApi POST "/api/admin/managers" @{email=$managerEmail;password=$pw} $admin.accessToken
$managerToken = (Login $managerEmail $pw).accessToken
Assert ($manager.role -eq "MANAGER") "administrator creates manager"
ExpectStatus 403 { CallApi GET "/api/admin/employees" $null $managerToken } "manager cannot administer employees"
$a = CallApi POST "/api/auth/register" @{firstName="Test";lastName="A";email=$emailA;password=$pw}
$b = CallApi POST "/api/auth/register" @{firstName="Test";lastName="B";email=$emailB;password=$pw}
Assert ($a.role -eq "CUSTOMER" -and $a.customerId -gt 0) "registration creates customer profile"
ExpectStatus 409 { CallApi POST "/api/auth/register" @{firstName="Test";lastName="A";email=$emailA;password=$pw} } "duplicate registration blocked"
ExpectStatus 401 { Login $emailA "incorrect-password" } "incorrect password rejected"
$tokenA = (Login $emailA $pw).accessToken
$tokenB = (Login $emailB $pw).accessToken
$profile = CallApi GET "/api/auth/me" $null $tokenA
Assert ($profile.customer.id -eq $a.customerId) "own profile"
ExpectStatus 403 { CallApi GET "/api/customers" $null $tokenA } "customer list protected"
ExpectStatus 403 { CallApi GET "/api/stock-movements" $null $tokenA } "stock history protected"
ExpectStatus 403 { CallApi POST "/api/admin/managers" @{email="forbidden-$tag@example.com";password=$pw} $tokenA } "customer cannot create managers"
$productBody = @{sku="SEC-$tag";name="Security test product";price=10;quantity=3}
ExpectStatus 403 { CallApi POST "/api/products" $productBody $tokenA } "customer cannot create products"
$product = CallApi POST "/api/products" $productBody $managerToken
Assert ($product.quantity -eq 3) "manager creates product"
$beforeEdit = CallApi GET "/api/products/$($product.id)"
$edit = @{sku=$product.sku;name=$product.name;price=$product.price;quantity=3;version=$beforeEdit.version}
# A genuine update increments the version.
$edit.name = "Updated security test product"
$edited = CallApi PUT "/api/products/$($product.id)" $edit $managerToken
Assert ($edited.version -gt $beforeEdit.version) "product version increments"
ExpectStatus 409 { CallApi PUT "/api/products/$($product.id)" $edit $managerToken } "stale product edit rejected"

$orderBody = @{customerId=$a.customerId;items=@(@{productId=$product.id;quantity=1})}
$key = [guid]::NewGuid().ToString()
function KeyedOrder($body) {
    Invoke-RestMethod -Uri "$BaseUrl/api/orders" -Method POST -ContentType "application/json" -Headers @{Authorization="Bearer $tokenA";"Idempotency-Key"=$key} -Body ($body | ConvertTo-Json -Depth 8 -Compress)
}
$order = KeyedOrder $orderBody
$retry = KeyedOrder $orderBody
Assert ($retry.id -eq $order.id) "idempotent checkout returns same order"
$afterRetry = CallApi GET "/api/products/$($product.id)"
Assert ($afterRetry.quantity -eq 2) "checkout retry deducts stock once"
ExpectStatus 409 { KeyedOrder @{customerId=$a.customerId;items=@(@{productId=$product.id;quantity=2})} } "same key with different items rejected"
Assert ($order.customerId -eq $a.customerId) "customer creates own order"
$movement = CallApi GET "/api/stock-movements?productId=$($product.id)&type=SALE_RESERVED&orderId=$($order.id)" $null $managerToken
Assert ($movement.totalElements -eq 1 -and $movement.content[0].actor.id -eq $a.id -and $movement.content[0].actor.email -eq $emailA -and $movement.content[0].actor.role -eq "CUSTOMER") "stock movement resolves customer actor"
ExpectStatus 403 { CallApi GET "/api/stock-movements" $null $tokenA } "actor details restricted to staff"
ExpectStatus 403 { CallApi GET "/api/orders/$($order.id)" $null $tokenB } "another customer's order protected"
ExpectStatus 403 { CallApi GET "/api/orders?customerId=$($a.customerId)" $null $tokenB } "another customer's order list protected"
ExpectStatus 403 { CallApi POST "/api/orders" @{customerId=$a.customerId;items=@(@{productId=$product.id;quantity=1})} $tokenB } "customer impersonation blocked"
ExpectStatus 403 { CallApi PATCH "/api/orders/$($order.id)/status" @{status="CONFIRMED"} $tokenA } "customer cannot confirm orders"
ExpectStatus 403 { CallApi POST "/api/orders/$($order.id)/cancel" $null $tokenB } "another customer's cancellation blocked"
$listB = CallApi GET "/api/orders" $null $tokenB
Assert ($listB.totalElements -eq 0) "customer order list scoped to owner"
$cancel = CallApi POST "/api/orders/$($order.id)/cancel" $null $tokenA
Assert ($cancel.status -eq "CANCELLED") "customer cancels own order"
$restored = CallApi GET "/api/products/$($product.id)"
Assert ($restored.quantity -eq 3) "cancellation restores stock"
ExpectStatus 409 { CallApi DELETE "/api/products/$($product.id)" $null $managerToken } "product with cancelled order history cannot be deleted"
ExpectStatus 403 { CallApi PATCH "/api/products/$($product.id)/archive" @{archived=$true} $tokenA } "customer cannot archive products"
$archived = CallApi PATCH "/api/products/$($product.id)/archive" @{archived=$true} $managerToken
Assert ($archived.archived -eq $true -and $archived.quantity -eq 3) "archive preserves stock"
ExpectStatus 404 { CallApi GET "/api/products/$($product.id)" } "archived product hidden from public detail"
$catalog = CallApi GET "/api/products/search?q=$($product.sku)"
Assert ($catalog.totalElements -eq 0) "archived product hidden from catalog search"
ExpectStatus 403 { CallApi GET "/api/products/manage/search?archived=true" $null $tokenA } "archive management staff only"
$archiveList = CallApi GET "/api/products/manage/search?archived=true&q=$($product.sku)" $null $managerToken
Assert ($archiveList.totalElements -eq 1) "staff can find archived product"
ExpectStatus 409 { CallApi POST "/api/orders" @{customerId=$a.customerId;items=@(@{productId=$product.id;quantity=1})} $tokenA } "archived product cannot be ordered"
$restoredProduct = CallApi PATCH "/api/products/$($product.id)/archive" @{archived=$false} $managerToken
Assert ($restoredProduct.archived -eq $false -and $restoredProduct.quantity -eq 3) "restore preserves stock"
ExpectStatus 401 { CallApi GET "/api/reports/overview" } "anonymous reporting blocked"
ExpectStatus 403 { CallApi GET "/api/reports/overview" $null $tokenA } "customer reporting blocked"
ExpectStatus 400 { CallApi GET "/api/reports/overview?from=2026-02-02&to=2026-01-01" $null $managerToken } "report rejects reversed dates"
$todayUtc = [DateTime]::UtcNow
$reportFrom = $todayUtc.AddDays(-1).ToString("yyyy-MM-dd")
$reportTo = $todayUtc.AddDays(1).ToString("yyyy-MM-dd")
$reportPath = "/api/reports/overview?from=$reportFrom&to=$reportTo"
$beforeReport = CallApi GET $reportPath $null $managerToken
$delivered = CallApi POST "/api/orders" @{customerId=$a.customerId;items=@(@{productId=$product.id;quantity=1})} $tokenA
foreach ($next in @("CONFIRMED","SHIPPED","DELIVERED")) {
    $null = CallApi PATCH "/api/orders/$($delivered.id)/status" @{status=$next} $managerToken
}
$afterReport = CallApi GET $reportPath $null $managerToken
Assert ([decimal]$afterReport.totals.delivered_sales -ge ([decimal]$beforeReport.totals.delivered_sales + 10)) "delivered order included in report"
Assert ($afterReport.totals.delivered_orders -ge ($beforeReport.totals.delivered_orders + 1)) "delivered order count updated"


$unused = CallApi POST "/api/products" @{sku="DEL-$tag";name="Deletion test product";price=1;quantity=1} $managerToken
$null = CallApi DELETE "/api/products/$($unused.id)" $null $managerToken
ExpectStatus 404 { CallApi GET "/api/products/$($unused.id)" } "unused product can be deleted"
$null = CallApi POST "/api/auth/logout" $null $tokenA
ExpectStatus 401 { CallApi GET "/api/auth/me" $null $tokenA } "logout revokes token"
$tokenA = (Login $emailA $pw).accessToken
$secondToken = (Login $emailA $pw).accessToken
$null = CallApi POST "/api/auth/change-password" @{currentPassword=$pw;newPassword=$newPw} $tokenA
ExpectStatus 401 { CallApi GET "/api/auth/me" $null $tokenA } "password change revokes current token"
ExpectStatus 401 { CallApi GET "/api/auth/me" $null $secondToken } "password change revokes other sessions"
ExpectStatus 401 { Login $emailA $pw } "old password rejected"
$null = Login $emailA $newPw
$null = CallApi PATCH "/api/admin/managers/$($manager.id)/active" @{active=$false} $admin.accessToken
ExpectStatus 401 { CallApi GET "/api/customers" $null $managerToken } "disabled manager token revoked"
$rateEmail = "rate-$tag@example.com"
foreach ($i in 1..8) { ExpectStatus 401 { Login $rateEmail "incorrect-password" } "invalid login attempt $i" }
ExpectStatus 429 { Login $rateEmail "incorrect-password" } "login throttled after eight requests"
Write-Host "All security smoke checks passed. Fictional test records remain in the local database."
