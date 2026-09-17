# PowerShell Startup Script for Hospitality System
Write-Host "===================================================" -ForegroundColor Cyan
Write-Host "Starting Multi-Property Hospitality Reservation System" -ForegroundColor Cyan
Write-Host "===================================================" -ForegroundColor Cyan

Write-Host "1. Starting Eureka Server (Port 8761)..." -ForegroundColor Yellow
Start-Process java -ArgumentList "-jar", "eureka-server\target\eureka-server-1.0.0.jar"
Start-Sleep -Seconds 10

Write-Host "2. Starting User Service (Port 8081)..." -ForegroundColor Yellow
Start-Process java -ArgumentList "-jar", "user-service\target\user-service-1.0.0.jar"

Write-Host "3. Starting Property Service (Port 8082)..." -ForegroundColor Yellow
Start-Process java -ArgumentList "-jar", "property-service\target\property-service-1.0.0.jar"

Write-Host "4. Starting Room Service (Port 8083)..." -ForegroundColor Yellow
Start-Process java -ArgumentList "-jar", "room-service\target\room-service-1.0.0.jar"

Write-Host "5. Starting Booking Service (Port 8084)..." -ForegroundColor Yellow
Start-Process java -ArgumentList "-jar", "booking-service\target\booking-service-1.0.0.jar"

Write-Host "6. Starting Notification Service (Port 8085)..." -ForegroundColor Yellow
Start-Process java -ArgumentList "-jar", "notification-service\target\notification-service-1.0.0.jar"

Start-Sleep -Seconds 10

Write-Host "7. Starting API Gateway (Port 8080)..." -ForegroundColor Yellow
Start-Process java -ArgumentList "-jar", "api-gateway\target\api-gateway-1.0.0.jar"

Start-Sleep -Seconds 5

Write-Host "8. Starting React Frontend (Port 5173)..." -ForegroundColor Yellow
Start-Process cmd -ArgumentList "/c", "cd frontend && npm run dev"

Write-Host "`nAll services successfully initiated!" -ForegroundColor Green
Write-Host "Eureka Dashboard : http://localhost:8761" -ForegroundColor Cyan
Write-Host "API Gateway      : http://localhost:8080" -ForegroundColor Cyan
Write-Host "React Frontend   : http://localhost:5173" -ForegroundColor Cyan
