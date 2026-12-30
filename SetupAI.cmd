@echo off
setlocal
chcp 65001 >nul
pushd "%~dp0" || exit /b 1
title WealthMate - Setup AI
where.exe node.exe >nul 2>&1
if not errorlevel 1 goto run
echo Please install Node.js 18 or newer, then reopen SetupAI.cmd.
set "status=1"
goto done
:run
node tools\setup-ai.mjs %*
set "status=%errorlevel%"
:done
popd
if "%~1"=="" if not defined WM_NO_PAUSE pause
exit /b %status%
