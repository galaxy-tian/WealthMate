@echo off
chcp 65001 >nul
setlocal
pushd "%~dp0" || exit /b 1
title WealthMate V4 Rebuild
node rebuild.mjs "%~1"
set "status=%errorlevel%"
popd
if not "%status%"=="0" pause
exit /b %status%
