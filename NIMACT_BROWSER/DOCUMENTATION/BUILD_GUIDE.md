# NIMACT Browser Build & Publishing Guide

## 1. Android APK & AAB Build
1. Open `ANDROID/` in Android Studio or run from CLI:
   ```bash
   ./gradlew :app:assembleRelease
   ./gradlew :app:bundleRelease
   ```
2. Provide release signing via environment variables (never commit `.jks` keys or passwords):
   - `KEYSTORE_PATH=/path/to/my-upload-key.jks`
   - `STORE_PASSWORD=...`
   - `KEY_PASSWORD=...`
3. Output artifacts appear under `app/build/outputs/apk/release/` and `app/build/outputs/bundle/release/`.

### Google Play Publishing Checklist
- [ ] Unique `applicationId` configured (`com.aistudio.nimactbrowser.nmcbwr`).
- [ ] `versionCode` and `versionName` (`1.0.0`) incremented for release.
- [ ] Signed `.aab` generated with Play App Signing upload key.
- [ ] Privacy Policy URL hosted and declared in Play Console Data Safety form.
- [ ] Zero prohibited permissions (Photo Picker / SAF used instead of broad storage permissions).

## 2. Windows EXE & Installer Build
1. On Windows 10/11, run `WINDOWS\build.bat` to package `dist\NIMACT Browser\NIMACT Browser.exe` with PyInstaller.
2. Open `WINDOWS\installer\nimact_installer.iss` in Inno Setup 6 and compile to generate `NIMACT_Browser_Setup_1.0.0.exe`.

### Windows Distribution Checklist
- [ ] Code-sign `NIMACT Browser.exe` and `NIMACT_Browser_Setup_1.0.0.exe` with an Authenticode certificate (`signtool.exe`).
- [ ] Verify SmartScreen & Windows Defender scan on clean Windows 10/11 VM.
- [ ] Test uninstaller and HKCU default-browser registry entries.

## 3. Optional Backend Deployment
Deploy `BACKEND/` with Docker or `uvicorn source.app:app --host 0.0.0.0 --port 8787` behind TLS (HTTPS).
