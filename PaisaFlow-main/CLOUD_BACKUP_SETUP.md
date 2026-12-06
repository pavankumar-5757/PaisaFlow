# Google Drive Cloud Backup Setup

Paisa Flow stores cloud backups privately in your Google account's hidden **Google Drive App Data** folder as `paisa_flow_cloud_backup.json` using the Google Drive REST API v3 and Google Identity Services (`AuthorizationClient`). Existing `rupeevault_cloud_backup.json` backups are still found and are renamed when the next backup is uploaded.

Because Google requires every Android app that requests Google Drive OAuth tokens to be registered in a Google Cloud project, complete the steps below once before testing cloud backup/restore on a device:

## 1. Create / Select a Google Cloud Project
1. Open [Google Cloud Console](https://console.cloud.google.com/).
2. Create a new project (e.g., `Paisa Flow`) or select your existing project.

## 2. Enable the Google Drive API
1. Go to **APIs & Services -> Library**.
2. Search for **Google Drive API** and click **Enable**.

## 3. Configure the OAuth Consent Screen
1. Go to **APIs & Services -> OAuth consent screen** (or **Google Auth Platform -> Branding / Audience / Data Access**).
2. Choose **External** (or **Internal** if using Google Workspace).
3. Fill in the app name (`Paisa Flow`) and support/developer email.
4. Under **Scopes / Data Access**, add the non-sensitive scope:
   - `https://www.googleapis.com/auth/drive.appdata` (See, create, and delete its own configuration data in your Google Drive)
5. Under **Test users** (while the app is in *Testing* publishing status), add the Gmail address(es) you will sign in with on your phone/emulator.

## 4. Create an Android OAuth 2.0 Client ID (Required for Google Drive)
1. Go to **APIs & Services -> Credentials -> Create Credentials -> OAuth client ID**.
2. Select **Application type**: **Android**.
3. Enter **Package name**:
   ```
   com.aistudio.expensetracker.mpnhpi
   ```
4. Enter **SHA-1 certificate fingerprint** for the debug keystore used by this machine. This project uses Android Studio's default `~/.android/debug.keystore` unless a project-level `debug.keystore` exists:
   ```
   90:B5:08:83:55:B5:72:97:AD:C1:D6:80:B6:E9:1D:33:78:90:0A:E8
   ```
   To confirm the current machine's fingerprint, run `keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android`. If you build on another machine, regenerate the debug keystore, or create a release keystore, register that keystore's SHA-1 as an Android OAuth client too.
5. Click **Create**.

## 5. Optional: Enable Credential Manager One-Tap Sign-In (`google-services.json`)
- Without `google-services.json`, Paisa Flow uses the device's system Google Account Picker (`AccountManager`), and then requests Google Drive consent when you tap **Back Up** / **Sync Now** or **Restore**.
- If you also want the native Credential Manager bottom sheet, create a **Web application** OAuth client (or link a Firebase project in [Firebase Console](https://console.firebase.google.com/)), enable Google Sign-In, and place `google-services.json` inside `app/google-services.json`.

## 6. Using Cloud Backup & Restore in Paisa Flow
1. Open **Settings -> Google Account & Cloud Backup** (or tap the profile icon on the Dashboard).
2. Sign in with your Google account (one listed under **Test users** if still in testing mode).
3. Tap **Back Up** (or **Sync Now**) — on first use, accept the Google Drive App Data permission prompt.
4. To restore on the same or another device, sign in with the same Google account and tap **Restore**.
5. You can also toggle **Automatic Cloud Sync** on or off in the Cloud Sync dialog.
