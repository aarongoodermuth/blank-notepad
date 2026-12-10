@echo off
REM Minimal Gradle wrapper for Blank Notepad (Windows).
REM Downloads Gradle 8.9 once and runs it. Requires Java 17.
setlocal
set GRADLE_VERSION=8.9
set DIST_URL=https://services.gradle.org/distributions/gradle-%GRADLE_VERSION%-bin.zip
set INSTALL_DIR=%USERPROFILE%\.gradle\wrapper\dists\gradle-%GRADLE_VERSION%-bin
set GRADLE_HOME=%INSTALL_DIR%\gradle-%GRADLE_VERSION%
if not exist "%GRADLE_HOME%\bin\gradle.bat" (
  echo Downloading Gradle %GRADLE_VERSION%...
  powershell -NoProfile -Command "New-Item -ItemType Directory -Force -Path '%INSTALL_DIR%' | Out-Null; Invoke-WebRequest -Uri '%DIST_URL%' -OutFile "$env:TEMP\gradle.zip"; Expand-Archive -Path "$env:TEMP\gradle.zip" -DestinationPath '%INSTALL_DIR%' -Force"
)
"%GRADLE_HOME%\bin\gradle.bat" %*
