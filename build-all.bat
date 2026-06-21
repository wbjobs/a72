@echo off
echo ========================================
echo Building Chaos Testing Platform
echo ========================================
echo.

echo [1/6] Building chaos-common...
cd chaos-common
call mvn clean install -DskipTests
if errorlevel 1 goto error
cd ..

echo [2/6] Building chaos-mybatis-interceptor...
cd chaos-mybatis-interceptor
call mvn clean install -DskipTests
if errorlevel 1 goto error
cd ..

echo [3/6] Building service-a...
cd service-a
call mvn clean package -DskipTests
if errorlevel 1 goto error
cd ..

echo [4/6] Building service-b...
cd service-b
call mvn clean package -DskipTests
if errorlevel 1 goto error
cd ..

echo [5/6] Building service-c...
cd service-c
call mvn clean package -DskipTests
if errorlevel 1 goto error
cd ..

echo [6/6] Building trace-api...
cd trace-api
call mvn clean package -DskipTests
if errorlevel 1 goto error
cd ..

echo.
echo ========================================
echo Build completed successfully!
echo ========================================
echo.
echo Run 'start-services.bat' to start all services.
goto end

:error
echo.
echo ========================================
echo Build failed!
echo ========================================
exit /b 1

:end
