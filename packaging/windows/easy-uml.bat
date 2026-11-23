@echo off
setlocal DisableDelayedExpansion
chcp 65001 >nul
where.exe $PATH:java.exe >nul 2>&1
if errorlevel 1 (
    echo Java 11 이상을 설치하세요
    pause
    exit /b 1
)

if /i "%~n0"=="easy-uml-debug" goto debug
where.exe $PATH:javaw.exe >nul 2>&1
if errorlevel 1 goto debug
start "" javaw.exe "-Deasyuml.node=%~dp0node\node.exe" "-Deasyuml.bridge.dir=%~dp0mermaid-bridge" -jar "%~dp0app\umlet.jar"
exit /b %errorlevel%

:debug
java.exe "-Deasyuml.node=%~dp0node\node.exe" "-Deasyuml.bridge.dir=%~dp0mermaid-bridge" -jar "%~dp0app\umlet.jar"
set "easyuml_exit=%errorlevel%"
pause
exit /b %easyuml_exit%
