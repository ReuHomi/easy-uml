@echo off
setlocal DisableDelayedExpansion
chcp 65001 >nul
if not exist "%~dp0java\bin\java.exe" goto incomplete
if not exist "%~dp0app\umlet.jar" goto incomplete

if /i "%~n0"=="easy-uml-debug" goto debug
start "" "%~dp0java\bin\javaw.exe" "-Deasyuml.node=%~dp0node\node.exe" "-Deasyuml.bridge.dir=%~dp0mermaid-bridge" -jar "%~dp0app\umlet.jar"
exit /b %errorlevel%

:debug
"%~dp0java\bin\java.exe" "-Deasyuml.node=%~dp0node\node.exe" "-Deasyuml.bridge.dir=%~dp0mermaid-bridge" -jar "%~dp0app\umlet.jar"
set "easyuml_exit=%errorlevel%"
pause
exit /b %easyuml_exit%

:incomplete
echo 압축을 모두 푼 폴더에서 실행하세요.
pause
exit /b 1
