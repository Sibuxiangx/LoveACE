; Replaces the Inno Setup install of the Flutter 彩带 client before this
; installer writes its own. That install is per machine (AppId
; {024BDD87-AACF-4ABF-8B96-DF312AAC2027}), so its uninstaller needs
; administrator rights, and Windows asks through the elevation prompt.
; mygo includes this file through windows.installerInclude and runs
; customInit from .onInit.

!define LEGACY_UNINSTALL_KEY "Software\Microsoft\Windows\CurrentVersion\Uninstall\{024BDD87-AACF-4ABF-8B96-DF312AAC2027}_is1"

Function ReplaceLegacyInstall
  ; Inno writes its uninstall key in the 64-bit view.
  SetRegView 64
  ReadRegStr $0 HKLM "${LEGACY_UNINSTALL_KEY}" "UninstallString"
  StrCmp $0 "" LegacyInstall_Done

  ; UninstallString is quoted: "C:\Program Files\LoveACE\unins000.exe"
  StrCpy $1 $0 -1 1
  ; A key whose uninstaller is gone was left by an earlier removal: nothing to replace.
  IfFileExists $1 0 LegacyInstall_Done

  IfSilent LegacyInstall_Remove
  MessageBox MB_OKCANCEL|MB_ICONQUESTION "检测到旧版彩带小工具（LoveACE 安装版）。$\r$\n继续安装会先卸载旧版，再安装新版。" IDOK LegacyInstall_Remove
  Abort

LegacyInstall_Remove:
  ; The old client may be running from its folder.
  nsExec::Exec 'taskkill /F /IM loveace.exe'
  Pop $2
  ExecShellWait "runas" "$1" "/VERYSILENT /SUPPRESSMSGBOXES /NORESTART"

  ; The uninstaller may return before it has finished; its key goes last.
  StrCpy $2 0
LegacyInstall_Wait:
  ReadRegStr $3 HKLM "${LEGACY_UNINSTALL_KEY}" "UninstallString"
  StrCmp $3 "" LegacyInstall_Done
  IntOp $2 $2 + 1
  IntCmp $2 120 LegacyInstall_Wait LegacyInstall_Failed LegacyInstall_Failed
  Sleep 1000
  Goto LegacyInstall_Wait

LegacyInstall_Failed:
  ; A silent install has no one to read a message box, so it only stops.
  IfSilent +2 0
  MessageBox MB_OK|MB_ICONSTOP "未能卸载旧版彩带小工具，安装已取消。请先在“应用”中卸载旧版，再重新安装。"
  Abort

LegacyInstall_Done:
  SetRegView lastused
FunctionEnd

!macro customInit
  Call ReplaceLegacyInstall
!macroend
