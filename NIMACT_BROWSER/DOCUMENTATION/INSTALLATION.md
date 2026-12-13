# NIMACT Browser Installation Guide

## Android (8.0+ / API 26+, compiled with minSdk 24, targetSdk 36)
1. Install the debug or signed release APK (`app-release.apk`) on an Android device, or open `ANDROID/` in Android Studio Ladybug+ and click **Run**.
2. Optionally set NIMACT Browser as your default browser in **Android Settings → Apps → Default apps → Browser app**.

## Windows 10 / 11
1. Extract `NIMACT_BROWSER_COMPLETE.zip` and navigate to `WINDOWS/`.
2. Run directly with Python 3.10+:
   ```bat
   pip install -r requirements.txt
   python main.py
   ```
3. Or run `NIMACT_Browser_Setup_1.0.0.exe` generated via Inno Setup (`WINDOWS/installer/nimact_installer.iss`), which installs the app to `Program Files\NIMACT Browser` and registers HTTP/HTTPS URL associations.
