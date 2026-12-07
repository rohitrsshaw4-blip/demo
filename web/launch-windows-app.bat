@echo off
setlocal
cd /d "%~dp0"

set PORT=4173
set APP_URL=http://127.0.0.1:%PORT%

echo Starting Super Service Windows Desktop App on %APP_URL% ...

where node >nul 2>nul
if %errorlevel%==0 (
  start "Super Service Server" /min cmd /c "node server.mjs"
) else (
  where python >nul 2>nul
  if %errorlevel%==0 (
    start "Super Service Server" /min cmd /c "python -m http.server %PORT% --bind 127.0.0.1"
  ) else (
    echo [ERROR] Please install Node.js or Python 3 to run the local Super Service Windows server.
    pause
    exit /b 1
  )
)

timeout /t 2 /nobreak >nul

if exist "%ProgramFiles(x86)%\Microsoft\Edge\Application\msedge.exe" (
  start "" "%ProgramFiles(x86)%\Microsoft\Edge\Application\msedge.exe" --app=%APP_URL%
  goto :eof
)
if exist "%ProgramFiles%\Microsoft\Edge\Application\msedge.exe" (
  start "" "%ProgramFiles%\Microsoft\Edge\Application\msedge.exe" --app=%APP_URL%
  goto :eof
)
if exist "%ProgramFiles%\Google\Chrome\Application\chrome.exe" (
  start "" "%ProgramFiles%\Google\Chrome\Application\chrome.exe" --app=%APP_URL%
  goto :eof
)
if exist "%ProgramFiles(x86)%\Google\Chrome\Application\chrome.exe" (
  start "" "%ProgramFiles(x86)%\Google\Chrome\Application\chrome.exe" --app=%APP_URL%
  goto :eof
)

start "" "%APP_URL%"
