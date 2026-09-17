$ports = @(8761, 8080, 8081, 8082, 8083, 8084, 8085, 5173)
$names = @{
    8761 = "Eureka Server"
    8080 = "API Gateway"
    8081 = "User Service"
    8082 = "Property Service"
    8083 = "Room Service"
    8084 = "Booking Service"
    8085 = "Notification Service"
    5173 = "Vite React Frontend"
}

Write-Host "`n=== VERIFYING ALL MICROSERVICE URLS & STATUS PAGES ===" -ForegroundColor Cyan
$allOk = $true
foreach ($p in $ports) {
    $url = "http://localhost:$p/"
    try {
        $res = Invoke-WebRequest -Uri $url -UseBasicParsing -TimeoutSec 5
        Write-Host ("[PASS] Port $p (" + $names[$p] + ") -> HTTP " + $res.StatusCode + " OK") -ForegroundColor Green
    } catch {
        Write-Host ("[FAIL] Port $p (" + $names[$p] + ") -> " + $_.Exception.Message) -ForegroundColor Red
        $allOk = $false
    }
}

if ($allOk) {
    Write-Host "`n>>> ALL 8 SERVICES ARE HEALTHY AND ACCESSIBLE ON LOCALHOST! <<<" -ForegroundColor Green
} else {
    Write-Host "`n>>> SOME SERVICES FAILED TO RESPOND! <<<" -ForegroundColor Red
}
