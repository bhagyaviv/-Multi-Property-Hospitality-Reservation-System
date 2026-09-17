@echo off
echo ===================================================
echo Stopping All Hospitality Microservices & Frontend
echo ===================================================

echo Terminating processes on ports: 8761, 8080, 8081, 8082, 8083, 8084, 8085, 5173...

for %%P in (8761 8080 8081 8082 8083 8084 8085 5173) do (
    for /f "tokens=5" %%a in ('netstat -aon ^| findstr ":%%P" ^| findstr "LISTENING"') do (
        echo Killing process on port %%P (PID: %%a)...
        taskkill /F /PID %%a 2>nul
    )
)

echo All services stopped.
pause
