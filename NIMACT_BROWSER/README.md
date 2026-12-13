# NIMACT Browser v1.0.0

**Developer:** NIMACT  
**Version:** 1.0.0  
**Platforms:** Android (Kotlin / Jetpack Compose / Chromium Android WebView) & Windows 10/11 (Python 3 / PySide6 / Qt WebEngine Chromium) + Optional E2E Encrypted Sync Backend (FastAPI).

## Project Structure
- `ANDROID/` — Complete Android Studio Gradle project (Kotlin, Room, Android Keystore, Chromium WebView)
- `WINDOWS/` — Complete Windows Desktop PySide6 + Qt WebEngine browser + `build.bat` EXE & Inno Setup installer
- `BACKEND/` — Optional FastAPI End-to-End Encrypted Cloud Sync Server + Dockerfile
- `DOCUMENTATION/` — Installation, User Guide, Build Guide, Security, Test Report, Features, Troubleshooting
- `ASSETS/` — NIMACT logo, launcher icons, hero artwork
- `LICENSES/` — Third-party license notices
- `RELEASE/` — Output folders and `ZIP/NIMACT_BROWSER_COMPLETE.zip`
