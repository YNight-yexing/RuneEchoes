@echo off
setlocal
where pwsh.exe >nul 2>&1
if errorlevel 1 (
  echo Please install PowerShell 7. See README.md.
  pause
  exit /b 1
)
pwsh.exe -NoProfile -File "%~dp0BuildAndPlay.ps1" %*
if errorlevel 1 (
  echo Build failed. Check README.md and the Build folder.
  pause
  exit /b 1
)
exit /b 0
