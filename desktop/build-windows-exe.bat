@echo off
setlocal
cd /d "%~dp0"

echo ==================================================
echo   Super Service - Windows .EXE Installer Builder
echo ==================================================
echo.

where node >nul 2>nul
if %errorlevel% neq 0 (
  echo [ERROR] Node.js 18+ is required to build the full standalone Electron .exe.
  echo Download Node.js LTS from: https://nodejs.org/
  echo Or run create-native-launcher-exe.bat for a zero-download Windows .exe!
  pause
  exit /b 1
)

echo [1/3] Installing Electron desktop packager dependencies...
call npm install
if %errorlevel% neq 0 (
  echo [ERROR] npm install failed. Check your internet connection and retry.
  pause
  exit /b 1
)

echo.
echo [2/3] Bundling web portal and compiling Windows .exe installer + portable app...
call npm run dist:win
if %errorlevel% neq 0 (
  echo [ERROR] Windows .exe build failed.
  pause
  exit /b 1
)

echo.
echo [3/3] Build complete! Generated .exe files in: %cd%\dist
dir /b "%cd%\dist\*.exe"
start "" "%cd%\dist"
pause
