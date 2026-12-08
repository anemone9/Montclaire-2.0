param(
    [string]$BaseUrl = 'http://localhost:8080',
    [int]$Quantity = 4
)

$ErrorActionPreference = 'Stop'
$taskApi = $BaseUrl.TrimEnd('/') + '/api'
$taskCsrf = Invoke-RestMethod -Uri "$taskApi/auth/csrf" -SessionVariable taskSession
$taskHeaders = @{ $taskCsrf.headerName = $taskCsrf.token }
$taskLogin = @{ username = 'customer'; password = 'COMP5348' } | ConvertTo-Json
Invoke-RestMethod -Uri "$taskApi/auth/login" -Method Post -WebSession $taskSession `
    -Headers $taskHeaders -ContentType 'application/json' -Body $taskLogin | Out-Null

# Authentication rotates the session and CSRF token. Fetch a new token before another POST.
$taskCsrf = Invoke-RestMethod -Uri "$taskApi/auth/csrf" -WebSession $taskSession
$taskHeaders = @{ $taskCsrf.headerName = $taskCsrf.token }
try {
    $taskProducts = Invoke-RestMethod -Uri "$taskApi/products" -WebSession $taskSession
    $taskProduct = $taskProducts | Where-Object name -eq 'The Summit' | Select-Object -First 1
    if (-not $taskProduct) { throw 'The Summit demo product was not found.' }
    if ($taskProduct.availableQuantity -lt $Quantity) {
        throw "The Summit has only $($taskProduct.availableQuantity) available. Use a smaller -Quantity or restart the disposable demo."
    }
    $taskBody = @{
        productId = $taskProduct.id
        quantity = $Quantity
        deliveryAddress = '1 Demo Street, Sydney NSW'
    } | ConvertTo-Json
    $taskOrder = Invoke-RestMethod -Uri "$taskApi/orders" -Method Post -WebSession $taskSession `
        -Headers $taskHeaders -ContentType 'application/json' -Body $taskBody
    $taskReadback = Invoke-RestMethod -Uri "$taskApi/orders/$($taskOrder.id)" -WebSession $taskSession
    $taskAllocated = ($taskReadback.allocations | Measure-Object quantity -Sum).Sum
    if ($taskReadback.status -ne 'STOCK_RESERVED' -or $taskAllocated -ne $Quantity) {
        throw 'Order readback did not match the requested reservation.'
    }
    if ($Quantity -gt 3 -and $taskReadback.allocations.Count -lt 2) {
        throw 'The Summit reservation was expected to use both warehouses for this quantity.'
    }
    [PSCustomObject]@{
        OrderId = $taskReadback.id
        Status = $taskReadback.status
        StockStatus = $taskReadback.stockStatus
        Quantity = $taskAllocated
        Warehouses = $taskReadback.allocations.Count
        TotalAmount = $taskReadback.totalAmount
    } | Format-List
    Write-Output 'PASS: login, product browsing, order placement and owned-order readback.'
} finally {
    Invoke-RestMethod -Uri "$taskApi/auth/logout" -Method Post -WebSession $taskSession -Headers $taskHeaders | Out-Null
}
