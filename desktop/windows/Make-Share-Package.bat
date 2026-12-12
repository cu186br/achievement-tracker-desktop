@echo off
setlocal
cd /d "%~dp0"
rem Builds a zip you can send to friends: AchievementTracker.exe + a small bundled Java runtime + the jar.
rem Usage: Make-Share-Package.bat "C:\path\to\launch4jc.exe"   (the path is remembered after the first run)

if not exist achievement-tracker.jar ( echo achievement-tracker.jar is missing from this folder. & exit /b 1 )
if not exist runtime\bin\jlink.exe ( echo runtime\bin\jlink.exe is missing. The runtime folder must be a full JDK 21. & exit /b 1 )

set L4J=%~1
if "%L4J%"=="" if exist launch4j-path.txt set /p L4J=<launch4j-path.txt
if "%L4J%"=="" ( echo Give the path to launch4jc.exe as the first argument. & exit /b 1 )
if not exist "%L4J%" ( echo Not found: %L4J% & exit /b 1 )
>launch4j-path.txt echo %L4J%

if exist dist rmdir /s /q dist
mkdir dist\AchievementTracker

echo Making the small Java runtime...
runtime\bin\jlink.exe --add-modules java.base,java.desktop,java.logging,java.naming,java.xml,jdk.crypto.ec --strip-debug --no-header-files --no-man-pages --compress=zip-6 --output dist\AchievementTracker\runtime || exit /b 1

echo Making the exe...
powershell -NoProfile -Command "(Get-Content launch4j-config.xml -Raw) -replace '<requiresJdk>true</requiresJdk>','<requiresJdk>false</requiresJdk>' -replace '<outfile>[^<]*</outfile>','<outfile>dist\AchievementTracker\AchievementTracker.exe</outfile>' | Set-Content launch4j-config-share.xml"
"%L4J%" "%CD%\launch4j-config-share.xml" || exit /b 1

copy /y achievement-tracker.jar dist\AchievementTracker\ >nul
if exist app.ico copy /y app.ico dist\AchievementTracker\ >nul
(
echo Achievement Tracker
echo.
echo Unzip this folder anywhere and double click AchievementTracker.exe. Java is not needed.
echo Windows may warn that the app is from an unknown publisher because it is not code signed.
echo Choose More info, then Run anyway.
echo.
echo Your data is stored in your own user folder under .achievement-tracker, so it is not shared with anyone.
echo You will be asked for your own Steam API key and Steam ID the first time.
) > dist\AchievementTracker\README.txt

echo Zipping...
powershell -NoProfile -Command "Compress-Archive -Path dist\AchievementTracker -DestinationPath AchievementTracker-Windows.zip -Force"
echo Done: %CD%\AchievementTracker-Windows.zip
