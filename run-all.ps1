# Robust Supervisor Script for All Hospitality Microservices & Frontend
$rootDir = "D:\KLU\SOAP\PROJECT"
$envFile = Join-Path $rootDir ".env"
if (Test-Path $envFile) {
    Get-Content $envFile | ForEach-Object {
        $line = $_.Trim().TrimStart([char]0xFEFF)
        if ($line -and -not $line.StartsWith("#") -and $line.Contains("=")) {
            $parts = $line.Split("=", 2)
            [Environment]::SetEnvironmentVariable($parts[0].Trim(), $parts[1].Trim(), "Process")
        }
    }
}
$logDir = Join-Path $rootDir "logs"
if (-not (Test-Path $logDir)) {
    New-Item -ItemType Directory -Path $logDir | Out-Null
}

function Start-ServiceProcess($name, $jarPath, $port) {
    Write-Host "Starting $name (Port $port)..." -ForegroundColor Yellow
    $outLog = Join-Path $logDir "$name.log"
    $errLog = Join-Path $logDir "$name.err.log"
    $fullJar = Join-Path $rootDir $jarPath
    $p = Start-Process -FilePath "java" -ArgumentList "-jar `"$fullJar`"" -WorkingDirectory $rootDir -RedirectStandardOutput $outLog -RedirectStandardError $errLog -PassThru
    return $p
}

function Wait-ForPort($port, $name, $timeoutSec = 120) {
    $sw = [System.Diagnostics.Stopwatch]::StartNew()
    while ($sw.Elapsed.TotalSeconds -lt $timeoutSec) {
        try {
            $tcp = [System.Net.Sockets.TcpClient]::new()
            $connect = $tcp.BeginConnect("127.0.0.1", $port, $null, $null)
            $success = $connect.AsyncWaitHandle.WaitOne(500, $false)
            if ($success -and $tcp.Connected) {
                $tcp.EndConnect($connect)
                $tcp.Close()
                Write-Host "  -> $name is ready on port $port!" -ForegroundColor Green
                return $true
            }
            $tcp.Close()
        } catch {
            # Port not yet open
        }
        Start-Sleep -Milliseconds 1000
    }
    Write-Host "  -> WARNING: $name on port $port did not respond within $timeoutSec seconds." -ForegroundColor Red
    return $false
}

Write-Host "`n=======================================================" -ForegroundColor Cyan
Write-Host " LAUNCHING ALL HOSPITALITY MICROSERVICES & FRONTEND     " -ForegroundColor Cyan
Write-Host "=======================================================`n" -ForegroundColor Cyan

# 1. Eureka Server
$pEureka = Start-ServiceProcess "eureka-server" "eureka-server\target\eureka-server-1.0.0.jar" 8761
Wait-ForPort 8761 "Eureka Server" 90

# 2. Domain Microservices
$pUser = Start-ServiceProcess "user-service" "user-service\target\user-service-1.0.0.jar" 8081
$pProperty = Start-ServiceProcess "property-service" "property-service\target\property-service-1.0.0.jar" 8082
$pRoom = Start-ServiceProcess "room-service" "room-service\target\room-service-1.0.0.jar" 8083
$pBooking = Start-ServiceProcess "booking-service" "booking-service\target\booking-service-1.0.0.jar" 8084
$pNotif = Start-ServiceProcess "notification-service" "notification-service\target\notification-service-1.0.0.jar" 8085
$pAi = Start-ServiceProcess "ai-recommendation-service" "ai-recommendation-service\target\ai-recommendation-service-1.0.0.jar" 8086

# Wait for domain services
Wait-ForPort 8081 "User Service" 120
Wait-ForPort 8082 "Property Service" 120
Wait-ForPort 8083 "Room Service" 120
Wait-ForPort 8084 "Booking Service" 120
Wait-ForPort 8085 "Notification Service" 120
Wait-ForPort 8086 "AI Recommendation Service" 120

# 3. API Gateway
$pGateway = Start-ServiceProcess "api-gateway" "api-gateway\target\api-gateway-1.0.0.jar" 8090
Wait-ForPort 8090 "API Gateway" 60

# 4. Vite React Frontend
Write-Host "Starting Vite React Frontend (Port 5173)..." -ForegroundColor Yellow
$frontendDir = Join-Path $rootDir "frontend"
$feOut = Join-Path $logDir "frontend.log"
$feErr = Join-Path $logDir "frontend.err.log"
$pFe = Start-Process -FilePath "cmd.exe" -ArgumentList "/c npm run dev" -WorkingDirectory $frontendDir -RedirectStandardOutput $feOut -RedirectStandardError $feErr -PassThru
Wait-ForPort 5173 "React Frontend" 30

Write-Host "`n=======================================================" -ForegroundColor Cyan
Write-Host " ALL SERVICES ARE RUNNING AND READY FOR TESTING!      " -ForegroundColor Green
Write-Host "=======================================================" -ForegroundColor Cyan
Write-Host "Eureka Dashboard : http://localhost:8761" -ForegroundColor Cyan
Write-Host "API Gateway      : http://localhost:8090" -ForegroundColor Cyan
Write-Host "React Frontend   : http://localhost:5173" -ForegroundColor Cyan
Write-Host "User Service     : http://localhost:8081" -ForegroundColor Cyan
Write-Host "Property Service : http://localhost:8082" -ForegroundColor Cyan
Write-Host "Room Service     : http://localhost:8083" -ForegroundColor Cyan
Write-Host "Booking Service  : http://localhost:8084" -ForegroundColor Cyan
Write-Host "Notification Svc : http://localhost:8085" -ForegroundColor Cyan
Write-Host "AI Assistant Svc : http://localhost:8086" -ForegroundColor Cyan
Write-Host "=======================================================`n" -ForegroundColor Cyan

Write-Host "All processes are active in background. Run .\stop-all-services.ps1 to stop all.`n" -ForegroundColor Green

$processes = @($pEureka, $pUser, $pProperty, $pRoom, $pBooking, $pNotif, $pAi, $pGateway, $pFe)
$processes | Wait-Process
