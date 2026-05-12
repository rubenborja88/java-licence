@echo off
setlocal
pushd "%~dp0"

set "CP=%~dp0bin"
set "MAIN=com.licenseapp.LicenseCleanup"

if not exist "%CP%\com\licenseapp\LicenseCleanup.class" (
  echo LicenseCleanup not found under bin\. Running build.bat ...
  call "%~dp0build.bat"
  if errorlevel 1 (
    popd
    exit /b 1
  )
)
if not exist "%CP%\com\licenseapp\LicenseCleanup.class" (
  echo [ERROR] %CP%\com\licenseapp\LicenseCleanup.class is still missing.
  echo Install JDK 7+ and ensure javac is on PATH, then run build.bat.
  popd
  exit /b 1
)

java -cp "%CP%" %MAIN%
set "ERR=%ERRORLEVEL%"
popd
exit /b %ERR%
