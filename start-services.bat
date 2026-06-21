@echo off
echo ========================================
echo Starting Chaos Testing Platform Services
echo ========================================
echo.

echo [1/4] Starting Service C (Database Service) on port 8083...
start "Service-C" cmd /k "cd service-c && java -jar target/service-c-1.0.0.jar"
timeout /t 5

echo [2/4] Starting Service B on port 8082...
start "Service-B" cmd /k "cd service-b && java -jar target/service-b-1.0.0.jar"
timeout /t 3

echo [3/4] Starting Service A (Entry Point) on port 8081...
start "Service-A" cmd /k "cd service-a && java -jar target/service-a-1.0.0.jar"
timeout /t 3

echo [4/4] Starting Trace API on port 8084...
start "Trace-API" cmd /k "cd trace-api && java -jar target/trace-api-1.0.0.jar"

echo.
echo ========================================
echo All services started!
echo ========================================
echo.
echo Service URLs:
echo   Service A:  http://localhost:8081
echo   Service B:  http://localhost:8082
echo   Service C:  http://localhost:8083
echo   Trace API:  http://localhost:8084
echo.
echo Test endpoint:
echo   curl http://localhost:8081/api/a/process?data=hello
echo.
pause
