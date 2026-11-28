# PowerShell Script to Stop All Hospitality Microservices & Frontend
Write-Host "Stopping all running hospitality microservices and frontend..." -ForegroundColor Yellow

$ports = @(8761, 8090, 8080, 8081, 8082, 8083, 8084, 8085, 5173)

foreach ($port in $ports) {
    $conns = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue
    if ($conns) {
        foreach ($conn in $conns) {
            $pidToKill = $conn.OwningProcess
            Write-Host "Stopping process on port $port (PID: $pidToKill)..." -ForegroundColor Red
            Stop-Process -Id $pidToKill -Force -ErrorAction SilentlyContinue
        }
    }
}

Write-Host "`nAll services successfully stopped." -ForegroundColor Green
