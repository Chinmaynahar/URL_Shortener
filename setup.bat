@echo off
setlocal

echo =====================================
echo    Starting Script
echo =====================================
echo.

REM Stop existing containers
echo Stopping old containers...
docker compose down

REM Save root directory
set ROOT_DIR=%cd%

echo.
echo Building analytics_service...
cd /d "%ROOT_DIR%\AnalyticsService"
cmd /c mvn clean package -DskipTests
if errorlevel 1 goto error
cd /d "%ROOT_DIR%"

echo.
echo Building key_generation_service...
cd /d "%ROOT_DIR%\Key_Generation_Service"
cmd /c mvn clean package -DskipTests
if errorlevel 1 goto error
cd /d "%ROOT_DIR%"

echo.
echo Building url_shortener_main_service...
cd /d "%ROOT_DIR%\URLShortener\url_shortener"
cmd /c mvn clean package -DskipTests
if errorlevel 1 goto error
cd /d "%ROOT_DIR%"

echo.
echo Starting Docker containers...
docker compose up --build -d
if errorlevel 1 goto error

echo.
echo =====================================
echo   All services started successfully
echo =====================================
echo.

docker ps
pause
exit /b

:error
echo.
echo ❌ Deployment failed. Check errors above.
pause
exit /b 1