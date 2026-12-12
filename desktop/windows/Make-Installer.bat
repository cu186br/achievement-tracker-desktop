@echo off
setlocal
cd /d "%~dp0"
rem Builds AchievementTracker-Setup.exe (a normal installer with Start menu entry, optional desktop shortcut and uninstaller).
rem Needs: runtime\ (a full JDK 21), achievement-tracker.jar, and Inno Setup 6 (free, jrsoftware.org/isinfo.php).
rem Usage: Make-Installer.bat            (finds Inno Setup by itself)
rem        Make-Installer.bat "C:\path\to\ISCC.exe"

if not exist achievement-tracker.jar ( echo achievement-tracker.jar is missing from this folder. & exit /b 1 )
if not exist runtime\bin\jlink.exe ( echo runtime\bin\jlink.exe is missing. The runtime folder must be a full JDK 21. & exit /b 1 )
if not exist runtime\bin\jpackage.exe ( echo runtime\bin\jpackage.exe is missing. The runtime folder must be a full JDK 21. & exit /b 1 )

set ISCC=%~1
if "%ISCC%"=="" if exist "%LocalAppData%\Programs\Inno Setup 6\ISCC.exe" set ISCC=%LocalAppData%\Programs\Inno Setup 6\ISCC.exe
if "%ISCC%"=="" if exist "%ProgramFiles(x86)%\Inno Setup 6\ISCC.exe" set ISCC=%ProgramFiles(x86)%\Inno Setup 6\ISCC.exe
if "%ISCC%"=="" if exist "%ProgramFiles%\Inno Setup 6\ISCC.exe" set ISCC=%ProgramFiles%\Inno Setup 6\ISCC.exe
if "%ISCC%"=="" ( echo Inno Setup 6 was not found. Install it, or pass the path to ISCC.exe as the first argument. & exit /b 1 )

if exist build rmdir /s /q build
if exist dist rmdir /s /q dist
mkdir build\input
copy /y achievement-tracker.jar build\input\ >nul

echo Making the small Java runtime...
rem Uncompressed on purpose: the installer then compresses everything together with LZMA, which makes the setup file much smaller.
runtime\bin\jlink.exe --add-modules java.base,java.desktop,java.logging,java.naming,java.xml,jdk.crypto.ec --strip-debug --no-header-files --no-man-pages --compress=0 --output build\rt || exit /b 1

echo Making the app folder...
set ICON=
if exist app.ico set ICON=--icon app.ico
runtime\bin\jpackage.exe --type app-image --name AchievementTracker --input build\input --main-jar achievement-tracker.jar --runtime-image build\rt --dest dist %ICON% --java-options -Dfile.encoding=UTF-8 --java-options -Xmx2g --java-options -XX:G1PeriodicGCInterval=60000 --java-options -XX:MaxHeapFreeRatio=30 --java-options -XX:MinHeapFreeRatio=10 || exit /b 1

echo Making the installer...
"%ISCC%" Installer.iss || exit /b 1
echo Done: %CD%\AchievementTracker-Setup.exe
