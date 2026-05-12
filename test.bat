@echo off
setlocal
cd /d "%~dp0"
REM ===========================================================
REM  TEST RUNNER - Run after build.bat and generating a key
REM
REM  Usage:
REM    test.bat "YOUR-DEVICE-SERIAL" "YOUR-LICENSE-KEY"
REM
REM  Example:
REM    test.bat "DESKTOP-ABC123" "APP1-2B3C-4D5E-6F7G-8H9J-KLMN"
REM ===========================================================

if "%~1"=="" (
  echo Usage: test.bat "deviceSerial" "licenseKey"
  exit /b 1
)
if "%~2"=="" (
  echo Usage: test.bat "deviceSerial" "licenseKey"
  exit /b 1
)

java -cp bin com.licenseapp.LicenseTest %1 %2
