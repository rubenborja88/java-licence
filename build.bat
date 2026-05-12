@echo off
setlocal
cd /d "%~dp0"
REM ===========================================================
REM  BUILD SCRIPT - JDK7 Offline License System
REM  (Script switches to its own folder; run by double-click or path.)
REM ===========================================================

echo.
echo [1/4] Compiling license classes...
if not exist bin mkdir bin
javac -encoding UTF-8 -source 1.7 -target 1.7 -d bin ^
  src\com\licenseapp\LicenseInfo.java ^
  src\com\licenseapp\KeyCodec.java ^
  src\com\licenseapp\LicenseSerializer.java ^
  src\com\licenseapp\CompactLicense.java ^
  src\com\licenseapp\validator\LicenseValidator.java ^
  src\com\licenseapp\store\LicenseStore.java ^
  src\com\licenseapp\store\DriveScanner.java ^
  src\com\licenseapp\guard\DateGuard.java ^
  src\com\licenseapp\LicenseManager.java ^
  src\com\licenseapp\LicenseTest.java ^
  src\com\licenseapp\LicenseCleanup.java
if errorlevel 1 ( echo [FAIL] Compile failed & exit /b 1 )
echo [OK] License classes compiled to bin\

echo.
echo [2/4] Compiling generator tool...
if not exist generator-tool\bin mkdir generator-tool\bin
javac -encoding UTF-8 -source 1.7 -target 1.7 -d generator-tool\bin ^
  src\com\licenseapp\LicenseInfo.java ^
  src\com\licenseapp\LicenseSerializer.java ^
  src\com\licenseapp\CompactLicense.java ^
  src\com\licenseapp\KeyCodec.java ^
  generator-tool\src\com\licenseapp\generator\GeneratorMain.java
if errorlevel 1 ( echo [FAIL] Generator compile failed & exit /b 1 )
echo [OK] Generator compiled to generator-tool\bin\

echo.
echo [3/4] Generating HMAC secret for compact license keys...
if not exist keys mkdir keys
java -cp generator-tool\bin com.licenseapp.generator.GeneratorMain genkeys keys
if errorlevel 1 ( echo [FAIL] Secret generation failed & exit /b 1 )

echo.
echo [4/4] Copying hmac-secret.dat for classpath resource /keys/hmac-secret.dat ...
if not exist bin\keys mkdir bin\keys
copy /Y keys\hmac-secret.dat bin\keys\hmac-secret.dat >nul
if errorlevel 1 ( echo [FAIL] Could not copy hmac-secret.dat to bin\keys\ & exit /b 1 )
echo [OK] hmac-secret.dat is in keys\ and bin\keys\  (use: java -cp bin ...)

echo.
echo ===========================================================
echo  Build complete!
echo.
echo  Next steps:
echo    1. Generate a test license key:
echo       java -cp generator-tool\bin com.licenseapp.generator.GeneratorMain
echo.
echo    2. Run the console test:
echo       java -cp bin com.licenseapp.LicenseTest "YOUR-SERIAL" "YOUR-KEY"
echo ===========================================================
