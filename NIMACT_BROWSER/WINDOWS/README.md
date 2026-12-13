# NIMACT Browser — Windows Desktop Edition

## Requirements
- Windows 10 / 11 (64-bit)
- Python 3.10+
- PySide6 + Qt WebEngine (Chromium-based rendering engine)

## Run Locally
```bat
python -m venv .venv
.venv\Scripts\activate
pip install -r requirements.txt
python main.py
```

## Build Standalone EXE
Run `build.bat` to generate `dist\NIMACT Browser\NIMACT Browser.exe`.

## Generate Installer
Install [Inno Setup 6](https://jrsoftware.org/isinfo.php) and compile `installer\nimact_installer.iss` to produce `NIMACT_Browser_Setup_1.0.0.exe` with default browser registration and uninstaller support.
