@echo off
chcp 65001 >nul
setlocal
where.exe node.exe >nul 2>&1
if errorlevel 1 (
  echo 请安装 Node.js 22 并重新打开窗口。
  pause
  exit /b 1
)
node.exe "%~dp0upgrade.mjs" "%~1"
set "result=%errorlevel%"
pause
exit /b %result%
