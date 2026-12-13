# NIMACT Browser Troubleshooting

- **Website says "Connection Not Secure" / SSL Error:** NIMACT strictly enforces TLS certificate validation. Check your device clock/date or avoid untrusted networks.
- **Windows PySide6 fails to start:** Ensure `PySide6-Addons` is installed (`pip install -r WINDOWS/requirements.txt`) and GPU drivers are up to date (or set `QTWEBENGINE_CHROMIUM_FLAGS=--disable-gpu` if needed in virtualized environments).
- **Android Sync fails to connect:** Verify the sync backend URL uses `https://` (or `http://10.0.2.2:8787` when testing from the Android Emulator to a local host backend).
- **Downloads pause/resume restarts from 0:** Resuming requires the remote web server to support HTTP `206 Partial Content` (`Accept-Ranges: bytes`).
