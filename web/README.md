# Super Service — Web & Windows Desktop App

This directory hosts the **Web Portal** and **Installable Windows Desktop App (PWA)** for **Super Service** (`Debt and Facility Management`), sharing the exact same Firebase project (`atomic-quasar-383316`), named Cloud Firestore database (`ai-studio-android-superser-ff9eee36-3565-4ea1-8abd-e9b9facee082`), and `firestore.rules` security policies as the Android app.

## 1. Run on Windows as a Standalone Desktop App

1. Double-click **`launch-windows-app.bat`** (or right-click **`launch-windows-app.ps1`** -> *Run with PowerShell*).
   - Uses Node.js (`node server.mjs`) or Python (`python -m http.server 4173`) locally on `http://127.0.0.1:4173`.
   - Launches Microsoft Edge or Google Chrome in frameless `--app=` Windows desktop mode.
2. **Optional Start Menu / Taskbar Pinning (PWA Install)**:
   - Open `http://127.0.0.1:4173` in Microsoft Edge or Google Chrome on Windows.
   - Click the **Install Super Service** button in the app bar (or Edge **Apps -> Install this site as an app**).
   - Once installed, Super Service launches directly from the Windows Start Menu, Desktop shortcut, or Taskbar.

## 2. Firebase Web Authentication Setup

- Google Sign-In works immediately via Firebase Auth popup (`GoogleAuthProvider`).
- If you host on a custom domain, add that domain (and `127.0.0.1` / `localhost` if needed) in **Firebase Console -> Authentication -> Settings -> Authorized domains**.
- You can inspect or override the Web Firebase config at runtime via the **Firebase Setup** button on the login screen.

## 3. Access & Data Protection Summary

- **Admin Oversight**: Restricted strictly to `superservice.kolkata@gmail.com`. Approves pending staff registrations, assigns staff roles & module permissions, and reviews/edits/approves GPS attendance entries.
- **Staff Login**: Any Google account can log in with no login barrier; enrolled active staff mark their own GPS attendance and access only Admin-enabled modules. New staff can submit self-enrollment directly from the portal.
- **Guest Self-Login**: Any Google user can log in directly to submit Service Bookings, Service Requests, and Work Complaints, viewing only their own records.
