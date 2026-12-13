# NIMACT Browser Test Report

## Automated Tests Executed in Build Environment
1. **Android Compile & Build Verification:** Verified via `./gradlew` / `compile_applet` (Kotlin + Jetpack Compose + Room KSP + Material 3).
2. **Android Robolectric JVM Suite (`NimactBrowserRobolectricTest`, `ExampleRobolectricTest`):**
   - App branding string (`NIMACT Browser`)
   - URL auto-detection & search engine routing (Google, Bing, DuckDuckGo, localhost, domain upgrade)
   - Room Bookmarks HTML export/import roundtrip
   - Room History recording & clearing
   - Encrypted password vault storage, decryption, and PBKDF2 master passphrase verification
   - E2E sync key derivation and AES-256-GCM payload roundtrip
3. **Windows Python Unit Suite (`WINDOWS/tests/test_windows_browser.py`):**
   - Omnibox URL/search routing
   - SQLite bookmarks & Netscape HTML export/import
   - AES-256-GCM credential vault & PBKDF2 master passphrase verification
   - History visit counting & clearing

## Manual / Device-Dependent Tests (Require Physical Android / Windows Hardware)
- Live YouTube 1080p video playback, WebRTC camera/mic prompts, Voice Search (`RecognizerIntent`), system Print Manager PDF output, Windows PyInstaller `.exe` generation, and Inno Setup installation/uninstallation must be executed on target Android 8.0+ and Windows 10/11 machines as there is no Windows desktop host or physical ADB emulator attached to the cloud build container.
