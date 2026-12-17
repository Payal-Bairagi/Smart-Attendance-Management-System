@echo off
cd /d "%~dp0"
where java >nul 2>&1
if errorlevel 1 (
  echo Java 17 or later is required. Install Java and add it to PATH.
  pause
  exit /b 1
)
echo Starting Attendly at http://localhost:8083/
java -jar smart-attendance.jar
pause
