# Paisa Flow for Android

Paisa Flow is a native Android expense tracker built with Kotlin and Jetpack Compose.

## Install on an Android phone

The Android package supports Android 7.0 (API 24) and newer. To build an installable APK:

1. Install Android Studio with Android SDK Platform 36 and JDK 17 or newer.
2. Open this project folder (`PaisaFlow-main`) in Android Studio and let Gradle sync.
3. In the project terminal, run `gradlew.bat assembleRelease` on Windows or `./gradlew assembleRelease` on macOS/Linux.
4. Copy `app/build/outputs/apk/release/app-release.apk` to your phone.
5. Open the APK on the phone and allow your file manager/browser to install unknown apps if Android asks.

For a debug build, run `gradlew.bat assembleDebug`; its APK is at `app/build/outputs/apk/debug/app-debug.apk`.

The release build is signed with the Android debug key when no release key is configured, which is suitable for personal sideloading. For Google Play or updates distributed outside this project, configure a private release keystore and keep it backed up. An APK signed with a different key cannot update an existing installation signed with the current key.

## Automatic UPI transaction capture

Open **Settings → UPI App Integration**, enable **Notification Access** for Paisa Flow in Android Settings, allow Paisa Flow notifications, and keep notifications enabled for the UPI apps you want to track. Turn on **Auto-Track UPI Payments** and select the supported UPI apps to monitor. Paisa Flow reads supported UPI payment notifications on-device; it does not need bank SMS access. This works only for supported apps that post a transaction notification.

## Optional Gemini category suggestions

AI category suggestions require a Gemini API key. Copy `.env.example` to `.env` and replace the placeholder `GEMINI_API_KEY` value. The app remains usable without this optional feature. Do not commit `.env` or share a built APK containing a personal API key.

## Optional Google Drive backup

Cloud backup requires Google OAuth configuration. Follow [CLOUD_BACKUP_SETUP.md](CLOUD_BACKUP_SETUP.md). Local transaction storage and local backup do not require this setup.
