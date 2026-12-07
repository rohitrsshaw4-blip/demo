# Super Service — Windows `.exe` Desktop App & Builder

This directory packages **Super Service (`Debt & Facility Management`)** as a standalone Windows Desktop `.exe` application connected to the same live Firebase backend and security rules as the Android app.

## Option 1: Build Standalone Electron `.exe` (Installer + Portable) on Windows
Requires **Node.js 18+** on your Windows PC:
1. Double-click **`build-windows-exe.bat`** (or run `npm install && npm run dist:win` inside `desktop/`).
2. Output `.exe` binaries are generated inside `desktop/dist/`:
   - **`Super Service-1.0.0-x64-nsis.exe`** (Full Windows installer with Desktop & Start Menu shortcuts)
   - **`Super Service-1.0.0-Portable.exe`** (Single standalone portable `.exe`)

## Option 2: Zero-Download Native `SuperService.exe` on Windows 10/11
No Node.js or extra downloads needed:
1. Double-click **`create-native-launcher-exe.bat`**.
2. Uses Windows' built-in `.NET` compiler (`csc.exe`) to produce **`SuperService.exe`** with the custom Super Service icon, serving `../web` natively inside a frameless Edge/Chrome desktop window.

## Option 3: Automatic Cloud `.exe` Build via GitHub Actions
Push this repository to GitHub (via AI Studio's **Push to GitHub** option). The included `.github/workflows/build-windows-exe.yml` workflow builds both Windows `.exe` files automatically on `windows-latest` and attaches them under **Actions -> Super-Service-Windows-EXE**.

> **Note on Google Sign-In:** Ensure `127.0.0.1` and `localhost` are enabled in **Firebase Console -> Authentication -> Settings -> Authorized domains**.
