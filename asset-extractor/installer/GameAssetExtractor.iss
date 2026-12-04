; 게임 아트 리소스 추출기 — Windows 설치 프로그램 (Inno Setup 6)
; 빌드: python build.py 로 dist\GameAssetExtractor 를 만든 뒤
;       iscc /DAppVersion=1.0.0 installer\GameAssetExtractor.iss
; 관리자 권한 없이 현재 사용자에게 설치합니다(%LOCALAPPDATA%\Programs). 설치 중에 모든 사용자용으로 바꿀 수도 있습니다.

#ifndef AppVersion
  #define AppVersion "1.0.0"
#endif
#define AppName "게임 아트 리소스 추출기"
#define AppExe "GameAssetExtractor.exe"

[Setup]
AppId={{6F1C2B7A-4E2D-4A8B-9C1E-5D3F7A9B2C40}
AppName={#AppName}
AppVersion={#AppVersion}
AppVerName={#AppName} {#AppVersion}
AppPublisher=GameAssetExtractor
DefaultDirName={autopf}\GameAssetExtractor
DefaultGroupName={#AppName}
DisableProgramGroupPage=yes
PrivilegesRequired=lowest
PrivilegesRequiredOverridesAllowed=dialog
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
MinVersion=10.0
OutputDir=..\dist
OutputBaseFilename=GameAssetExtractor-Setup-{#AppVersion}
SetupIconFile=..\assets\app.ico
UninstallDisplayIcon={app}\{#AppExe}
Compression=lzma2/max
SolidCompression=yes
WizardStyle=modern
LicenseFile=..\installer\notice_ko.txt
CloseApplications=yes

[Languages]
Name: "korean"; MessagesFile: "compiler:Languages\Korean.isl"
Name: "english"; MessagesFile: "compiler:Default.isl"

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"

[Files]
Source: "..\dist\GameAssetExtractor\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{autoprograms}\{#AppName}"; Filename: "{app}\{#AppExe}"
Name: "{autoprograms}\{#AppName} 라이선스"; Filename: "{app}\THIRD_PARTY_NOTICES.txt"
Name: "{autodesktop}\{#AppName}"; Filename: "{app}\{#AppExe}"; Tasks: desktopicon

[Run]
Filename: "{app}\{#AppExe}"; Description: "{cm:LaunchProgram,{#AppName}}"; Flags: nowait postinstall skipifsilent

; 등록한 게임 목록·설정(%APPDATA%\GameAssetExtractor)과 추출 결과는 제거할 때 지우지 않습니다.
