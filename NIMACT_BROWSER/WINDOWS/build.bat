@echo off
echo === Building NIMACT Browser for Windows ===
python -m pip install --upgrade pip
pip install -r requirements.txt
pyinstaller --noconfirm --windowed --name "NIMACT Browser" ^
  --add-data "source;source" ^
  --add-data "database;database" ^
  --add-data "assets;assets" ^
  main.py
echo Build output located at dist\NIMACT Browser\NIMACT Browser.exe
