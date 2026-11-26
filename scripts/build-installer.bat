@echo off
setlocal EnableDelayedExpansion

set "ROOT=%~dp0.."

if /I not "%~1"=="--no-build" (
    call "%ROOT%\build-local.bat" -q -DskipTests package
    if errorlevel 1 (
        echo [ERROR] Build JAR gagal.
        exit /b 1
    )
)

set "JAR=%ROOT%\target\umkm-smartpos-1.0.0-SNAPSHOT.jar"
if not exist "%JAR%" (
    echo [ERROR] JAR tidak ditemukan: %JAR%
    exit /b 1
)

set "JPACKAGE="
if defined JAVA_HOME (
    if exist "%JAVA_HOME%\bin\jpackage.exe" set "JPACKAGE=%JAVA_HOME%\bin\jpackage.exe"
)
if not defined JPACKAGE (
    for /f "delims=" %%J in ('where jpackage 2^>nul') do set "JPACKAGE=%%J"
)
if not defined JPACKAGE (
    echo [ERROR] jpackage tidak ditemukan.
    echo Gunakan JDK 21 lengkap ^(mis. Temurin 21^) yang menyertakan bin\jpackage.exe.
    echo JDK portabel di workspace ini sengaja hanya berisi java/javac/javap, jadi EXE/MSI
    echo tidak dapat dibangun di lingkungan ini.
    exit /b 1
)

set "INPUT=%ROOT%\target\installer-input"
set "OUT=%ROOT%\dist\installer"
if exist "%INPUT%" rmdir /s /q "%INPUT%"
mkdir "%INPUT%"
copy /y "%JAR%" "%INPUT%\umkm-smartpos.jar" >nul
if exist "%OUT%" rmdir /s /q "%OUT%"
mkdir "%OUT%"

echo Membuat EXE dengan jpackage...
"%JPACKAGE%" --type exe --input "%INPUT%" --main-jar umkm-smartpos.jar ^
    --main-class com.umkm.smartpos.Main --name "UMKM SmartPOS" --app-version 1.0.0 ^
    --vendor "UMKM SmartPOS" --dest "%OUT%" --win-shortcut --win-menu
if errorlevel 1 (
    echo [ERROR] Pembuatan EXE gagal.
    exit /b 1
)

echo Membuat MSI dengan jpackage...
echo Jika gagal, pasang WiX Toolset 3 lalu jalankan ulang script ini.
"%JPACKAGE%" --type msi --input "%INPUT%" --main-jar umkm-smartpos.jar ^
    --main-class com.umkm.smartpos.Main --name "UMKM SmartPOS" --app-version 1.0.0 ^
    --vendor "UMKM SmartPOS" --dest "%OUT%" --win-shortcut --win-menu
if errorlevel 1 (
    echo [ERROR] Pembuatan MSI gagal. EXE tetap tersedia di %OUT%.
    exit /b 1
)

echo.
echo Installer dibuat di: %OUT%
echo.
dir "%OUT%"
