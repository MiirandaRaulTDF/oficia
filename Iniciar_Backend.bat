@echo off
setlocal
cd /d "%~dp0backend"
if exist "%USERPROFILE%\.jdks\ms-11.0.32\bin\java.exe" set "JAVA_HOME=%USERPROFILE%\.jdks\ms-11.0.32"
if exist "%USERPROFILE%\.jdks\ms-11.0.32\bin\java.exe" set "PATH=%USERPROFILE%\.jdks\ms-11.0.32\bin;%PATH%"
call gradlew.bat bootRun
pause
