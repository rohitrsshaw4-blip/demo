@echo off
setlocal
cd /d "%~dp0"

set CSC=%WINDIR%\Microsoft.NET\Framework64\v4.0.30319\csc.exe
if not exist "%CSC%" set CSC=%WINDIR%\Microsoft.NET\Framework\v4.0.30319\csc.exe

if not exist "%CSC%" (
  echo [ERROR] Built-in Windows .NET compiler csc.exe was not found.
  echo Use build-windows-exe.bat with Node.js instead.
  pause
  exit /b 1
)

echo Compiling native Windows SuperService.exe with custom icon...
"%CSC%" /nologo /target:winexe /optimize+ /win32icon:assets\icon.ico /out:SuperService.exe SuperServiceLauncher.cs
if %errorlevel% neq 0 (
  echo [ERROR] Compilation failed.
  pause
  exit /b 1
)

echo.
echo [SUCCESS] Created: %cd%\SuperService.exe
echo Double-click SuperService.exe anytime to launch Super Service on Windows!
pause
