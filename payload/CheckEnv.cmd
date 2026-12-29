@echo off
chcp 65001 >nul
setlocal
pushd "%~dp0" || exit /b 1
title WealthMate V5.3 - CheckEnv
where.exe node.exe >nul 2>&1
if errorlevel 1 (
  echo [提示] 请安装 Node.js 22 并重新打开 CMD。需要 node.exe 在 PATH 中。
  if not defined WM_NO_PAUSE pause
  popd
  exit /b 1
)
node tools/check.mjs %*
set "status=%errorlevel%"
popd
if /i not "%~1"=="--ci" pause
exit /b %status%
