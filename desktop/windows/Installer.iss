; Inno Setup script. Built by Make-Installer.bat (it expects dist\AchievementTracker from jpackage).
#define AppName "Achievement Tracker"
#define AppVer "1.0.0"

[Setup]
AppId={{6B1E7C52-3C1D-4E55-9A56-AC41E7D0A7F1}
AppName={#AppName}
AppVersion={#AppVer}
DefaultDirName={autopf}\AchievementTracker
DefaultGroupName={#AppName}
PrivilegesRequired=lowest
PrivilegesRequiredOverridesAllowed=dialog
OutputDir=.
OutputBaseFilename=AchievementTracker-Setup
Compression=lzma2/ultra64
LZMAUseSeparateProcess=yes
LZMADictionarySize=65536
SolidCompression=yes
WizardStyle=modern
UninstallDisplayIcon={app}\AchievementTracker.exe
#ifexist "app.ico"
SetupIconFile=app.ico
#endif
DisableProgramGroupPage=yes

[Tasks]
Name: "desktopicon"; Description: "Create a desktop shortcut"; Flags: unchecked

[Files]
Source: "dist\AchievementTracker\*"; DestDir: "{app}"; Flags: recursesubdirs createallsubdirs ignoreversion

[Icons]
Name: "{autoprograms}\{#AppName}"; Filename: "{app}\AchievementTracker.exe"
Name: "{autodesktop}\{#AppName}"; Filename: "{app}\AchievementTracker.exe"; Tasks: desktopicon

[Run]
Filename: "{app}\AchievementTracker.exe"; Description: "Start Achievement Tracker"; Flags: nowait postinstall skipifsilent
