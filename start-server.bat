@echo off
rem Starts the Achievement Tracker friends server. Needs a JDK 17 or newer (javac must work).
cd /d "%~dp0"
if not exist out\app\achievementtracker\server\SocialServer.class (
  echo Building the server...
  javac -d out app\src\main\java\app\achievementtracker\core\Json.java server\app\achievementtracker\server\SocialServer.java
  if errorlevel 1 (
    echo Could not build. Install a JDK 17 or newer from adoptium.net and try again.
    pause
    exit /b 1
  )
)
echo.
echo Your addresses (use one of these in the app, with :8787 on the end):
echo   Same PC:           http://localhost:8787
for /f "tokens=2 delims=:" %%a in ('ipconfig ^| findstr /c:"IPv4"') do echo   Home network:      http://%%a:8787
echo   Friends elsewhere: forward port 8787 on your router to this PC, or use Tailscale.
echo.
java -cp out app.achievementtracker.server.SocialServer 8787 social-data.json
pause
