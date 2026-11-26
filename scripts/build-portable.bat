@echo off
setlocal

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

set "DEST=%ROOT%\dist\smartpos-portable"
if exist "%DEST%" rmdir /s /q "%DEST%"
mkdir "%DEST%"

copy /y "%JAR%" "%DEST%\umkm-smartpos.jar" >nul
copy /y "%ROOT%\scripts\SmartPOS.bat" "%DEST%\SmartPOS.bat" >nul
copy /y "%ROOT%\docs\DISTRIBUTION.md" "%DEST%\PANDUAN.txt" >nul

echo.
echo Portable bundle dibuat: %DEST%
echo Jalankan SmartPOS.bat pada komputer yang sudah memasang Java 21.
echo.
dir "%DEST%"
