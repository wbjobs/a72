@echo off
echo Starting PostgreSQL for Chaos Testing Platform...
docker-compose up -d postgres
echo Waiting for PostgreSQL to be ready...
timeout /t 15
echo PostgreSQL started successfully!
echo.
echo Connection info:
echo   URL: jdbc:postgresql://localhost:5432/chaosdb
echo   User: chaosuser
echo   Password: chaospass
echo.
