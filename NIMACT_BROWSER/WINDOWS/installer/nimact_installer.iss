; Inno Setup Installer Script for NIMACT Browser v1.0.0
[Setup]
AppName=NIMACT Browser
AppVersion=1.0.0
AppPublisher=NIMACT
DefaultDirName={autopf}\NIMACT Browser
DefaultGroupName=NIMACT Browser
OutputBaseFilename=NIMACT_Browser_Setup_1.0.0
Compression=lzma2
SolidCompression=yes
UninstallDisplayIcon={app}\NIMACT Browser.exe

[Files]
Source: "..\dist\NIMACT Browser\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{group}\NIMACT Browser"; Filename: "{app}\NIMACT Browser.exe"
Name: "{autodesktop}\NIMACT Browser"; Filename: "{app}\NIMACT Browser.exe"

[Registry]
; Default browser registration keys (HKCU)
Root: HKCU; Subkey: "Software\RegisteredApplications"; ValueType: string; ValueName: "NIMACT Browser"; ValueData: "Software\Clients\StartMenuInternet\NIMACT Browser\Capabilities"; Flags: uninsdeletevalue
Root: HKCU; Subkey: "Software\Clients\StartMenuInternet\NIMACT Browser\Capabilities"; ValueType: string; ValueName: "ApplicationName"; ValueData: "NIMACT Browser"; Flags: uninsdeletekey
Root: HKCU; Subkey: "Software\Clients\StartMenuInternet\NIMACT Browser\Capabilities\URLAssociations"; ValueType: string; ValueName: "http"; ValueData: "NimactHTML"
Root: HKCU; Subkey: "Software\Clients\StartMenuInternet\NIMACT Browser\Capabilities\URLAssociations"; ValueType: string; ValueName: "https"; ValueData: "NimactHTML"
Root: HKCU; Subkey: "Software\Classes\NimactHTML\shell\open\command"; ValueType: string; ValueData: """{app}\NIMACT Browser.exe"" ""%1"""; Flags: uninsdeletekey

[Run]
Filename: "{app}\NIMACT Browser.exe"; Description: "Launch NIMACT Browser"; Flags: nowait postinstall skipifsilent
