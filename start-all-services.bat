@echo off
echo ===================================================
echo Starting Multi-Property Hospitality Reservation System
echo ===================================================

echo Starting Eureka Server (:8761)...
start "Eureka Server [8761]" cmd /c "java -jar eureka-server\target\eureka-server-1.0.0.jar"
timeout /t 10

echo Starting User Service (:8081)...
start "User Service [8081]" cmd /c "java -jar user-service\target\user-service-1.0.0.jar"

echo Starting Property Service (:8082)...
start "Property Service [8082]" cmd /c "java -jar property-service\target\property-service-1.0.0.jar"

echo Starting Room Service (:8083)...
start "Room Service [8083]" cmd /c "java -jar room-service\target\room-service-1.0.0.jar"

echo Starting Booking Service (:8084)...
start "Booking Service [8084]" cmd /c "java -jar booking-service\target\booking-service-1.0.0.jar"

echo Starting Notification Service (:8085)...
start "Notification Service [8085]" cmd /c "java -jar notification-service\target\notification-service-1.0.0.jar"

timeout /t 10

echo Starting API Gateway (:8090)...
start "API Gateway [8090]" cmd /c "java -jar api-gateway\target\api-gateway-1.0.0.jar"

timeout /t 5

echo Starting React Frontend (:5173)...
cd frontend
start "React Frontend [5173]" cmd /c "npm run dev"
cd ..

echo ===================================================
echo All microservices and frontend launched!
echo Eureka Dashboard: http://localhost:8761
echo API Gateway:      http://localhost:8090
echo Frontend UI:      http://localhost:5173
echo ===================================================
pause
