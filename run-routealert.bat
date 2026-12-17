@echo off
setlocal
set "JAVA_HOME=C:\Program Files\Eclipse Adoptium\jdk-21.0.13.10002-hotspot"
set "PATH=%JAVA_HOME%\bin;%PATH%"

echo Starting RouteAlert on http://localhost:8080 ...
start "" /b powershell -NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -File "%~dp0.vscode\open-chrome.ps1"
call "%~dp0.tools\apache-maven-3.9.9\bin\mvn.cmd" spring-boot:run
endlocal
